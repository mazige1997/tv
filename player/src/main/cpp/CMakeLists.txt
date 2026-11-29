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
