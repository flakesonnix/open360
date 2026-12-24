// SPDX-License-Identifier: Apache-2.0
package app.open360;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Insets;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** More/Settings tab: saved camera, diagnostics, permissions, demo, restart setup and about. */
public final class MoreActivity extends Activity {
    private static final int REQ_PERMS = 43;

    private PrefsStore prefs;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new PrefsStore(this);
        Settings s = prefs.snapshot();
        if (!s.onboarded) {
            startActivity(new Intent(this, SetupActivity.class));
            finish();
            return;
        }

        String last = s.lastCameraName != null ? s.lastCameraName : s.lastCameraSsid;
        boolean allowedAll = BleScan.hasPermissions(this)
            && (Build.VERSION.SDK_INT < 33
                || checkSelfPermission(Manifest.permission.NEARBY_WIFI_DEVICES)
                    == PackageManager.PERMISSION_GRANTED);

        LinearLayout content = Ui.screen(this);
        content.addView(Ui.title(this, getString(R.string.settings_title)));

        content.addView(Ui.sectionLabel(this, getString(R.string.settings_section_device)));
        content.addView(SettingsRows.group(this,
            SettingsRows.row(this, "📷", getString(R.string.home_camera_control), last,
                true, false, v -> startActivity(new Intent(this,
                    last != null ? CameraActivity.class : SetupActivity.class))),
            SettingsRows.row(this, "🔧", getString(R.string.diag_title), null,
                true, false, v -> startActivity(new Intent(this, DiagnosticsActivity.class))),
            SettingsRows.row(this, "🖼", getString(R.string.tab_gallery), null,
                true, false, v -> startActivity(new Intent(this, GalleryActivity.class))),
            SettingsRows.row(this, "📟", getString(R.string.deviceinfo_title), null,
                true, false, v -> startActivity(new Intent(this, DeviceInfoActivity.class)))));

        content.addView(Ui.sectionLabel(this, getString(R.string.settings_section_app)));
        // Demo only appears here once seen (on Home it is shown until first seen).
        View demoRow = s.demoSeen ? SettingsRows.row(this, "▶", getString(R.string.home_demo),
            null, true, false, v -> {
                prefs.setDemoSeen(true);
                Intent i = new Intent(this, ViewerActivity.class);
                i.putExtra(ViewerActivity.EXTRA_DEMO, true);
                startActivity(i);
            }) : null;
        content.addView(SettingsRows.group(this,
            SettingsRows.row(this, "🔒", getString(R.string.settings_permissions),
                getString(allowedAll ? R.string.settings_allowed : R.string.settings_not_allowed),
                false, false, v -> {
                    if (allowedAll) {
                        Toast.makeText(this, R.string.perm_granted, Toast.LENGTH_LONG).show();
                    } else {
                        requestNearbyPerms();
                    }
                }),
            demoRow,
            SettingsRows.row(this, "↺", getString(R.string.home_restart_setup), null,
                false, true, v -> confirmRestart())));

        content.addView(SettingsRows.group(this,
            SettingsRows.row(this, "ⓘ", getString(R.string.home_about), null,
                true, false, v -> startActivity(new Intent(this, AboutActivity.class)))));

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(Ui.windowBg(this));

        ScrollView scroll = Ui.scroll(this, content);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        outer.addView(scroll);

        View tabBar = TabBarView.create(this, Tab.MORE, t -> Nav.openTab(this, t));
        tabBar.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        outer.addView(tabBar);

        applyTopInsets(outer);
        setContentView(outer);
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        recreate();
    }

    private void requestNearbyPerms() {
        List<String> perms = new ArrayList<>();
        for (String p : BleScan.requiredPermissions()) perms.add(p);
        if (Build.VERSION.SDK_INT >= 33) perms.add(Manifest.permission.NEARBY_WIFI_DEVICES);
        requestPermissions(perms.toArray(new String[0]), REQ_PERMS);
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                                     int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQ_PERMS) return;
        recreate();
    }

    private void confirmRestart() {
        new AlertDialog.Builder(this)
            .setTitle(R.string.home_restart_setup)
            .setMessage(R.string.restart_confirm)
            .setPositiveButton(R.string.common_restart, (d, w) -> {
                prefs.resetWizard();
                startActivity(new Intent(this, SetupActivity.class));
            })
            .setNegativeButton(R.string.common_cancel, null)
            .show();
    }

    /** Top/left/right system-bar insets only (API 30+); TabBarView owns the bottom inset. */
    private void applyTopInsets(View v) {
        if (Build.VERSION.SDK_INT < 30 || v == null) return;
        getWindow().setDecorFitsSystemWindows(false);
        if (!Ui.isNight(this)) {
            getWindow().getInsetsController().setSystemBarsAppearance(
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
        }
        v.setOnApplyWindowInsetsListener((view, insets) -> {
            Insets cut = insets.getInsets(WindowInsets.Type.systemBars());
            view.setPadding(cut.left, cut.top, cut.right, 0);
            return insets;
        });
        v.requestApplyInsets();
    }
}
