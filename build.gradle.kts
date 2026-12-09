// 顶层构建脚本:AGP 9 / Kotlin 2.5,匹配 Miuix 0.9.5-rc05 的元数据与字节码要求。
// 说明:AGP 9 默认开启 built-in Kotlin,本项目仍有 kapt(Room/Glide),
// 通过 gradle.properties 的 android.builtInKotlin=false 暂时关闭,保留 KGP + kapt。
plugins {
    id("com.android.application") version "9.4.1" apply false
    id("com.android.library") version "9.4.1" apply false
    id("org.jetbrains.kotlin.android") version "2.5.0" apply false
    id("org.jetbrains.kotlin.kapt") version "2.5.0" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0" apply false
}

tasks.register<Delete>("clean") {
    delete(rootProject.layout.buildDirectory)
}
