package com.kuriyona.qqcleaner;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ImageView;
import android.widget.MediaController;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class PreviewActivity extends Activity {
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());

    private ImageView image;
    private VideoView video;
    private ProgressBar progress;
    private TextView title;
    private TextView detail;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_preview);

        image = findViewById(R.id.image);
        video = findViewById(R.id.video);
        progress = findViewById(R.id.progress);
        title = findViewById(R.id.title);
        detail = findViewById(R.id.detail);

        String path = getIntent().getStringExtra("path");
        String kind = getIntent().getStringExtra("kind");
        String name = getIntent().getStringExtra("name");
        long size = getIntent().getLongExtra("size", 0);

        title.setText(name == null ? path : name);
        detail.setText(path);

        if (path == null) {
            finish();
            return;
        }
        boolean isVideo = "VIDEO".equals(kind);
        if (isVideo) {
            image.setVisibility(View.GONE);
            video.setVisibility(View.VISIBLE);
        } else {
            image.setVisibility(View.VISIBLE);
            video.setVisibility(View.GONE);
        }

        io.execute(() -> {
            File local = resolve(path, isVideo);
            ui.post(() -> show(local, isVideo, size));
        });
    }

    private File resolve(String path, boolean isVideo) {
        File f = new File(path);
        if (f.isFile() && f.canRead()) {
            return f;
        }
        if (!Privilege.canAccessQqData()) {
            return null;
        }
        long max = isVideo ? 64L * 1024 * 1024 : 32L * 1024 * 1024;
        // Check size first through shell when possible.
        Privilege.Result st = Privilege.exec("stat -c %s " + Privilege.quote(path), 8000);
        if (st.ok()) {
            try {
                long n = Long.parseLong(st.text().trim());
                if (n > max) {
                    return null;
                }
            } catch (Throwable ignored) {
            }
        }
        byte[] data = Privilege.readFile(path);
        if (data == null || data.length == 0) {
            return null;
        }
        File cache = new File(getCacheDir(), "preview_" + Math.abs(path.hashCode()));
        try (FileOutputStream fos = new FileOutputStream(cache)) {
            fos.write(data);
            return cache;
        } catch (Throwable t) {
            return null;
        }
    }

    private void show(File file, boolean isVideo, long size) {
        progress.setVisibility(View.GONE);
        if (file == null) {
            detail.setText("无法读取文件（需要 Shizuku 权限，或文件过大无法预览）");
            return;
        }
        android.util.Log.i("QqCleaner", "preview show " + file.getAbsolutePath() + " video=" + isVideo);
        detail.setText(file.getAbsolutePath() + (size > 0 ? "  ·  " + Fmt.size(size) : ""));
        if (isVideo) {
            MediaController mc = new MediaController(this);
            mc.setAnchorView(video);
            video.setMediaController(mc);
            video.setVideoPath(file.getAbsolutePath());
            video.setOnErrorListener((mp, what, extra) -> {
                Toast.makeText(this, "视频解码失败", Toast.LENGTH_SHORT).show();
                return true;
            });
            video.start();
        } else {
            Bitmap b = BitmapFactory.decodeFile(file.getAbsolutePath());
            if (b == null) {
                detail.setText("图片解码失败：" + file.getAbsolutePath());
            } else {
                image.setImageBitmap(b);
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (video != null) {
            try {
                video.stopPlayback();
            } catch (Throwable ignored) {
            }
        }
    }
}
