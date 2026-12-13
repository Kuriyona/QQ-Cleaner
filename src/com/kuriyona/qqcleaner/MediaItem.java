package com.kuriyona.qqcleaner;

public final class MediaItem {
    public enum Kind { IMAGE, VIDEO, FILE, THUMB, CACHE }

    public final String path;
    public final String name;
    public final long size;
    public long time;
    public final Kind kind;

    public MediaItem(String path, String name, long size, long time, Kind kind) {
        this.path = path;
        this.name = name;
        this.size = size;
        this.time = time;
        this.kind = kind;
    }

    public boolean isCategory(String category) {
        switch (category) {
            case "image":
                return kind == Kind.IMAGE || kind == Kind.THUMB;
            case "video":
                return kind == Kind.VIDEO;
            case "file":
                return kind == Kind.FILE;
            case "cache":
                return kind == Kind.THUMB || kind == Kind.CACHE;
            default:
                return true;
        }
    }

    public String kindName() {
        switch (kind) {
            case IMAGE:
                return "图片";
            case VIDEO:
                return "视频";
            case FILE:
                return "附件";
            case THUMB:
                return "缩略图";
            default:
                return "缓存";
        }
    }
}
