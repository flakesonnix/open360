// SPDX-License-Identifier: Apache-2.0
package app.open360;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class CameraModeStateTest {
    @Test public void oscStrings() {
        assertEquals("image", CameraModeState.Mode.PHOTO.osc());
        assertEquals("video", CameraModeState.Mode.VIDEO.osc());
    }

    @Test public void shutterActionMatrix() {
        assertEquals(CameraModeState.Action.TAKE_PHOTO,
                CameraModeState.shutterAction(false, CameraModeState.Mode.PHOTO));
        assertEquals(CameraModeState.Action.START_VIDEO,
                CameraModeState.shutterAction(false, CameraModeState.Mode.VIDEO));
        assertEquals(CameraModeState.Action.STOP_VIDEO,
                CameraModeState.shutterAction(true, CameraModeState.Mode.PHOTO));
        assertEquals(CameraModeState.Action.STOP_VIDEO,
                CameraModeState.shutterAction(true, CameraModeState.Mode.VIDEO));
    }

    @Test public void phaseMatrix() {
        assertEquals(CameraModeState.Phase.PHOTO_IDLE,
                CameraModeState.phase(false, CameraModeState.Mode.PHOTO));
        assertEquals(CameraModeState.Phase.VIDEO_IDLE,
                CameraModeState.phase(false, CameraModeState.Mode.VIDEO));
        assertEquals(CameraModeState.Phase.RECORDING,
                CameraModeState.phase(true, CameraModeState.Mode.PHOTO));
        assertEquals(CameraModeState.Phase.RECORDING,
                CameraModeState.phase(true, CameraModeState.Mode.VIDEO));
    }

    @Test public void capturingPrecedenceInBothModes() {
        assertEquals(CameraModeState.Action.STOP_VIDEO,
                CameraModeState.shutterAction(true, CameraModeState.Mode.PHOTO));
        assertEquals(CameraModeState.Action.STOP_VIDEO,
                CameraModeState.shutterAction(true, CameraModeState.Mode.VIDEO));
        assertEquals(CameraModeState.Phase.RECORDING,
                CameraModeState.phase(true, CameraModeState.Mode.PHOTO));
        assertEquals(CameraModeState.Phase.RECORDING,
                CameraModeState.phase(true, CameraModeState.Mode.VIDEO));
    }

    @Test public void fromOscVideoOnlyExactMatch() {
        assertEquals(CameraModeState.Mode.VIDEO, CameraModeState.fromOsc("video"));
        assertEquals(CameraModeState.Mode.PHOTO, CameraModeState.fromOsc("image"));
        assertEquals(CameraModeState.Mode.PHOTO, CameraModeState.fromOsc(null));
        assertEquals(CameraModeState.Mode.PHOTO, CameraModeState.fromOsc(""));
        assertEquals(CameraModeState.Mode.PHOTO, CameraModeState.fromOsc("VIDEO"));
    }

    @Test public void fromOscRoundTrip() {
        for (CameraModeState.Mode mode : CameraModeState.Mode.values()) {
            assertEquals(mode, CameraModeState.fromOsc(mode.osc()));
        }
    }

    @Test public void nullModeTreatedAsPhoto() {
        assertEquals(CameraModeState.Action.TAKE_PHOTO,
                CameraModeState.shutterAction(false, null));
        assertEquals(CameraModeState.Action.STOP_VIDEO,
                CameraModeState.shutterAction(true, null));
        assertEquals(CameraModeState.Phase.PHOTO_IDLE,
                CameraModeState.phase(false, null));
        assertEquals(CameraModeState.Phase.RECORDING,
                CameraModeState.phase(true, null));
    }

    @Test public void stopFromPhotoMode() {
        assertEquals(CameraModeState.Action.STOP_VIDEO,
                CameraModeState.shutterAction(true, CameraModeState.Mode.PHOTO));
        assertEquals(CameraModeState.Phase.RECORDING,
                CameraModeState.phase(true, CameraModeState.Mode.PHOTO));
    }
}
