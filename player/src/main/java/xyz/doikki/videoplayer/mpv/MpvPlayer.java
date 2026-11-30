package xyz.doikki.videoplayer.mpv;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Surface;
import android.view.SurfaceHolder;

import java.util.Map;

import dev.jdtech.mpv.MPVLib;
import xyz.doikki.videoplayer.player.AbstractPlayer;

/**
 * mpv(libmpv)播放内核,按 MdkPlayer 的方式接入 dkplayer 框架。
 * 渲染走 mpv 的 wid 嵌入(内核自处理窗口尺寸);事件在 mpv 事件线程回调,
 * 经主线程 Handler 派发给 dkplayer。
 */
public class MpvPlayer extends AbstractPlayer implements MPVLib.EventObserver {

    private static final String TAG = "MPV-PLAYER";

    protected MPVLib mMpvLib;
    private final Context mAppContext;
    private final Handler mMainHandler = new Handler(Looper.getMainLooper());

    private int mBufferedPercent;
    private String mUrl;
    private float mSpeed = 1.0f;
    private double mCachedTimePos;
    private double mCachedDuration;
    private long mVideoWidth;
    private long mVideoHeight;
    private boolean mPaused = true;
    private boolean mFileLoaded;
    private Surface mCurrentSurface;
    private SurfaceHolder mCurrentHolder;

    public MpvPlayer(Context context) {
        mAppContext = context.getApplicationContext();
    }

    @Override
    public void initPlayer() {
        try {
            createPlayer();
            Log.i(TAG, "initPlayer");
        } catch (Throwable e) {
            Log.e(TAG, "initPlayer failed", e);
            if (mPlayerEventListener != null) mPlayerEventListener.onError();
        }
    }

    private void createPlayer() {
        onMPVStage("stage=lib-load");
        mMpvLib = MPVLib.create(mAppContext);
        if (mMpvLib == null) {
            throw new IllegalStateException("MPVLib.create failed");
        }
        onMPVStage("stage=observers");
        mMpvLib.addObserver(this);
        // setOptionString 只在 mpv_initialize 之前有效,必须先于 init()
        onMPVStage("stage=options");
        setOptions();
        mMpvLib.setOptionString("hwdec", "auto");
        onMPVStage("stage=init");
        mMpvLib.init();
        // 默认 verbose 日志包含播放地址,生产环境收敛到 warn;属性观察需初始化后才可用
        onMPVStage("stage=observe");
        mMpvLib.requestLogMessages("warn");
        observeProperties();
        onMPVStage("stage=ready");
    }

    private void observeProperties() {
        MPVLib lib = mMpvLib;
        lib.observeProperty("duration", MPVLib.MpvFormat.MPV_FORMAT_DOUBLE);
        lib.observeProperty("time-pos", MPVLib.MpvFormat.MPV_FORMAT_DOUBLE);
        lib.observeProperty("width", MPVLib.MpvFormat.MPV_FORMAT_INT64);
        lib.observeProperty("height", MPVLib.MpvFormat.MPV_FORMAT_INT64);
        lib.observeProperty("paused-for-cache", MPVLib.MpvFormat.MPV_FORMAT_FLAG);
        lib.observeProperty("cache-buffering-state", MPVLib.MpvFormat.MPV_FORMAT_INT64);
        lib.observeProperty("pause", MPVLib.MpvFormat.MPV_FORMAT_FLAG);
    }

    /** 事件日志钩子,子类可覆写输出到应用诊断日志 */
    protected void onMPVEvent(String description) {
    }

    /** 初始化阶段打点,子类可覆写输出到应用诊断日志 */
    protected void onMPVStage(String stage) {
    }

    @Override
    public void setOptions() {
    }

    @Override
    public void setDataSource(String path, Map<String, String> headers) {
        // headers 由子类(MpvMediaPlayer)在 loadfile 前转成 mpv 选项
        mUrl = path;
    }

    @Override
    public void setDataSource(AssetFileDescriptor fd) {
        mPlayerEventListener.onError();
    }

    @Override
    public void start() {
        if (mMpvLib != null) setPaused(false);
    }

    @Override
    public void pause() {
        if (mMpvLib != null) setPaused(true);
    }

    private void setPaused(boolean paused) {
        try {
            mMpvLib.setPropertyBoolean("pause", paused);
        } catch (Throwable e) {
            Log.e(TAG, "setPaused failed", e);
        }
    }

    @Override
    public void stop() {
        if (mMpvLib != null) {
            try {
                mMpvLib.command(new String[]{"stop"});
            } catch (Throwable e) {
                Log.e(TAG, "stop failed", e);
            }
        }
    }

    @Override
    public void prepareAsync() {
        if (mMpvLib == null || mUrl == null) {
            if (mPlayerEventListener != null) mPlayerEventListener.onError();
            return;
        }
        try {
            mFileLoaded = false;
            mCachedTimePos = 0;
            mCachedDuration = 0;
            long startPosition = getStartPosition();
            if (startPosition > 0 && !isStartPositionApplied()) {
                markStartPositionApplied();
                // loadfile 的 start 选项直接从指定位置起播,避免加载后二次 seek
                mMpvLib.command(new String[]{"loadfile", mUrl, "replace",
                        "start=" + String.format("%.3f", startPosition / 1000.0f)});
            } else {
                markStartPositionApplied();
                mMpvLib.command(new String[]{"loadfile", mUrl, "replace"});
            }
        } catch (Throwable e) {
            Log.e(TAG, "prepare failed", e);
            if (mPlayerEventListener != null) mPlayerEventListener.onError();
        }
    }

    @Override
    public void reset() {
        // 与 MdkPlayer 一致:销毁重建,每次 prepare 从全新内核开始
        destroyPlayer();
        try {
            createPlayer();
        } catch (Throwable e) {
            Log.e(TAG, "reset failed", e);
            if (mPlayerEventListener != null) mPlayerEventListener.onError();
        }
        mBufferedPercent = 0;
        mCachedTimePos = 0;
        mCachedDuration = 0;
        mVideoWidth = 0;
        mVideoHeight = 0;
        mFileLoaded = false;
    }

    private void destroyPlayer() {
        final MPVLib lib = mMpvLib;
        mCurrentSurface = null;
        mCurrentHolder = null;
        mMpvLib = null;
        if (lib == null) return;
        try {
            lib.destroy();
        } catch (Throwable e) {
            Log.e(TAG, "destroy failed", e);
        }
    }

    @Override
    public boolean isPlaying() {
        if (mMpvLib == null || !mFileLoaded) return false;
        Boolean paused = null;
        try {
            paused = mMpvLib.getPropertyBoolean("pause");
        } catch (Throwable ignored) {
        }
        return paused != null && !paused;
    }

    @Override
    public void seekTo(long time) {
        if (mMpvLib == null) return;
        try {
            mMpvLib.command(new String[]{"seek",
                    String.format("%.3f", time / 1000.0f), "absolute"});
        } catch (Throwable e) {
            Log.e(TAG, "seekTo failed", e);
        }
    }

    @Override
    public void release() {
        // 同步销毁:事件线程 join + 渲染窗口随内核一起释放,避免悬挂引用
        destroyPlayer();
    }

    @Override
    public long getCurrentPosition() {
        if (mMpvLib == null) return 0;
        try {
            Double pos = mMpvLib.getPropertyDouble("time-pos");
            if (pos != null) mCachedTimePos = pos;
        } catch (Throwable ignored) {
        }
        return (long) (mCachedTimePos * 1000.0);
    }

    @Override
    public long getDuration() {
        if (mMpvLib == null) return 0;
        try {
            Double duration = mMpvLib.getPropertyDouble("duration");
            if (duration != null) mCachedDuration = duration;
        } catch (Throwable ignored) {
        }
        return (long) (mCachedDuration * 1000.0);
    }

    @Override
    public int getBufferedPercentage() {
        return mBufferedPercent;
    }

    @Override
    public void setSurface(Surface surface) {
        mCurrentSurface = surface;
        mCurrentHolder = null;
        if (mMpvLib != null) {
            try {
                if (surface != null) {
                    mMpvLib.attachSurface(surface);
                } else {
                    mMpvLib.detachSurface();
                }
            } catch (Throwable e) {
                Log.e(TAG, "setSurface failed", e);
            }
        }
    }

    @Override
    public void setDisplay(SurfaceHolder holder) {
        mCurrentHolder = holder;
        mCurrentSurface = null;
        if (mMpvLib != null) {
            try {
                if (holder != null) {
                    mMpvLib.attachSurface(holder.getSurface());
                } else {
                    mMpvLib.detachSurface();
                }
            } catch (Throwable e) {
                Log.e(TAG, "setDisplay failed", e);
            }
        }
    }

    @Override
    public void setVolume(float v1, float v2) {
        if (mMpvLib == null) return;
        try {
            // mpv 音量范围 0-100
            mMpvLib.setPropertyDouble("volume", ((v1 + v2) / 2.0f) * 100.0);
        } catch (Throwable e) {
            Log.e(TAG, "setVolume failed", e);
        }
    }

    @Override
    public void setLooping(boolean isLooping) {
        // mpv 循环属性未接入,TVBox 未使用该功能
    }

    @Override
    public void setSpeed(float speed) {
        mSpeed = speed;
        if (mMpvLib == null) return;
        try {
            mMpvLib.setPropertyDouble("speed", speed);
        } catch (Throwable e) {
            Log.e(TAG, "setSpeed failed", e);
        }
    }

    @Override
    public float getSpeed() {
        return mSpeed;
    }

    @Override
    public long getTcpSpeed() {
        // mpv 未暴露实时网速
        return 0;
    }

    // ---- 事件派发(mpv 事件线程 → 主线程) ----

    @Override
    public void event(int eventId) {
        if (eventId == MPVLib.MpvEvent.MPV_EVENT_FILE_LOADED) {
            mFileLoaded = true;
            onMPVEvent("event=file-loaded");
            mMainHandler.post(() -> {
                if (mPlayerEventListener == null || mMpvLib == null) return;
                dispatchVideoSizeIfNeeded();
                mPlayerEventListener.onPrepared();
            });
        }
    }

    @Override
    public void eventEndFile(int reason, int error) {
        onMPVEvent("event=end-file reason=" + reason + " error=" + error);
        if (reason == MPVLib.MpvEndFileReason.MPV_END_FILE_REASON_EOF) {
            mMainHandler.post(() -> {
                if (mPlayerEventListener == null) return;
                mPlayerEventListener.onCompletion();
            });
        } else if (reason == MPVLib.MpvEndFileReason.MPV_END_FILE_REASON_ERROR) {
            mMainHandler.post(() -> {
                if (mPlayerEventListener == null) return;
                mPlayerEventListener.onError();
            });
        }
        // STOP/QUIT/REDIRECT:自身 stop 或换源,不向 dkplayer 派发
    }

    @Override
    public void eventProperty(String property, long value) {
        if ("width".equals(property)) {
            mVideoWidth = value;
            dispatchVideoSizeIfNeeded();
        } else if ("height".equals(property)) {
            mVideoHeight = value;
            dispatchVideoSizeIfNeeded();
        } else if ("cache-buffering-state".equals(property)) {
            mBufferedPercent = (int) Math.max(0, Math.min(100, value));
        }
    }

    @Override
    public void eventProperty(String property, double value) {
        if ("time-pos".equals(property)) {
            mCachedTimePos = value;
        } else if ("duration".equals(property)) {
            mCachedDuration = value;
        }
    }

    @Override
    public void eventProperty(String property, boolean value) {
        if ("paused-for-cache".equals(property)) {
            onMPVEvent("prop=paused-for-cache=" + value);
            mMainHandler.post(() -> {
                if (mPlayerEventListener == null) return;
                mPlayerEventListener.onInfo(value ? 701 : 702, 0);
            });
        } else if ("pause".equals(property)) {
            mPaused = value;
        }
    }

    private void dispatchVideoSizeIfNeeded() {
        if (mVideoWidth <= 0 || mVideoHeight <= 0) return;
        onMPVEvent("video-size=" + mVideoWidth + "x" + mVideoHeight);
        mMainHandler.post(() -> {
            if (mPlayerEventListener == null) return;
            mPlayerEventListener.onVideoSizeChanged((int) mVideoWidth, (int) mVideoHeight);
        });
    }
}
