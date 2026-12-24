// SPDX-License-Identifier: Apache-2.0
package app.open360;

public final class DeviceInfoFormatter {
    private DeviceInfoFormatter() {}

    public static String batteryLabel(double level) {
        if (level < 0 || Double.isNaN(level)) return "\u2014";
        long percent = Math.round(level * 100);
        if (percent < 0) percent = 0;
        if (percent > 100) percent = 100;
        return percent + "%";
    }

    public static String unknownDash(String s) {
        if (s == null) return "\u2014";
        String trimmed = s.trim();
        if (trimmed.isEmpty()) return "\u2014";
        return trimmed;
    }
}
