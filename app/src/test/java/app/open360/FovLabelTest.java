// SPDX-License-Identifier: Apache-2.0
package app.open360;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class FovLabelTest {
    @Test public void formatsNominalAndBoundaries() {
        assertEquals("85°", FovLabel.format(85f));
        assertEquals("30°", FovLabel.format(30f));
        assertEquals("110°", FovLabel.format(110f));
    }

    @Test public void clampsOutOfRange() {
        assertEquals("30°", FovLabel.format(10f));
        assertEquals("110°", FovLabel.format(200f));
    }

    @Test public void nanDefaultsTo85() {
        assertEquals("85°", FovLabel.format(Float.NaN));
    }

    @Test public void roundsToNearestDegree() {
        assertEquals("85°", FovLabel.format(84.6f));
        assertEquals("30°", FovLabel.format(29.6f));
    }
}
