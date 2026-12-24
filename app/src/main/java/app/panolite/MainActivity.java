// SPDX-License-Identifier: Apache-2.0
package app.panolite;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class MainActivity extends Activity {
    private static final int REQ_OPEN_FILE = 7;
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
        LinearLayout root = Ui.screen(this);
        root.addView(Ui.title(this, getString(R.string.home_title)));

        // Saved-camera status card (tap = continue where you left off)
        String last = s.lastCameraName != null ? s.lastCameraName : s.lastCameraSsid;
        LinearLayout card = Ui.card(this);
        TextView lastView = new TextView(this);
        lastView.setText(last != null
            ? getString(R.string.home_last_camera, last)
            : getString(R.string.home_no_camera));
        lastView.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, DesignTokens.BODY_SP);
        lastView.setTextColor(Ui.text2(this));
        lastView.setLineSpacing(0, 1.3f);
        lastView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        card.addView(lastView);
        card.setClickable(true);
        card.setFocusable(true);
        card.setContentDescription(lastView.getText());
        card.setOnClickListener(v -> {
            if (last != null) {
                startActivity(new Intent(this, CameraActivity.class));
            } else {
                startActivity(new Intent(this, SetupActivity.class));
            }
        });
        root.addView(card);

        // ONE primary action: open your own file (always works, no camera needed)
        root.addView(Ui.caption(this, getString(R.string.home_open_hint)));
        Button open = Ui.primaryButton(this, getString(R.string.home_open_file), v -> {
            Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            pick.addCategory(Intent.CATEGORY_OPENABLE);
            pick.setType("*/*");
            pick.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "video/*"});
            // Read grant for this session only (no persistable grant = no standing file access).
            pick.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(pick, REQ_OPEN_FILE);
        });
        root.addView(open);

        root.addView(Ui.secondaryButton(this, getString(R.string.home_camera_control),
            v -> startActivity(new Intent(this, CameraActivity.class))));

        // Demo: quiet text action until seen once, then it moves to "More".
        View.OnClickListener demoClick = v -> {
            prefs.setDemoSeen(true);
            Intent i = new Intent(this, ViewerActivity.class);
            i.putExtra(ViewerActivity.EXTRA_DEMO, true);
            startActivity(i);
        };
        if (!s.demoSeen) {
            root.addView(Ui.textButton(this, getString(R.string.home_demo), demoClick));
        }

        // "More" — everything low-frequency, small text rows
        root.addView(Ui.sectionHeading(this, getString(R.string.home_more)));
        if (s.demoSeen) {
            root.addView(moreRow(getString(R.string.home_demo), demoClick));
        }
        root.addView(moreRow(getString(R.string.diag_title),
            v -> startActivity(new Intent(this, DiagnosticsActivity.class))));
        root.addView(moreRow(getString(R.string.home_about),
            v -> startActivity(new Intent(this, AboutActivity.class))));
        root.addView(moreRow(getString(R.string.home_restart_setup), v -> confirmRestart()));

        android.widget.ScrollView scroll = Ui.scroll(this, root);
        Ui.edgeToEdge(this, scroll);
        setContentView(scroll);
    }

    private Button moreRow(String text, View.OnClickListener l) {
        Button b = Ui.textButton(this, text, l);
        b.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        b.setPadding(Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4), Ui.dp(this, 6));
        return b;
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

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_OPEN_FILE || resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        Intent i = new Intent(this, ViewerActivity.class);
        i.setData(uri);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        if (data.getType() != null) i.setType(data.getType());
        startActivity(i);
    }
}
