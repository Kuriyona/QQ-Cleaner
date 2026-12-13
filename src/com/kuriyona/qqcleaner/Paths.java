package com.kuriyona.qqcleaner;

import java.util.Arrays;
import java.util.List;

public final class Paths {
    public static final String STORAGE = "/storage/emulated/0";
    public static final String QQ_BASE = STORAGE + "/Android/data/com.tencent.mobileqq";
    public static final String QQ_TENCENT = QQ_BASE + "/Tencent";
    public static final String QQ_MOBILE = QQ_TENCENT + "/MobileQQ";
    public static final String CHATPIC = QQ_MOBILE + "/chatpic";
    public static final String CHATRAW = CHATPIC + "/chatraw";
    public static final String CHATIMG = CHATPIC + "/chatimg";
    public static final String CHATTHUMB = CHATPIC + "/chatthumb";
    public static final String SHORTVIDEO = QQ_MOBILE + "/shortvideo";
    public static final String QQFILE = QQ_TENCENT + "/QQfile_recv";
    public static final String THUMBNAILS = QQFILE + "/.thumbnails";
    public static final String TEMP = CHATPIC + "/Temp";
    public static final String DISKCACHE = QQ_MOBILE + "/diskcache";
    public static final String THUMB = QQ_MOBILE + "/thumb";

    public static final List<String> PUBLIC_DIRS = Arrays.asList(
            STORAGE + "/Pictures/QQ",
            STORAGE + "/Pictures/QQ_Images",
            STORAGE + "/DCIM/QQ",
            STORAGE + "/Tencent/QQ_Images",
            STORAGE + "/Download/QQ"
    );

    public static final List<String> QQ_MEDIA_DIRS = Arrays.asList(
            CHATRAW, CHATIMG, CHATTHUMB, SHORTVIDEO, QQFILE,
            THUMBNAILS, TEMP, DISKCACHE, THUMB
    );

    private Paths() {
    }

    public static String displayPath(String path) {
        if (path.startsWith(STORAGE + "/")) {
            return path.substring((STORAGE + "/").length());
        }
        return path;
    }
}
