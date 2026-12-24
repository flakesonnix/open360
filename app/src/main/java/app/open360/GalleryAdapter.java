// SPDX-License-Identifier: Apache-2.0
package app.open360;

import android.content.Context;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Gallery grid tiles. Holds the host's mutable entry list by reference,
 * so host-side addAll + notifyDataSetChanged updates the grid.
 */
public final class GalleryAdapter extends BaseAdapter {
    private final Context context;
    private final List<OscClient.FileEntry> entries;

    private static final class Holder {
        TextView glyph;
        TextView name;
        TextView size;
    }

    public GalleryAdapter(Context c, List<OscClient.FileEntry> entries) {
        this.context = c;
        this.entries = entries != null ? entries : new ArrayList<OscClient.FileEntry>();
    }

    @Override
    public int getCount() {
        return entries == null ? 0 : entries.size();
    }

    @Override
    public OscClient.FileEntry getItem(int position) {
        if (entries == null || position < 0 || position >= entries.size()) return null;
        return entries.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public boolean hasStableIds() {
        return true;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        LinearLayout tile;
        Holder holder;
        if (convertView instanceof LinearLayout && convertView.getTag() instanceof Holder) {
            tile = (LinearLayout) convertView;
            holder = (Holder) tile.getTag();
        } else {
            holder = new Holder();
            tile = new LinearLayout(context);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.CENTER_HORIZONTAL);
            tile.setBackground(Ui.rounded(context, Ui.surfaceAlt(context), Ui.stroke(context), 16f));
            int pad = Ui.dp(context, 10);
            tile.setPadding(pad, pad, pad, pad);
            tile.setMinimumHeight(Ui.dp(context, 110));

            holder.glyph = new TextView(context);
            holder.glyph.setGravity(Gravity.CENTER_HORIZONTAL);
            holder.glyph.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f);
            holder.glyph.setTextColor(Ui.text2(context));
            holder.glyph.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            holder.name = new TextView(context);
            holder.name.setGravity(Gravity.CENTER_HORIZONTAL);
            holder.name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            holder.name.setTextColor(Ui.text(context));
            holder.name.setMaxLines(2);
            holder.name.setEllipsize(TextUtils.TruncateAt.END);
            holder.name.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            holder.size = new TextView(context);
            holder.size.setGravity(Gravity.CENTER_HORIZONTAL);
            holder.size.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
            holder.size.setTextColor(Ui.text3(context));
            holder.size.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            tile.addView(holder.glyph);
            tile.addView(holder.name);
            tile.addView(holder.size);
            tile.setTag(holder);
        }

        OscClient.FileEntry entry = getItem(position);
        if (entry == null) {
            holder.glyph.setText("");
            holder.name.setText("");
            holder.size.setText("");
            tile.setContentDescription("");
            return tile;
        }
        String displayName = GalleryLabel.displayName(entry.name);
        String sizeLabel = GalleryLabel.sizeLabel(entry.size);
        holder.glyph.setText(GalleryLabel.glyph(entry.name));
        holder.name.setText(displayName);
        holder.size.setText(sizeLabel);
        tile.setContentDescription(GalleryLabel.badge(entry.name) + ", " + displayName + ", " + sizeLabel);
        return tile;
    }
}
