cmake_minimum_required(VERSION 3.22)
project(pocket_tank_android C)

# The repo: apktank/android/app -> ../../..
get_filename_component(PT_ROOT "${CMAKE_CURRENT_SOURCE_DIR}/../../.." ABSOLUTE)
set(PT_SIM "${PT_ROOT}/sim")

# SDL3 from source (scripts/fetch_sdl3.sh puts it in apktank/third_party/SDL3)
if(NOT SDL3_SRC_DIR)
    set(SDL3_SRC_DIR "${PT_ROOT}/apktank/third_party/SDL3")
endif()
if(NOT EXISTS "${SDL3_SRC_DIR}/CMakeLists.txt")
    message(FATAL_ERROR "SDL3 source not found in ${SDL3_SRC_DIR}: run apktank/scripts/fetch_sdl3.sh")
endif()
set(SDL_SHARED ON CACHE BOOL "" FORCE)
set(SDL_STATIC OFF CACHE BOOL "" FORCE)
set(SDL_TEST_LIBRARY OFF CACHE BOOL "" FORCE)
set(SDL_TESTS OFF CACHE BOOL "" FORCE)
set(SDL_EXAMPLES OFF CACHE BOOL "" FORCE)
add_subdirectory("${SDL3_SRC_DIR}" SDL3 EXCLUDE_FROM_ALL)

# The sim's sources, read from sim/Makefile's APP_SRCS lines so the app
# builds exactly what `make` builds (the default board: the 1.8 rectangle).
file(STRINGS "${PT_SIM}/Makefile" _mk REGEX "^APP_SRCS[ \t]*[:+]?=")
set_property(DIRECTORY APPEND PROPERTY CMAKE_CONFIGURE_DEPENDS "${PT_SIM}/Makefile")   # a source added there re-runs this
set(SIM_SRCS "")
foreach(_line IN LISTS _mk)
    string(REGEX REPLACE "#.*$" "" _line "${_line}")
    string(REGEX REPLACE "^APP_SRCS[ \t]*[:+]?=" "" _line "${_line}")
    separate_arguments(_files UNIX_COMMAND "${_line}")
    foreach(_f IN LISTS _files)
        get_filename_component(_abs "${PT_SIM}/${_f}" ABSOLUTE)
        list(APPEND SIM_SRCS "${_abs}")
    endforeach()
endforeach()
list(LENGTH SIM_SRCS _n)
message(STATUS "pocket-tank: ${_n} sim sources from sim/Makefile")

find_package(Git QUIET)
set(PT_GIT "android")
if(GIT_FOUND)
    execute_process(COMMAND "${GIT_EXECUTABLE}" describe --always --dirty --exclude=*
                    WORKING_DIRECTORY "${PT_ROOT}" OUTPUT_VARIABLE _g OUTPUT_STRIP_TRAILING_WHITESPACE ERROR_QUIET)
    if(_g)
        set(PT_GIT "${_g}")
    endif()
endif()

add_library(main SHARED "${PT_ROOT}/apktank/platform/android_main.c" ${SIM_SRCS})
set_source_files_properties("${PT_SIM}/main.c" PROPERTIES COMPILE_DEFINITIONS "main=pt_sim_main"
    INCLUDE_DIRECTORIES "${PT_ROOT}/apktank/platform")   # android_ui.inc
target_include_directories(main PRIVATE "${PT_SIM}" "${PT_ROOT}/common" "${PT_ROOT}/common/llm")
# The phone's world: the Tab5's 720-tall home tank, as wide as the screen's shape
# (1472 x 720 is 2.04:1, the Pixel 3a's 2220 x 1080 at 1.5x). Must be a multiple of 32.
set(PT_TANK_W 1472 CACHE STRING "the tank's width in pixels (TANK_H is 720)")
math(EXPR _pt_w_rem "${PT_TANK_W} % 32")
if(NOT _pt_w_rem EQUAL 0)
    message(FATAL_ERROR "PT_TANK_W (${PT_TANK_W}) must be a multiple of 32")
endif()
target_compile_definitions(main PRIVATE
    TANK_P4 TANK_TAB5 TANK_W=${PT_TANK_W}
    PT_SIM_SWITCHES
    PT_APP_ONLY               # main.c without its tests, shots and tools (below)
    SOUNDS_BIN="../assets/sounds/sounds.bin"
    PT_VERSION="${PT_GIT}")
target_compile_options(main PRIVATE -O2 -std=c11 -Wno-unused-parameter -Wno-unused-function -Wno-unused-variable
    -ffunction-sections -fdata-sections)
# The selftests, shots and tools sim/Makefile's APP_SRCS carries hold about 1.1 GB of static picture buffers.
# A 64-bit phone reserves that untouched; a 32-bit one (Android 7+'s linker reserves a library's whole span at once)
# finds no room and the app does not start. With PT_APP_ONLY nothing calls them, and the linker drops them.
target_link_options(main PRIVATE -Wl,--gc-sections)
# -PptJavaPresent=ON (app/build.gradle): the frame shown by an Android view, not SDL's OpenGL surface,
# for a ROM that never puts a SurfaceView on screen (android_ui.inc, PocketTankActivity.presentFrame)
option(PT_JAVA_PRESENT "show the frame through the activity's view" OFF)
if(PT_JAVA_PRESENT)
    target_compile_definitions(main PRIVATE PT_JAVA_PRESENT)
endif()
target_link_libraries(main PRIVATE SDL3::SDL3 log android m)

# sim/Makefile's per-object flags, kept the same
foreach(_f progression notice setup collection shelf)
    set_property(SOURCE "${PT_ROOT}/common/${_f}.c" APPEND PROPERTY COMPILE_OPTIONS -include "${PT_SIM}/seam_sect.h")
    set_property(SOURCE "${PT_ROOT}/common/${_f}.c" APPEND PROPERTY COMPILE_DEFINITIONS PT_SEAM)
endforeach()
set_property(SOURCE "${PT_ROOT}/common/vicons.c" APPEND PROPERTY COMPILE_OPTIONS -ffp-contract=off)
set_property(SOURCE "${PT_SIM}/selftest_audit044.c" APPEND PROPERTY COMPILE_OPTIONS "-I${PT_ROOT}/firmware/main")
set_property(SOURCE "${PT_SIM}/selftest_touch.c" APPEND PROPERTY COMPILE_OPTIONS "-I${PT_SIM}/touchhost" "-I${PT_ROOT}/firmware/main")
