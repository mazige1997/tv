@file:Suppress("DEPRECATION")

import java.io.File

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.kapt")
    id("org.jetbrains.kotlin.plugin.compose")
}

// ---------- Rust 原生核心 ----------
// tvbox-core 以 cdylib 形式参与构建;QuickJS JNI 也由同一任务生成。
// 工具链或产物缺失时直接失败,避免打包无 JS 引擎或过期架构的 APK。
val rustProjectDir = rootProject.projectDir.resolve("rust")
val rustJniDir = rustProjectDir.resolve("jni")
val rustLibName = "libtvbox_core.so"
val rustAbis = listOf("arm64-v8a", "armeabi-v7a")

val rustOutDir = File(rootDir, "build/rust")          // jniLibs 源:build/rust/<abi>/libtvbox_core.so
val rustTargetDir = File(rootDir, "build/rust-target") // cargo 原始产物(不得混入 jniLibs)

// ---------- 播放器解码 so 按 ABI 拆分 + 按需加载(路径 A 修正版) ----------
// 三套播放器(IJK/MDK/MPV)的 ffmpeg 解码 so 从 lib/<abi> 移到 assets/player/<abi>,
// 由 SoLoader 按用户所选播放器解压到私有目录并按依赖序 System.load。安装包只保留
// JNI 胶水库(mdk-jni/mpv-jni)与公共 libc++_shared,解码 so 从 nativeLibraryDir 移除,
// 可按播放器延迟加载。
//
// 【体积教训】早期路径 A 用 splits.abi 拆包,但 AGP 的 ABI split 只拆 lib/<abi>,
// assets 是 variant 级共享——每个 split APK 的 assets 都被塞进 arm64+armv7 两份 so,
// 且 AGP 把 .so 按扩展名加入 no-compress、assets 里的 so 同样不压缩(STORED),
// 于是每包凭空多 41~49MB,90MB 膨胀到 120MB+。根因是"以为 assets 内 so 会压缩",
// 从未实测。修正:ABI 从 splits 改为 flavor 维度(mode × abi),每个 ABI flavor 有独立
// assets 源目录,只聚合自己那份 so。每包解码 so:arm64 49.3MB / armv7 41.6MB。
// SoLoader 读取路径 assets/player/<abi>/<so> 不变,只把 ABI 判定从设备 SUPPORTED_ABIS[0]
// 改为 buildConfig 注入的本包 ABI(避免 64 位设备装 32 位包时找错目录)。
val playerAssetsDir = File(rootDir, "build/player-assets")
val playerDecoderSoNames = listOf(
    // MPV(8)
    "libavcodec.so", "libavdevice.so", "libavfilter.so", "libavformat.so",
    "libavutil.so", "libswresample.so", "libswscale.so", "libmpv.so",
    // MDK(3)
    "libffmpeg.so", "libass.so", "libmdk.so",
    // IJK(3)
    "libijkffmpeg.so", "libijksdl.so", "libplayer.so"
)
val playerDecoderSrcDirs = listOf(
    File(rootDir, "player/libmpv-sdk/lib"),
    File(rootDir, "player/mdk-sdk/lib"),
    File(rootDir, "player/src/main/jniLibs")
)
// ABI 全名 -> abi flavor 名,用于把每份 so 聚合到对应 flavor 的独立 assets 源。
// APK 内路径仍为 assets/player/<abi全名>/<so>,SoLoader 的读取路径不变。
val abiToFlavor = mapOf("arm64-v8a" to "arm64", "armeabi-v7a" to "v7a")

val preparePlayerAssets by tasks.registering {
    group = "build"
    description = "聚合解码 so 到 assets/player/<abi>,供 SoLoader 按需加载"
    inputs.dir(File(rootDir, "player/libmpv-sdk/lib"))
    inputs.dir(File(rootDir, "player/mdk-sdk/lib"))
    inputs.dir(File(rootDir, "player/src/main/jniLibs"))
    outputs.dir(playerAssetsDir)
    doLast {
        // 按 ABI 拆成独立 assets 源根:player-assets/<abi>/player/<abi>/<so>。
        // 每个 ABI flavor 的 assets.srcDir 指向 player-assets/<abi>,
        // 因此该 APK 内只有 assets/player/<abi>/ 一份 so,不再双份冗余。
        rustAbis.forEach { abi ->
            val flavor = abiToFlavor.getValue(abi)
            val outDir = File(File(playerAssetsDir, flavor), "player/$abi")
            outDir.mkdirs()
            playerDecoderSrcDirs.forEach { base ->
                val dir = File(base, abi)
                if (!dir.isDirectory) return@forEach
                dir.listFiles()?.forEach { so ->
                    if (so.name in playerDecoderSoNames) {
                        so.copyTo(File(outDir, so.name), overwrite = true)
                    }
                }
            }
            val copied = outDir.listFiles()?.count { it.name in playerDecoderSoNames } ?: 0
            if (copied != playerDecoderSoNames.size) {
                throw GradleException("解码 so 聚合不全: $abi 找到 $copied/${playerDecoderSoNames.size}")
            }
        }
        // 清理旧版遗留的双 ABI 共享目录 player-assets/player/<abi>,防止误打包。
        File(playerAssetsDir, "player").deleteRecursively()
    }
}

tasks.register("buildRustCore") {
    group = "build"
    description = "用 cargo-ndk 交叉编译 Rust 核心库(libtvbox_core.so)"
    outputs.dir(rustOutDir)
    // 输入跟踪 Rust 源码与清单,防止源码变更后任务被误判 up-to-date 而打包过期 .so
    inputs.dir(rustProjectDir.resolve("core/src"))
    inputs.dir(rustProjectDir.resolve("jni/src"))
    inputs.dir(rootProject.projectDir.resolve("quickjs-rust/crates/quickjs/src"))
    inputs.file(rustProjectDir.resolve("core/Cargo.toml"))
    inputs.file(rustProjectDir.resolve("jni/Cargo.toml"))
    inputs.file(rustProjectDir.resolve("Cargo.toml"))
    inputs.file(rootProject.projectDir.resolve("quickjs-rust/crates/quickjs/Cargo.toml"))
    inputs.file(rootProject.projectDir.resolve("quickjs-rust/Cargo.toml"))
    inputs.file(rootProject.projectDir.resolve("quickjs-rust/Cargo.lock"))
    inputs.file(rustProjectDir.resolve("Cargo.lock"))
    doLast {
        val isWindows = org.gradle.internal.os.OperatingSystem.current().isWindows
        val cargoHome = System.getenv("CARGO_HOME") ?: "${System.getProperty("user.home")}/.cargo"
        val cargo = File("$cargoHome/bin", if (isWindows) "cargo.exe" else "cargo")
        if (!cargo.exists()) {
            throw GradleException("未检测到 cargo;构建需要 Rust 工具链来生成 QuickJS JNI 库")
        }
        // AGP 在未安装 NDK 时访问 ndkDirectory 会抛异常,必须容错
        val ndkDir = try {
            val d = android.ndkDirectory
            if (d.exists()) d else null
        } catch (th: Throwable) {
            null
        }
        if (ndkDir == null) {
            throw GradleException("未检测到 Android NDK;构建需要交叉编译 QuickJS JNI 库")
        }
        val ndkBin = ndkDir.resolve("toolchains/llvm/prebuilt")
            .listFiles()?.firstOrNull()?.resolve("bin")
            ?: throw GradleException("Android NDK 缺少 LLVM 工具链")
        val host = if (org.gradle.internal.os.OperatingSystem.current().isWindows) "windows-x86_64" else "linux-x86_64"
        rustAbis.forEach { abi ->
            val triple = when (abi) {
                "arm64-v8a" -> "aarch64-linux-android21"
                "armeabi-v7a" -> "armv7a-linux-androideabi21"
                else -> "x86_64-linux-android21"
            }
            val target = when (abi) {
                "arm64-v8a" -> "aarch64-linux-android"
                "armeabi-v7a" -> "armv7-linux-androideabi"
                else -> "x86_64-linux-android"
            }
            val clang = ndkBin.resolve("$triple-clang${if (isWindows) ".cmd" else ""}")
            val pb = ProcessBuilder(
                listOf(
                    cargo.absolutePath, "build", "--release",
                    "--target", target,
                    "--manifest-path", rustJniDir.resolve("Cargo.toml").absolutePath
                )
            )
            pb.environment()["CC"] = clang.absolutePath
            pb.environment()["AR"] = ndkBin.resolve("llvm-ar${if (isWindows) ".exe" else ""}").absolutePath
            // cargo 需要为每个 target 显式指定链接器(NDK clang wrapper)
            pb.environment()["CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER"] = clang.absolutePath
            pb.environment()["CARGO_TARGET_ARMV7_LINUX_ANDROIDEABI_LINKER"] = clang.absolutePath
            pb.environment()["CARGO_TARGET_X86_64_LINUX_ANDROID_LINKER"] = clang.absolutePath
            pb.environment()["CARGO_TARGET_DIR"] = rustTargetDir.absolutePath
            val rustFlagsKey = "CARGO_TARGET_${target.uppercase().replace('-', '_')}_RUSTFLAGS"
            val existingRustFlags = pb.environment()[rustFlagsKey]
            pb.environment()[rustFlagsKey] = listOfNotNull(
                existingRustFlags?.takeIf { it.isNotBlank() },
                "-C link-arg=-Wl,-z,max-page-size=16384"
            ).joinToString(" ")
            pb.directory(rustProjectDir)
            pb.inheritIO()
            val exit = pb.start().waitFor()
            if (exit != 0) throw GradleException("Rust 编译失败: $abi")
            val so = rustTargetDir.resolve("$target/release/$rustLibName")
            if (!so.isFile) {
                throw GradleException("Rust 编译未生成 $abi/$rustLibName")
            }
            val dest = rustOutDir.resolve(abi)
            dest.mkdirs()
            val library = dest.resolve(rustLibName)
            so.copyTo(library, overwrite = true)
            val requiredSymbol = "Java_com_whl_quickjs_wrapper_QuickJSContext_createContext"
            if (!String(library.readBytes(), Charsets.ISO_8859_1).contains(requiredSymbol)) {
                throw GradleException("$abi/$rustLibName 缺少 QuickJS JNI 导出,拒绝打包")
            }
        }
    }
}

android {
    namespace = "com.github.tvbox.kt"
    // Miuix 0.9.5-rc05 的 AAR 元数据要求 minCompileSdk=37 / minCompileMinorSdk=2
    // API 37 起包名带小版本(platforms;android-37.2),AGP 9 需用结构化 DSL 声明 minorApiLevel
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.github.tvbox.osc.jun"   // 与原版一致,配置/历史数据可直接沿用
        minSdk = 24                                   // Miuix 0.9.5-rc05 AAR 要求 minSdk>=24
        targetSdk = 28                                // 电视盒兼容性:维持原版行为
        versionCode = 2
        versionName = "2.0.0-kt"
        ndkVersion = "25.2.9519653"                   // 显式声明,保证 buildRustCore 能拿到 NDK
    }

    // ABI 从 splits 改为 flavor 维度(mode × abi):AGP 的 split 只拆 lib/<abi>,
    // assets 是 variant 级共享、无法按 split 过滤,才会把双 ABI 解码 so 塞进每个包。
    // 改成 flavor 后每个 ABI variant 有独立 assets.srcDir,只带自己那份解码 so。
    // 不再产 x86_64 universal:player 模块没有 x86_64 播放器 so。

    // 公开签名:keystore 与密码随仓库提交,仅用于 TVBox 社区构建,勿用于个人敏感应用
    signingConfigs {
        create("release") {
            storeFile = file("tvbox-release.jks")
            storePassword = "tvbox123"
            keyAlias = "tvbox"
            keyPassword = "tvbox123"
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    flavorDimensions += listOf("mode", "abi")
    productFlavors {
        create("tv") {
            dimension = "mode"
            targetSdk = 28
            manifestPlaceholders += mapOf(
                "screenOrientation" to "sensorLandscape",
                "applicationClass" to ".tv.TvApp"
            )
            buildConfigField("String", "DEVICE_FORM", "\"tv\"")
        }
        create("mobile") {
            dimension = "mode"
            applicationId = "com.github.tvbox.osc.jun.mobile"
            targetSdk = 36
            versionNameSuffix = "-mobile"
            manifestPlaceholders += mapOf(
                "screenOrientation" to "unspecified",
                "applicationClass" to ".mobile.MobileApp"
            )
            buildConfigField("String", "DEVICE_FORM", "\"mobile\"")
        }
        // abi 维度:每个 variant 只打包对应 ABI 的解码 so(独立 assets.srcDir)。
        // 同时注入 PACKAGED_ABI,供 SoLoader 区分"本包含哪份 so"——不能用设备
        // SUPPORTED_ABIS[0],64 位设备装 32 位包时会返回 arm64-v8a 找错目录。
        create("arm64") {
            dimension = "abi"
            ndk { abiFilters += listOf("arm64-v8a") }
            buildConfigField("String", "PACKAGED_ABI", "\"arm64-v8a\"")
        }
        create("v7a") {
            dimension = "abi"
            ndk { abiFilters += listOf("armeabi-v7a") }
            buildConfigField("String", "PACKAGED_ABI", "\"armeabi-v7a\"")
        }
    }

    sourceSets {
        getByName("main") {
            jniLibs.srcDir(File(rootDir, "build/rust")) // buildRustCore 产物
        }
        // 每个 ABI flavor 的 assets 只指向自己那份解码 so,避免双份打包。
        getByName("arm64") {
            assets.srcDir(File(playerAssetsDir, "arm64"))
        }
        getByName("v7a") {
            assets.srcDir(File(playerAssetsDir, "v7a"))
        }
    }

    compileOptions {
        // Miuix 的 class 文件为 Java 21 bytecode,AGP 9 / Gradle 9 也要求 JDK 21
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    // Jetpack Compose:使用 Kotlin 2.2.10 对应的 Compose 编译器插件。
    // 采用 ComposeView 混合方案,不引入 activity-compose,避免拉高 activity 版本与 appcompat 1.3.0 冲突。
    buildFeatures {
        compose = true
        buildConfig = true
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

    packaging {
        resources {
            excludes += setOf("META-INF/DEPENDENCIES", "META-INF/beans.xml")
        }
        // 解码 so 由 SoLoader 从 assets 按需加载,不进 lib/<abi>;
        // 保留:libmdk-jni/libmpv-jni(JNI 胶水)、libc++_shared(公共 C++ 运行时)、
        // libp2p/libxl_stat/libxl_thunder_sdk(迅雷)、libtvbox_core(Rust)。
        jniLibs {
            excludes += setOf(
                "**/libavcodec.so", "**/libavdevice.so", "**/libavfilter.so", "**/libavformat.so",
                "**/libavutil.so", "**/libswresample.so", "**/libswscale.so", "**/libmpv.so",
                "**/libffmpeg.so", "**/libass.so", "**/libmdk.so",
                "**/libijkffmpeg.so", "**/libijksdl.so", "**/libplayer.so"
            )
        }
    }

    androidComponents {
        // 禁用变体必须在 beforeVariants 用 builder.enable(AGP 9 里 enabled 已移除);
        // onVariants 拿到的是已确定 variant,无法再禁用。mobile 只保留 arm64。
        beforeVariants { builder ->
            if (builder.flavorName == "mobileV7a") {
                builder.enable = false
            }
        }
    }

    applicationVariants.configureEach {
        val variant = this
        outputs.configureEach {
            val outputImpl = this as? com.android.build.gradle.internal.api.BaseVariantOutputImpl
            outputImpl?.let { impl ->
                // ABI split 已移除,ABI 从 flavor 名推断;文件名沿用 CI 既有格式。
                val mode = if (variant.flavorName.startsWith("mobile")) "mobile" else "tv"
                val abi = if (variant.flavorName.contains("Arm64")) "arm64-v8a" else "armeabi-v7a"
                impl.outputFileName = "TVBox_${mode}_${variant.buildType.name}-kt-${abi}.apk"
            }
        }
    }
}

// KGP 2.5:kotlinOptions DSL 已废弃并提升为 error,改用顶层 compilerOptions DSL。
// Miuix 的 class 文件为 Java 21 bytecode,jvmTarget 必须对齐 JVM_21。
kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
    }
}

tasks.named("preBuild") {
    dependsOn("buildRustCore")
    dependsOn("preparePlayerAssets")
}

configurations.configureEach {
    resolutionStrategy {
        // 必须与 Compose 1.13.0 / CMP 1.13.0 配套:
        // - CMP 的 ui-android 依赖 lifecycle-runtime-compose 2.10.0 / savedstate-compose 1.5.0;
        // - 其 SavedStateHandlesProvider 调用 SavedStateWriter(该类自 savedstate 1.3.0 才有)。
        // 迁移前这里是 Compose 1.6.8 配套的 2.6.1/1.2.1,升到 CMP 1.13.0 后未同步,
        // 导致启动时 NoClassDefFoundError: androidx.savedstate.SavedStateWriter 闪退。
        // lifecycle-extensions:2.2.0 会试图拉低版本,force 锁定到新版本。
        force("androidx.lifecycle:lifecycle-runtime:2.10.0")
        force("androidx.savedstate:savedstate:1.5.0")
    }
}

dependencies {
    // 复用成熟的播放器框架;QuickJS Java 包装辅助类位于 app 源码,原生引擎由 Rust JNI 提供
    implementation(project(":player"))
    implementation("wang.harlon.quickjs:wrapper-java:2.1.0")

    // 单元测试(集名匹配等纯 JVM 逻辑)
    testImplementation("junit:junit:4.13.2")

    // 原版依赖库(jar/aar),保证 thunder(磁力/迅雷)、xwalk(webview嗅探)能力不丢
    api(fileTree(mapOf("dir" to "libs", "include" to listOf("*.jar", "*.aar"))))

    implementation("org.nanohttpd:nanohttpd:2.3.1")
    implementation("org.fourthline.cling:cling-core:2.1.2")
    implementation("org.fourthline.cling:cling-support:2.1.2")
    compileOnly("javax.enterprise:cdi-api:1.2")
    compileOnly("javax.inject:javax.inject:1")
    compileOnly("javax.annotation:javax.annotation-api:1.3.2")
    compileOnly("javax.servlet:javax.servlet-api:3.1.0")
    implementation("com.google.zxing:core:3.3.0")
    implementation("androidx.appcompat:appcompat:1.3.0")
    // BaseDialog 继承 androidx.activity.ComponentDialog(该类自 activity 1.5.0 起提供)。
    // 迁移到 Miuix 后失去原先传递引入的 activity 依赖,需显式声明,否则所有 Dialog 连锁报 unresolved。
    // 必须用 1.7.2+:它配套 lifecycle-runtime 2.6.1(Kotlin 版 LifecycleOwner)与 savedstate 1.2.1,
    // 与下方 force 的版本一致。1.5.x 按 lifecycle 2.5.1 的 Java 版 LifecycleOwner 编译,
    // 在 Kotlin 2.5 下会被判定为未实现 val lifecycle,导致所有 Dialog 子类编译失败。
    implementation("androidx.activity:activity:1.7.2")

    // ---- Compose UI(Miuix)----
    // BOM 2026.11.01 对应 AndroidX Compose 1.13.0,与 Miuix 依赖的 CMP 1.13.0 对齐。
    // TV + Mobile 的 UI 组件已全量切换到 Miuix;Material3 / tv-material 依赖移除。
    // windowsizeclass 由 Miuix 的 CMP 依赖传递引入,不再重复声明 AndroidX 版本。
    val composeBom = platform("androidx.compose:compose-bom:2026.11.01")
    implementation(composeBom)
    implementation("top.yukonga.miuix.kmp:miuix-ui:0.9.5-rc05")
    implementation("top.yukonga.miuix.kmp:miuix-preference:0.9.5-rc05")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material:material-icons-extended")
    // TvLayout 仍用 androidx.compose.material3.windowsizeclass 做尺寸分档(与 Miuix 无关的独立工具类)。
    implementation("androidx.compose.material3:material3-window-size-class")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.media:media:1.2.1")
    implementation("androidx.constraintlayout:constraintlayout:2.0.4")
    implementation("androidx.lifecycle:lifecycle-extensions:2.2.0")
    // ComposeView/Dialog 需要直接引用 ViewTreeLifecycleOwner / ViewTreeSavedStateRegistryOwner；
    // 这两个类在 Compose 的传递依赖里不会暴露到 app 的编译类路径。
    implementation("androidx.lifecycle:lifecycle-runtime:2.10.0")
    implementation("androidx.savedstate:savedstate:1.5.0")
    implementation("androidx.recyclerview:recyclerview:1.2.1")

    implementation("com.squareup.okhttp3:okhttp:3.12.11")
    kapt("androidx.room:room-compiler:2.3.0")
    implementation("androidx.room:room-runtime:2.3.0")
    implementation("com.squareup.okio:okio:2.8.0")
    implementation("com.github.CymChad:BaseRecyclerViewAdapterHelper:2.9.45-androidx")
    implementation("com.kingja.loadsir:loadsir:1.3.8")
    implementation("com.google.code.gson:gson:2.10.1")
    implementation("com.squareup.picasso:picasso:2.71828")
    implementation("com.github.bumptech.glide:glide:4.16.0")
    kapt("com.github.bumptech.glide:compiler:4.16.0")
    implementation("com.thoughtworks.xstream:xstream:1.4.15") {
        // Android 框架自带 XmlPullParser;排除 xmlpull/xpp3 避免 R8 "library class implements program class" 冲突
        exclude(group = "xmlpull", module = "xmlpull")
        exclude(group = "xpp3", module = "xpp3_min")
    }
    implementation("org.greenrobot:eventbus:3.2.0")
    implementation("com.orhanobut:hawk:2.0.1")
    implementation("com.github.ctiao:DanmakuFlameMaster:0.9.25")

    implementation("com.lzy.net:okgo:3.0.4")
    implementation("com.owen:tv-recyclerview:3.0.0")
    implementation("com.github.getActivity:XXPermissions:13.6")
    implementation("org.jsoup:jsoup:1.14.1")
    implementation("com.github.hedzr:android-file-chooser:v1.2.0-final")
    implementation("commons-io:commons-io:2.11.0")
    implementation("com.googlecode.juniversalchardet:juniversalchardet:1.0.3")
    // http3 / cronet
    implementation("com.google.net.cronet:cronet-okhttp:0.1.0")
    implementation("org.chromium.net:cronet-embedded:101.4951.41")
    implementation("org.brotli:dec:0.1.2")
}
