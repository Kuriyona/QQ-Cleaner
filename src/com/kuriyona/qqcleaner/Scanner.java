package com.kuriyona.qqcleaner;

import android.util.Log;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class Scanner {
    private static final String TAG = "QqCleaner.Scan";

    public static final class Result {
        public final List<MediaItem> items = new ArrayList<>();
        public String error;
    }

    private Scanner() {
    }

    public static Result scan() {
        Result r = new Result();
        boolean privileged = Privilege.canAccessQqData();
        Map<String, MediaItem> byPath = new LinkedHashMap<>();

        if (privileged) {
            StringBuilder cmd = new StringBuilder("find");
            for (String d : Paths.QQ_MEDIA_DIRS) {
                cmd.append(' ').append(Privilege.quote(d));
            }
            for (String d : Paths.PUBLIC_DIRS) {
                cmd.append(' ').append(Privilege.quote(d));
            }
            cmd.append(" -type f -print0 2>/dev/null | xargs -0 -r stat -c '%n|%s|%Y' 2>/dev/null");
            Privilege.Result pr = Privilege.exec(cmd.toString(), 180000);
            if (!pr.ok() && pr.out.length == 0) {
                r.error = pr.err;
            }
            parseStatOutput(new String(pr.out, StandardCharsets.UTF_8), byPath);
        } else {
            r.error = "没有 Shizuku 权限，无法读取 QQ 聊天文件";
        }

        r.items.addAll(byPath.values());

        Collections.sort(r.items, (a, b) -> {
            if (a.time != b.time) {
                return Long.compare(b.time, a.time);
            }
            return a.path.compareToIgnoreCase(b.path);
        });
        return r;
    }

    private static void parseStatOutput(String text, Map<String, MediaItem> out) {
        for (String line : text.split("\n")) {
            if (line.isEmpty()) {
                continue;
            }
            int i1 = line.lastIndexOf('|');
            int i0 = i1 > 0 ? line.lastIndexOf('|', i1 - 1) : -1;
            if (i0 <= 0) {
                continue;
            }
            String path = line.substring(0, i0);
            try {
                long size = Long.parseLong(line.substring(i0 + 1, i1));
                long mtime = Long.parseLong(line.substring(i1 + 1));
                add(path, size, mtime, out);
            } catch (Throwable t) {
                Log.w(TAG, "bad stat line: " + line);
            }
        }
    }

    private static void add(String path, long size, long mtime, Map<String, MediaItem> out) {
        if (path.endsWith("/.nomedia") || path.endsWith(".nomedia")) {
            return;
        }
        MediaItem.Kind kind = classify(path);
        if (kind == null) {
            return;
        }
        MediaItem item = new MediaItem(path, basename(path), size, mtime, kind);
        if (Fmt.isQqPlaceholder(mtime) && kind != MediaItem.Kind.VIDEO && kind != MediaItem.Kind.FILE) {
            item.time = 0;
        }
        out.put(path, item);
    }

    public static MediaItem.Kind classify(String path) {
        String p = path.toLowerCase(Locale.ROOT);
        if (p.contains("/chatthumb/") || p.contains("/shortvideo/thumbs/")
                || p.contains("/qqfile_recv/.thumbnails/") || p.contains("/qqfile_recv/_thumb/")) {
            return MediaItem.Kind.THUMB;
        }
        if (p.contains("/chatraw/") || p.contains("/chatimg/")) {
            return MediaItem.Kind.IMAGE;
        }
        if (p.contains("/shortvideo/")) {
            if (isExt(p, "mp4", "mov", "mkv", "3gp", "avi")) {
                return MediaItem.Kind.VIDEO;
            }
            if (isExt(p, "jpg", "jpeg", "png", "webp", "gif")) {
                return MediaItem.Kind.THUMB;
            }
            return null;
        }
        if (p.contains("/qqfile_recv/")) {
            return MediaItem.Kind.FILE;
        }
        if (p.contains("/chatpic/temp/") || p.contains("/diskcache/")
                || p.contains("/mobileqq/thumb/")) {
            return MediaItem.Kind.CACHE;
        }
        if (isExt(p, "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic")) {
            return MediaItem.Kind.IMAGE;
        }
        if (isExt(p, "mp4", "mov", "mkv", "3gp", "avi")) {
            return MediaItem.Kind.VIDEO;
        }
        if (p.startsWith(Paths.STORAGE.toLowerCase(Locale.ROOT))) {
            return MediaItem.Kind.FILE;
        }
        return null;
    }

    private static boolean isExt(String path, String... exts) {
        int i = path.lastIndexOf('.');
        if (i < 0) {
            return false;
        }
        String e = path.substring(i + 1);
        for (String x : exts) {
            if (e.equals(x)) {
                return true;
            }
        }
        return false;
    }

    private static String basename(String path) {
        int i = path.lastIndexOf('/');
        return i >= 0 ? path.substring(i + 1) : path;
    }
}
