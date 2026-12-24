// SPDX-License-Identifier: Apache-2.0
package app.open360;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class TimeFormatTest {
    @Test public void zeroAndNegativeClampToZero() {
        assertEquals("0:00", TimeFormat.format(0));
        assertEquals("0:00", TimeFormat.format(-5));
    }

    @Test public void subSecondTruncates() {
        assertEquals("0:00", TimeFormat.format(999));
        assertEquals("0:01", TimeFormat.format(1000));
    }

    @Test public void minutesAndSeconds() {
        assertEquals("1:01", TimeFormat.format(61000));
        assertEquals("59:59", TimeFormat.format(3599000));
    }

    @Test public void hoursWhenPresent() {
        assertEquals("1:00:00", TimeFormat.format(3600000));
        assertEquals("1:01:01", TimeFormat.format(3661000));
    }
}
