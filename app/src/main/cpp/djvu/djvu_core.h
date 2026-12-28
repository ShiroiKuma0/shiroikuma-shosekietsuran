// shiroikuma fork: DjVu documents, read with DjVuLibre (GPL-2.0-or-later, see djvulibre/COPYING).
//
// A small blocking layer over DjVuLibre's message-driven C interface, free of JNI so that the
// same code is built and tested on the PC (djvu/host-test). One Doc owns one DjVuLibre context;
// every call takes the Doc's own lock, so a Doc may be used from any thread.

#ifndef WHITEBEAR_DJVU_CORE_H
#define WHITEBEAR_DJVU_CORE_H

#include <cstdint>
#include <string>
#include <vector>

namespace wbdjvu {

struct Doc;

struct PageInfo {
    int width = 0;     // pixels, as the page is shown (the rotation already applied)
    int height = 0;
    int dpi = 0;
    int rotation = 0;  // quarter turns counter-clockwise that the stored image is shown with
};

// One piece of the hidden text: a word, or a whole line where the file goes no deeper.
struct TextLeaf {
    std::string text;            // UTF-8 as stored; may be invalid
    int x0 = 0, y0 = 0, x1 = 0, y1 = 0;  // pixels of the shown page, origin bottom left, y up
    int line = 0;                // leaves of one line share this number
};

struct OutlineItem {
    std::string title;
    int page = -1;   // zero-based page, or -1 when the target is not a page of this document
    int depth = 0;
};

struct Link {
    std::string url;  // as stored: "#12", "#name", or an address
    int page = -1;    // zero-based target page when the link stays in the document
    int x0 = 0, y0 = 0, x1 = 0, y1 = 0;  // as TextLeaf
};

// Null when the file is not a DjVu document that can be read.
Doc *open(const char *utf8Path);
void close(Doc *doc);

int pageCount(Doc *doc);
bool pageInfo(Doc *doc, int page, PageInfo *out);

// The page scaled to sizeX by sizeY and put at (startX, startY) of a pixel buffer of
// width by height, rows from the top, `stride` bytes apart. `rgb565` picks 16-bit pixels,
// otherwise four bytes R, G, B, A. Only the part inside the buffer is drawn. False when the
// page could not be decoded; the buffer is then left as it was.
bool render(Doc *doc, int page, uint8_t *pixels, int width, int height, int stride, bool rgb565,
            int startX, int startY, int sizeX, int sizeY);

bool pageText(Doc *doc, int page, std::vector<TextLeaf> *out);
bool outline(Doc *doc, std::vector<OutlineItem> *out);
bool links(Doc *doc, int page, std::vector<Link> *out);

// Title, author and the other pairs of the document's metadata, as "key", "value", ...
bool metadata(Doc *doc, std::vector<std::string> *out);

}  // namespace wbdjvu

#endif
