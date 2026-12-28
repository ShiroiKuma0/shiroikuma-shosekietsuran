# shiroikuma fork: the DjVu layer built for the PC, to try it on real files without a phone.
#
#   cmake -S app/src/main/cpp/djvu/host-test -B /tmp/djvu-host -DCMAKE_BUILD_TYPE=Release
#   cmake --build /tmp/djvu-host -j
#   /tmp/djvu-host/djvu_probe FILE.djvu [page [out.ppm [width]]]
cmake_minimum_required(VERSION 3.18)
project(djvu_probe CXX)
add_subdirectory(${CMAKE_CURRENT_SOURCE_DIR}/../../djvulibre djvulibre)
add_executable(djvu_probe probe.cpp ../djvu_core.cpp)
target_include_directories(djvu_probe PRIVATE ${CMAKE_CURRENT_SOURCE_DIR}/..)
set_target_properties(djvu_probe PROPERTIES CXX_STANDARD 17)
find_package(Threads REQUIRED)
target_link_libraries(djvu_probe PRIVATE djvulibre Threads::Threads)
