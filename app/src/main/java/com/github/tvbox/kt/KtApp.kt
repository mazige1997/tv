package com.github.tvbox.kt

import android.app.Activity
import android.app.Application
import android.os.Build
import android.os.SystemClock
import com.github.tvbox.kt.bean.VodInfo
import com.github.tvbox.kt.callback.EmptyCallback
import com.github.tvbox.kt.callback.LoadingCallback
import com.github.tvbox.kt.core.NativeCore
import com.github.tvbox.kt.core.spider.JsLoader
import com.github.tvbox.kt.data.AppDataManager
import com.github.tvbox.kt.server.ControlManager
import com.github.tvbox.kt.util.AppManager
import com.github.tvbox.kt.util.EpgUtil
import com.github.tvbox.kt.util.FileUtils
import com.github.tvbox.kt.util.HawkConfig
import com.github.tvbox.kt.util.LOG
import com.github.tvbox.kt.util.OkGoHelper
import com.github.tvbox.kt.util.PlayerHelper
import com.github.tvbox.kt.util.SoLoader
import com.kingja.loadsir.core.LoadSir
import com.orhanobut.hawk.Hawk

/**
 * 应用入口,Kotlin 移植(与旧版 base.App 一致;新增 NativeCore 加载)。
 */
abstract class KtApp : Application() {

    private var vodInfo: VodInfo? = null
    private var dashData: String? = null

    override fun onCreate() {
        markAppCreateStart()
        super.onCreate()
        instance = this
        installCrashHandler()
        initParams()
        OkGoHelper.init() // 台标获取
        EpgUtil.init()
        NativeCore.load() // Rust 原生核心(已启用;加载失败时自动回退 Kotlin 实现)
        logStartupDiag()
        // 初始化 Web 服务器
        ControlManager.init(this)
        // 初始化数据库
        AppDataManager.init()
        LoadSir.beginBuilder()
            .addCallback(EmptyCallback())
            .addCallback(LoadingCallback())
            .commit()
        // 屏幕适配：已全面移除 AndroidAutoSize（mm 单位设计基准体系）。
        // UI 统一用 Miuix/Compose 按窗口尺寸自适应 + 标准 dp/sp；不再全局改写密度。
        PlayerHelper.init()
        // 播放器解码 so 按需加载器:仅初始化上下文,不预加载 so(首次选对应播放器时才解压加载)
        SoLoader.init(this)
        // 播放器缓存清理移到后台线程:冷启动时缓存目录可能残留大量文件,主线程删除会造成卡顿
        Thread {
            try {
                FileUtils.cleanPlayerCache()
            } catch (th: Throwable) {
                th.printStackTrace()
            }
        }.apply { isDaemon = true; name = "clean-player-cache"; start() }
        startCacheDiagTimer()
        LOG.i("DIAG app_create_ms=${SystemClock.elapsedRealtime() - appCreateStartMs}")
    }

    /**
     * 边下边播缓存自动快照:app 运行期间每 15 秒统计一次 exo-video-cache,
     * 仅在统计结果变化且日志落盘开启时写入,避免刷屏。这样无需打开「诊断日志」
     * 对话框,直接复制播放日志即可看到 files/size 随播放增长,确认缓存确实落盘。
     * 完全独立于播放链路,只读取缓存目录,不影响播放。
     */
    private var lastCacheSummary: String? = null
    // 缓存统计需要递归扫描 exo-video-cache/0~9/,放到主 Looper 会周期性造成掉帧;
    // 改用低优先级后台线程。且仅在磁盘日志开启时才懒创建线程,避免默认关闭日志的设备
    // 为一个永远不写日志的定时器常驻线程。
    private val cacheDiagThread by lazy {
        android.os.HandlerThread(
            "cache-diag", android.os.Process.THREAD_PRIORITY_BACKGROUND
        ).apply { start() }
    }
    private val cacheDiagHandler by lazy { android.os.Handler(cacheDiagThread.looper) }
    @Volatile
    private var cacheDiagScheduled = false
    private val cacheDiagRunnable by lazy {
        object : Runnable {
            override fun run() {
                try {
                    if (!LOG.diskEnabled) {
                        synchronized(this@KtApp) { cacheDiagScheduled = false }
                        return
                    }
                    val summary = FileUtils.exoCacheSummary()
                    // 注意:Java 类在 Kotlin 里不能作为值引用(无 companion object),
                    // 必须用全限定类名直接访问其静态字段。
                    val evt = try {
                        xyz.doikki.videoplayer.exo.ExoMediaSourceHelper.sCacheEvent
                    } catch (_: Throwable) {
                        "?"
                    }
                    // 决定性诊断:写入失败的证据全部来自这里,不依赖 EventListener(首次
                    // 播放不会触发它的回调)。writes=本次 write() 调用字节,opens=sink
                    // 打开次数,err=首个 IOException。files/size 恒为 0 时看这三个值即可:
                    //   writes>0          -> 落盘正常,只是统计口径问题;
                    //   writes=0 err!=none -> 写入抛异常,err 即根因;
                    //   opens=0           -> HLS 请求压根没经过 CacheDataSource。
                    val writes = try { xyz.doikki.videoplayer.exo.ExoMediaSourceHelper.sCacheWriteBytes.get() } catch (_: Throwable) { -1L }
                    val wcalls = try { xyz.doikki.videoplayer.exo.ExoMediaSourceHelper.sCacheWriteCalls.get() } catch (_: Throwable) { -1L }
                    val opens = try { xyz.doikki.videoplayer.exo.ExoMediaSourceHelper.sCacheOpenCalls.get() } catch (_: Throwable) { -1L }
                    val werr = try { xyz.doikki.videoplayer.exo.ExoMediaSourceHelper.sCacheWriteError } catch (_: Throwable) { "?" }
                    val space = try { xyz.doikki.videoplayer.exo.ExoMediaSourceHelper.getCacheSpace() } catch (_: Throwable) { -3L }
                    // limit/pct:动态 LRU 上限与当前占用比例;hits/hitB:真正命中本地缓存的次数/字节;
                    // ignored:绕过缓存次数(0 为正常)。三者与 writes 配合可区分首播写入与重播命中。
                    val limit = try { xyz.doikki.videoplayer.exo.ExoMediaSourceHelper.sCacheLimitBytes } catch (_: Throwable) { -1L }
                    val pct = if (limit > 0 && space >= 0) space * 100 / limit else -1L
                    val hits = try { xyz.doikki.videoplayer.exo.ExoMediaSourceHelper.sCacheHitCalls.get() } catch (_: Throwable) { -1L }
                    val hitB = try { xyz.doikki.videoplayer.exo.ExoMediaSourceHelper.sCacheHitBytes.get() } catch (_: Throwable) { -1L }
                    val ign = try { xyz.doikki.videoplayer.exo.ExoMediaSourceHelper.sCacheIgnoredCalls.get() } catch (_: Throwable) { -1L }
                    val line = "$summary evt=$evt writes=${writes}B wcalls=$wcalls opens=$opens werr=$werr idxspace=${space}B limit=${limit}B pct=${pct}% hits=$hits hitB=${hitB}B ignored=$ign"
                    if (line != lastCacheSummary) {
                        lastCacheSummary = line
                        LOG.i("DIAG exo_cache_auto $line")
                    }
                } catch (_: Throwable) {
                }
                cacheDiagHandler.postDelayed(this, 15_000L)
            }
        }
    }

    private fun startCacheDiagTimer() {
        ensureCacheDiagTimer()
    }

    /** 设置页运行时开启日志落盘时调用;关闭时调用 [stopCacheDiagTimer]。 */
    fun ensureCacheDiagTimer() {
        if (!LOG.diskEnabled) return
        val shouldStart = synchronized(this) {
            if (cacheDiagScheduled) false else {
                cacheDiagScheduled = true
                true
            }
        }
        if (shouldStart) cacheDiagHandler.postDelayed(cacheDiagRunnable, 15_000L)
    }

    fun stopCacheDiagTimer() {
        val shouldStop = synchronized(this) {
            if (!cacheDiagScheduled) false else {
                cacheDiagScheduled = false
                true
            }
        }
        if (shouldStop) cacheDiagHandler.removeCallbacks(cacheDiagRunnable)
    }

    /**
     * 崩溃堆栈落盘:电视盒没有 adb 时,也能从设置页的诊断日志里拿到完整异常链。
     */
    private fun installCrashHandler() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val activity = try {
                    AppManager.instance.currentActivity()?.javaClass?.name ?: "?"
                } catch (_: Throwable) {
                    "?"
                }
                LOG.e("DIAG ==== CRASH thread=${thread.name} activity=$activity ====")
                var depth = 0
                var cause: Throwable? = throwable
                while (depth < 6) {
                    val c = cause ?: break
                    val sw = java.io.StringWriter()
                    c.printStackTrace(java.io.PrintWriter(sw))
                    LOG.e("DIAG crash[$depth] ${c.javaClass.name}: ${c.message}\n$sw")
                    cause = c.cause
                    depth++
                }
            } catch (_: Throwable) {
            }
            if (previous != null) {
                previous.uncaughtException(thread, throwable)
            } else {
                android.os.Process.killProcess(android.os.Process.myPid())
                System.exit(10)
            }
        }
    }

    /**
     * 启动诊断快照:在没有 adb 的电视盒上,用于确认测的是哪一版、配置是否已设置、
     * 原生核心是否启用。结果写入 Download/tvbox_diag.log。
     */
    private fun logStartupDiag() {
        try {
            val ver = try {
                packageManager.getPackageInfo(packageName, 0).versionName ?: "?"
            } catch (_: Throwable) {
                "?"
            }
            val apiUrl = Hawk.get(HawkConfig.API_URL, "") ?: ""
            LOG.i("DIAG ==== app start ====")
            LOG.i("DIAG version=$ver sdk=${Build.VERSION.SDK_INT} abi=${Build.SUPPORTED_ABIS.joinToString(",")} native=${NativeCore.available}")
            LOG.i("DIAG api_url_set=${apiUrl.isNotEmpty()} len=${apiUrl.length} prefix=${apiUrl.take(20)}")
            LOG.i("DIAG log_file=${LOG.diagPath()}")
            LOG.i("DIAG log_disk=${if (LOG.diskEnabled) "on" else "off"} play_cache=${if (Hawk.get(HawkConfig.PLAY_CACHE, false)) "on" else "off"}")
        } catch (th: Throwable) {
            LOG.e("DIAG snapshot failed: ${th.message}")
        }
    }

    private fun initParams() {
        Hawk.init(this).build()
        LOG.diskEnabled = Hawk.get(HawkConfig.LOG_DISK, true)
        // 这两项每次冷启动都写一次 Hawk(加密+落盘),但它们只会被启动流程重置为 false。
        // 仅在当前值确实为 true 时回写,最终状态不变,少两次同步 IO。
        if (Hawk.get(HawkConfig.DEBUG_OPEN, false)) Hawk.put(HawkConfig.DEBUG_OPEN, false)
        if (Hawk.get(HawkConfig.PLAYER_IS_LIVE, false)) Hawk.put(HawkConfig.PLAYER_IS_LIVE, false)
        if (!Hawk.contains(HawkConfig.PLAY_TYPE)) {
            Hawk.put(HawkConfig.PLAY_TYPE, 2)
        } else if (Hawk.get(HawkConfig.PLAY_TYPE, 2) == 0) {
            Hawk.put(HawkConfig.PLAY_TYPE, 2)
        }
    }

    override fun onTerminate() {
        super.onTerminate()
        JsLoader.destroy()
    }

    fun setVodInfo(vodinfo: VodInfo?) {
        this.vodInfo = vodinfo
    }

    fun getVodInfo(): VodInfo? {
        return this.vodInfo
    }

    fun getCurrentActivity(): Activity? {
        return try {
            AppManager.instance.currentActivity()
        } catch (th: Throwable) {
            LOG.e(th.toString())
            null
        }
    }

    fun setDashData(data: String?) {
        dashData = data
    }

    fun getDashData(): String? = dashData

    companion object {
        private lateinit var instance: KtApp
        private var p2p: com.p2p.P2PClass? = null
        private var appCreateStartMs = 0L
        private var firstActivityReadyMs = 0L

        @JvmField
        var burl: String? = null // p2p 当前播放地址(与旧版 App.burl 一致)

        @JvmStatic
        fun instance(): KtApp = instance

        /** 启动可观测性:只记一次 Application.onCreate 起点,首屏就绪时由 BaseActivity 打点。 */
        internal fun markAppCreateStart() {
            appCreateStartMs = SystemClock.elapsedRealtime()
            firstActivityReadyMs = 0L
        }

        internal fun logFirstActivityReady(tag: String) {
            if (appCreateStartMs == 0L || firstActivityReadyMs != 0L) return
            firstActivityReadyMs = SystemClock.elapsedRealtime()
            LOG.i("DIAG startup first_activity=$tag elapsed=${firstActivityReadyMs - appCreateStartMs}ms")
        }

        @JvmStatic
        @Synchronized // 防止并发首次调用重复初始化原生 p2p 引擎
        fun getp2p(): com.p2p.P2PClass? {
            return try {
                if (p2p == null) {
                    p2p = com.p2p.P2PClass(FileUtils.getExternalCachePath())
                }
                p2p
            } catch (e: Exception) {
                LOG.e(e.toString())
                null
            }
        }
    }
}
