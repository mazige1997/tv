package com.mediadevkit.sdk;

import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

/**
 * mdk-sdk Java 封装,取自 wang-bin/mdk-android(https://github.com/wang-bin/mdk-android),
 * 与自编译的 libmdk-jni 配套。在官方基础上扩展:事件监听、TextureView Surface、音量与视频尺寸。
 */
public class MDKPlayer implements SurfaceHolder.Callback {
    // 事件码与 MDKPlayerJNI.cpp 的枚举一一对应(-1,0,1,2,3),
    // 不是 android.media.MediaPlayer 的码值,勿凭经验推断
    public static final int MEDIA_ERROR = -1;
    public static final int MEDIA_INFO = 0;
    public static final int MEDIA_PREPARED = 1;
    public static final int MEDIA_PLAYBACK_COMPLETE = 2;
    public static final int MEDIA_BUFFERING_UPDATE = 3;

    public interface OnEventListener {
        void onEvent(int what, int arg1, int arg2);
    }

    public final Handler mHandler = new Handler(Looper.getMainLooper()) {
        @Override
        public void handleMessage(Message msg) {
            if (mListener != null) {
                mListener.onEvent(msg.what, msg.arg1, msg.arg2);
            }
        }
    };

    private volatile OnEventListener mListener;
    private volatile long native_ptr;

    private static void postEventFromNative(Object tgt, int what, int arg1, int arg2, Object obj) {
        MDKPlayer mp = (MDKPlayer) tgt;
        if (mp == null || mp.mHandler == null)
            return;
        mp.mHandler.obtainMessage(what, arg1, arg2, obj).sendToTarget();
    }

    public MDKPlayer() {
        native_ptr = nativeCreate();
    }

    public void setOnEventListener(OnEventListener listener) {
        mListener = listener;
    }

    public void setMedia(String url) {
        nativeSetMedia(native_ptr, url);
    }

    public void setState(int state) {
        nativeSetState(native_ptr, state);
    }

    public int state() {
        return nativeState(native_ptr);
    }

    public void seek(int ms) {
        nativeSeek(native_ptr, ms);
    }

    public int position() {
        return nativePosition(native_ptr);
    }

    public int getDuration() {
        return nativeGetDuration(native_ptr);
    }

    public void setProperty(String key, String value) {
        nativeSetProperty(native_ptr, key, value);
    }

    /** 不存在流时返回 0,见 MediaInfo.video 为空向量 */
    public int[] videoSize() {
        return nativeVideoSize(native_ptr);
    }

    public void setVolume(float value) {
        nativeSetVolume(native_ptr, value);
    }

    public void setSurface(Surface surface) {
        applySurface(surface, -1, -1); // 官方语义:-1 表示尺寸未知,由内核查询窗口
    }

    /**
     * 带渲染目标尺寸挂载。已知视频尺寸时应显式传入:缓冲尺寸的调整对已入队
     * 缓冲是异步生效的,依赖内核重新查询窗口会拿到旧尺寸(表现为画面很小)
     */
    public void setSurface(Surface surface, int width, int height) {
        applySurface(surface, width, height);
    }

    public void destroy() {
        synchronized (this) {
            long ptr = native_ptr;
            if (ptr != 0) {
                native_ptr = 0;
                nativeDestroy(ptr);
            }
        }
    }

    @Override
    protected void finalize() throws Throwable {
        destroy();
        super.finalize();
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
        setSurface(holder.getSurface(), width, height);
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        setSurface(null, 0, 0); // if surfaceDestroyed() was not called
        setSurface(holder.getSurface(), -1, -1);
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        setSurface(null, 0, 0);
        holder.removeCallback(this);
    }

    public void setSurfaceView(SurfaceView sv) {
        if (sv == null)
            setSurfaceHolder(null);
        else
            setSurfaceHolder(sv.getHolder());
    }

    public void setSurfaceHolder(SurfaceHolder holder) {
        if (mSurfaceHolder == holder)
            return;
        if (mSurfaceHolder != null)
            mSurfaceHolder.removeCallback(this);
        mSurfaceHolder = holder;
        if (mSurfaceHolder != null)
            mSurfaceHolder.addCallback(this);
    }

    private void applySurface(Surface surface, int w, int h) {
        if (native_ptr == 0)
            return;
        nativeSetSurface(native_ptr, surface, w, h);
    }

    private SurfaceHolder mSurfaceHolder;

    private native long nativeCreate();

    private native void nativeDestroy(long obj_ptr);

    private native void nativeSetMedia(long obj_ptr, String url);

    private native void nativeSetState(long obj_ptr, int state);

    private native int nativeState(long obj_ptr);

    private native void nativeSetSurface(long obj_ptr, Surface surface, int w, int h);

    private native int nativeGetDuration(long obj_ptr);

    private native int nativePosition(long obj_ptr);

    private native void nativeSeek(long obj_ptr, int msec);

    private native void nativeSetProperty(long obj_ptr, String key, String value);

    private native int[] nativeVideoSize(long obj_ptr);

    private native void nativeSetVolume(long obj_ptr, float value);

    static {
        // android 4.2 linker can not load dependencies in apk, so manually load them
        try {
            System.loadLibrary("c++_shared");
        } catch (UnsatisfiedLinkError ignored) {
        }
        try {
            System.loadLibrary("ffmpeg");
        } catch (UnsatisfiedLinkError ignored) {
        }
        System.loadLibrary("mdk");
        try {
            System.loadLibrary("mdk-avglue");
        } catch (UnsatisfiedLinkError ignored) {
        }
        System.loadLibrary("mdk-jni");
    }
}
