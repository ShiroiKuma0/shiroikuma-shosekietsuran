// shiroikuma fork: see CMakeLists.txt beside this file. DjVuLibre's calls of setlocale() end
// here: the locale of the process is left alone, and DjVuLibre is told that it is UTF-8.

#include <locale.h>

extern "C" char *whitebear_djvu_setlocale(int, const char *) {
    static char name[] = "C.UTF-8";
    return name;
}
