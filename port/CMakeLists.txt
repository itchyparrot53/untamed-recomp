# untamed - ReXGlue Recompiled Project
#
# The SDK package provides rexglue_project and the rexglue_setup_* functions.

cmake_minimum_required(VERSION 3.25)
project(untamed LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 23)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

if (REXSDK_DIR)
  add_subdirectory("${REXSDK_DIR}" rexglue-sdk)
else ()
  find_package(rexglue 0.16.1 REQUIRED CONFIG)
endif ()
rexglue_project(untamed OUTPUT_DIR generated/default)

# Host sources. src/main.cpp stays on the executable.
set(UNTAMED_HOST_SOURCES src/untamed_hooks.cpp src/ui_trace.cpp src/test_pad.cpp src/cheats.cpp
    src/app_layer.cpp src/quality.cpp src/wide_view.cpp)
if (REXSDK_DIR)
  # The phone engine, also when it is tested on the PC.
  list(APPEND UNTAMED_HOST_SOURCES src/phone_waits.cpp)
endif ()
if (ANDROID)
  list(APPEND UNTAMED_HOST_SOURCES src/android_glue.cpp)
endif ()

# OBJECT and never STATIC, an archive drops the REX_EXPORT symbols.
add_library(untamed_common OBJECT ${UNTAMED_HOST_SOURCES})
rexglue_setup_host_library(untamed_common)
if (REXSDK_DIR)
  target_compile_definitions(untamed_common PRIVATE UNTAMED_PHONE_ENGINE)
endif ()

if (ANDROID)
  # An Android app loads the program as a library (scripts/build-apk.ps1 packs it).
  add_library(untamed SHARED src/main.cpp)
elseif (WIN32)
  add_executable(untamed WIN32 src/main.cpp)
else ()
  add_executable(untamed src/main.cpp)
endif ()

rexglue_setup_target(untamed)
target_link_libraries(untamed PRIVATE untamed_common)

if (ANDROID)
  # Every call between two functions of the game went through a table that another library could change. None does.
  target_link_options(untamed PRIVATE -Wl,-Bsymbolic-functions)
  # The game's code keeps no buffers on the host's stack to protect.
  target_compile_options(untamed_recompiled PRIVATE -fno-stack-protector -U_FORTIFY_SOURCE -mtune=cortex-a78)
endif ()
