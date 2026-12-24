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

    @Test public void boundaryRollovers() {
        assertEquals("0:59", TimeFormat.format(59999));
        assertEquals("1:00", TimeFormat.format(60000));
        assertEquals("59:59", TimeFormat.format(3599999));
        assertEquals("10:00:00", TimeFormat.format(36000000));
    }

    @Test public void maxIntDoesNotOverflow() {
        // ms / 1000 first: 2147483647 / 1000 = 2147483 s = 596h 31m 23s.
        assertEquals("596:31:23", TimeFormat.format(Integer.MAX_VALUE));
    }
}
