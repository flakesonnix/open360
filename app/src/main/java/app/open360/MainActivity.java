// SPDX-License-Identifier: Apache-2.0
package app.open360;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;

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
        root.addView(Ui.heroTitle(this, getString(R.string.home_title)));
        root.addView(Ui.caption(this, getString(R.string.home_subtitle)));

        String last = s.lastCameraName != null ? s.lastCameraName : s.lastCameraSsid;
        View.OnClickListener demoClick = null;
        if (!s.demoSeen) {
            demoClick = v -> {
                prefs.setDemoSeen(true);
                Intent i = new Intent(this, ViewerActivity.class);
                i.putExtra(ViewerActivity.EXTRA_DEMO, true);
                startActivity(i);
            };
        }
        root.addView(HeroCardView.create(this, last, v -> {
            if (last != null) {
                startActivity(new Intent(this, CameraActivity.class));
            } else {
                startActivity(new Intent(this, SetupActivity.class));
            }
        }, v -> startActivity(new Intent(this, GalleryActivity.class)), demoClick));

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

        if (!s.demoSeen) {
            root.addView(Ui.textButton(this, getString(R.string.home_demo), demoClick));
        }

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(Ui.windowBg(this));

        ScrollView scroll = Ui.scroll(this, root);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        outer.addView(scroll);

        View tabBar = TabBarView.create(this, Tab.HOME, t -> Nav.openTab(this, t));
        tabBar.setLayoutParams(new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        outer.addView(tabBar);

        // Edge-to-edge (Ui.edgeToEdge pattern) but bottom=0: TabBarView owns the
        // bottom inset, outer only takes top/left/right system bars.
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            if (!Ui.isNight(this)) {
                getWindow().getInsetsController().setSystemBarsAppearance(
                    WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                    WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
            }
            outer.setOnApplyWindowInsetsListener((view, insets) -> {
                Insets cut = insets.getInsets(WindowInsets.Type.systemBars());
                view.setPadding(cut.left, cut.top, cut.right, 0);
                return insets;
            });
            outer.requestApplyInsets();
        }

        setContentView(outer);
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        recreate();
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
