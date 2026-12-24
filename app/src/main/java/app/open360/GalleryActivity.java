// SPDX-License-Identifier: Apache-2.0
package app.open360;

import android.Manifest;
import android.app.Activity;
import android.content.ContentUris;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.util.Size;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Local album: downloaded images/videos in DCIM/Open360 only (no cloud, no camera files). */
public final class GalleryActivity extends Activity {
    private static final int REQ_PERMISSIONS = 51;
    private static final String ALBUM_PATH = "DCIM/Open360";

    private final List<Item> items = new ArrayList<>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private boolean loadPending;
    private GridView gridView;
    private TextView stateView;
    private BaseAdapter adapter;

    private static final class Item {
        final Uri uri;
        final String name;
        final String mime;
        final boolean video;

        Item(Uri uri, String name, String mime, boolean video) {
            this.uri = uri;
            this.name = name;
            this.mime = mime;
            this.video = video;
        }
    }

    private static final class Holder {
        ImageView thumb;
        TextView glyph;
        TextView name;
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(Ui.windowBg(this));
        outer.setLayoutParams(new ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        outer.addView(Ui.topBar(this, getString(R.string.gallery_title), null));

        LinearLayout content = Ui.screen(this);
        content.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        outer.addView(content);

        stateView = Ui.body(this, "");
        stateView.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        stateView.setVisibility(View.GONE);
        content.addView(stateView);

        gridView = new GridView(this);
        gridView.setNumColumns(3);
        gridView.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        int spacing = Ui.dp(this, 8);
        gridView.setHorizontalSpacing(spacing);
        gridView.setVerticalSpacing(spacing);
        gridView.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        adapter = new TilesAdapter();
        gridView.setAdapter(adapter);
        gridView.setOnItemClickListener((parent, view, position, id) -> openItem(position));
        content.addView(gridView);

        View tabBar = TabBarView.create(this, Tab.GALLERY, t -> Nav.openTab(this, t));
        tabBar.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        outer.addView(tabBar);

        // Top/side insets on outer; bottom inset owned by TabBarView.
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            outer.setOnApplyWindowInsetsListener((view, insets) -> {
                Insets cut = insets.getInsets(WindowInsets.Type.systemBars());
                view.setPadding(cut.left, cut.top, cut.right, 0);
                return insets;
            });
            outer.requestApplyInsets();
        }
        setContentView(outer);

        if (!hasMediaPermission()) {
            requestPermissions(mediaPermissions(), REQ_PERMISSIONS);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (hasMediaPermission()) load();
    }

    @Override protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                                     int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQ_PERMISSIONS) return;
        boolean granted = grantResults != null && grantResults.length > 0;
        if (granted) {
            for (int r : grantResults) {
                if (r != PackageManager.PERMISSION_GRANTED) granted = false;
            }
        }
        if (granted) load();
        else showDenied();
    }

    private String[] mediaPermissions() {
        if (Build.VERSION.SDK_INT >= 33) {
            return new String[]{
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO};
        }
        return new String[]{Manifest.permission.READ_EXTERNAL_STORAGE};
    }

    private boolean hasMediaPermission() {
        for (String p : mediaPermissions()) {
            if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) return false;
        }
        return true;
    }

    private void load() {
        if (loadPending || executor.isShutdown()) return;
        loadPending = true;
        executor.execute(() -> {
            List<Item> fetched = queryItems();
            runOnUiThread(() -> {
                loadPending = false;
                if (isDestroyed()) return;
                items.clear();
                items.addAll(fetched);
                adapter.notifyDataSetChanged();
                if (items.isEmpty()) showState(R.string.gallery_empty);
                else showGrid();
            });
        });
    }

    private List<Item> queryItems() {
        List<Item> result = new ArrayList<>();
        queryCollection(result, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, false);
        queryCollection(result, MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true);
        return result;
    }

    private void queryCollection(List<Item> out, Uri collection, boolean videoCollection) {
        String[] projection = {
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.RELATIVE_PATH,
            MediaStore.MediaColumns.MIME_TYPE};
        // RELATIVE_PATH ends with '/', so "/%" stays inside the album
        // (a bare "%" would also match sibling folders like DCIM/Open360Backup/).
        String selection = MediaStore.MediaColumns.RELATIVE_PATH + " LIKE ?";
        String[] selectionArgs = {ALBUM_PATH + "/%"};
        String sortOrder = MediaStore.MediaColumns.DATE_ADDED + " DESC";
        Cursor cursor = null;
        try {
            // RELATIVE_PATH is API 29+; on a provider without the column the
            // query fails and this collection is skipped (never show other albums).
            cursor = getContentResolver().query(collection, projection, selection,
                selectionArgs, sortOrder);
            if (cursor == null) return;
            int idCol = cursor.getColumnIndex(MediaStore.MediaColumns._ID);
            int nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME);
            int mimeCol = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE);
            if (idCol < 0) return;
            while (cursor.moveToNext()) {
                long id = cursor.getLong(idCol);
                String name = nameCol >= 0 ? cursor.getString(nameCol) : null;
                String mime = mimeCol >= 0 ? cursor.getString(mimeCol) : null;
                Uri uri = ContentUris.withAppendedId(collection, id);
                boolean video = videoCollection
                    || (mime != null && mime.startsWith("video/"));
                out.add(new Item(uri, name != null ? name : "", mime, video));
            }
        } catch (Exception e) {
            // Missing RELATIVE_PATH or unreadable collection: skip this collection.
        } finally {
            if (cursor != null) {
                try { cursor.close(); } catch (Exception ignored) {}
            }
        }
    }

    private void openItem(int position) {
        if (position < 0 || position >= items.size()) return;
        Item item = items.get(position);
        Intent intent = new Intent(this, ViewerActivity.class);
        intent.setData(item.uri);
        String mime = item.mime != null ? item.mime : getContentResolver().getType(item.uri);
        if (mime != null) intent.setType(mime);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(intent);
    }

    private void showDenied() {
        if (stateView == null || gridView == null) return;
        stateView.setText(R.string.gallery_permission_denied);
        stateView.setVisibility(View.VISIBLE);
        gridView.setVisibility(View.GONE);
    }

    private void showState(int resId) {
        if (stateView == null || gridView == null) return;
        stateView.setText(resId);
        stateView.setVisibility(View.VISIBLE);
        gridView.setVisibility(View.GONE);
    }

    private void showGrid() {
        if (stateView == null || gridView == null) return;
        stateView.setVisibility(View.GONE);
        gridView.setVisibility(View.VISIBLE);
    }

    private final class TilesAdapter extends BaseAdapter {
        @Override public int getCount() {
            return items.size();
        }

        @Override public Item getItem(int position) {
            return position >= 0 && position < items.size() ? items.get(position) : null;
        }

        @Override public long getItemId(int position) {
            return position;
        }

        @Override public View getView(int position, View convertView, ViewGroup parent) {
            LinearLayout tile;
            Holder holder;
            if (convertView instanceof LinearLayout && convertView.getTag() instanceof Holder) {
                tile = (LinearLayout) convertView;
                holder = (Holder) tile.getTag();
            } else {
                holder = new Holder();
                tile = new LinearLayout(GalleryActivity.this);
                tile.setOrientation(LinearLayout.VERTICAL);
                tile.setGravity(Gravity.CENTER_HORIZONTAL);
                tile.setBackground(Ui.rounded(GalleryActivity.this,
                    Ui.surfaceAlt(GalleryActivity.this), Ui.stroke(GalleryActivity.this), 16f));
                int pad = Ui.dp(GalleryActivity.this, 8);
                tile.setPadding(pad, pad, pad, pad);

                FrameLayout thumbFrame = new FrameLayout(GalleryActivity.this);
                thumbFrame.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(GalleryActivity.this, 120)));

                holder.thumb = new ImageView(GalleryActivity.this);
                holder.thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
                holder.thumb.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                holder.thumb.setVisibility(View.GONE);
                thumbFrame.addView(holder.thumb);

                holder.glyph = new TextView(GalleryActivity.this);
                holder.glyph.setGravity(Gravity.CENTER);
                holder.glyph.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f);
                holder.glyph.setTextColor(Ui.text2(GalleryActivity.this));
                holder.glyph.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                thumbFrame.addView(holder.glyph);
                tile.addView(thumbFrame);

                holder.name = new TextView(GalleryActivity.this);
                holder.name.setGravity(Gravity.CENTER_HORIZONTAL);
                holder.name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
                holder.name.setTextColor(Ui.text(GalleryActivity.this));
                holder.name.setMaxLines(2);
                holder.name.setEllipsize(TextUtils.TruncateAt.END);
                LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                nameParams.setMargins(0, Ui.dp(GalleryActivity.this, 4), 0, 0);
                holder.name.setLayoutParams(nameParams);
                tile.addView(holder.name);

                tile.setTag(holder);
            }

            Item item = getItem(position);
            if (item == null) {
                holder.thumb.setImageBitmap(null);
                holder.thumb.setVisibility(View.GONE);
                holder.glyph.setText("");
                holder.glyph.setVisibility(View.VISIBLE);
                holder.name.setText("");
                tile.setContentDescription("");
                return tile;
            }

            holder.name.setText(item.name);
            tile.setContentDescription(item.name);
            holder.thumb.setImageBitmap(null);
            holder.thumb.setVisibility(View.GONE);
            holder.glyph.setText(item.video ? "🎬" : "📷");
            holder.glyph.setVisibility(View.VISIBLE);
            if (Build.VERSION.SDK_INT >= 29) {
                try {
                    Bitmap thumb = getContentResolver().loadThumbnail(
                        item.uri, new Size(256, 256), null);
                    if (thumb != null) {
                        holder.thumb.setImageBitmap(thumb);
                        holder.thumb.setVisibility(View.VISIBLE);
                        holder.glyph.setVisibility(View.GONE);
                    }
                } catch (Exception e) {
                    // No thumbnail available: keep the glyph fallback.
                }
            }
            return tile;
        }
    }
}
