// SPDX-License-Identifier: Apache-2.0
package app.open360;

public final class SignalLabel {
    private SignalLabel() {}

    public static int level(int rssi) {
        if (rssi == 0) return 0;
        if (rssi >= -55) return 3;
        if (rssi >= -70) return 2;
        return 1;
    }

    public static String bars(int level) {
        switch (level) {
            case 3:
                return "\u2582\u2584\u2586";
            case 2:
                return "\u2582\u2584";
            case 1:
                return "\u2582";
            case 0:
            default:
                return "";
        }
    }
}
