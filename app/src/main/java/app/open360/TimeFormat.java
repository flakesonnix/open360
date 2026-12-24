// SPDX-License-Identifier: Apache-2.0
package app.open360;

import java.util.Locale;

/** Pure duration formatting: milliseconds to "m:ss" or "h:mm:ss". */
public final class TimeFormat {
    private TimeFormat() {}

    public static String format(int ms) {
        if (ms <= 0) return "0:00";
        int totalSec = ms / 1000;
        int h = totalSec / 3600;
        int m = (totalSec % 3600) / 60;
        int s = totalSec % 60;
        if (h > 0) return String.format(Locale.US, "%d:%02d:%02d", h, m, s);
        return String.format(Locale.US, "%d:%02d", m, s);
    }
}
