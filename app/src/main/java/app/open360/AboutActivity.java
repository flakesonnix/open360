// SPDX-License-Identifier: Apache-2.0
package app.open360;

import android.app.Activity;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public final class AboutActivity extends Activity {
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = Ui.screen(this);
        root.addView(Ui.title(this, getString(R.string.about_title)));

        LinearLayout offlineCard = Ui.card(this);
        TextView offlineHeading = Ui.sectionHeading(this, getString(R.string.about_offline_title));
        offlineHeading.setPadding(0, 0, 0, Ui.dp(this, 8));
        offlineCard.addView(offlineHeading);
        TextView offlineBody = Ui.body(this, getString(R.string.about_offline_body));
        offlineBody.setPadding(0, 0, 0, 0);
        offlineCard.addView(offlineBody);
        root.addView(offlineCard);

        LinearLayout statusCard = Ui.card(this);
        TextView statusHeading = Ui.sectionHeading(this, getString(R.string.about_status_title));
        statusHeading.setPadding(0, 0, 0, Ui.dp(this, 8));
        statusCard.addView(statusHeading);
        TextView statusBody = Ui.body(this, getString(R.string.about_status_body));
        statusBody.setPadding(0, 0, 0, 0);
        statusCard.addView(statusBody);
        root.addView(statusCard);

        LinearLayout legalCard = Ui.card(this);
        TextView legalHeading = Ui.caption(this, getString(R.string.about_title));
        legalHeading.setPadding(0, 0, 0, Ui.dp(this, 8));
        legalCard.addView(legalHeading);
        TextView legalBody = Ui.body(this, getString(R.string.about_legal_footer));
        legalBody.setPadding(0, 0, 0, 0);
        legalCard.addView(legalBody);
        root.addView(legalCard);

        root.addView(Ui.secondaryButton(this, getString(R.string.common_back), v -> finish()));

        ScrollView scroll = Ui.scroll(this, root);
        Ui.edgeToEdge(this, scroll);
        setContentView(scroll);
    }
}
