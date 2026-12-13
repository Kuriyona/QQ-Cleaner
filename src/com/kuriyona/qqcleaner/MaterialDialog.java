package com.kuriyona.qqcleaner;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.util.DisplayMetrics;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ScrollView;
import android.widget.TextView;

/** Material 3 style dialog built on the platform Dialog so no AndroidX is needed. */
final class MaterialDialog {
    private MaterialDialog() {
    }

    static Builder builder(Activity activity) {
        return new Builder(activity);
    }

    static final class Builder {
        private final Activity activity;
        private CharSequence title;
        private CharSequence message;
        private CharSequence positive;
        private CharSequence negative;
        private CharSequence neutral;
        private Runnable onPositive;
        private Runnable onNegative;
        private Runnable onNeutral;
        private boolean destructive;

        Builder(Activity activity) {
            this.activity = activity;
        }

        Builder title(CharSequence title) {
            this.title = title;
            return this;
        }

        Builder message(CharSequence message) {
            this.message = message;
            return this;
        }

        Builder positive(CharSequence text, Runnable action) {
            this.positive = text;
            this.onPositive = action;
            return this;
        }

        Builder negative(CharSequence text, Runnable action) {
            this.negative = text;
            this.onNegative = action;
            return this;
        }

        Builder neutral(CharSequence text, Runnable action) {
            this.neutral = text;
            this.onNeutral = action;
            return this;
        }

        /** Positive action uses the error color, e.g. destructive delete. */
        Builder destructive() {
            this.destructive = true;
            return this;
        }

        void show() {
            View content = activity.getLayoutInflater().inflate(R.layout.dialog_material, null);
            TextView titleView = content.findViewById(R.id.md_title);
            TextView messageView = content.findViewById(R.id.md_message);
            ScrollView scroll = content.findViewById(R.id.md_scroll);
            TextView positiveView = content.findViewById(R.id.md_positive);
            TextView negativeView = content.findViewById(R.id.md_negative);
            TextView neutralView = content.findViewById(R.id.md_neutral);

            titleView.setText(title);
            messageView.setText(message);
            positiveView.setTextColor(activity.getColor(
                    destructive ? R.color.red : R.color.accent));

            Dialog dialog = new Dialog(activity);
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
            dialog.setContentView(content);
            dialog.setCanceledOnTouchOutside(true);

            bind(dialog, positiveView, positive, onPositive);
            bind(dialog, negativeView, negative, onNegative);
            bind(dialog, neutralView, neutral, onNeutral);

            DisplayMetrics dm = activity.getResources().getDisplayMetrics();
            int width = Math.min(dm.widthPixels - (int) (32 * dm.density),
                    (int) (560 * dm.density));
            content.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            int maxMessageHeight = (int) (dm.heightPixels * 0.5f);
            if (messageView.getMeasuredHeight() > maxMessageHeight) {
                ViewGroup.LayoutParams lp = scroll.getLayoutParams();
                lp.height = maxMessageHeight;
                scroll.setLayoutParams(lp);
            }

            dialog.show();
            Window window = dialog.getWindow();
            if (window != null) {
                window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                window.setLayout(width, WindowManager.LayoutParams.WRAP_CONTENT);
                window.setDimAmount(0.5f);
            }
        }

        private static void bind(Dialog dialog, TextView view, CharSequence label, Runnable action) {
            if (label == null || label.length() == 0) {
                view.setVisibility(View.GONE);
                return;
            }
            view.setVisibility(View.VISIBLE);
            view.setText(label);
            view.setOnClickListener(v -> {
                dialog.dismiss();
                if (action != null) {
                    action.run();
                }
            });
        }
    }
}
