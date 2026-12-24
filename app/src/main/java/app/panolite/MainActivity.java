// SPDX-License-Identifier: Apache-2.0
package app.panolite;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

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
        root.addView(Ui.body(this, getString(R.string.home_subtitle)));

        String last = s.lastCameraName != null ? s.lastCameraName : s.lastCameraSsid;
        TextView lastView = Ui.body(this, last != null
            ? getString(R.string.home_last_camera, last)
            : getString(R.string.home_no_camera));
        root.addView(lastView);

        Button demo = Ui.button(this, getString(R.string.home_demo), v -> {
            prefs.setDemoSeen(true);
            Intent i = new Intent(this, ViewerActivity.class);
            i.putExtra(ViewerActivity.EXTRA_DEMO, true);
            startActivity(i);
        });
        root.addView(demo);

        Button open = Ui.button(this, getString(R.string.home_open_file), v -> {
            Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            pick.addCategory(Intent.CATEGORY_OPENABLE);
            pick.setType("*/*");
            pick.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "video/*"});
            pick.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            startActivityForResult(pick, REQ_OPEN_FILE);
        });
        root.addView(open);

        root.addView(Ui.button(this, getString(R.string.home_camera_control),
            v -> startActivity(new Intent(this, CameraActivity.class))));

        root.addView(Ui.button(this, getString(R.string.home_camera),
            v -> startActivity(new Intent(this, DiagnosticsActivity.class))));

        root.addView(Ui.button(this, getString(R.string.home_restart_setup), v -> {
            prefs.resetWizard();
            startActivity(new Intent(this, SetupActivity.class));
        }));

        root.addView(Ui.button(this, getString(R.string.home_about),
            v -> startActivity(new Intent(this, AboutActivity.class))));

        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_OPEN_FILE || resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try {
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException ignored) {
            // Non-persistable grant: still usable for this launch via intent flag below.
        }
        Intent i = new Intent(this, ViewerActivity.class);
        i.setData(uri);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        if (data.getType() != null) i.setType(data.getType());
        startActivity(i);
    }
}
