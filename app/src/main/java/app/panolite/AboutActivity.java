// SPDX-License-Identifier: Apache-2.0
package app.panolite;

import android.app.Activity;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.ScrollView;

public final class AboutActivity extends Activity {
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = Ui.screen(this);
        root.addView(Ui.title(this, getString(R.string.about_title)));

        root.addView(Ui.sectionHeading(this, getString(R.string.about_offline_title)));
        root.addView(Ui.body(this, getString(R.string.about_offline_body)));

        root.addView(Ui.sectionHeading(this, getString(R.string.about_status_title)));
        root.addView(Ui.body(this, getString(R.string.about_status_body)));

        root.addView(Ui.body(this, getString(R.string.about_legal_footer)));

        root.addView(Ui.secondaryButton(this, getString(R.string.common_back), v -> finish()));

        ScrollView scroll = Ui.scroll(this, root);
        Ui.edgeToEdge(this, scroll);
        setContentView(scroll);
    }
}
