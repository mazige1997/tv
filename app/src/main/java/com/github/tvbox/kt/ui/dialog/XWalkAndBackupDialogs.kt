package com.github.tvbox.kt.ui.dialog
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.Text

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Environment
import android.os.Handler
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.tvbox.kt.KtApp
import com.github.tvbox.kt.data.AppDataManager
import com.github.tvbox.kt.ui.compose.TvColors
import com.github.tvbox.kt.util.FileUtils
import com.github.tvbox.kt.util.PlatformInput
import com.github.tvbox.kt.util.XWalkUtils
import com.hjq.permissions.OnPermissionCallback
import com.hjq.permissions.Permission
import com.hjq.permissions.XXPermissions
import com.lzy.okgo.OkGo
import com.lzy.okgo.callback.FileCallback
import com.lzy.okgo.model.Response
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.ArrayList
import java.util.Arrays
import java.util.Date

/** XWalk 内核下载对话框：下载/解压逻辑保留在类内，Compose 只渲染进度。 */
class XWalkInitDialog(context: Context) : ComposeDialog(context) {
    private var listener: OnListener? = null
    private var progress by mutableStateOf<Float?>(null)
    private var downloadEnabled by mutableStateOf(true)
    private val archText = "下载XWalkView运行组件\nArch:" + XWalkUtils.getRuntimeAbi()
    private val initialText = if (XWalkUtils.xWalkLibExist(context)) "重新下载" else "下载"

    interface OnListener {
        fun onchange()
    }

    init {
        setCanceledOnTouchOutside(false)
        setCancelable(true)
        setOnDismissListener { OkGo.getInstance().cancelTag("down_xwalk") }
    }

    fun setOnListener(listener: OnListener?): XWalkInitDialog {
        this.listener = listener
        return this
    }

    private fun startDownload() {
        downloadEnabled = false
        OkGo.get<File>(XWalkUtils.downUrl())
            .tag("down_xwalk")
            .execute(object : FileCallback(context.cacheDir.absolutePath, XWalkUtils.saveZipFile()) {
                override fun onSuccess(response: Response<File>) {
                    try {
                        XWalkUtils.unzipXWalkZip(context, response.body().absolutePath)
                        XWalkUtils.extractXWalkLib(context)
                        progress = null
                        downloadEnabled = true
                        listener?.onchange()
                        dismiss()
                    } catch (e: Throwable) {
                        e.printStackTrace()
                        Toast.makeText(context, e.message, Toast.LENGTH_LONG).show()
                        downloadEnabled = true
                    }
                }

                override fun onError(response: Response<File>) {
                    super.onError(response)
                    Toast.makeText(context, response.exception.message, Toast.LENGTH_LONG).show()
                    downloadEnabled = true
                }

                override fun downloadProgress(p: com.lzy.okgo.model.Progress) {
                    super.downloadProgress(p)
                    // OkGo 的 downloadProgress 回调在主线程（原 View 版直接setText），可直接更新 Compose state
                    progress = p.fraction
                }
            })
    }

    @Composable
    override fun Content() {
        DialogTitle("XWalk 运行组件")
        DialogText(archText)
        DialogButton(
            text = progress?.let { "%.2f%%".format(it * 100) } ?: initialText,
            onClick = { startDownload() },
            enabled = downloadEnabled,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** 备份/恢复对话框：文件与权限逻辑保持原样，Compose 只做列表渲染 + 事件转发。 */
class BackupDialog(context: Context) : ComposeDialog(context) {

    override val scrollable: Boolean = false

    private val backups = mutableStateListOf<String>()

    init {
        backups.addAll(allBackup())
    }

    @Composable
    override fun Content() {
        val listState = rememberLazyListState()
        DialogTitle("备份与恢复")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DialogButton("立即备份", {
                backup()
                refreshBackups()
            }, modifier = Modifier.weight(1f))
            if (!PlatformInput.touchEnabled) {
                DialogButton("存储权限", { requestStorage() }, primary = false, modifier = Modifier.weight(1f))
            }
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().height(320.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(backups.size) { pos ->
                val name = backups[pos]
                BackupRow(
                    name = name,
                    onClick = { restore(name) },
                    onDelete = {
                        delete(name)
                        refreshBackups()
                    }
                )
            }
        }
    }

    private fun refreshBackups() {
        backups.clear()
        backups.addAll(allBackup())
    }

    private fun requestStorage() {
        if (XXPermissions.isGranted(context, Permission.Group.STORAGE)) {
            Toast.makeText(context, "已获得存储权限", Toast.LENGTH_SHORT).show()
        } else {
            XXPermissions.with(context)
                .permission(Permission.Group.STORAGE)
                .request(object : OnPermissionCallback {
                    override fun onGranted(permissions: MutableList<String>, all: Boolean) {
                        if (all) {
                            refreshBackups()
                            Toast.makeText(context, "已获得存储权限", Toast.LENGTH_SHORT).show()
                        }
                    }

                    override fun onDenied(permissions: MutableList<String>, never: Boolean) {
                        if (never) {
                            Toast.makeText(context, "获取存储权限失败,请在系统设置中开启", Toast.LENGTH_SHORT).show()
                            XXPermissions.startPermissionActivity(context as Activity, permissions)
                        } else {
                            Toast.makeText(context, "获取存储权限失败", Toast.LENGTH_SHORT).show()
                        }
                    }
                })
        }
    }

    private fun backupDirectory(): File {
        val base = if (PlatformInput.touchEnabled) {
            KtApp.instance().getExternalFilesDir(null) ?: KtApp.instance().cacheDir
        } else {
            Environment.getExternalStorageDirectory()
        }
        return File(base, "tvbox_backup")
    }

    fun allBackup(): List<String> {
        val result = ArrayList<String>()
        try {
            val file = backupDirectory()
            val list = file.listFiles()
            if (file.exists() && list != null) {
                Arrays.sort(list) { o1, o2 ->
                    if (o1.isDirectory && o2.isFile) return@sort -1
                    if (o1.isFile && o2.isDirectory) 1 else o2.name.compareTo(o1.name)
                }
                for (f in list) {
                    if (result.size > 10) {
                        FileUtils.recursiveDelete(f)
                        continue
                    }
                    if (f.isDirectory) {
                        result.add(f.name)
                    }
                }
            }
        } catch (e: Throwable) {
            e.printStackTrace()
        }
        return result
    }

    fun restore(dir: String) {
        try {
            val backup = File(backupDirectory(), dir)
            if (backup.exists()) {
                val db = File(backup, "sqlite")
                if (AppDataManager.restore(db)) {
                    val data = FileUtils.readSimple(File(backup, "hawk"))
                    if (data != null) {
                        val hawkJson = String(data, Charsets.UTF_8)
                        val jsonObject = JSONObject(hawkJson)
                        val it = jsonObject.keys()
                        // 原来每个 key 都 edit().commit() 一次,逐条同步落盘会卡住界面;
                        // 改为两份 SP 各收集完再提交一次,仍然保证重启前已写盘。
                        val mainEditor = KtApp.instance()
                            .getSharedPreferences("Hawk2", Context.MODE_PRIVATE).edit()
                        val cryptoEditor = KtApp.instance()
                            .getSharedPreferences("crypto.KEY_256", Context.MODE_PRIVATE).edit()
                        while (it.hasNext()) {
                            val key = it.next()
                            val value = jsonObject.getString(key)
                            if (key == "cipher_key") {
                                cryptoEditor.putString(key, value)
                            } else {
                                mainEditor.putString(key, value)
                            }
                        }
                        mainEditor.commit()
                        cryptoEditor.commit()
                        Toast.makeText(context, "恢复成功,即将自动重启应用!", Toast.LENGTH_SHORT).show()
                        Handler().postDelayed({ restartApp() }, 3000)
                    } else {
                        Toast.makeText(context, "Hawk恢复失败!", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(context, "DB文件恢复失败!", Toast.LENGTH_SHORT).show()
                }
            }
        } catch (e: Throwable) {
            e.printStackTrace()
        }
    }

    private fun restartApp() {
        val context: Context? = context
        if (context != null) {
            val i = context.packageManager.getLaunchIntentForPackage(context.packageName)
            if (i != null) {
                i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                context.startActivity(i)
                System.exit(0)
            }
        }
    }

    fun backup() {
        try {
            val file = backupDirectory()
            if (!file.exists()) file.mkdirs()
            val now = Date()
            val f = SimpleDateFormat("yyyy-MM-dd-HHmmss")
            val backup = File(file, f.format(now))
            backup.mkdirs()
            val db = File(backup, "sqlite")
            if (AppDataManager.backup(db)) {
                var sharedPreferences: SharedPreferences =
                    KtApp.instance().getSharedPreferences("Hawk2", Context.MODE_PRIVATE)
                val jsonObject = JSONObject()
                for (key in sharedPreferences.all.keys) {
                    jsonObject.put(key, sharedPreferences.getString(key, ""))
                }
                sharedPreferences = KtApp.instance().getSharedPreferences("crypto.KEY_256", Context.MODE_PRIVATE)
                for (key in sharedPreferences.all.keys) {
                    jsonObject.put(key, sharedPreferences.getString(key, ""))
                }
                if (!FileUtils.writeSimple(jsonObject.toString().toByteArray(Charsets.UTF_8), File(backup, "hawk"))) {
                    backup.delete()
                    Toast.makeText(context, "备份Hawk失败!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "备份成功!", Toast.LENGTH_SHORT).show()
                }
            } else {
                Toast.makeText(context, "DB文件不存在!", Toast.LENGTH_SHORT).show()
                backup.delete()
            }
        } catch (e: Throwable) {
            e.printStackTrace()
            Toast.makeText(context, "备份失败!", Toast.LENGTH_SHORT).show()
        }
    }

    fun delete(dir: String) {
        try {
            val backup = File(backupDirectory(), dir)
            FileUtils.recursiveDelete(backup)
            Toast.makeText(context, "删除成功!", Toast.LENGTH_SHORT).show()
        } catch (e: Throwable) {
            e.printStackTrace()
        }
    }
}

@Composable
private fun BackupRow(name: String, onClick: () -> Unit, onDelete: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (focused) TvColors.PanelStrong else Color.Transparent)
            .border(
                width = if (focused) 1.dp else 0.dp,
                color = TvColors.Accent,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(role = Role.Button, onClick = onClick)
            .focusable(true)
            .onFocusChanged { focused = it.isFocused },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = name,
            color = TvColors.RowText,
            style = MiuixTheme.textStyles.body2,
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
        )
        IconButton(onClick = onDelete) {
            Icon(Icons.Default.Delete, contentDescription = "删除", tint = TvColors.HintText)
        }
    }
}
