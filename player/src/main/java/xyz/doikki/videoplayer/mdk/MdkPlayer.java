package xyz.doikki.videoplayer.mdk;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.util.Log;
import android.view.Surface;
import android.view.SurfaceHolder;

import com.mediadevkit.sdk.MDKPlayer;

import java.util.Map;

import xyz.doikki.videoplayer.player.AbstractPlayer;
import xyz.doikki.videoplayer.util.PlayerUtils;

/**
 * mdk-sdk 播放内核(wang-bin/mdk-sdk),按 IjkPlayer 的方式接入 dkplayer 框架。
 * 状态值:0=停止,1=播放,2=暂停(对应 mdk State::Stopped/Playing/Paused)。
 */
public class MdkPlayer extends AbstractPlayer implements MDKPlayer.OnEventListener {

    private static final String TAG = "MDK-PLAYER";

    protected MDKPlayer mMediaPlayer;
    private int mBufferedPercent;
    private String mUrl;
    private float mSpeed = 1.0f;
    private int mLastReportedWidth;
    private int mLastReportedHeight;
    private Surface mCurrentSurface;
    private SurfaceHolder mCurrentHolder;
    private final android.os.Handler mHandler = new android.os.Handler(android.os.Looper.getMainLooper());

    public MdkPlayer(Context context) {
    }

    @Override
    public void initPlayer() {
        try {
            createPlayer();
            Log.i(TAG, "initPlayer");
        } catch (Throwable e) {
            // 内核初始化异常(UnsatisfiedLinkError 等)转播放错误,避免闪退整个应用
            Log.e(TAG, "initPlayer failed", e);
            if (mPlayerEventListener != null) mPlayerEventListener.onError();
        }
    }

    private void createPlayer() {
        mMediaPlayer = new MDKPlayer();
        mMediaPlayer.setOnEventListener(this);
        mLastReportedWidth = 0;
        mLastReportedHeight = 0;
        setOptions();
    }

    /** 事件日志钩子,子类可覆写输出到应用诊断日志 */
    protected void onMDKEvent(int what, int arg1, int arg2) {
    }

    /** 视频尺寸上报钩子,子类可覆写输出到应用诊断日志 */
    protected void onMDKVideoSize(int width, int height) {
    }

    @Override
    public void setOptions() {
    }

    @Override
    public void setDataSource(String path, Map<String, String> headers) {
        // headers 由子类(MdkMediaPlayer)在 setMedia 前转成 mdk 属性
        mUrl = path;
    }

    @Override
    public void setDataSource(AssetFileDescriptor fd) {
        mPlayerEventListener.onError();
    }

    @Override
    public void start() {
        if (mMediaPlayer != null) mMediaPlayer.setState(1);
    }

    @Override
    public void pause() {
        if (mMediaPlayer != null) mMediaPlayer.setState(2);
    }

    @Override
    public void stop() {
        if (mMediaPlayer != null) mMediaPlayer.setState(0);
    }

    @Override
    public void prepareAsync() {
        if (mMediaPlayer == null || mUrl == null) {
            if (mPlayerEventListener != null) mPlayerEventListener.onError();
            return;
        }
        try {
            // setMedia 会自行停掉上一个媒体(mdk changelog);
            // 不能先 setState(0) 再 setState(1):mdk 的停止是异步的,紧跟的播放
            // 会被吞掉(官方文档:final state is Stopped),表现为永不播放也不报错
            mMediaPlayer.setMedia(mUrl);
            mMediaPlayer.setState(1);
        } catch (Throwable e) {
            Log.e(TAG, "prepare failed", e);
            if (mPlayerEventListener != null) mPlayerEventListener.onError();
        }
    }

    @Override
    public void reset() {
        // 销毁并重建内核实例:复用实例的停止→播放存在异步竞态,
        // 重建后每次 prepare 都从全新内核开始,与官方示例一致
        destroyPlayer();
        try {
            createPlayer();
        } catch (Throwable e) {
            Log.e(TAG, "reset failed", e);
            if (mPlayerEventListener != null) mPlayerEventListener.onError();
        }
        mBufferedPercent = 0;
    }

    private void destroyPlayer() {
        final MDKPlayer player = mMediaPlayer;
        mMediaPlayer = null;
        mCurrentSurface = null;
        mCurrentHolder = null;
        if (player == null) return;
        try {
            player.destroy();
        } catch (Throwable e) {
            Log.e(TAG, "destroy failed", e);
        }
    }

    @Override
    public boolean isPlaying() {
        return mMediaPlayer != null && mMediaPlayer.state() == 1;
    }

    @Override
    public void seekTo(long time) {
        if (mMediaPlayer != null) mMediaPlayer.seek((int) PlayerUtils.safeTimeMs(time));
    }

    @Override
    public void release() {
        // 同步销毁:release 之后渲染视图的 Surface 可能马上释放,
        // 异步销毁会让 mdk 渲染线程读到已失效的 ANativeWindow(快速切集时崩溃)
        destroyPlayer();
    }

    @Override
    public long getCurrentPosition() {
        // VideoView 进度计时约 500ms 轮询一次,顺带上报视频尺寸:
        // HLS 等流在 prepared 时 mediaInfo 可能还没有宽高,解码后才可用
        checkVideoSize();
        return mMediaPlayer != null ? mMediaPlayer.position() : 0;
    }

    private void checkVideoSize() {
        if (mMediaPlayer == null) return;
        int[] size = mMediaPlayer.videoSize();
        if (size == null || size.length != 2 || size[0] <= 0 || size[1] <= 0) return;
        if (size[0] == mLastReportedWidth && size[1] == mLastReportedHeight) return;
        mLastReportedWidth = size[0];
        mLastReportedHeight = size[1];
        onMDKEvent(-1, size[0], size[1]); // -1 占位:诊断日志输出内核上报的视频尺寸
        if (mPlayerEventListener != null) {
            mPlayerEventListener.onVideoSizeChanged(size[0], size[1]);
        }
        // setDefaultBufferSize 对已入队缓冲异步生效,立刻重查窗口会拿到旧尺寸
        // (第一集画面小的根因);延迟重挂 surface 让内核在缓冲扩容后再查一次
        scheduleSurfaceReapply(300);
        scheduleSurfaceReapply(1000);
    }

    private void scheduleSurfaceReapply(long delay) {
        scheduleSurfaceReapply(delay, -1, -1);
    }

    private void scheduleSurfaceReapply(long delay, int width, int height) {
        if (mCurrentSurface == null) return;
        final Surface surface = mCurrentSurface;
        mHandler.postDelayed(() -> {
            if (mMediaPlayer == null || surface != mCurrentSurface) return;
            try {
                mMediaPlayer.setSurface(surface, width, height);
            } catch (Throwable ignored) {
            }
        }, delay);
    }

    @Override
    public void onRenderViewSizeChanged(int width, int height) {
        if (mCurrentSurface == null || mMediaPlayer == null) return;
        mHandler.removeCallbacksAndMessages(null);
        // TextureView 先扩容再回调,MDK 不会主动轮询新的全屏视口
        try {
            mMediaPlayer.setSurface(mCurrentSurface, width, height);
        } catch (Throwable e) {
            Log.e(TAG, "resize surface failed", e);
        }
        scheduleSurfaceReapply(100, width, height);
        scheduleSurfaceReapply(300, width, height);
    }

    @Override
    public long getDuration() {
        return mMediaPlayer != null ? mMediaPlayer.getDuration() : 0;
    }

    @Override
    public int getBufferedPercentage() {
        return mBufferedPercent;
    }

    @Override
    public void setSurface(Surface surface) {
        mCurrentSurface = surface;
        if (mMediaPlayer != null) {
            // -1,-1 = 由内核查询窗口实际尺寸(v79 行为,已验证第二集路径正确)
            mMediaPlayer.setSurface(surface, -1, -1);
        }
    }

    @Override
    public void setDisplay(SurfaceHolder holder) {
        mCurrentHolder = holder;
        mCurrentSurface = null;
        if (mMediaPlayer != null) mMediaPlayer.setSurfaceHolder(holder);
    }

    @Override
    public void setVolume(float v1, float v2) {
        if (mMediaPlayer != null) mMediaPlayer.setVolume((v1 + v2) / 2.0f);
    }

    @Override
    public void setLooping(boolean isLooping) {
        // mdk 循环播放属性未暴露,TVBox 未使用该功能
    }

    @Override
    public void setSpeed(float speed) {
        mSpeed = speed;
        if (mMediaPlayer != null) mMediaPlayer.setProperty("playbackRate", String.valueOf(speed));
    }

    @Override
    public float getSpeed() {
        return mSpeed;
    }

    @Override
    public long getTcpSpeed() {
        // mdk 未暴露实时网速
        return 0;
    }

    @Override
    public void onEvent(int what, int arg1, int arg2) {
        onMDKEvent(what, arg1, arg2);
        if (mPlayerEventListener == null || mMediaPlayer == null) return;
        switch (what) {
            case MDKPlayer.MEDIA_PREPARED:
                long startPosition = getStartPosition();
                if (startPosition > 0) {
                    mMediaPlayer.seek((int) PlayerUtils.safeTimeMs(startPosition));
                }
                markStartPositionApplied();
                checkVideoSize();
                mPlayerEventListener.onPrepared();
                break;
            case MDKPlayer.MEDIA_PLAYBACK_COMPLETE:
                mPlayerEventListener.onCompletion();
                break;
            case MDKPlayer.MEDIA_INFO:
                if (arg1 == 701 || arg1 == 702) {
                    mPlayerEventListener.onInfo(arg1, 0);
                }
                break;
            case MDKPlayer.MEDIA_BUFFERING_UPDATE:
                mBufferedPercent = Math.max(0, Math.min(100, arg1));
                break;
            case MDKPlayer.MEDIA_ERROR:
                mPlayerEventListener.onError();
                break;
            default:
                break;
        }
    }
}
