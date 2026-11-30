package com.github.tvbox.kt.ui.activity

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.view.KeyEvent
import android.widget.Toast
import androidx.compose.ui.platform.ComposeView
import com.github.tvbox.kt.BuildConfig
import com.github.tvbox.kt.R
import com.github.tvbox.kt.api.ApiConfig
import com.github.tvbox.kt.base.BaseActivity
import com.github.tvbox.kt.ui.compose.SettingScreen
import com.github.tvbox.kt.ui.compose.TvAdaptiveLayout
import com.github.tvbox.kt.ui.compose.TvTheme
import com.github.tvbox.kt.util.AppManager
import com.github.tvbox.kt.util.HawkConfig
import com.github.tvbox.kt.util.LocalConfigStore
import com.hjq.permissions.OnPermissionCallback
import com.hjq.permissions.Permission
import com.hjq.permissions.XXPermissions
import com.orhanobut.hawk.Hawk

/**
 * 设置 Activity(Jetpack Compose 版)。
 * UI 由 [SettingScreen] 声明式构建;保留开发者模式(dispatchKeyEvent)与配置变更返回(onBackPressed)逻辑。
 */
class SettingActivity : BaseActivity() {
    private var mHandler = Handler()
    private var currentApi = ""
    private var homeRec = 0
    private var currentLiveApi = ""
    private var devMode = ""
    private var restartRequested = false
    private var pendingLocalConfigLive = false
    private var localConfigCallback: ((Boolean, String) -> Unit)? = null

    private val mDevModeRun = Runnable { devMode = "" }
    private val restartRunnable = Runnable {
        if (!isFinishing) onBackPressed()
    }

    interface DevModeCallback {
        fun onChange()
    }

    override val layoutResID: Int
        get() = R.layout.activity_setting_compose

    override fun onCreate(savedInstanceState: Bundle?) {
        restartRequested = savedInstanceState?.getBoolean("restartRequested", false) ?: false
        super.onCreate(savedInstanceState)
        if (restartRequested) scheduleConfigRestart()
    }

    override fun shouldRefreshAutoSize(): Boolean {
        return true
    }

    override fun init() {
        currentApi = Hawk.get(HawkConfig.API_URL, "")
        homeRec = Hawk.get(HawkConfig.HOME_REC, HawkConfig.DEFAULT_HOME_REC)
        currentLiveApi = Hawk.get(HawkConfig.LIVE_API_URL, "")
        findViewById<ComposeView>(R.id.settingComposeView).setContent {
            TvTheme {
                TvAdaptiveLayout {
                    SettingScreen(this@SettingActivity)
                }
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && event.keyCode == KeyEvent.KEYCODE_0) {
            mHandler.removeCallbacks(mDevModeRun)
            devMode += "0"
            mHandler.postDelayed(mDevModeRun, 200)
            if (devMode.length >= 4) {
                callback?.onChange()
            }
        }
        return super.dispatchKeyEvent(event)
    }

    fun requestConfigRestart() {
        restartRequested = true
        scheduleConfigRestart()
    }

    private fun scheduleConfigRestart() {
        mHandler.removeCallbacks(restartRunnable)
        mHandler.postDelayed(restartRunnable, 2500)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("restartRequested", restartRequested)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        clearLocalConfigCallback()
        mHandler.removeCallbacks(restartRunnable)
        super.onDestroy()
    }

    override fun onBackPressed() {
        if (restartRequested || currentApi != Hawk.get(HawkConfig.API_URL, "")) {
            AppManager.instance.finishActivity(HomeActivity::class.java)
            jumpActivity(HomeActivity::class.java)
            finish()
            return
        }
        if (homeRec != Hawk.get(HawkConfig.HOME_REC, HawkConfig.DEFAULT_HOME_REC) ||
            currentLiveApi != Hawk.get(HawkConfig.LIVE_API_URL, "")
        ) {
            jumpActivity(HomeActivity::class.java, createBundle())
        }
        super.onBackPressed()
    }

    fun pickLocalConfig(live: Boolean, callback: (Boolean, String) -> Unit) {
        pendingLocalConfigLive = live
        localConfigCallback = callback
        if (BuildConfig.DEVICE_FORM == "mobile" || XXPermissions.isGranted(this, Permission.Group.STORAGE)) {
            launchLocalConfig()
            return
        }
        XXPermissions.with(this)
            .permission(Permission.Group.STORAGE)
            .request(object : OnPermissionCallback {
                override fun onGranted(permissions: MutableList<String>, all: Boolean) {
                    if (all) launchLocalConfig() else clearLocalConfigCallback()
                }

                override fun onDenied(permissions: MutableList<String>, never: Boolean) {
                    clearLocalConfigCallback()
                    Toast.makeText(this@SettingActivity, "获取存储权限失败", Toast.LENGTH_SHORT).show()
                }
            })
    }

    private fun launchLocalConfig() {
        val intent = Intent(this, LocalFileActivity::class.java)
        intent.putExtra(LocalFileActivity.EXTRA_LIVE, pendingLocalConfigLive)
        startActivityForResult(intent, REQUEST_LOCAL_CONFIG)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_LOCAL_CONFIG) return
        val live = pendingLocalConfigLive
        val callback = localConfigCallback
        clearLocalConfigCallback()
        if (resultCode != RESULT_OK) return
        val api = data?.data?.let { LocalConfigStore.toApi(this, it) }.orEmpty()
        callback?.invoke(live, api)
    }

    private fun clearLocalConfigCallback() {
        pendingLocalConfigLive = false
        localConfigCallback = null
    }

    private fun createBundle(): Bundle {
        val bundle = Bundle()
        bundle.putBoolean("useCache", true)
        return bundle
    }

    companion object {
        private const val REQUEST_LOCAL_CONFIG = 7101
        @JvmField
        var callback: DevModeCallback? = null
    }
}
