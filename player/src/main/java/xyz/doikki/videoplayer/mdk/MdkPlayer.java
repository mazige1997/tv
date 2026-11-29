package xyz.doikki.videoplayer.mdk;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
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

    protected MDKPlayer mMediaPlayer;
    private final Context mAppContext;
    private int mBufferedPercent;
    private String mUrl;
    private float mSpeed = 1.0f;

    public MdkPlayer(Context context) {
        mAppContext = context.getApplicationContext();
    }

    @Override
    public void initPlayer() {
        mMediaPlayer = new MDKPlayer();
        mMediaPlayer.setOnEventListener(this);
        setOptions();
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
            mPlayerEventListener.onError();
            return;
        }
        try {
            // 与官方示例一致:先停止旧媒体,再设置新地址并开始播放
            mMediaPlayer.setState(0);
            mMediaPlayer.setMedia(mUrl);
            mMediaPlayer.setState(1);
        } catch (Throwable e) {
            mPlayerEventListener.onError();
        }
    }

    @Override
    public void reset() {
        if (mMediaPlayer != null) {
            mMediaPlayer.setState(0);
            // 与 IjkPlayer.reset 一致:reset 后重新应用选项
            setOptions();
        }
        mBufferedPercent = 0;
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
        final MDKPlayer player = mMediaPlayer;
        mMediaPlayer = null;
        if (player == null) return;
        new Thread() {
            @Override
            public void run() {
                try {
                    player.destroy();
                } catch (Throwable e) {
                    e.printStackTrace();
                }
            }
        }.start();
    }

    @Override
    public long getCurrentPosition() {
        return mMediaPlayer != null ? mMediaPlayer.position() : 0;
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
        if (mMediaPlayer != null) mMediaPlayer.setSurface(surface);
    }

    @Override
    public void setDisplay(SurfaceHolder holder) {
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
        if (mPlayerEventListener == null || mMediaPlayer == null) return;
        switch (what) {
            case MDKPlayer.MEDIA_PREPARED:
                long startPosition = getStartPosition();
                if (startPosition > 0) {
                    mMediaPlayer.seek((int) PlayerUtils.safeTimeMs(startPosition));
                }
                markStartPositionApplied();
                int[] size = mMediaPlayer.videoSize();
                if (size != null && size.length == 2 && size[0] > 0 && size[1] > 0) {
                    mPlayerEventListener.onVideoSizeChanged(size[0], size[1]);
                }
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
