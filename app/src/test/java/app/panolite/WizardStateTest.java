// SPDX-License-Identifier: Apache-2.0
package app.panolite;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class WizardStateTest {
    @Test public void stepOrderAndBackAtRootIsNoOp() {
        WizardState w = new WizardState(0);
        assertEquals(WizardState.Step.WELCOME, w.step());
        assertFalse(w.canGoBack());
        w.back();
        assertEquals(WizardState.Step.WELCOME, w.step());
        assertEquals(WizardState.Step.PERMISSIONS, w.next());
        assertEquals(WizardState.Step.SOURCE, w.next());
        assertEquals(WizardState.Step.PAIRING, w.next());
        assertEquals(WizardState.Step.TEST, w.next());
        assertEquals(WizardState.Step.DONE, w.next());
        assertEquals(WizardState.Step.DONE, w.next()); // clamped
        assertFalse(w.canSkip());
    }

    @Test public void resumeFromSavedIndexClamped() {
        assertEquals(WizardState.Step.PAIRING, new WizardState(3).step());
        assertEquals(WizardState.Step.DONE, new WizardState(999).step());
        assertEquals(WizardState.Step.WELCOME, new WizardState(-5).step());
    }

    @Test public void cameraSourceResetsTestDone() {
        WizardState w = new WizardState(0);
        w.markTestDone();
        assertTrue(w.testDone());
        w.setSource(WizardState.Source.CAMERA);
        assertFalse(w.testDone());
    }

    @Test public void goToNullIsNoOpAndJumpsWork() {
        WizardState w = new WizardState(2);
        assertEquals(WizardState.Step.SOURCE, w.goTo(null));
        assertEquals(WizardState.Step.PAIRING, w.goTo(WizardState.Step.PAIRING));
        assertEquals(3, w.stepIndex());
        assertEquals(WizardState.Step.TEST, new WizardState(2).goTo(WizardState.Step.TEST));
        assertEquals(WizardState.Step.WELCOME, w.goTo(WizardState.Step.WELCOME));
        assertFalse(w.canGoBack());
    }

    @Test public void setSourceNullAndDemoSemantics() {
        WizardState w = new WizardState(0);
        assertEquals(WizardState.Source.UNSET, w.source());
        assertFalse(w.testDone());
        w.markTestDone();
        w.setSource(WizardState.Source.DEMO);
        assertEquals(WizardState.Source.DEMO, w.source());
        assertTrue(w.testDone());
        w.setSource(null);
        assertEquals(WizardState.Source.UNSET, w.source());
        assertTrue(w.testDone());
    }

    @Test public void skipFinishes() {
        WizardState w = new WizardState(1);
        assertTrue(w.canSkip());
        w.finish();
        assertEquals(WizardState.Step.DONE, w.step());
    }

    @Test public void backFromMiddleSteps() {
        WizardState w = new WizardState(3); // PAIRING
        assertEquals(WizardState.Step.SOURCE, w.back());
        WizardState d = new WizardState(5); // DONE
        assertFalse(d.canGoBack()); // DONE is terminal: no back into the wizard
        assertEquals(WizardState.Step.TEST, d.back()); // raw back() still moves; UI gates via canGoBack
        assertTrue(new WizardState(4).canGoBack());
    }

    @Test public void stepIndexRoundTripAllSteps() {
        for (int i = 0; i < WizardState.Step.values().length; i++) {
            WizardState w = new WizardState(i);
            assertEquals(i, w.stepIndex());
            assertEquals(WizardState.Step.values()[i], new WizardState(w.stepIndex()).step());
        }
    }

    @Test public void progressCameraPathIsSixStepsMonotonic() {
        WizardState w = new WizardState(0);
        assertEquals(6, w.progressTotal());
        assertEquals(1, w.progressShown());
        float prev = 0f;
        for (int i = 0; i < WizardState.Step.values().length; i++) {
            WizardState s = new WizardState(i);
            assertEquals(i + 1, s.progressShown());
            assertTrue(s.progressFraction() >= prev);
            prev = s.progressFraction();
        }
        assertEquals(1.0f, new WizardState(5).progressFraction(), 0.001f);
    }

    @Test public void progressDemoPathSkipsPairing() {
        WizardState w = new WizardState(2); // SOURCE
        w.setSource(WizardState.Source.DEMO);
        assertEquals(6, w.progressTotal()); // path not known until TEST/DONE
        w.goTo(WizardState.Step.TEST);
        assertEquals(5, w.progressTotal());
        assertEquals(4, w.progressShown());
        w.next(); // DONE
        assertEquals(5, w.progressTotal());
        assertEquals(5, w.progressShown());
        assertEquals(1.0f, w.progressFraction(), 0.001f);
    }

    @Test public void canSkipTrueEverywhereExceptDone() {
        for (WizardState.Step s : WizardState.Step.values()) {
            WizardState w = new WizardState(s.ordinal());
            assertEquals(s != WizardState.Step.DONE, w.canSkip());
        }
        WizardState fromWelcome = new WizardState(0);
        fromWelcome.finish();
        assertEquals(WizardState.Step.DONE, fromWelcome.step());
    }
}
