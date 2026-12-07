package android.util;

/** Shows the code's own log lines on the twin's page. The FTC SDK's routine ones are left out. */
public final class Log {
    public static final int VERBOSE = 2;
    public static final int DEBUG = 3;
    public static final int INFO = 4;
    public static final int WARN = 5;
    public static final int ERROR = 6;
    public static final int ASSERT = 7;

    private Log() {}

    public static int v(String tag, String text) { return println(VERBOSE, tag, text); }
    public static int v(String tag, String text, Throwable e) { return println(VERBOSE, tag, text); }
    public static int d(String tag, String text) { return println(DEBUG, tag, text); }
    public static int d(String tag, String text, Throwable e) { return println(DEBUG, tag, text); }
    public static int i(String tag, String text) { return println(INFO, tag, text); }
    public static int i(String tag, String text, Throwable e) { return println(INFO, tag, text); }
    public static int w(String tag, String text) { return println(WARN, tag, text); }
    public static int w(String tag, String text, Throwable e) { return println(WARN, tag, text + " " + e); }
    public static int w(String tag, Throwable e) { return println(WARN, tag, String.valueOf(e)); }
    public static int e(String tag, String text) { return println(ERROR, tag, text); }
    public static int e(String tag, String text, Throwable e) { return println(ERROR, tag, text + " " + e); }
    public static int wtf(String tag, String text) { return println(ASSERT, tag, text); }

    public static boolean isLoggable(String tag, int level) {
        return true;
    }

    public static int println(int level, String tag, String text) {
        boolean routine = "ThreadPool".equals(tag) || "RobotCore".equals(tag) && level < ERROR;
        if (!routine) System.out.println(tag + ": " + text);
        return 0;
    }
}
