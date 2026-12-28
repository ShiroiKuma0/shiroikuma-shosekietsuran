# shiroikuma fork: DjVuLibre's library sources (libdjvu), built as a static library.
#
# Origin: https://git.code.sf.net/p/djvu/djvulibre-git, commit
# e673d9d30e1230a08e7865442dd68a45e158b290 (2026-12-19, release.3.5.30.1-20-ge673d9d).
# Only libdjvu/ is taken, unchanged, with COPYING and COPYRIGHT. Licence: GPL-2.0-or-later.
# To update: replace libdjvu/*.cpp and libdjvu/*.h by upstream's and put the new commit here.
#
# Upstream configures with autoconf; here the few switches the sources ask for are given
# directly. No JPEG decoder (NEED_JPEG_DECODER unset): the rare page whose background is a
# JPEG chunk shows without that background.

cmake_minimum_required(VERSION 3.18)

file(GLOB DJVULIBRE_SOURCES CONFIGURE_DEPENDS "${CMAKE_CURRENT_SOURCE_DIR}/libdjvu/*.cpp")

add_library(djvulibre STATIC ${DJVULIBRE_SOURCES})
target_include_directories(djvulibre PUBLIC ${CMAKE_CURRENT_SOURCE_DIR}/libdjvu)
target_compile_definitions(djvulibre PRIVATE
        UNIX=1
        HAVE_PTHREAD=1
        HAVE_NAMESPACES=1
        HAVE_STDINCLUDES=1
        HAVE_STDINT_H=1
        HAVE_WCHAR_H=1
        HAS_WCHAR=1
        HAS_WCTYPE=1
        HAS_MBSTATE=1
        HAVE_MBSTATE_T=1
        HAVE_SNPRINTF=1
        HAVE_GETPWUID=1
        NDEBUG=1
)
target_compile_options(djvulibre PRIVATE
        -fexceptions
        -frtti
        -fvisibility=hidden
        -ffunction-sections
        -fdata-sections
        -w
)
if(ANDROID)
    # DjVuLibre sets the C locale of the whole process when a context is made. On Android
    # setlocale() ignores the category, so its `setlocale(LC_NUMERIC, "C")` would take the
    # app out of UTF-8. Its calls are sent to a function of ours that changes nothing
    # (whitebear_locale.cpp); file names stay UTF-8, as Android's own conversions keep them.
    target_sources(djvulibre PRIVATE ${CMAKE_CURRENT_SOURCE_DIR}/whitebear_locale.cpp)
    target_compile_definitions(djvulibre PRIVATE setlocale=whitebear_djvu_setlocale)
endif()
set_target_properties(djvulibre PROPERTIES
        CXX_STANDARD 11
        CXX_STANDARD_REQUIRED ON
        POSITION_INDEPENDENT_CODE ON
)
