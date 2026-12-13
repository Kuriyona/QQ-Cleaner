package com.kuriyona.qqcleaner;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final String[] PERIOD_LABELS = {"1 周", "1 个月", "3 个月", "半年", "1 年", "自定义日期…"};
    private static final int[] PERIOD_DAYS = {7, 30, 90, 180, 365, 0};

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());

    private View privilegeCard;
    private TextView privilege;
    private TextView summary;
    private ProgressBar progress;
    private ListView list;
    private Spinner category;
    private Spinner period;
    private RadioGroup timeKnown;
    private View filterBody;
    private TextView filterSummary;
    private ImageView filterChevron;

    private Scanner.Result scan;
    private final List<MediaItem> rows = new ArrayList<>();
    private MediaAdapter adapter;
    private long customCutoff;
    private int lastPeriod = 0;
    private boolean busy;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        privilegeCard = findViewById(R.id.privilege_card);
        privilege = findViewById(R.id.privilege);
        summary = findViewById(R.id.summary);
        progress = findViewById(R.id.progress);
        list = findViewById(R.id.list);
        category = findViewById(R.id.category);
        period = findViewById(R.id.period);
        timeKnown = findViewById(R.id.time_known);
        filterBody = findViewById(R.id.filter_body);
        filterSummary = findViewById(R.id.filter_summary);
        filterChevron = findViewById(R.id.filter_chevron);

        adapter = new MediaAdapter();
        list.setAdapter(adapter);

        ArrayAdapter<String> cat = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item,
                new String[]{"全部", "图片", "视频", "附件", "缓存"});
        cat.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        category.setAdapter(cat);

        ArrayAdapter<String> per = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, PERIOD_LABELS);
        per.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        period.setAdapter(per);

        category.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                rebuildRows();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        period.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position == 5) {
                    pickCustomDate();
                    return;
                }
                lastPeriod = position;
                customCutoff = 0;
                rebuildRows();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        timeKnown.setOnCheckedChangeListener((group, checkedId) -> {
            updateKnownUi();
            rebuildRows();
        });

        findViewById(R.id.filter_header).setOnClickListener(
                v -> setFilterExpanded(filterBody.getVisibility() != View.VISIBLE));
        findViewById(R.id.btn_shizuku).setOnClickListener(v -> onShizuku());
        findViewById(R.id.btn_refresh).setOnClickListener(v -> refresh());
        findViewById(R.id.btn_delete).setOnClickListener(v -> confirmDelete());

        list.setOnItemClickListener((parent, view, position, id)
                -> openPreview(rows.get(position)));
        list.setOnItemLongClickListener((parent, view, position, id) -> {
            confirmDeleteOne(rows.get(position));
            return true;
        });

        updateKnownUi();
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updatePrivilegeUi();
    }

    @Override
    protected void onDestroy() {
        io.shutdownNow();
        super.onDestroy();
    }

    /** Shown only when Shizuku is missing or unauthorized. */
    private void updatePrivilegeUi() {
        boolean ready = Privilege.canAccessQqData();
        privilegeCard.setVisibility(ready ? View.GONE : View.VISIBLE);
        if (!ready) {
            privilege.setText(Privilege.isBinderAlive()
                    ? "权限：Shizuku 已运行，未授权"
                    : "权限：未检测到 Shizuku");
        }
    }

    private void onShizuku() {
        Privilege.refreshState();
        if (!Privilege.isBinderAlive()) {
            openPackage("moe.shizuku.privileged.api", "请先安装并启动 Shizuku");
            return;
        }
        if (!Privilege.isPermissionGranted()) {
            Privilege.requestPermission();
            Toast.makeText(this, "请在 Shizuku 弹窗中允许本应用", Toast.LENGTH_LONG).show();
            ui.postDelayed(this::refresh, 1500);
            return;
        }
        Toast.makeText(this, "Shizuku 已授权", Toast.LENGTH_SHORT).show();
        refresh();
    }

    private boolean openPackage(String pkg, String notFound) {
        try {
            Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
            if (i != null) {
                startActivity(i);
                return true;
            }
        } catch (Throwable ignored) {
        }
        if (notFound != null) {
            toast(notFound);
        }
        return false;
    }

    private void refresh() {
        if (busy) {
            return;
        }
        busy = true;
        progress.setVisibility(View.VISIBLE);
        updatePrivilegeUi();
        io.execute(() -> {
            Scanner.Result sr = Scanner.scan();
            android.util.Log.i("QqCleaner", "refresh privileged=" + Privilege.canAccessQqData()
                    + " items=" + sr.items.size() + " err=" + sr.error);
            ui.post(() -> {
                busy = false;
                progress.setVisibility(View.GONE);
                scan = sr;
                rebuildRows();
            });
        });
    }

    private String selectedCategory() {
        switch (category.getSelectedItemPosition()) {
            case 1:
                return "image";
            case 2:
                return "video";
            case 3:
                return "file";
            case 4:
                return "cache";
            default:
                return "all";
        }
    }

    private int knownMode() {
        int id = timeKnown.getCheckedRadioButtonId();
        if (id == R.id.known_only) {
            return 1;
        }
        if (id == R.id.unknown_only) {
            return 2;
        }
        return 0;
    }

    private void updateKnownUi() {
        boolean ignoreTime = knownMode() == 2;
        period.setEnabled(!ignoreTime);
        period.setAlpha(ignoreTime ? 0.45f : 1f);
        updateFilterSummary();
    }

    private void setFilterExpanded(boolean expanded) {
        filterBody.setVisibility(expanded ? View.VISIBLE : View.GONE);
        filterChevron.setImageResource(expanded ? R.drawable.ic_expand_less : R.drawable.ic_expand_more);
        filterChevron.setContentDescription(getString(
                expanded ? R.string.filter_collapse : R.string.filter_expand));
    }

    private void updateFilterSummary() {
        Object formatItem = category.getSelectedItem();
        String format = formatItem == null ? "全部" : formatItem.toString();
        String known;
        switch (knownMode()) {
            case 1:
                known = "仅已知";
                break;
            case 2:
                known = "仅未知";
                break;
            default:
                known = "全部时间";
                break;
        }
        String time;
        if (knownMode() == 2) {
            time = "不限时间";
        } else if (period.getSelectedItemPosition() == 5 && customCutoff > 0) {
            time = Fmt.day(customCutoff) + " 之前";
        } else {
            Object periodItem = period.getSelectedItem();
            time = periodItem == null ? "" : periodItem.toString();
        }
        filterSummary.setText(format + " · " + known + " · " + time);
    }

    /** Deletion target and displayed list come from the same filter. */
    private List<MediaItem> filteredItems() {
        List<MediaItem> out = new ArrayList<>();
        int mode = knownMode();
        long cutoff = cutoffSeconds();
        String cat = selectedCategory();
        for (MediaItem i : scan == null ? Collections.<MediaItem>emptyList() : scan.items) {
            if (!i.isCategory(cat)) {
                continue;
            }
            if (mode == 2) {
                if (i.time <= 0) {
                    out.add(i);
                }
                continue;
            }
            if (i.time <= 0) {
                if (mode == 0) {
                    out.add(i);
                }
                continue;
            }
            if (i.time < cutoff) {
                out.add(i);
            }
        }
        return out;
    }

    private void rebuildRows() {
        rows.clear();
        List<MediaItem> visible = filteredItems();
        rows.addAll(visible);
        adapter.notifyDataSetChanged();
        updateFilterSummary();
        updateSummary(visible);
        if (visible.isEmpty()) {
            if (Privilege.canAccessQqData()) {
                summary.setText(R.string.empty_list);
            } else {
                summary.setText(R.string.need_privilege);
            }
        }
    }

    private void updateSummary(List<MediaItem> visible) {
        if (visible.isEmpty() && !Privilege.canAccessQqData()) {
            return;
        }
        int unknown = 0;
        long totalSize = 0;
        for (MediaItem i : visible) {
            totalSize += i.size;
            if (i.time <= 0) {
                unknown++;
            }
        }
        String s = "筛选结果：" + visible.size() + " 项 · " + Fmt.size(totalSize)
                + "；时间未知 " + unknown + " 项";
        int mode = knownMode();
        if (mode == 2) {
            s += "（仅未知，忽略时间筛选）";
        } else if (mode == 1) {
            s += "（仅已知，早于所选时间）";
        } else {
            s += "（含未知，时间仅作用于已知文件）";
        }
        summary.setText(s);
    }

    private long cutoffSeconds() {
        if (customCutoff > 0) {
            return customCutoff;
        }
        int p = Math.max(0, Math.min(4, period.getSelectedItemPosition()));
        int days = PERIOD_DAYS[p];
        return System.currentTimeMillis() / 1000L - days * 86400L;
    }

    private void pickCustomDate() {
        Calendar c = Calendar.getInstance();
        DatePickerDialog d = new DatePickerDialog(this, (view, y, m, day) -> {
            Calendar picked = Calendar.getInstance();
            picked.set(y, m, day, 23, 59, 59);
            customCutoff = picked.getTimeInMillis() / 1000L;
            rebuildRows();
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
        d.setOnCancelListener(x -> period.setSelection(lastPeriod, false));
        d.show();
    }

    private void confirmDelete() {
        List<MediaItem> items = filteredItems();
        if (items.isEmpty()) {
            toast("筛选结果为空");
            return;
        }
        long size = 0;
        int unknown = 0;
        for (MediaItem i : items) {
            size += i.size;
            if (i.time <= 0) {
                unknown++;
            }
        }
        String msg = getString(R.string.delete_confirm_msg, items.size(), Fmt.size(size));
        if (unknown > 0) {
            msg += "\n\n" + getString(R.string.delete_confirm_unknown, unknown);
        }
        MaterialDialog.builder(this)
                .title(getString(R.string.delete_confirm_title))
                .message(msg)
                .positive(getString(R.string.delete_continue), () -> confirmDeleteFinal(items))
                .negative(getString(R.string.cancel), null)
                .show();
    }

    private void confirmDeleteFinal(List<MediaItem> items) {
        long size = 0;
        for (MediaItem i : items) {
            size += i.size;
        }
        MaterialDialog.builder(this)
                .title(getString(R.string.delete_final_title))
                .message(getString(R.string.delete_final_msg, items.size(), Fmt.size(size)))
                .destructive()
                .positive(getString(R.string.delete_final), () -> doDelete(items))
                .negative(getString(R.string.cancel), null)
                .show();
    }

    private void confirmDeleteOne(MediaItem item) {
        MaterialDialog.builder(this)
                .title("删除单个文件")
                .message(item.path + "\n\n" + Fmt.size(item.size))
                .destructive()
                .positive(getString(R.string.delete), () -> doDelete(Collections.singletonList(item)))
                .negative(getString(R.string.cancel), null)
                .show();
    }

    private void doDelete(List<MediaItem> items) {
        progress.setVisibility(View.VISIBLE);
        toast("正在删除…");
        io.execute(() -> {
            Deleter.Report r = Deleter.delete(items);
            ui.post(() -> {
                progress.setVisibility(View.GONE);
                String msg = "已删除 " + r.deleted + " 项，失败 " + r.failed + " 项，"
                        + Fmt.size(r.bytes) + "。";
                if (r.error != null && !r.error.isEmpty()) {
                    msg += "\n\n" + r.error;
                }
                MaterialDialog.builder(this)
                        .title("删除完成")
                        .message(msg)
                        .positive("刷新", this::refresh)
                        .negative("关闭", null)
                        .show();
            });
        });
    }

    private void openPreview(MediaItem item) {
        if (item.kind != MediaItem.Kind.IMAGE && item.kind != MediaItem.Kind.VIDEO
                && item.kind != MediaItem.Kind.THUMB) {
            MaterialDialog.builder(this)
                    .title(item.name)
                    .message(item.path + "\n\n" + Fmt.size(item.size) + "\n"
                            + Fmt.date(item.time))
                    .destructive()
                    .positive(getString(R.string.delete), () -> confirmDeleteOne(item))
                    .negative("关闭", null)
                    .show();
            return;
        }
        if (!Privilege.canAccessQqData() && item.path.contains("/Android/data/")) {
            toast("预览 Android/data 文件需要 Shizuku 权限");
            return;
        }
        Intent i = new Intent(this, PreviewActivity.class);
        i.putExtra("path", item.path);
        i.putExtra("kind", item.kind.name());
        i.putExtra("name", item.name);
        i.putExtra("size", item.size);
        startActivity(i);
    }

    private int getColorCompat(int id) {
        return Build.VERSION.SDK_INT >= 23 ? getColor(id) : getResources().getColor(id);
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private final class MediaAdapter extends android.widget.BaseAdapter {
        @Override
        public int getCount() {
            return rows.size();
        }

        @Override
        public Object getItem(int position) {
            return rows.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            MediaItem item = rows.get(position);
            View v = convertView;
            if (v == null || !(v.getTag() instanceof Holder)) {
                v = getLayoutInflater().inflate(R.layout.item_media, parent, false);
                Holder h = new Holder();
                h.kind = v.findViewById(R.id.kind);
                h.name = v.findViewById(R.id.name);
                h.meta = v.findViewById(R.id.meta);
                h.size = v.findViewById(R.id.size);
                v.setTag(h);
            }
            Holder h = (Holder) v.getTag();
            h.kind.setImageResource(iconFor(item.kind));
            h.kind.setColorFilter(colorFor(item.kind));
            h.name.setText(item.name);
            String time = item.time > 0 ? Fmt.date(item.time) : "时间未知";
            String meta = time + " · " + item.kindName() + " · " + Paths.displayPath(item.path);
            h.meta.setText(meta);
            h.size.setText(item.size > 0 ? Fmt.size(item.size) : "—");
            return v;
        }
    }

    private int iconFor(MediaItem.Kind kind) {
        switch (kind) {
            case IMAGE:
                return R.drawable.ic_image;
            case VIDEO:
                return R.drawable.ic_video;
            case FILE:
                return R.drawable.ic_file;
            case THUMB:
                return R.drawable.ic_thumb;
            default:
                return R.drawable.ic_cache;
        }
    }

    private int colorFor(MediaItem.Kind kind) {
        switch (kind) {
            case IMAGE:
                return getColorCompat(R.color.accent);
            case VIDEO:
                return getColorCompat(R.color.green);
            case FILE:
                return getColorCompat(R.color.amber);
            default:
                return getColorCompat(R.color.muted);
        }
    }

    private static final class Holder {
        ImageView kind;
        TextView name;
        TextView meta;
        TextView size;
    }
}
