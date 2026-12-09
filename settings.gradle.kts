pluginManagement {
    // GitHub Actions runner 位于海外,阿里云镜像从海外访问经常返回 502;
    // Gradle 会把报错的仓库标记为 disabled,导致整条依赖链解析失败。
    // 因此 CI 上直接用官方仓库,本地构建仍走阿里云镜像提速。
    val isCi = System.getenv("GITHUB_ACTIONS") == "true"
    repositories {
        if (isCi) {
            google()
            mavenCentral()
            gradlePluginPortal()
        } else {
            maven { url = uri("https://maven.aliyun.com/repository/google") }
            maven { url = uri("https://maven.aliyun.com/repository/public") }
            maven { url = uri("https://maven.aliyun.com/repository/gradle-plugin") }
            gradlePluginPortal()
            google()
            mavenCentral()
        }
        maven { url = uri("https://jitpack.io") }
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
    val isCi = System.getenv("GITHUB_ACTIONS") == "true"
    repositories {
        if (isCi) {
            google()
            mavenCentral()
        } else {
            maven { url = uri("https://maven.aliyun.com/repository/google") }
            maven { url = uri("https://maven.aliyun.com/repository/public") }
            google()
            mavenCentral()
        }
        maven {
            // cling/seamless 2.1.2 仅此仓库发布(与原项目一致)
            url = uri("http://4thline.org/m2")
            isAllowInsecureProtocol = true
        }
        maven { url = uri("https://jitpack.io") }
        maven { url = uri("https://j4uq.github.io/crosswalk/releases/crosswalk/android/maven2") }
        maven { url = uri("https://chaquo.com/maven") }
        if (!isCi) {
            maven { url = uri("https://maven.aliyun.com/repository/releases") }
        }
    }
}

rootProject.name = "TVBox-Kotlin"

// 新版 Kotlin 应用模块
include(":app")
project(":app").projectDir = file("app")

// 复用成熟稳定的 Java 库模块(播放器框架),保证零回归
// 模块已随仓库一起提交,不再依赖上一级目录,保证 GitHub Actions 可独立构建
include(":player")
project(":player").projectDir = file("player")
