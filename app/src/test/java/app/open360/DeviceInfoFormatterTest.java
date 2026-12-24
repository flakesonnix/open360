// SPDX-License-Identifier: Apache-2.0
package app.open360;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class DeviceInfoFormatterTest {
    @Test public void batteryUnknownIsDash() {
        assertEquals("—", DeviceInfoFormatter.batteryLabel(-1));
        assertEquals("—", DeviceInfoFormatter.batteryLabel(Double.NaN));
        assertEquals("—", DeviceInfoFormatter.batteryLabel(-0.5));
    }

    @Test public void batteryPercent() {
        assertEquals("0%", DeviceInfoFormatter.batteryLabel(0));
        assertEquals("42%", DeviceInfoFormatter.batteryLabel(0.42));
        assertEquals("100%", DeviceInfoFormatter.batteryLabel(0.999));
    }

    @Test public void batteryClampsAbove100() {
        assertEquals("100%", DeviceInfoFormatter.batteryLabel(1.5));
    }

    @Test public void unknownDashBlankIsDash() {
        assertEquals("—", DeviceInfoFormatter.unknownDash(null));
        assertEquals("—", DeviceInfoFormatter.unknownDash(""));
        assertEquals("—", DeviceInfoFormatter.unknownDash("  "));
    }

    @Test public void unknownDashTrims() {
        assertEquals("X5", DeviceInfoFormatter.unknownDash(" X5 "));
    }
}
