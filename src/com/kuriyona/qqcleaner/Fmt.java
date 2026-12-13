package com.kuriyona.qqcleaner;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class Fmt {
    private static final SimpleDateFormat DAY = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
    private static final SimpleDateFormat MINUTE = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault());

    private Fmt() {
    }

    public static String size(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        double v = bytes / 1024.0;
        if (v < 1024) {
            return String.format(Locale.US, "%.0f KB", v);
        }
        v /= 1024.0;
        if (v < 1024) {
            return String.format(Locale.US, "%.1f MB", v);
        }
        v /= 1024.0;
        return String.format(Locale.US, "%.2f GB", v);
    }

    public static String date(long seconds) {
        if (seconds <= 0) {
            return "时间未知";
        }
        return MINUTE.format(new Date(seconds * 1000L));
    }

    public static String day(long seconds) {
        if (seconds <= 0) {
            return "未知";
        }
        return DAY.format(new Date(seconds * 1000L));
    }

    /** QQ rewrites many chat image mtimes to 2026-01-01 00:0x as a placeholder. */
    public static boolean isQqPlaceholder(long seconds) {
        if (seconds <= 0) {
            return false;
        }
        long start = 1767196800L; // 2026-01-01 00:00:00 +08:00
        return seconds >= start && seconds < start + 30 * 60;
    }
}
