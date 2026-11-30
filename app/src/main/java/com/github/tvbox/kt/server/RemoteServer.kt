package com.github.tvbox.kt.server

import android.annotation.SuppressLint
import android.content.Context
import android.net.wifi.WifiManager
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.TextUtils
import android.util.Base64
import com.github.tvbox.kt.KtApp
import com.github.tvbox.kt.R
import com.github.tvbox.kt.api.ApiConfig
import com.github.tvbox.kt.bean.VodInfo
import com.github.tvbox.kt.event.RefreshEvent
import com.github.tvbox.kt.event.ServerEvent
import com.github.tvbox.kt.receiver.PushReceiver
import com.github.tvbox.kt.ui.activity.DetailActivity
import com.github.tvbox.kt.util.AppManager
import com.github.tvbox.kt.util.FileUtils
import com.github.tvbox.kt.util.LOG
import com.github.tvbox.kt.util.OkGoHelper
import com.github.tvbox.kt.util.PlatformInput
import com.github.tvbox.kt.util.ProxyUtil
import com.github.tvbox.kt.util.RegexUtils
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import fi.iki.elonen.NanoHTTPD
import org.greenrobot.eventbus.EventBus
import java.io.BufferedOutputStream
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.SocketException
import java.net.URLDecoder
import java.text.SimpleDateFormat
import java.util.ArrayList
import java.util.Arrays
import java.util.Calendar
import java.util.Collections
import java.util.Date
import java.util.HashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.regex.Matcher
import java.util.regex.Pattern
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/**
 * 本地 Web 服务器(遥控推送/代理/文件传输),Kotlin 移植(与旧版 RemoteServer 一致)。
 */
class RemoteServer(port: Int, context: Context) : NanoHTTPD(port) {

    private val mContext: Context = context
    var isStarted = false
        private set
    private var mDataReceiver: DataReceiver? = null

    // P3-7:上次发布 ServerEvent 的时间戳;手机端页面刷新依赖该事件,节流后仍每 0.8s 最多一次
    @Volatile
    private var lastEventPost = 0L

    private val getRequestList = ArrayList<RequestProcess>()
    private val postRequestList = ArrayList<RequestProcess>()

    init {
        addGetRequestProcess()
        addPostRequestProcess()
    }

    private fun addGetRequestProcess() {
        getRequestList.add(RawRequestProcess(mContext, "/", R.raw.index, NanoHTTPD.MIME_HTML))
        getRequestList.add(RawRequestProcess(mContext, "/index.html", R.raw.index, NanoHTTPD.MIME_HTML))
        getRequestList.add(RawRequestProcess(mContext, "/style.css", R.raw.style, "text/css"))
        getRequestList.add(RawRequestProcess(mContext, "/ui.css", R.raw.ui, "text/css"))
        getRequestList.add(RawRequestProcess(mContext, "/jquery.js", R.raw.jquery, "application/x-javascript"))
        getRequestList.add(RawRequestProcess(mContext, "/script.js", R.raw.script, "application/x-javascript"))
        getRequestList.add(RawRequestProcess(mContext, "/transfer.html", R.raw.transfer, NanoHTTPD.MIME_HTML))
        getRequestList.add(RawRequestProcess(mContext, "/favicon.ico", R.drawable.app_icon, "image/x-icon"))
        getRequestList.add(CacheRequestProcess())
    }

    private fun addPostRequestProcess() {
        postRequestList.add(InputRequestProcess(this))
        postRequestList.add(CacheRequestProcess())
    }

    override fun start(timeout: Int, daemon: Boolean) {
        isStarted = true
        super.start(timeout, daemon)
        EventBus.getDefault().post(ServerEvent(ServerEvent.SERVER_SUCCESS))
    }

    override fun stop() {
        super.stop()
        isStarted = false
    }

    private fun getProxy(rs: Array<Any?>?): Response {
        try {
            if (rs == null || rs.size < 3) {
                LOG.e("echo-proxy error: empty proxy result")
                return NanoHTTPD.newFixedLengthResponse(Response.Status.INTERNAL_ERROR, NanoHTTPD.MIME_PLAINTEXT, "500")
            }
            if (rs[0] is NanoHTTPD.Response) return rs[0] as NanoHTTPD.Response
            val code = rs[0] as Int
            val mime = rs[1] as String
            val stream = if (rs[2] != null) rs[2] as InputStream else null
            val response = NanoHTTPD.newChunkedResponse(
                Response.Status.lookup(code),
                mime,
                stream
            )
            // 添加头部信息
            if (rs.size >= 4 && rs[3] is Map<*, *>) {
                @Suppress("UNCHECKED_CAST")
                val mapHeader = rs[3] as Map<String, String>
                if (mapHeader.isNotEmpty()) {
                    for (key in mapHeader.keys) {
                        response.addHeader(key, mapHeader[key])
                    }
                }
            }
            return response
        } catch (th: Throwable) {
            LOG.e("echo-proxy error: " + th.message)
            return NanoHTTPD.newFixedLengthResponse(Response.Status.INTERNAL_ERROR, NanoHTTPD.MIME_PLAINTEXT, "500")
        }
    }

    override fun serve(session: IHTTPSession): Response {
        // P3-7:节流发布——距上次不足 800ms 则跳过,消除手机端轮询引发的事件风暴,IP 展示体验不变
        val now = SystemClock.elapsedRealtime()
        if (now - lastEventPost >= 800L) {
            lastEventPost = now
            EventBus.getDefault().post(ServerEvent(ServerEvent.SERVER_CONNECTION))
        }
        if (!session.uri.isEmpty()) {
            var fileName = session.uri.trim()
            if (fileName.indexOf('?') >= 0) {
                fileName = fileName.substring(0, fileName.indexOf('?'))
            }
            if (session.method == Method.GET) {
                if (isProxyRequest(fileName, session.parms)) {
                    return handleProxy(session)
                }
                for (process in getRequestList) {
                    if (process.isRequest(session, fileName)) {
                        return process.doResponse(session, fileName, session.parms, null)
                    }
                }
                if (fileName == "/transfer/files") {
                    return transferFiles()
                }
                if (fileName == "/transfer/progress") {
                    val progress = JsonObject()
                    progress.addProperty("name", transferProgressName)
                    progress.addProperty("progress", transferProgress)
                    return NanoHTTPD.newFixedLengthResponse(Response.Status.OK, "application/json; charset=utf-8", progress.toString())
                }
                if (fileName.startsWith("/file/")) {
                    try {
                        val relative = fileName.substring(6).trimStart('/')
                        val externalRoot = Environment.getExternalStorageDirectory()
                        val appPathPrefix = "Android/data/${mContext.packageName}/"
                        val root = if (PlatformInput.touchEnabled && !relative.startsWith(appPathPrefix)) {
                            getMobileStorageRoot()
                        } else {
                            externalRoot
                        }
                        val localFile = resolveWithin(root, relative)
                            ?: return NanoHTTPD.newFixedLengthResponse(Response.Status.FORBIDDEN, NanoHTTPD.MIME_PLAINTEXT, "Forbidden")
                        return if (localFile.exists()) {
                            if (localFile.isFile) {
                                NanoHTTPD.newChunkedResponse(Response.Status.OK, "application/octet-stream", FileInputStream(localFile))
                            } else {
                                NanoHTTPD.newFixedLengthResponse(Response.Status.OK, NanoHTTPD.MIME_PLAINTEXT, fileList(root.absolutePath, relative))
                            }
                        } else {
                            NanoHTTPD.newFixedLengthResponse(Response.Status.INTERNAL_ERROR, NanoHTTPD.MIME_PLAINTEXT, "File $relative not found!")
                        }
                    } catch (th: Throwable) {
                        return NanoHTTPD.newFixedLengthResponse(Response.Status.INTERNAL_ERROR, NanoHTTPD.MIME_PLAINTEXT, th.message)
                    }
                } else if (fileName == "/dns-query") {
                    val name = session.parms["name"]
                    val rs: ByteArray = try {
                        OkGoHelper.dnsOverHttps!!.lookupHttpsForwardSync(name)
                    } catch (th: Throwable) {
                        ByteArray(0)
                    }
                    return NanoHTTPD.newFixedLengthResponse(Response.Status.OK, "application/dns-message", ByteArrayInputStream(rs), rs.size.toLong())
                } else if (fileName.startsWith("/push/")) {
                    var url = fileName.substring(6)
                    if (url.startsWith("b64:")) {
                        try {
                            url = String(
                                Base64.decode(url.substring(4), Base64.DEFAULT or Base64.URL_SAFE or Base64.NO_WRAP),
                                Charsets.UTF_8
                            )
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    } else {
                        url = URLDecoder.decode(url)
                    }
                    PushReceiver.send(mContext, url)
                    return NanoHTTPD.newFixedLengthResponse(Response.Status.OK, NanoHTTPD.MIME_PLAINTEXT, "ok")
                } else if (fileName == "/action") {
                    return handleAction(session.parms)
                } else if (fileName == "/media") {
                    return handleMedia()
                } else if (fileName.startsWith("/proxyM3u8")) {
                    return NanoHTTPD.newFixedLengthResponse(Response.Status.OK, "application/vnd.apple.mpegurl", m3u8Content ?: "")
                } else if (fileName.startsWith("/dash/")) {
                    val dashData = KtApp.instance().getDashData()
                    return try {
                        val data = String(
                            Base64.decode(dashData, Base64.DEFAULT or Base64.NO_WRAP),
                            Charsets.UTF_8
                        )
                        NanoHTTPD.newFixedLengthResponse(Response.Status.OK, "application/dash+xml", data)
                    } catch (th: Throwable) {
                        NanoHTTPD.newFixedLengthResponse(Response.Status.INTERNAL_ERROR, NanoHTTPD.MIME_PLAINTEXT, dashData)
                    }
                }
            } else if (session.method == Method.POST) {
                val files = HashMap<String, String>()
                try {
                    if (session.headers.containsKey("content-type")) {
                        val hd = session.headers["content-type"]
                        if (hd != null) {
                            // cuke: 修正中文乱码问题
                            if (hd.lowercase().contains("multipart/form-data") && !hd.lowercase().contains("charset=")) {
                                val matcher = RegexUtils.getPattern(
                                    "[ |\t]*(boundary[ |\t]*=[ |\t]*['|\"]?[^\"^'^;^,]*['|\"]?)",
                                    Pattern.CASE_INSENSITIVE
                                ).matcher(hd)
                                val boundary = if (matcher.find()) matcher.group(1) else null
                                if (boundary != null) {
                                    session.headers["content-type"] = "multipart/form-data; charset=utf-8; $boundary"
                                }
                            }
                        }
                    }
                    session.parseBody(files)
                } catch (IOExc: IOException) {
                    return createPlainTextResponse(Response.Status.INTERNAL_ERROR, "SERVER INTERNAL ERROR: IOException: " + IOExc.message)
                } catch (rex: NanoHTTPD.ResponseException) {
                    return createPlainTextResponse(rex.status, rex.message)
                }
                for (process in postRequestList) {
                    if (process.isRequest(session, fileName)) {
                        return process.doResponse(session, fileName, session.parms, files)
                    }
                }
                try {
                    val params = session.parms
                    if (fileName == "/transfer/progress") {
                        transferProgressName = safeTransferName(params["name"])
                        transferProgress = try {
                            params["progress"]?.toInt()?.coerceIn(0, 100) ?: 0
                        } catch (ignored: Throwable) {
                            0
                        }
                        return NanoHTTPD.newFixedLengthResponse(Response.Status.OK, NanoHTTPD.MIME_PLAINTEXT, "OK")
                    } else if (fileName == "/transfer/upload") {
                        val name = safeTransferName(params["name"])
                        for (k in files.keys) {
                            if ("file" == k || k.startsWith("files-")) {
                                val tmpFile = files[k]
                                val tmp = File(tmpFile)
                                if (name.isNotEmpty() && tmp.exists()) {
                                    synchronized(RemoteServer::class.java) {
                                        val target = uniqueTransferFile(name)
                                        target.createNewFile()
                                        FileUtils.copyFile(tmp, target)
                                    }
                                    transferProgress = 100
                                }
                                if (tmp.exists()) tmp.delete()
                            }
                        }
                        return NanoHTTPD.newFixedLengthResponse(Response.Status.OK, NanoHTTPD.MIME_PLAINTEXT, "OK")
                    } else if (fileName == "/transfer/delete") {
                        val name = safeTransferName(params["name"])
                        if (name.isNotEmpty()) {
                            val target = File(getTransferDirectory(), name)
                            if (target.exists() && target.isFile) target.delete()
                        }
                        return NanoHTTPD.newFixedLengthResponse(Response.Status.OK, NanoHTTPD.MIME_PLAINTEXT, "OK")
                    } else if (fileName == "/upload") {
                        val path = params["path"]?.trimStart('/').orEmpty()
                        val directory = resolveWithin(getWriteRoot(), path)
                            ?: return NanoHTTPD.newFixedLengthResponse(Response.Status.FORBIDDEN, NanoHTTPD.MIME_PLAINTEXT, "Forbidden")
                        for (k in files.keys) {
                            if (k.startsWith("files-")) {
                                val fn = params[k]
                                val tmpFile = files[k]
                                val tmp = File(tmpFile)
                                val file = resolveWithin(directory, fn.orEmpty())
                                    ?: return NanoHTTPD.newFixedLengthResponse(Response.Status.FORBIDDEN, NanoHTTPD.MIME_PLAINTEXT, "Forbidden")
                                if (file.path == directory.path) {
                                    return NanoHTTPD.newFixedLengthResponse(Response.Status.BAD_REQUEST, NanoHTTPD.MIME_PLAINTEXT, "Invalid file name")
                                }
                                if (file.exists()) file.delete()
                                if (tmp.exists()) {
                                    if (fn?.lowercase()?.endsWith(".zip") == true) {
                                        unzip(tmp, directory.absolutePath)
                                    } else {
                                        FileUtils.copyFile(tmp, file)
                                    }
                                }
                                if (tmp.exists()) tmp.delete()
                            }
                        }
                        return NanoHTTPD.newFixedLengthResponse(Response.Status.OK, NanoHTTPD.MIME_PLAINTEXT, "OK")
                    } else if (fileName == "/newFolder") {
                        val path = params["path"]?.trimStart('/').orEmpty()
                        val name = params["name"].orEmpty()
                        val directory = resolveWithin(getWriteRoot(), path)
                            ?: return NanoHTTPD.newFixedLengthResponse(Response.Status.FORBIDDEN, NanoHTTPD.MIME_PLAINTEXT, "Forbidden")
                        val file = resolveWithin(directory, name)
                            ?: return NanoHTTPD.newFixedLengthResponse(Response.Status.FORBIDDEN, NanoHTTPD.MIME_PLAINTEXT, "Forbidden")
                        if (name.isBlank() || file.path == directory.path) {
                            return NanoHTTPD.newFixedLengthResponse(Response.Status.BAD_REQUEST, NanoHTTPD.MIME_PLAINTEXT, "Invalid folder name")
                        }
                        if (!file.exists()) {
                            file.mkdirs()
                            val flag = File(file, ".tvbox_folder")
                            if (!flag.exists()) flag.createNewFile()
                        }
                        return NanoHTTPD.newFixedLengthResponse(Response.Status.OK, NanoHTTPD.MIME_PLAINTEXT, "OK")
                    } else if (fileName == "/delFolder") {
                        val path = params["path"]?.trimStart('/').orEmpty()
                        val root = getWriteRoot()
                        val file = resolveWithin(root, path)
                            ?: return NanoHTTPD.newFixedLengthResponse(Response.Status.FORBIDDEN, NanoHTTPD.MIME_PLAINTEXT, "Forbidden")
                        if (file.path == root.canonicalPath) {
                            return NanoHTTPD.newFixedLengthResponse(Response.Status.BAD_REQUEST, NanoHTTPD.MIME_PLAINTEXT, "Invalid folder path")
                        }
                        if (file.exists()) {
                            FileUtils.recursiveDelete(file)
                        }
                        return NanoHTTPD.newFixedLengthResponse(Response.Status.OK, NanoHTTPD.MIME_PLAINTEXT, "OK")
                    } else if (fileName == "/delFile") {
                        val path = params["path"]?.trimStart('/').orEmpty()
                        val root = getWriteRoot()
                        val file = resolveWithin(root, path)
                            ?: return NanoHTTPD.newFixedLengthResponse(Response.Status.FORBIDDEN, NanoHTTPD.MIME_PLAINTEXT, "Forbidden")
                        if (file.path == root.canonicalPath || !file.isFile) {
                            return NanoHTTPD.newFixedLengthResponse(Response.Status.BAD_REQUEST, NanoHTTPD.MIME_PLAINTEXT, "Invalid file path")
                        }
                        file.delete()
                        return NanoHTTPD.newFixedLengthResponse(Response.Status.OK, NanoHTTPD.MIME_PLAINTEXT, "OK")
                    }
                } catch (th: Throwable) {
                    return NanoHTTPD.newFixedLengthResponse(Response.Status.INTERNAL_ERROR, NanoHTTPD.MIME_PLAINTEXT, th.message)
                }
            }
        }
        // default page: index.html
        return getRequestList[0].doResponse(session, "", null, null)
    }

    private fun isProxyRequest(fileName: String, params: Map<String, String>?): Boolean {
        if (params == null) return false
        if (!params.containsKey("do") && !params.containsKey("go")) return false
        return fileName == "/proxy" || fileName == "/"
    }

    private fun handleProxy(session: IHTTPSession): Response {
        val params = session.parms
        params.putAll(session.headers)
        if (params.containsKey("do")) {
            val isDanmuProxy = "danmu" == params["do"]
            if (isDanmuProxy) normalizeDanmuParams(params)
            if (isDanmuProxy) LOG.i("echo-proxy-danmu params: $params")
            val rs = ApiConfig.get().proxyLocal(params)
            return getProxy(rs)
        }
        if (params.containsKey("go")) {
            val rs = ProxyUtil.proxy(params)
            return getProxy(rs)
        }
        return getProxy(null)
    }

    private fun handleAction(params: Map<String, String>?): Response {
        if (params == null) return createPlainTextResponse(Response.Status.OK, "ok")
        val action = params["do"]
        if ("refresh" == action) {
            handleRefreshAction(params)
        }
        return createPlainTextResponse(Response.Status.OK, "ok")
    }

    private fun handleRefreshAction(params: Map<String, String>) {
        val type = params["type"]
        if ("danmaku" == type) {
            val path = params["path"]
            EventBus.getDefault().post(RefreshEvent(RefreshEvent.TYPE_DANMU_REFRESH, path ?: ""))
        }
    }

    private fun handleMedia(): Response {
        try {
            val activity = AppManager.instance.currentActivity()
                ?: return createJSONResponse(Response.Status.OK, "{}")
            val latch = CountDownLatch(1)
            val result = arrayOf(JsonObject())
            val act = activity
            Handler(Looper.getMainLooper()).post {
                try {
                    if (act is DetailActivity) {
                        val playFragment = act.playFragment
                        if (playFragment != null) result[0] = playFragment.mediaInfo
                    }
                } catch (th: Throwable) {
                    LOG.e("echo-media handleMedia error: " + th.message)
                } finally {
                    latch.countDown()
                }
            }
            latch.await(2, TimeUnit.SECONDS)
            return createJSONResponse(Response.Status.OK, result[0].toString())
        } catch (th: Throwable) {
            LOG.e("echo-media error: " + th.message)
            return createJSONResponse(Response.Status.OK, "{}")
        }
    }

    private fun normalizeDanmuParams(params: MutableMap<String, String>) {
        try {
            val vodInfo = KtApp.instance().getVodInfo() ?: return
            if (!TextUtils.isEmpty(vodInfo.name)) params["vodName"] = vodInfo.name!!
            if (!isNumeric(params["vodIndex"])) {
                val episode = getCurrentEpisodeIndex(vodInfo)
                if (!TextUtils.isEmpty(episode)) params["vodIndex"] = episode
            }
        } catch (th: Throwable) {
            LOG.e("echo-proxy-danmu normalize error: " + th.message)
        }
    }

    private fun getCurrentEpisodeIndex(vodInfo: VodInfo): String {
        if (vodInfo.seriesMap != null && !TextUtils.isEmpty(vodInfo.playFlag)) {
            val series = vodInfo.seriesMap!![vodInfo.playFlag]
            if (series != null && vodInfo.playIndex >= 0 && vodInfo.playIndex < series.size) {
                val current = series[vodInfo.playIndex]
                if (current != null && !TextUtils.isEmpty(current.name)) {
                    val number = extractNumber(current.name)
                    return if (TextUtils.isEmpty(number)) current.name ?: "" else number
                }
            }
        }
        return (maxOf(0, vodInfo.playIndex) + 1).toString()
    }

    private fun isNumeric(text: String?): Boolean {
        return !TextUtils.isEmpty(text) && text!!.matches("\\d+".toRegex())
    }

    private fun extractNumber(text: String?): String {
        if (TextUtils.isEmpty(text)) return ""
        val matcher = RegexUtils.getPattern("\\d+").matcher(text)
        return if (matcher.find()) matcher.group() else ""
    }

    fun setDataReceiver(receiver: DataReceiver?) {
        mDataReceiver = receiver
    }

    fun getDataReceiver(): DataReceiver? {
        return mDataReceiver
    }

    fun isStarting(): Boolean {
        return isStarted
    }

    fun getServerAddress(): String {
        val ipAddress = getLocalIPAddress(mContext)
        return "http://$ipAddress:$serverPort/"
    }

    fun getLoadAddress(): String {
        return "http://127.0.0.1:$serverPort/"
    }

    fun fileTime(time: Long, fmt: String): String {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = time
        val date: Date = calendar.time
        val sdf = SimpleDateFormat(fmt)
        return sdf.format(date)
    }

    fun fileList(root: String, path: String): String {
        val file = File("$root/$path")
        val list = file.listFiles()
        val info = JsonObject()
        info.addProperty("remote", getServerAddress().replace("http://", "clan://"))
        info.addProperty("del", 0)
        if (path.isEmpty()) {
            info.addProperty("parent", ".")
        } else {
            info.addProperty(
                "parent",
                file.parentFile!!.absolutePath.replace("$root/", "").replace(root, "")
            )
        }
        if (list == null || list.isEmpty()) {
            info.add("files", JsonArray())
            return info.toString()
        }
        list.sortWith { o1, o2 ->
            when {
                o1.isDirectory && o2.isFile -> -1
                o1.isFile && o2.isDirectory -> 1
                else -> o1.name.compareTo(o2.name)
            }
        }
        val result = JsonArray()
        for (f in list) {
            if (f.name.startsWith(".")) {
                if (f.name == ".tvbox_folder") {
                    info.addProperty("del", 1)
                }
                continue
            }
            val fileObj = JsonObject()
            fileObj.addProperty("name", f.name)
            fileObj.addProperty("path", f.absolutePath.replace("$root/", ""))
            fileObj.addProperty("time", fileTime(f.lastModified(), "yyyy/MM/dd aHH:mm:ss"))
            fileObj.addProperty("dir", if (f.isDirectory) 1 else 0)
            result.add(fileObj)
        }
        info.add("files", result)
        return info.toString()
    }

    @Throws(Throwable::class)
    fun unzip(zipFilePath: File?, destDirectory: String) {
        val destDir = File(destDirectory)
        if (!destDir.exists()) destDir.mkdirs()
        ZipFile(zipFilePath).use { zip ->
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement() as ZipEntry
                val target = resolveWithin(destDir, entry.name)
                    ?: throw IOException("Unsafe zip entry: ${entry.name}")
                if (!entry.isDirectory) {
                    target.parentFile?.mkdirs()
                    zip.getInputStream(entry).use { input -> extractFile(input, target.absolutePath) }
                } else {
                    if (!target.exists()) target.mkdirs()
                    val flag = File(target, ".tvbox_folder")
                    if (!flag.exists()) flag.createNewFile()
                }
            }
        }
    }

    @Throws(Throwable::class)
    fun extractFile(inputStream: InputStream, destFilePath: String) {
        val dst = File(destFilePath)
        if (dst.exists()) dst.delete()
        dst.parentFile?.mkdirs()
        BufferedOutputStream(FileOutputStream(dst)).use { bos ->
            val bytesIn = ByteArray(2048)
            var len = inputStream.read(bytesIn)
            while (len > 0) {
                bos.write(bytesIn, 0, len)
                len = inputStream.read(bytesIn)
            }
        }
    }

    companion object {
        @JvmField
        var serverPort: Int = 9978

        @JvmField
        var m3u8Content: String? = null

        private var transferProgress = 0
        private var transferProgressName = ""

        fun getMobileStorageRoot(): File {
            return KtApp.instance().getExternalFilesDir(null) ?: KtApp.instance().cacheDir
        }

        private fun getWriteRoot(): File {
            return if (PlatformInput.touchEnabled) getMobileStorageRoot() else Environment.getExternalStorageDirectory()
        }

        private fun resolveWithin(root: File, relative: String): File? {
            return try {
                val base = root.canonicalFile
                val target = File(base, relative.trimStart('/')).canonicalFile
                if (target.path == base.path || target.path.startsWith(base.path + File.separator)) target else null
            } catch (th: Throwable) {
                null
            }
        }

        fun getTransferDirectory(): File {
            val dir = File(getWriteRoot(), "TVBox/Transfer")
            if (!dir.exists()) dir.mkdirs()
            return dir
        }

        private fun safeTransferName(value: String?): String {
            if (value == null) return ""
            var name = value.replace('\\', '/')
            val slash = name.lastIndexOf('/')
            if (slash >= 0) name = name.substring(slash + 1)
            name = name.trim()
            if (name.isEmpty() || "." == name || ".." == name) return ""
            return name.replace("[^a-zA-Z0-9._\\-一-龥() ]".toRegex(), "_")
        }

        @Synchronized
        private fun uniqueTransferFile(name: String): File {
            val directory = getTransferDirectory()
            var target = File(directory, name)
            if (!target.exists()) return target
            val dot = name.lastIndexOf('.')
            val base = if (dot > 0) name.substring(0, dot) else name
            val extension = if (dot > 0) name.substring(dot) else ""
            var index = 1
            do {
                target = File(directory, "$base ($index)$extension")
                index++
            } while (target.exists())
            return target
        }

        private fun transferFiles(): Response {
            val array = JsonArray()
            val files = getTransferDirectory().listFiles()
            if (files != null) {
                Arrays.sort(files) { a: File, b: File ->
                    a.name.compareTo(b.name, ignoreCase = true)
                }
                for (file in files) {
                    if (!file.isFile) continue
                    val item = JsonObject()
                    item.addProperty("name", file.name)
                    item.addProperty("size", file.length())
                    item.addProperty("modified", file.lastModified())
                    array.add(item)
                }
            }
            return NanoHTTPD.newFixedLengthResponse(Response.Status.OK, "application/json; charset=utf-8", array.toString())
        }

        fun createPlainTextResponse(status: Response.IStatus, text: String?): Response {
            return newFixedLengthResponse(status, NanoHTTPD.MIME_PLAINTEXT, text)
        }

        fun createJSONResponse(status: Response.IStatus, text: String?): Response {
            return newFixedLengthResponse(status, "application/json", text)
        }

        @SuppressLint("DefaultLocale", "WifiManagerPotentialLeak")
        fun getLocalIPAddress(context: Context): String {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val ipAddress = wifiManager.connectionInfo.ipAddress
            if (ipAddress == 0) {
                try {
                    val enumerationNi: java.util.Enumeration<NetworkInterface> = NetworkInterface.getNetworkInterfaces()
                    while (enumerationNi.hasMoreElements()) {
                        val networkInterface = enumerationNi.nextElement()
                        val interfaceName = networkInterface.displayName
                        if (interfaceName == "eth0" || interfaceName == "wlan0") {
                            val enumIpAddr = networkInterface.inetAddresses
                            while (enumIpAddr.hasMoreElements()) {
                                val inetAddress = enumIpAddr.nextElement()
                                if (!inetAddress.isLoopbackAddress && inetAddress is Inet4Address) {
                                    return inetAddress.hostAddress
                                }
                            }
                        }
                    }
                } catch (e: SocketException) {
                    e.printStackTrace()
                }
            } else {
                return String.format(
                    "%d.%d.%d.%d",
                    (ipAddress and 0xff), (ipAddress shr 8 and 0xff), (ipAddress shr 16 and 0xff), (ipAddress shr 24 and 0xff)
                )
            }
            return "0.0.0.0"
        }
    }
}
