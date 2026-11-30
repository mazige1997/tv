package dev.jdtech.mpv;

import android.content.Context;
import android.view.Surface;

import java.util.ArrayList;
import java.util.List;

/**
 * libmpv Java 绑定,转写自 jarnedemeulemeester/libmpv-android 的 MPVLib.kt(MIT)。
 * 与本仓库自编译的 libmpv-jni 配套;注意 getter 的 JNI 层返回装箱对象,签名勿改。
 */
public class MPVLib {

    private long nativeInstance;
    private final List<EventObserver> observers = new ArrayList<>();
    private final List<LogObserver> logObservers = new ArrayList<>();

    static {
        // "mpv" 为内核本体,"mpv-jni" 为本仓库编译的 JNI 胶水(原版叫 "player",与 IJK 冲突)。
        // 逐步打点:若进程在加载阶段被 native 崩溃杀死,logcat 能看到最后一步
        android.util.Log.i("MPV-PLAYER", "loadLibrary mpv");
        System.loadLibrary("mpv");
        android.util.Log.i("MPV-PLAYER", "loadLibrary mpv-jni");
        System.loadLibrary("mpv-jni");
        android.util.Log.i("MPV-PLAYER", "libs loaded");
    }

    private MPVLib(long nativePtr) {
        nativeInstance = nativePtr;
    }

    public static MPVLib create(Context context) {
        Context appCtx = context.getApplicationContext();
        MPVLib instance = new MPVLib(0L);
        android.util.Log.i("MPV-PLAYER", "nativeCreate begin");
        long ptr = instance.nativeCreate(instance, appCtx);
        android.util.Log.i("MPV-PLAYER", "nativeCreate done ptr=" + ptr);
        if (ptr == 0L) {
            return null;
        }
        instance.nativeInstance = ptr;
        return instance;
    }

    private void checkCreated() {
        if (nativeInstance == 0L) {
            throw new IllegalStateException("MPVLib is not initialized");
        }
    }

    public void init() {
        checkCreated();
        nativeInit(nativeInstance);
    }

    public void destroy() {
        if (nativeInstance != 0L) {
            nativeDestroy(nativeInstance);
            nativeInstance = 0L;
        }
    }

    public void attachSurface(Surface surface) {
        checkCreated();
        nativeAttachSurface(nativeInstance, surface);
    }

    public void detachSurface() {
        checkCreated();
        nativeDetachSurface(nativeInstance);
    }

    public void command(String[] cmd) {
        checkCreated();
        nativeCommand(nativeInstance, cmd);
    }

    /**
     * 设置投递给 LogObserver 的最低日志级别("no","fatal","error","warn",
     * "info","v","debug","trace"),默认 "v"。返回 mpv 错误码(0 为成功)。
     */
    public int requestLogMessages(String level) {
        checkCreated();
        return nativeRequestLogMessages(nativeInstance, level);
    }

    public int setOptionString(String name, String value) {
        checkCreated();
        return nativeSetOptionString(nativeInstance, name, value);
    }

    public Integer getPropertyInt(String property) {
        checkCreated();
        return nativeGetPropertyInt(nativeInstance, property);
    }

    public void setPropertyInt(String property, int value) {
        checkCreated();
        nativeSetPropertyInt(nativeInstance, property, value);
    }

    public Double getPropertyDouble(String property) {
        checkCreated();
        return nativeGetPropertyDouble(nativeInstance, property);
    }

    public void setPropertyDouble(String property, double value) {
        checkCreated();
        nativeSetPropertyDouble(nativeInstance, property, value);
    }

    public Boolean getPropertyBoolean(String property) {
        checkCreated();
        return nativeGetPropertyBoolean(nativeInstance, property);
    }

    public void setPropertyBoolean(String property, boolean value) {
        checkCreated();
        nativeSetPropertyBoolean(nativeInstance, property, value);
    }

    public String getPropertyString(String property) {
        checkCreated();
        return nativeGetPropertyString(nativeInstance, property);
    }

    public void setPropertyString(String property, String value) {
        checkCreated();
        nativeSetPropertyString(nativeInstance, property, value);
    }

    public void observeProperty(String property, int format) {
        checkCreated();
        nativeObserveProperty(nativeInstance, property, format);
    }

    public synchronized void addObserver(EventObserver o) {
        observers.add(o);
    }

    public synchronized void removeObserver(EventObserver o) {
        observers.remove(o);
    }

    // ---- 以下方法由 JNI 回调,勿在应用代码中调用 ----

    public void event(int eventId) {
        synchronized (observers) {
            for (EventObserver o : observers) {
                o.event(eventId);
            }
        }
    }

    public void eventEndFile(int reason, int error) {
        synchronized (observers) {
            for (EventObserver o : observers) {
                o.eventEndFile(reason, error);
            }
        }
    }

    public void eventProperty(String property) {
        synchronized (observers) {
            for (EventObserver o : observers) {
                o.eventProperty(property);
            }
        }
    }

    public void eventProperty(String property, long value) {
        synchronized (observers) {
            for (EventObserver o : observers) {
                o.eventProperty(property, value);
            }
        }
    }

    public void eventProperty(String property, double value) {
        synchronized (observers) {
            for (EventObserver o : observers) {
                o.eventProperty(property, value);
            }
        }
    }

    public void eventProperty(String property, boolean value) {
        synchronized (observers) {
            for (EventObserver o : observers) {
                o.eventProperty(property, value);
            }
        }
    }

    public void eventProperty(String property, String value) {
        synchronized (observers) {
            for (EventObserver o : observers) {
                o.eventProperty(property, value);
            }
        }
    }

    public synchronized void addLogObserver(LogObserver o) {
        logObservers.add(o);
    }

    public synchronized void removeLogObserver(LogObserver o) {
        logObservers.remove(o);
    }

    public void logMessage(String prefix, int level, String text) {
        synchronized (logObservers) {
            for (LogObserver o : logObservers) {
                o.logMessage(prefix, level, text);
            }
        }
    }

    public interface EventObserver {
        default void event(int eventId) {
        }

        default void eventEndFile(int reason, int error) {
        }

        default void eventProperty(String property) {
        }

        default void eventProperty(String property, long value) {
        }

        default void eventProperty(String property, double value) {
        }

        default void eventProperty(String property, boolean value) {
        }

        default void eventProperty(String property, String value) {
        }
    }

    public interface LogObserver {
        default void logMessage(String prefix, int level, String text) {
        }
    }

    public static final class MpvFormat {
        public static final int MPV_FORMAT_NONE = 0;
        public static final int MPV_FORMAT_STRING = 1;
        public static final int MPV_FORMAT_OSD_STRING = 2;
        public static final int MPV_FORMAT_FLAG = 3;
        public static final int MPV_FORMAT_INT64 = 4;
        public static final int MPV_FORMAT_DOUBLE = 5;
        public static final int MPV_FORMAT_NODE = 6;
        public static final int MPV_FORMAT_NODE_ARRAY = 7;
        public static final int MPV_FORMAT_NODE_MAP = 8;
        public static final int MPV_FORMAT_BYTE_ARRAY = 9;

        private MpvFormat() {
        }
    }

    public static final class MpvEndFileReason {
        public static final int MPV_END_FILE_REASON_EOF = 0;
        public static final int MPV_END_FILE_REASON_STOP = 2;
        public static final int MPV_END_FILE_REASON_QUIT = 3;
        public static final int MPV_END_FILE_REASON_ERROR = 4;
        public static final int MPV_END_FILE_REASON_REDIRECT = 5;

        private MpvEndFileReason() {
        }
    }

    public static final class MpvEvent {
        public static final int MPV_EVENT_NONE = 0;
        public static final int MPV_EVENT_SHUTDOWN = 1;
        public static final int MPV_EVENT_LOG_MESSAGE = 2;
        public static final int MPV_EVENT_GET_PROPERTY_REPLY = 3;
        public static final int MPV_EVENT_SET_PROPERTY_REPLY = 4;
        public static final int MPV_EVENT_COMMAND_REPLY = 5;
        public static final int MPV_EVENT_START_FILE = 6;
        public static final int MPV_EVENT_END_FILE = 7;
        public static final int MPV_EVENT_FILE_LOADED = 8;
        public static final int MPV_EVENT_VIDEO_RECONFIG = 17;
        public static final int MPV_EVENT_AUDIO_RECONFIG = 18;
        public static final int MPV_EVENT_SEEK = 20;
        public static final int MPV_EVENT_PLAYBACK_RESTART = 21;
        public static final int MPV_EVENT_PROPERTY_CHANGE = 22;
        public static final int MPV_EVENT_QUEUE_OVERFLOW = 24;
        public static final int MPV_EVENT_HOOK = 25;

        private MpvEvent() {
        }
    }

    public static final class MpvLogLevel {
        public static final int MPV_LOG_LEVEL_NONE = 0;
        public static final int MPV_LOG_LEVEL_FATAL = 10;
        public static final int MPV_LOG_LEVEL_ERROR = 20;
        public static final int MPV_LOG_LEVEL_WARN = 30;
        public static final int MPV_LOG_LEVEL_INFO = 40;
        public static final int MPV_LOG_LEVEL_V = 50;
        public static final int MPV_LOG_LEVEL_DEBUG = 60;
        public static final int MPV_LOG_LEVEL_TRACE = 70;

        private MpvLogLevel() {
        }
    }

    public static final class MpvError {
        public static final int MPV_ERROR_SUCCESS = 0;
        public static final int MPV_ERROR_EVENT_QUEUE_FULL = -1;
        public static final int MPV_ERROR_NOMEM = -2;
        public static final int MPV_ERROR_UNINITIALIZED = -3;
        public static final int MPV_ERROR_INVALID_PARAMETER = -4;
        public static final int MPV_ERROR_OPTION_NOT_FOUND = -5;
        public static final int MPV_ERROR_OPTION_FORMAT = -6;
        public static final int MPV_ERROR_OPTION_ERROR = -7;
        public static final int MPV_ERROR_PROPERTY_NOT_FOUND = -8;
        public static final int MPV_ERROR_PROPERTY_FORMAT = -9;
        public static final int MPV_ERROR_PROPERTY_UNAVAILABLE = -10;
        public static final int MPV_ERROR_PROPERTY_ERROR = -11;
        public static final int MPV_ERROR_COMMAND = -12;
        public static final int MPV_ERROR_LOADING_FAILED = -13;
        public static final int MPV_ERROR_AO_INIT_FAILED = -14;
        public static final int MPV_ERROR_VO_INIT_FAILED = -15;
        public static final int MPV_ERROR_NOTHING_TO_PLAY = -16;
        public static final int MPV_ERROR_UNKNOWN_FORMAT = -17;
        public static final int MPV_ERROR_UNSUPPORTED = -18;
        public static final int MPV_ERROR_NOT_IMPLEMENTED = -19;
        public static final int MPV_ERROR_GENERIC = -20;

        private MpvError() {
        }
    }

    private native long nativeCreate(Object thiz, Context appctx);

    private native void nativeInit(long instance);

    private native void nativeDestroy(long instance);

    private native void nativeAttachSurface(long instance, Surface surface);

    private native void nativeDetachSurface(long instance);

    private native void nativeCommand(long instance, String[] cmd);

    private native int nativeRequestLogMessages(long instance, String level);

    private native int nativeSetOptionString(long instance, String name, String value);

    private native Integer nativeGetPropertyInt(long instance, String property);

    private native void nativeSetPropertyInt(long instance, String property, int value);

    private native Double nativeGetPropertyDouble(long instance, String property);

    private native void nativeSetPropertyDouble(long instance, String property, double value);

    private native Boolean nativeGetPropertyBoolean(long instance, String property);

    private native void nativeSetPropertyBoolean(long instance, String property, boolean value);

    private native String nativeGetPropertyString(long instance, String property);

    private native void nativeSetPropertyString(long instance, String property, String value);

    private native void nativeObserveProperty(long instance, String property, int format);
}
