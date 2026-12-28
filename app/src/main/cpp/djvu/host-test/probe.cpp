// shiroikuma fork: tries djvu_core on a file — pages, sizes, outline, text, links, one render.
#include <chrono>
#include <cstdio>
#include <cstdlib>
#include <vector>

#include "djvu_core.h"

int main(int argc, char **argv) {
    if (argc < 2) {
        std::fprintf(stderr, "usage: %s FILE.djvu [page [out.ppm [width [zoom tileX tileY]]]]\n", argv[0]);
        return 2;
    }
    wbdjvu::Doc *doc = wbdjvu::open(argv[1]);
    if (!doc) {
        std::fprintf(stderr, "cannot open\n");
        return 1;
    }
    const int pages = wbdjvu::pageCount(doc);
    const int page = argc > 2 ? std::atoi(argv[2]) : 0;
    std::printf("pages %d\n", pages);

    int rotated = 0, failed = 0;
    for (int i = 0; i < pages; i++) {
        wbdjvu::PageInfo each;
        if (!wbdjvu::pageInfo(doc, i, &each)) failed++;
        else if (each.rotation) rotated++;
    }
    std::printf("rotated pages %d, pages without size %d\n", rotated, failed);

    wbdjvu::PageInfo info;
    if (!wbdjvu::pageInfo(doc, page, &info)) {
        std::fprintf(stderr, "no page info\n");
        return 1;
    }
    std::printf("page %d: %d x %d px, %d dpi, rotation %d\n", page, info.width, info.height, info.dpi, info.rotation);

    std::vector<wbdjvu::OutlineItem> outline;
    wbdjvu::outline(doc, &outline);
    std::printf("outline entries %zu\n", outline.size());
    for (size_t i = 0; i < outline.size() && i < 8; i++) {
        std::printf("  %*s%s -> %d\n", outline[i].depth * 2, "", outline[i].title.c_str(), outline[i].page);
    }

    std::vector<std::string> meta;
    wbdjvu::metadata(doc, &meta);
    for (size_t i = 0; i + 1 < meta.size(); i += 2) std::printf("meta %s = %s\n", meta[i].c_str(), meta[i + 1].c_str());

    std::vector<wbdjvu::TextLeaf> text;
    wbdjvu::pageText(doc, page, &text);
    std::printf("text leaves %zu\n", text.size());
    for (size_t i = 0; i < text.size() && i < 12; i++) {
        std::printf("  line %d [%d %d %d %d] %s\n", text[i].line, text[i].x0, text[i].y0, text[i].x1, text[i].y1, text[i].text.c_str());
    }

    std::vector<wbdjvu::Link> links;
    wbdjvu::links(doc, page, &links);
    std::printf("links %zu\n", links.size());
    for (size_t i = 0; i < links.size() && i < 8; i++) {
        std::printf("  [%d %d %d %d] %s -> %d\n", links[i].x0, links[i].y0, links[i].x1, links[i].y1, links[i].url.c_str(), links[i].page);
    }

    if (argc > 3) {
        const int width = argc > 4 ? std::atoi(argv[4]) : 800;
        const int height = static_cast<int>(static_cast<long long>(width) * info.height / info.width);
        // With a zoom, one tile of the size of the unzoomed page, cut out at (tileX, tileY).
        const int zoom = argc > 5 ? std::atoi(argv[5]) : 1;
        const int tileX = argc > 6 ? std::atoi(argv[6]) : 0;
        const int tileY = argc > 7 ? std::atoi(argv[7]) : 0;
        std::vector<unsigned char> pixels(static_cast<size_t>(width) * height * 4, 0x80);
        const auto before = std::chrono::steady_clock::now();
        const bool ok = wbdjvu::render(doc, page, pixels.data(), width, height, width * 4, false,
                                       -tileX, -tileY, width * zoom, height * zoom);
        const auto between = std::chrono::steady_clock::now();
        wbdjvu::render(doc, page, pixels.data(), width, height, width * 4, false,
                       -tileX, -tileY, width * zoom, height * zoom);
        const auto after = std::chrono::steady_clock::now();
        std::printf("render %s: first %lld ms, again %lld ms\n", ok ? "ok" : "FAILED",
                    static_cast<long long>(std::chrono::duration_cast<std::chrono::milliseconds>(between - before).count()),
                    static_cast<long long>(std::chrono::duration_cast<std::chrono::milliseconds>(after - between).count()));
        FILE *file = std::fopen(argv[3], "wb");
        if (!file) return 1;
        std::fprintf(file, "P6\n%d %d\n255\n", width, height);
        for (size_t i = 0; i < pixels.size(); i += 4) std::fwrite(&pixels[i], 1, 3, file);
        std::fclose(file);
    }
    wbdjvu::close(doc);
    return 0;
}
