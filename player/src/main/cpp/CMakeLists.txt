# MDK Java 层 JNI 胶水库(libmdk-jni),源码取自 wang-bin/mdk-android,
# 预编译 mdk-sdk(v0.40.1)位于 player/mdk-sdk,由官方 FindMDK.cmake 定义导入目标,
# AGP 会随 libmdk-jni 一起打包 libmdk.so/libffmpeg.so/libass.so。
cmake_minimum_required(VERSION 3.10.2)
project(mdkplayer)

include(${CMAKE_CURRENT_SOURCE_DIR}/../../../mdk-sdk/lib/cmake/FindMDK.cmake)

add_link_options(-Wl,-z,max-page-size=16384)

add_library(mdk-jni SHARED
        jmi/jmi.cpp
        MDKPlayerJNI.cpp)

target_link_libraries(mdk-jni PRIVATE mdk -llog -landroid)

# MPV(libmpv-sdk,自 dev.jdtech.mpv:libmpv 1.1.0 AAR 提取;胶水源码取自 libmpv-android,MIT)
set(MPV_SDK_DIR ${CMAKE_CURRENT_SOURCE_DIR}/../../../libmpv-sdk)

foreach(mpv_lib avcodec avdevice avfilter avformat avutil swresample swscale)
    add_library(mpv-${mpv_lib} SHARED IMPORTED)
    set_target_properties(mpv-${mpv_lib} PROPERTIES IMPORTED_LOCATION
            ${MPV_SDK_DIR}/lib/${ANDROID_ABI}/lib${mpv_lib}.so)
endforeach()

add_library(mpv-libmpv SHARED IMPORTED)
set_target_properties(mpv-libmpv PROPERTIES IMPORTED_LOCATION
        ${MPV_SDK_DIR}/lib/${ANDROID_ABI}/libmpv.so)

add_library(mpv-libcxx SHARED IMPORTED)
set_target_properties(mpv-libcxx PROPERTIES IMPORTED_LOCATION
        ${MPV_SDK_DIR}/lib/${ANDROID_ABI}/libc++_shared.so)

add_library(mpv-jni SHARED
        mpv/main.cpp
        mpv/render.cpp
        mpv/property.cpp
        mpv/event.cpp
        mpv/jni_utils.cpp
        mpv/log.cpp)

target_include_directories(mpv-jni PRIVATE ${MPV_SDK_DIR}/include)

target_link_libraries(mpv-jni PRIVATE
        mpv-libmpv
        mpv-avcodec
        mpv-avdevice
        mpv-avfilter
        mpv-avformat
        mpv-avutil
        mpv-swresample
        mpv-swscale
        mpv-libcxx
        -llog -landroid)
