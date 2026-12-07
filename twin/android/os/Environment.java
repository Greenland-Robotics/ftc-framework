package android.os;

import java.io.File;

/** The robot's SD card is the folder build/twin/sdcard, where saved tuning goes. */
public class Environment {
    public static final String MEDIA_MOUNTED = "mounted";
    public static String DIRECTORY_DOWNLOADS = "Download";

    public static File getExternalStorageDirectory() {
        return new File(System.getProperty("twin.sdcard", "build/twin/sdcard"));
    }

    public static File getExternalStoragePublicDirectory(String type) {
        return new File(getExternalStorageDirectory(), type);
    }

    public static String getExternalStorageState() {
        return MEDIA_MOUNTED;
    }
}
