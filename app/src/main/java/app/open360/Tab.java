// SPDX-License-Identifier: Apache-2.0
package app.open360;

/**
 * Top-level navigation tabs, in display/pager order.
 *
 * <p>Pure model only: this enum identifies a destination and its stable
 * persisted index. It does not decide whether a tab is accessible --
 * navigation (onboarding gating, back stack) is handled by the caller.
 * All tabs are top-level destinations.
 */
public enum Tab {
    HOME,
    CAMERA,
    GALLERY,
    MORE;

    /** Stable index of this tab: {@code HOME=0}, {@code CAMERA=1}, {@code GALLERY=2}, {@code MORE=3}. */
    public int index() {
        return ordinal();
    }

    /**
     * Tab for a persisted index. Indices {@code 0..3} map to
     * {@link #HOME}/{@link #CAMERA}/{@link #GALLERY}/{@link #MORE}; any out-of-range
     * (corrupt) value resolves to {@link #HOME} instead of throwing,
     * so the result is always a valid tab in {@code 0..3}.
     */
    public static Tab fromIndex(int i) {
        Tab[] all = values();
        if (i < 0 || i >= all.length) return HOME;
        return all[i];
    }

    /**
     * Where Back from tab {@code t} lands: {@link #HOME} for every tab
     * ({@code HOME} itself stays on {@code HOME}; {@code null} also
     * resolves to {@code HOME}).
     */
    public static Tab backTarget(Tab t) {
        return HOME;
    }
}
