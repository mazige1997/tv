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
            // 官方源在前:AGP/Compose 等依赖从这里解析,避免海外 runner 访问阿里云镜像偶发 502
            // 导致整条依赖链失败(上一轮就是阿里云 google 镜像 502 被 Gradle 禁用)。
            google()
            mavenCentral()
            // 一批老库(loadsir / autosize / DanmakuFlameMaster / okgo / tv-recyclerview)
            // 仅在原 jcenter 镜像发布,google()/mavenCentral()/jitpack 均为 404。
            // 关键:必须用 content filter 把镜像限定为"只服务这几个 group"。否则 com.github.*
            // 的 jitpack 库(XXPermissions / BaseRecyclerViewAdapterHelper 等)会被镜像的 POM
            // 截获,Gradle 的 metadata pinning 会锁定同一仓库取 AAR —— 而 jcenter 镜像往往
            // 只有 POM 没有 AAR,导致 transform 失败且不会回退 jitpack。
            val jcenterOnlyGroups = listOf(
                "com.kingja.loadsir",   // loadsir
                "me.jessyan",           // autosize
                "com.github.ctiao",     // DanmakuFlameMaster(jitpack 404,必须走镜像)
                "com.lzy.net",          // okgo
                "com.owen",             // tv-recyclerview
            )
            for (repoUrl in listOf(
                "https://repo.huaweicloud.com/repository/maven",
                "https://maven.aliyun.com/repository/public",
                "https://mirrors.cloud.tencent.com/nexus/repository/maven-public",
            )) {
                maven {
                    url = uri(repoUrl)
                    content { jcenterOnlyGroups.forEach { includeGroup(it) } }
                }
            }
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
