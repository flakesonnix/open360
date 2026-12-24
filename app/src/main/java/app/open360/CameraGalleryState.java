// SPDX-License-Identifier: Apache-2.0
package app.open360;

/**
 * Pure camera-gallery UI-state mapping. No Android imports.
 * Resolves only loading vs. empty vs. content from a loading flag and a
 * downloadable-entry count; it does not fetch, decode, or provide
 * thumbnails or previews. {@link UiState#CONTENT} means downloadable
 * entries exist to list, nothing more.
 */
public final class CameraGalleryState {
    private CameraGalleryState() {}

    public enum UiState {
        LOADING,
        EMPTY,
        CONTENT
    }

    public static UiState resolve(boolean loading, int downloadableCount) {
        if (loading) return UiState.LOADING;
        return downloadableCount > 0 ? UiState.CONTENT : UiState.EMPTY;
    }

    public static boolean showGrid(boolean loading, int count) {
        return resolve(loading, count) == UiState.CONTENT;
    }
}
