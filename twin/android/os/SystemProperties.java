package android.os;

/** Android's hidden settings, which the FTC SDK looks up. There are none here. */
public class SystemProperties {
    public static String get(String key) {
        return "";
    }

    public static String get(String key, String otherwise) {
        return otherwise;
    }

    public static int getInt(String key, int otherwise) {
        return otherwise;
    }

    public static long getLong(String key, long otherwise) {
        return otherwise;
    }

    public static boolean getBoolean(String key, boolean otherwise) {
        return otherwise;
    }

    public static void set(String key, String value) {}
}
