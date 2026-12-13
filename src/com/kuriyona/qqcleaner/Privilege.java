package com.kuriyona.qqcleaner;

import android.content.pm.PackageManager;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.reflect.Method;

import rikka.shizuku.Shizuku;

/** Runs shell commands as Shizuku's shell user. */
public final class Privilege {
    private static final String TAG = "QqCleaner.Priv";
    private static final int SHIZUKU_REQUEST_CODE = 4201;

    public static final class Result {
        public final int code;
        public final byte[] out;
        public final String err;

        Result(int code, byte[] out, String err) {
            this.code = code;
            this.out = out == null ? new byte[0] : out;
            this.err = err == null ? "" : err;
        }

        public boolean ok() {
            return code == 0;
        }

        public String text() {
            return new String(out);
        }
    }

    private static Method newProcessMethod;
    private static volatile boolean binderAlive;
    private static volatile boolean permissionGranted;

    static {
        try {
            Shizuku.addBinderReceivedListenerSticky(() -> {
                binderAlive = true;
                refreshPermission();
                Log.i(TAG, "binder received, permission=" + permissionGranted);
            });
            Shizuku.addBinderDeadListener(() -> {
                binderAlive = false;
                permissionGranted = false;
                Log.i(TAG, "binder dead");
            });
            Shizuku.addRequestPermissionResultListener((requestCode, grantResult) ->
                    permissionGranted = grantResult == PackageManager.PERMISSION_GRANTED);
            binderAlive = Shizuku.pingBinder();
            refreshPermission();
        } catch (Throwable t) {
            Log.w(TAG, "shizuku init failed", t);
        }
    }

    private Privilege() {
    }

    public static boolean canAccessQqData() {
        return isBinderAlive() && isPermissionGranted();
    }

    public static boolean isBinderAlive() {
        if (!binderAlive) {
            refreshState();
        }
        return binderAlive;
    }

    public static boolean isPermissionGranted() {
        if (!permissionGranted) {
            refreshState();
        }
        return permissionGranted;
    }

    public static void refreshState() {
        try {
            binderAlive = Shizuku.pingBinder();
        } catch (Throwable t) {
            binderAlive = false;
        }
        refreshPermission();
    }

    private static void refreshPermission() {
        try {
            permissionGranted = Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            permissionGranted = false;
        }
    }

    public static void requestPermission() {
        try {
            Shizuku.requestPermission(SHIZUKU_REQUEST_CODE);
        } catch (Throwable t) {
            Log.w(TAG, "request permission failed", t);
        }
    }

    public static Result exec(String cmd) {
        return exec(cmd, 45000);
    }

    public static Result exec(String cmd, long timeoutMs) {
        if (canAccessQqData()) {
            return execShizuku(cmd, timeoutMs);
        }
        return new Result(-1, new byte[0], "没有 Shizuku 权限");
    }

    private static Result execShizuku(String cmd, long timeoutMs) {
        try {
            if (newProcessMethod == null) {
                newProcessMethod = Shizuku.class.getDeclaredMethod("newProcess",
                        String[].class, String[].class, String.class);
                newProcessMethod.setAccessible(true);
            }
            Process p = (Process) newProcessMethod.invoke(null,
                    new String[]{"sh", "-c", cmd}, null, null);
            return collect(p, timeoutMs);
        } catch (Throwable t) {
            Log.w(TAG, "shizuku exec failed", t);
            return new Result(-1, new byte[0], String.valueOf(t));
        }
    }

    private static Result collect(Process p, long timeoutMs) {
        StreamReader out = new StreamReader(p.getInputStream());
        StreamReader err = new StreamReader(p.getErrorStream());
        Thread t1 = new Thread(out, "priv-out");
        Thread t2 = new Thread(err, "priv-err");
        t1.start();
        t2.start();
        final int[] code = {-1};
        Thread waiter = new Thread(() -> {
            try {
                code[0] = p.waitFor();
            } catch (Throwable t) {
                code[0] = -1;
            }
        }, "priv-wait");
        waiter.start();
        try {
            waiter.join(timeoutMs);
            if (waiter.isAlive()) {
                p.destroy();
                waiter.join(1000);
                t1.join(1000);
                t2.join(1000);
                return new Result(-1, out.bytes(), "命令超时");
            }
            t1.join(5000);
            t2.join(1000);
            return new Result(code[0], out.bytes(), err.text());
        } catch (Throwable t) {
            p.destroy();
            return new Result(-1, out.bytes(), String.valueOf(t));
        }
    }

    public static byte[] readFile(String path) {
        Result r = exec("cat " + quote(path), 60000);
        if (!r.ok()) {
            return null;
        }
        return r.out;
    }

    public static void stopQq() {
        exec("am force-stop com.tencent.mobileqq", 15000);
    }

    public static String quote(String s) {
        return "'" + s.replace("'", "'\\''") + "'";
    }

    private static final class StreamReader implements Runnable {
        private final InputStream in;
        private final ByteArrayOutputStream buf = new ByteArrayOutputStream();

        StreamReader(InputStream in) {
            this.in = in;
        }

        @Override
        public void run() {
            byte[] b = new byte[8192];
            try {
                int n;
                while ((n = in.read(b)) > 0) {
                    buf.write(b, 0, n);
                }
            } catch (Throwable ignored) {
            } finally {
                try {
                    in.close();
                } catch (Throwable ignored) {
                }
            }
        }

        byte[] bytes() {
            return buf.toByteArray();
        }

        String text() {
            return buf.toString();
        }
    }
}
