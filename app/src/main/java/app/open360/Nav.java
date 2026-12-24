// SPDX-License-Identifier: Apache-2.0
package app.open360;

import android.app.Activity;
import android.content.Intent;

/** Tab navigation: maps the bottom-bar {@link Tab} to its top-level activity. */
public final class Nav {
    private Nav() {}

    public static Class<? extends Activity> target(Tab t) {
        if (t == null) return MainActivity.class;
        switch (t) {
            case CAMERA:
                return CameraActivity.class;
            case GALLERY:
                return GalleryActivity.class;
            case MORE:
                return MoreActivity.class;
            case HOME:
            default:
                return MainActivity.class;
        }
    }

    public static void openTab(Activity a, Tab t) {
        if (a == null || a.isFinishing()) return;
        if (!new PrefsStore(a).snapshot().onboarded) {
            a.startActivity(new Intent(a, SetupActivity.class));
            a.finish();
            return;
        }
        Intent intent = new Intent(a, target(t));
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        a.startActivity(intent);
        a.finish();
    }
}
