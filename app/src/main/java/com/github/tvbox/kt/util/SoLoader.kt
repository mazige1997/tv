package com.github.tvbox.kt.util

import android.content.Context
import android.os.Build
import android.util.Log
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

/**
 * 播放器解码 so 的按需加载器（路径 A：assets 内置 + 单 namespace 按序加载）。
 *
 * 背景：IJK / MDK / MPV 三套播放器各自携带一份 ffmpeg（avcodec_* 等符号同名，
 * 现状即在同一 linker namespace 下共存，切播放器不卸载是既有行为）。将解码 so
 * 从 APK 的 lib/<abi> 移到 assets/player/<abi>，运行时按用户所选播放器解压到私有
 * 目录并按依赖拓扑序 System.load(绝对路径)。JNI 胶水库（libmdk-jni/libmpv-jni/
 * libplayer）仍留在 lib/<abi> 由 System.loadLibrary 加载，其 DT_NEEDED 依赖按
 * SONAME 命中本加载器已载入的解码 so。
 *
 * 关键不变量：
 * 1. 每组 so 的依赖必须先于依赖者加载（顺序见 GROUP_* 常量，注释标注拓扑依据）。
 * 2. 同一路径的 so 只 System.load 一次（Android 重复 load 会抛 "already loaded"）。
 * 3. libc++_shared.so 归各需要它的组，先于 libmdk/libmpv 加载（两者 DT_NEEDED 它）。
 * 4. 进程内每组幂等：切回已加载的播放器直接返回 true。
 */
object SoLoader {
    private const val TAG = "SoLoader"
    private const val ASSETS_ROOT = "player"
    private const val DIR_NAME = "player"
    private const val VERSION_TAG = "v1"

    // ---- 解码 so 分组，顺序 = 依赖拓扑序（被依赖者在前）----
    // 注意：libc++_shared.so 刻意保留在 lib/<abi> 不纳入本加载器——它是 mpv/mdk 共享的
    // C++ 运行时，且 Rust 核心(App 启动即加载)可能依赖它；移入 assets 私有目录会引入
    // 同名 SONAME 重复加载与启动期加载失败风险，而它仅 1.39MB 不是冗余大头。
    // MPV: libmpv 依赖 avcodec/avfilter/avformat/avutil/swresample/swscale/avdevice;
    //      avcodec 依赖 swresample+avutil; avformat 依赖 avcodec+avutil; avdevice 依赖 avformat+avutil。
    private val GROUP_MPV = listOf(
        "libavutil.so", "libswresample.so", "libswscale.so",
        "libavfilter.so", "libavcodec.so", "libavformat.so", "libavdevice.so", "libmpv.so"
    )
    // MDK: libffmpeg/libass 仅依赖系统库；libmdk 依赖 c++_shared(保留在 lib/<abi>)。
    private val GROUP_MDK = listOf(
        "libffmpeg.so", "libass.so", "libmdk.so"
    )
    // IJK: libplayer 依赖 ijkffmpeg + ijksdl; ijksdl 依赖 ijkffmpeg。
    // libplayer 是 ijk 的 JNI 胶水（native_init 等在此），System.load 绝对路径同样注册 native 方法。
    private val GROUP_IJK = listOf(
        "libijkffmpeg.so", "libijksdl.so", "libplayer.so"
    )

    private val GROUP_SOS = mapOf(
        "mpv" to GROUP_MPV,
        "mdk" to GROUP_MDK,
        "ijk" to GROUP_IJK
    )

    @Volatile
    private var appContext: Context? = null
    // 当前进程已 System.load 的绝对路径，避免重复加载
    private val loaded = HashSet<String>()
    // 已成功加载的分组（进程内幂等）
    private val loadedGroups = HashSet<String>()

    /** 在 Application.onCreate 调用，缓存 applicationContext 供按需加载使用。 */
    fun init(ctx: Context) {
        appContext = ctx.applicationContext
    }

    private fun primaryAbi(): String =
        appContext?.let {
            if (Build.SUPPORTED_ABIS.isNotEmpty()) Build.SUPPORTED_ABIS[0] else Build.CPU_ABI
        } ?: (if (Build.SUPPORTED_ABIS.isNotEmpty()) Build.SUPPORTED_ABIS[0] else Build.CPU_ABI)

    /**
     * 解压 assets/player/<abi>/<group so> 到 filesDir/player/<abi>/。
     * marker 按组区分（mpv/mdk/ijk 各自独立），避免一组解压后另一组误判已就绪；
     * 整组全部复制成功才写 marker，中断的下次启动会重解压覆盖。
     */
    private fun ensureExtracted(ctx: Context, abi: String, group: String): File? {
        val groupSos = GROUP_SOS[group] ?: return null
        val outDir = File(ctx.filesDir, "$DIR_NAME/$abi")
        val marker = File(outDir, ".extracted-$group-$VERSION_TAG")
        if (!marker.exists()) {
            for (name in groupSos) {
                val assetPath = "$ASSETS_ROOT/$abi/$name"
                val target = File(outDir, name)
                if (target.exists() && target.length() > 0) continue
                try {
                    if (!copyAsset(ctx.assets.open(assetPath), target)) {
                        Log.e(TAG, "extract failed: $assetPath")
                        return null
                    }
                } catch (t: Throwable) {
                    Log.e(TAG, "asset missing: $assetPath", t)
                    return null
                }
            }
            try {
                if (!outDir.exists()) outDir.mkdirs()
                marker.writeText(VERSION_TAG)
            } catch (t: Throwable) {
                Log.w(TAG, "write marker failed", t)
            }
        }
        return outDir.takeIf { it.isDirectory }
    }

    private fun copyAsset(input: InputStream, target: File): Boolean = try {
        val parent = target.parentFile
        if (parent != null && !parent.exists()) parent.mkdirs()
        BufferedInputStream(input).use { bis ->
            FileOutputStream(target).use { fos ->
                val buf = ByteArray(64 * 1024)
                var n = bis.read(buf)
                while (n > 0) {
                    fos.write(buf, 0, n)
                    n = bis.read(buf)
                }
                fos.flush()
            }
        }
        target.exists() && target.length() > 0
    } catch (t: Throwable) {
        Log.e(TAG, "copyAsset failed: ${target.name}", t)
        false
    }

    /**
     * 按组加载解码 so。线程安全、进程内幂等。
     * 调用点必须在对应 JNI 胶水库（mdk-jni/mpv-jni）首次被 System.loadLibrary 之前。
     * @param group "mpv" / "mdk" / "ijk"
     */
    @Synchronized
    fun loadGroup(group: String): Boolean {
        if (loadedGroups.contains(group)) return true
        val ctx = appContext ?: run {
            Log.e(TAG, "SoLoader not initialized")
            return false
        }
        val abi = primaryAbi()
        val dir = ensureExtracted(ctx, abi, group) ?: return false
        val sos = GROUP_SOS[group] ?: return false
        for (name in sos) {
            val path = File(dir, name).absolutePath
            if (loaded.contains(path)) continue
            try {
                System.load(path)
                loaded.add(path)
                Log.i(TAG, "loaded $group/$abi/$name")
            } catch (t: Throwable) {
                Log.e(TAG, "System.load failed: $group/$abi/$name", t)
                return false
            }
        }
        loadedGroups.add(group)
        return true
    }

    /** 供 IJK 的 IjkLibLoader 回调：首次触发整组加载，后续回调命中 loadedGroups 幂等返回。 */
    fun loadIjkLib(libName: String): Boolean = loadGroup("ijk")
}
