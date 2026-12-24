// SPDX-License-Identifier: Apache-2.0
package app.open360;

/**
 * Pure camera mode / shutter state mapping. No Android imports.
 * A null mode is treated as {@link Mode#PHOTO}, matching {@link #fromOsc(String)}.
 */
public final class CameraModeState {
    private CameraModeState() {}

    public enum Mode {
        PHOTO("image"),
        VIDEO("video");

        private final String osc;

        Mode(String osc) {
            this.osc = osc;
        }

        public String osc() {
            return osc;
        }
    }

    public enum Action {
        TAKE_PHOTO,
        START_VIDEO,
        STOP_VIDEO
    }

    public enum Phase {
        PHOTO_IDLE,
        VIDEO_IDLE,
        RECORDING
    }

    public static Action shutterAction(boolean capturing, Mode m) {
        if (capturing) return Action.STOP_VIDEO;
        return m == Mode.VIDEO ? Action.START_VIDEO : Action.TAKE_PHOTO;
    }

    public static Phase phase(boolean capturing, Mode m) {
        if (capturing) return Phase.RECORDING;
        return m == Mode.VIDEO ? Phase.VIDEO_IDLE : Phase.PHOTO_IDLE;
    }

    public static Mode fromOsc(String s) {
        return "video".equals(s) ? Mode.VIDEO : Mode.PHOTO;
    }
}
