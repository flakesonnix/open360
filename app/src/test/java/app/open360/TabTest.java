// SPDX-License-Identifier: Apache-2.0
package app.open360;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class TabTest {
    @Test public void indexOrderHomeCameraGalleryMore() {
        assertEquals(0, Tab.HOME.index());
        assertEquals(1, Tab.CAMERA.index());
        assertEquals(2, Tab.GALLERY.index());
        assertEquals(3, Tab.MORE.index());
    }

    @Test public void tabCountIsFour() {
        assertEquals(4, Tab.values().length);
    }

    @Test public void fromIndexRoundTripAllValues() {
        for (Tab t : Tab.values()) {
            assertEquals(t, Tab.fromIndex(t.index()));
        }
        for (int i = 0; i < Tab.values().length; i++) {
            assertEquals(Tab.values()[i], Tab.fromIndex(i));
            assertEquals(i, Tab.fromIndex(i).index());
        }
    }

    @Test public void fromIndexOutOfRangeClamps() {
        // corrupt index resolves HOME by design
        assertEquals(Tab.HOME, Tab.fromIndex(-5));
        assertEquals(Tab.HOME, Tab.fromIndex(999));
    }

    @Test public void backTargetAlwaysHome() {
        for (Tab t : Tab.values()) {
            assertEquals(Tab.HOME, Tab.backTarget(t));
        }
    }
}
