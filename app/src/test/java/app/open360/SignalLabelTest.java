// SPDX-License-Identifier: Apache-2.0
package app.open360;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class SignalLabelTest {
    @Test public void levelBoundaries() {
        assertEquals(0, SignalLabel.level(0));
        assertEquals(3, SignalLabel.level(-30));
        assertEquals(3, SignalLabel.level(-55));
        assertEquals(2, SignalLabel.level(-56));
        assertEquals(2, SignalLabel.level(-70));
        assertEquals(1, SignalLabel.level(-71));
        assertEquals(1, SignalLabel.level(-100));
    }

    @Test public void barsForAllLevels() {
        assertEquals("▂▄▆", SignalLabel.bars(3));
        assertEquals("▂▄", SignalLabel.bars(2));
        assertEquals("▂", SignalLabel.bars(1));
        assertEquals("", SignalLabel.bars(0));
    }

    @Test public void barsOutOfRangeIsEmpty() {
        assertEquals("", SignalLabel.bars(99));
        assertEquals("", SignalLabel.bars(-1));
    }
}
