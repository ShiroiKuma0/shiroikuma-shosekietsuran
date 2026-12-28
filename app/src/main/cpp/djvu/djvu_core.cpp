// shiroikuma fork: see djvu_core.h.

#include "djvu_core.h"

#include <algorithm>
#include <cstdlib>
#include <cstring>
#include <list>
#include <mutex>
#include <utility>

#include "ddjvuapi.h"
#include "miniexp.h"

namespace wbdjvu {

namespace {

// Decoded pages kept per document, so that the tiles of one page do not each decode it anew.
// Five: two rows of two pages side by side, and the one being turned to.
const size_t kPagesKept = 5;

// DjVuLibre's own cache of decoded files, in bytes.
const unsigned long kCacheBytes = 24UL * 1024UL * 1024UL;

// A page claiming a resolution outside what the format allows is taken to be this.
const int kDefaultDpi = 300;

// S-expressions are built and collected in one heap shared by all documents.
std::mutex &expressionLock() {
    static std::mutex lock;
    return lock;
}

}  // namespace

struct Doc {
    ddjvu_context_t *context = nullptr;
    ddjvu_document_t *document = nullptr;
    ddjvu_format_t *rgba = nullptr;
    ddjvu_format_t *rgb565 = nullptr;
    int pages = 0;
    std::mutex lock;
    std::list<std::pair<int, ddjvu_page_t *>> decoded;  // most recently used first
};

namespace {

// Takes what DjVuLibre has to say off its queue; with `wait`, blocks until there is something.
void pump(Doc *doc, bool wait) {
    if (wait) ddjvu_message_wait(doc->context);
    while (ddjvu_message_peek(doc->context)) ddjvu_message_pop(doc->context);
}

ddjvu_page_t *decodedPage(Doc *doc, int page) {
    for (auto it = doc->decoded.begin(); it != doc->decoded.end(); ++it) {
        if (it->first == page) {
            doc->decoded.splice(doc->decoded.begin(), doc->decoded, it);
            return doc->decoded.front().second;
        }
    }
    ddjvu_page_t *made = ddjvu_page_create_by_pageno(doc->document, page);
    if (!made) return nullptr;
    while (!ddjvu_page_decoding_done(made)) pump(doc, true);
    pump(doc, false);
    if (ddjvu_page_decoding_error(made)) {
        ddjvu_page_release(made);
        return nullptr;
    }
    doc->decoded.emplace_front(page, made);
    while (doc->decoded.size() > kPagesKept) {
        ddjvu_page_release(doc->decoded.back().second);
        doc->decoded.pop_back();
    }
    return made;
}

bool infoLocked(Doc *doc, int page, PageInfo *out) {
    if (page < 0 || page >= doc->pages) return false;
    ddjvu_pageinfo_t info;
    ddjvu_status_t status;
    while ((status = ddjvu_document_get_pageinfo(doc->document, page, &info)) < DDJVU_JOB_OK) {
        pump(doc, true);
    }
    pump(doc, false);
    if (status != DDJVU_JOB_OK || info.width <= 0 || info.height <= 0) return false;
    out->width = info.width;
    out->height = info.height;
    out->dpi = (info.dpi >= 25 && info.dpi <= 6000) ? info.dpi : kDefaultDpi;
    out->rotation = info.rotation & 3;
    return true;
}

// A box of the stored image, (x0, y0) to (x1, y1) with y up, as it lies on the shown page,
// which is the stored image turned `rotation` quarter turns counter-clockwise.
void toShown(const PageInfo &info, int *x0, int *y0, int *x1, int *y1) {
    const int storedWidth = (info.rotation & 1) ? info.height : info.width;
    const int storedHeight = (info.rotation & 1) ? info.width : info.height;
    int ax = *x0, ay = *y0, bx = *x1, by = *y1;
    switch (info.rotation) {
        case 1:
            *x0 = storedHeight - by; *x1 = storedHeight - ay; *y0 = ax; *y1 = bx;
            break;
        case 2:
            *x0 = storedWidth - bx; *x1 = storedWidth - ax;
            *y0 = storedHeight - by; *y1 = storedHeight - ay;
            break;
        case 3:
            *x0 = ay; *x1 = by; *y0 = storedWidth - bx; *y1 = storedWidth - ax;
            break;
        default:
            break;
    }
    if (*x0 > *x1) std::swap(*x0, *x1);
    if (*y0 > *y1) std::swap(*y0, *y1);
}

bool isSymbol(miniexp_t expression, const char *name) {
    return miniexp_symbolp(expression) && std::strcmp(miniexp_to_name(expression), name) == 0;
}

bool usable(miniexp_t expression) {
    return expression != miniexp_dummy && miniexp_consp(expression);
}

// (type x0 y0 x1 y1 "text") or (type x0 y0 x1 y1 zone zone ...)
void collectText(miniexp_t zone, const PageInfo &info, int line, int *lines,
                 std::vector<TextLeaf> *out, int depth) {
    if (depth > 16 || !miniexp_consp(zone) || miniexp_length(zone) < 6) return;
    miniexp_t type = miniexp_car(zone);
    if (!miniexp_symbolp(type)) return;
    for (int i = 1; i <= 4; i++) {
        if (!miniexp_numberp(miniexp_nth(i, zone))) return;
    }
    if (isSymbol(type, "line")) line = (*lines)++;
    miniexp_t rest = miniexp_cdr(miniexp_cdr(miniexp_cdr(miniexp_cdr(miniexp_cdr(zone)))));
    for (; miniexp_consp(rest); rest = miniexp_cdr(rest)) {
        miniexp_t item = miniexp_car(rest);
        if (miniexp_stringp(item)) {
            const char *text = miniexp_to_str(item);
            if (!text || !*text) continue;
            TextLeaf leaf;
            leaf.text = text;
            leaf.x0 = miniexp_to_int(miniexp_nth(1, zone));
            leaf.y0 = miniexp_to_int(miniexp_nth(2, zone));
            leaf.x1 = miniexp_to_int(miniexp_nth(3, zone));
            leaf.y1 = miniexp_to_int(miniexp_nth(4, zone));
            toShown(info, &leaf.x0, &leaf.y0, &leaf.x1, &leaf.y1);
            leaf.line = line >= 0 ? line : (*lines)++;
            out->push_back(std::move(leaf));
        } else {
            collectText(item, info, line, lines, out, depth + 1);
        }
    }
}

// The page a link or an outline entry points at, or -1: "#12", "#+1", "#-1", "#name".
int targetPage(Doc *doc, const char *url, int from) {
    if (!url || url[0] != '#' || !url[1]) return -1;
    const char *name = url + 1;
    int page = -1;
    char *end = nullptr;
    if ((name[0] == '+' || name[0] == '-') && from >= 0) {
        long step = std::strtol(name, &end, 10);
        if (end && !*end) page = from + static_cast<int>(step);
    } else {
        // A component's name comes first: a file named "12" is not page twelve.
        page = ddjvu_document_search_pageno(doc->document, name);
        if (page < 0) {
            long number = std::strtol(name, &end, 10);
            if (end != name && !*end) page = static_cast<int>(number) - 1;
        }
    }
    return (page >= 0 && page < doc->pages) ? page : -1;
}

// ("title" "url" child child ...)
void collectOutline(Doc *doc, miniexp_t entries, int depth, std::vector<OutlineItem> *out) {
    if (depth > 32) return;
    for (; miniexp_consp(entries); entries = miniexp_cdr(entries)) {
        miniexp_t entry = miniexp_car(entries);
        if (!miniexp_consp(entry)) continue;
        miniexp_t title = miniexp_car(entry);
        miniexp_t url = miniexp_car(miniexp_cdr(entry));
        if (!miniexp_stringp(title)) continue;
        OutlineItem item;
        item.title = miniexp_to_str(title);
        item.page = miniexp_stringp(url) ? targetPage(doc, miniexp_to_str(url), -1) : -1;
        item.depth = depth;
        out->push_back(std::move(item));
        collectOutline(doc, miniexp_cdr(miniexp_cdr(entry)), depth + 1, out);
    }
}

// The outer box of (rect x y w h), (oval x y w h), (text x y w h), (poly x y x y ...) or
// (line x y x y), in the stored image with y up.
bool areaBox(miniexp_t area, int *x0, int *y0, int *x1, int *y1) {
    if (!miniexp_consp(area) || !miniexp_symbolp(miniexp_car(area))) return false;
    std::vector<int> numbers;
    for (miniexp_t rest = miniexp_cdr(area); miniexp_consp(rest); rest = miniexp_cdr(rest)) {
        if (!miniexp_numberp(miniexp_car(rest))) break;
        numbers.push_back(miniexp_to_int(miniexp_car(rest)));
    }
    miniexp_t kind = miniexp_car(area);
    if (isSymbol(kind, "rect") || isSymbol(kind, "oval") || isSymbol(kind, "text")) {
        if (numbers.size() < 4) return false;
        *x0 = numbers[0];
        *y0 = numbers[1];
        *x1 = numbers[0] + numbers[2];
        *y1 = numbers[1] + numbers[3];
        return true;
    }
    if (isSymbol(kind, "poly") || isSymbol(kind, "line")) {
        if (numbers.size() < 4) return false;
        *x0 = *x1 = numbers[0];
        *y0 = *y1 = numbers[1];
        for (size_t i = 2; i + 1 < numbers.size(); i += 2) {
            *x0 = std::min(*x0, numbers[i]);
            *x1 = std::max(*x1, numbers[i]);
            *y0 = std::min(*y0, numbers[i + 1]);
            *y1 = std::max(*y1, numbers[i + 1]);
        }
        return true;
    }
    return false;
}

}  // namespace

Doc *open(const char *utf8Path) {
    if (!utf8Path || !*utf8Path) return nullptr;
    Doc *doc = new Doc();
    doc->context = ddjvu_context_create("shosekietsuran");
    if (!doc->context) {
        delete doc;
        return nullptr;
    }
    ddjvu_cache_set_size(doc->context, kCacheBytes);
    doc->document = ddjvu_document_create_by_filename_utf8(doc->context, utf8Path, 1);
    if (!doc->document) {
        close(doc);
        return nullptr;
    }
    while (!ddjvu_document_decoding_done(doc->document)) pump(doc, true);
    pump(doc, false);
    if (ddjvu_document_decoding_error(doc->document)) {
        close(doc);
        return nullptr;
    }
    doc->pages = ddjvu_document_get_pagenum(doc->document);
    if (doc->pages <= 0) {
        close(doc);
        return nullptr;
    }
    // Four bytes R, G, B, A in memory, which a little-endian word reads as A B G R.
    unsigned int masks32[4] = {0x000000ffu, 0x0000ff00u, 0x00ff0000u, 0xff000000u};
    doc->rgba = ddjvu_format_create(DDJVU_FORMAT_RGBMASK32, 4, masks32);
    unsigned int masks16[3] = {0xf800u, 0x07e0u, 0x001fu};
    doc->rgb565 = ddjvu_format_create(DDJVU_FORMAT_RGBMASK16, 3, masks16);
    if (!doc->rgba || !doc->rgb565) {
        close(doc);
        return nullptr;
    }
    for (ddjvu_format_t *format : {doc->rgba, doc->rgb565}) {
        ddjvu_format_set_row_order(format, 1);
        ddjvu_format_set_y_direction(format, 1);
    }
    return doc;
}

void close(Doc *doc) {
    if (!doc) return;
    {
        std::lock_guard<std::mutex> hold(doc->lock);
        for (auto &kept : doc->decoded) ddjvu_page_release(kept.second);
        doc->decoded.clear();
        if (doc->rgba) ddjvu_format_release(doc->rgba);
        if (doc->rgb565) ddjvu_format_release(doc->rgb565);
        if (doc->document) ddjvu_document_release(doc->document);
        if (doc->context) ddjvu_context_release(doc->context);
        doc->rgba = doc->rgb565 = nullptr;
        doc->document = nullptr;
        doc->context = nullptr;
    }
    delete doc;
}

int pageCount(Doc *doc) {
    return doc ? doc->pages : 0;
}

bool pageInfo(Doc *doc, int page, PageInfo *out) {
    if (!doc || !out) return false;
    std::lock_guard<std::mutex> hold(doc->lock);
    return infoLocked(doc, page, out);
}

bool render(Doc *doc, int page, uint8_t *pixels, int width, int height, int stride, bool rgb565,
            int startX, int startY, int sizeX, int sizeY) {
    if (!doc || !pixels || width <= 0 || height <= 0 || sizeX <= 0 || sizeY <= 0) return false;
    if (page < 0 || page >= doc->pages) return false;
    const long left = std::max<long>(0, startX);
    const long top = std::max<long>(0, startY);
    const long right = std::min<long>(width, static_cast<long>(startX) + sizeX);
    const long bottom = std::min<long>(height, static_cast<long>(startY) + sizeY);
    if (right <= left || bottom <= top) return true;

    std::lock_guard<std::mutex> hold(doc->lock);
    ddjvu_page_t *decoded = decodedPage(doc, page);
    if (!decoded) return false;

    ddjvu_rect_t whole;
    whole.x = startX;
    whole.y = startY;
    whole.w = static_cast<unsigned int>(sizeX);
    whole.h = static_cast<unsigned int>(sizeY);
    ddjvu_rect_t part;
    part.x = static_cast<int>(left);
    part.y = static_cast<int>(top);
    part.w = static_cast<unsigned int>(right - left);
    part.h = static_cast<unsigned int>(bottom - top);
    const int bytes = rgb565 ? 2 : 4;
    uint8_t *first = pixels + top * stride + left * bytes;
    const int drawn = ddjvu_page_render(decoded, DDJVU_RENDER_COLOR, &whole, &part,
                                        rgb565 ? doc->rgb565 : doc->rgba,
                                        static_cast<unsigned long>(stride),
                                        reinterpret_cast<char *>(first));
    pump(doc, false);
    if (!drawn) {
        // A page with nothing to draw is a white page.
        for (long row = 0; row < bottom - top; row++) {
            std::memset(first + row * stride, 0xff, static_cast<size_t>(right - left) * bytes);
        }
    }
    return true;
}

bool pageText(Doc *doc, int page, std::vector<TextLeaf> *out) {
    if (!doc || !out) return false;
    std::lock_guard<std::mutex> hold(doc->lock);
    PageInfo info;
    if (!infoLocked(doc, page, &info)) return false;
    std::lock_guard<std::mutex> expressions(expressionLock());
    miniexp_t text;
    while ((text = ddjvu_document_get_pagetext(doc->document, page, "word")) == miniexp_dummy) {
        pump(doc, true);
    }
    pump(doc, false);
    if (usable(text)) {
        int lines = 0;
        collectText(text, info, -1, &lines, out, 0);
    }
    if (text != miniexp_nil) ddjvu_miniexp_release(doc->document, text);
    return true;
}

bool outline(Doc *doc, std::vector<OutlineItem> *out) {
    if (!doc || !out) return false;
    std::lock_guard<std::mutex> hold(doc->lock);
    std::lock_guard<std::mutex> expressions(expressionLock());
    miniexp_t tree;
    while ((tree = ddjvu_document_get_outline(doc->document)) == miniexp_dummy) pump(doc, true);
    pump(doc, false);
    // (bookmarks entry entry ...)
    if (usable(tree) && isSymbol(miniexp_car(tree), "bookmarks")) {
        collectOutline(doc, miniexp_cdr(tree), 0, out);
    }
    if (tree != miniexp_nil) ddjvu_miniexp_release(doc->document, tree);
    return true;
}

bool links(Doc *doc, int page, std::vector<Link> *out) {
    if (!doc || !out) return false;
    std::lock_guard<std::mutex> hold(doc->lock);
    PageInfo info;
    if (!infoLocked(doc, page, &info)) return false;
    std::lock_guard<std::mutex> expressions(expressionLock());
    miniexp_t annotations;
    while ((annotations = ddjvu_document_get_pageanno(doc->document, page)) == miniexp_dummy) {
        pump(doc, true);
    }
    pump(doc, false);
    if (usable(annotations)) {
        miniexp_t *areas = ddjvu_anno_get_hyperlinks(annotations);
        for (miniexp_t *area = areas; area && *area; area++) {
            // (maparea url comment area ...), url being "address" or (url "address" "target")
            miniexp_t url = miniexp_nth(1, *area);
            if (miniexp_consp(url)) url = miniexp_nth(1, url);
            if (!miniexp_stringp(url)) continue;
            const char *address = miniexp_to_str(url);
            if (!address || !*address) continue;
            Link link;
            if (!areaBox(miniexp_nth(3, *area), &link.x0, &link.y0, &link.x1, &link.y1)) continue;
            toShown(info, &link.x0, &link.y0, &link.x1, &link.y1);
            link.url = address;
            link.page = targetPage(doc, address, page);
            out->push_back(std::move(link));
        }
        std::free(areas);
    }
    if (annotations != miniexp_nil) ddjvu_miniexp_release(doc->document, annotations);
    return true;
}

bool metadata(Doc *doc, std::vector<std::string> *out) {
    if (!doc || !out) return false;
    std::lock_guard<std::mutex> hold(doc->lock);
    std::lock_guard<std::mutex> expressions(expressionLock());
    miniexp_t annotations;
    while ((annotations = ddjvu_document_get_anno(doc->document, 1)) == miniexp_dummy) {
        pump(doc, true);
    }
    pump(doc, false);
    if (usable(annotations)) {
        miniexp_t *keys = ddjvu_anno_get_metadata_keys(annotations);
        for (miniexp_t *key = keys; key && *key; key++) {
            const char *value = ddjvu_anno_get_metadata(annotations, *key);
            if (!miniexp_symbolp(*key) || !value) continue;
            out->push_back(miniexp_to_name(*key));
            out->push_back(value);
        }
        std::free(keys);
    }
    if (annotations != miniexp_nil) ddjvu_miniexp_release(doc->document, annotations);
    return true;
}

}  // namespace wbdjvu
