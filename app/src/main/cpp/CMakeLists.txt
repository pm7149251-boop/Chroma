cmake_minimum_required(VERSION 3.22.1)
project("chroma_engine" LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

add_library(chroma_engine SHARED
    color_oklab.cpp
    brush_engine.cpp
    file_io.cpp
    engine.cpp
    jni_bridge.cpp
)

target_include_directories(chroma_engine PRIVATE ${CMAKE_CURRENT_SOURCE_DIR})

find_library(log-lib log)
find_library(gles3-lib GLESv3)
find_library(egl-lib EGL)
find_library(android-lib android)
find_library(jnigraphics-lib jnigraphics)
find_library(z-lib z)

target_link_libraries(chroma_engine
    ${log-lib}
    ${gles3-lib}
    ${egl-lib}
    ${android-lib}
    ${jnigraphics-lib}
    ${z-lib}
)

# Align LOAD segments to 16KB for Android 15+ page size compatibility
target_link_options(chroma_engine PRIVATE "-Wl,-z,max-page-size=16384")
