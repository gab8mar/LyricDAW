cmake_minimum_required(VERSION 3.22.1)
project(lyricdaw_audio LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_EXTENSIONS OFF)

include(FetchContent)
FetchContent_Declare(
    oboe
    GIT_REPOSITORY https://github.com/google/oboe.git
    GIT_TAG 1.9.3
    GIT_SHALLOW TRUE
)
FetchContent_MakeAvailable(oboe)

add_library(
    lyricdaw_audio
    SHARED
    jni_bridge.cpp
    AudioEngine.cpp
    AudioAnalyzer.cpp
    Track.cpp
    WavIO.cpp
    dsp/Freeverb.cpp
)

target_include_directories(
    lyricdaw_audio
    PRIVATE
    ${CMAKE_CURRENT_SOURCE_DIR}
)

target_compile_options(
    lyricdaw_audio
    PRIVATE
    -Wall
    -Wextra
    $<$<NOT:$<CONFIG:Debug>>:-O3>
    $<$<NOT:$<CONFIG:Debug>>:-ffast-math>
)

target_link_libraries(
    lyricdaw_audio
    PRIVATE
    oboe
    log
    android
)
