package android.util;

/** No-op Android logging for local JVM tests. Not packaged in the app. */
public final class Log {
    private Log() {}

    public static int i(String tag, String message) {
        return 0;
    }

    public static int w(String tag, String message) {
        return 0;
    }

    public static int e(String tag, String message) {
        return 0;
    }
}
