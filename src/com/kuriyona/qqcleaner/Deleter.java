package com.kuriyona.qqcleaner;

import java.util.ArrayList;
import java.util.List;

public final class Deleter {
    public static final class Report {
        public int deleted;
        public int failed;
        public long bytes;
        public String error;
    }

    private Deleter() {
    }

    public static Report delete(List<MediaItem> items) {
        Report report = new Report();
        if (items.isEmpty()) {
            return report;
        }
        for (MediaItem i : items) {
            report.bytes += i.size;
        }

        if (Privilege.canAccessQqData()) {
            Privilege.stopQq();
            List<String> paths = new ArrayList<>();
            for (MediaItem i : items) {
                paths.add(i.path);
            }
            for (int start = 0; start < paths.size(); start += 80) {
                int end = Math.min(paths.size(), start + 80);
                StringBuilder cmd = new StringBuilder("rm -rf --");
                for (int i = start; i < end; i++) {
                    cmd.append(' ').append(Privilege.quote(paths.get(i)));
                }
                Privilege.Result r = Privilege.exec(cmd.toString(), 60000);
                if (r.ok()) {
                    report.deleted += end - start;
                } else {
                    report.failed += end - start;
                    report.error = r.err;
                }
            }
            return report;
        }

        report.failed = items.size();
        report.error = "需要 Shizuku 权限才能删除 QQ 聊天文件";
        return report;
    }
}
