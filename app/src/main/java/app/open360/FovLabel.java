// SPDX-License-Identifier: Apache-2.0
package app.open360;

/** Pure FOV label: clamped degrees formatted as e.g. "85°". Unit-testable. */
public final class FovLabel {
    private FovLabel() {}

    public static String format(float fovDeg) {
        float clamped = Float.isNaN(fovDeg) ? 85f : Math.max(30f, Math.min(110f, fovDeg));
        int value = Math.round(clamped);
        return value + "°";
    }
}
