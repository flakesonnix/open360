// SPDX-License-Identifier: Apache-2.0
package app.open360;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

public final class SplashActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable goToMain = () -> {
        if (isFinishing() || isDestroyed()) return;
        startActivity(new Intent(this, MainActivity.class));
        finish();
    };

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Ui.windowBg(this));
        root.setLayoutParams(new ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout center = new LinearLayout(this);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER);
        center.setLayoutParams(new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.CENTER));
        root.addView(center);

        TextView title = Ui.heroTitle(this, getString(R.string.app_name));
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleLp.gravity = Gravity.CENTER_HORIZONTAL;
        title.setLayoutParams(titleLp);
        center.addView(title);

        TextView tagline = new TextView(this);
        tagline.setText(R.string.splash_tagline);
        tagline.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        tagline.setTextColor(Ui.text2(this));
        tagline.setGravity(Gravity.CENTER);
        tagline.setPadding(0, Ui.dp(this, 8), 0, 0);
        LinearLayout.LayoutParams taglineLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        taglineLp.gravity = Gravity.CENTER_HORIZONTAL;
        tagline.setLayoutParams(taglineLp);
        center.addView(tagline);

        ProgressBar progress = new ProgressBar(this);
        progress.setIndeterminate(true);
        LinearLayout.LayoutParams progressLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        progressLp.gravity = Gravity.CENTER_HORIZONTAL;
        progressLp.setMargins(0, Ui.dp(this, 24), 0, 0);
        progress.setLayoutParams(progressLp);
        center.addView(progress);

        setContentView(root);
        handler.postDelayed(goToMain, 900L);
    }

    @Override protected void onDestroy() {
        handler.removeCallbacks(goToMain);
        super.onDestroy();
    }
}
