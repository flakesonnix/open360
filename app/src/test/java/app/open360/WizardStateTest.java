// SPDX-License-Identifier: Apache-2.0
package app.open360;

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

    @Test public void exhaustiveTransitionTableNextBackCanGoBackCanSkip() {
        WizardState.Step[] steps = WizardState.Step.values();
        WizardState.Step[] expectedNext = {
            WizardState.Step.PERMISSIONS, WizardState.Step.SOURCE,
            WizardState.Step.PAIRING, WizardState.Step.TEST,
            WizardState.Step.DONE, WizardState.Step.DONE // clamped at DONE
        };
        WizardState.Step[] expectedBack = {
            WizardState.Step.WELCOME, // no-op at WELCOME
            WizardState.Step.WELCOME, WizardState.Step.PERMISSIONS,
            WizardState.Step.SOURCE, WizardState.Step.PAIRING,
            WizardState.Step.TEST // raw back() from DONE (UI gates via canGoBack)
        };
        boolean[] expectedCanGoBack = {false, true, true, true, true, false};
        boolean[] expectedCanSkip = {true, true, true, true, true, false};
        assertEquals(6, steps.length);
        for (int i = 0; i < steps.length; i++) {
            WizardState atStep = new WizardState(i);
            assertEquals(steps[i], atStep.step());
            assertEquals(i, atStep.stepIndex());
            assertEquals("canGoBack at " + steps[i], expectedCanGoBack[i], atStep.canGoBack());
            assertEquals("canSkip at " + steps[i], expectedCanSkip[i], atStep.canSkip());

            WizardState viaNext = new WizardState(i);
            assertEquals("next() from " + steps[i], expectedNext[i], viaNext.next());
            assertEquals(expectedNext[i].ordinal(), viaNext.stepIndex());

            WizardState viaBack = new WizardState(i);
            assertEquals("back() from " + steps[i], expectedBack[i], viaBack.back());
            assertEquals(expectedBack[i].ordinal(), viaBack.stepIndex());
        }
        // Repeated clamping / no-op at the two ends.
        WizardState done = new WizardState(WizardState.Step.DONE.ordinal());
        assertEquals(WizardState.Step.DONE, done.next());
        assertEquals(WizardState.Step.DONE, done.next());
        assertFalse(done.canGoBack());
        assertFalse(done.canSkip());
        WizardState welcome = new WizardState(WizardState.Step.WELCOME.ordinal());
        assertEquals(WizardState.Step.WELCOME, welcome.back());
        assertEquals(WizardState.Step.WELCOME, welcome.back());
        assertFalse(welcome.canGoBack());
    }

    @Test public void exhaustiveForwardWalkThenBackwardWalk() {
        WizardState w = new WizardState(0);
        WizardState.Step[] forward = {
            WizardState.Step.PERMISSIONS, WizardState.Step.SOURCE,
            WizardState.Step.PAIRING, WizardState.Step.TEST, WizardState.Step.DONE
        };
        for (WizardState.Step expected : forward) {
            assertEquals(expected, w.next());
        }
        assertEquals(WizardState.Step.DONE, w.next()); // clamped
        assertFalse(w.canGoBack()); // DONE terminal for UI, though raw back() moves
        WizardState.Step[] backward = {
            WizardState.Step.TEST, WizardState.Step.PAIRING, WizardState.Step.SOURCE,
            WizardState.Step.PERMISSIONS, WizardState.Step.WELCOME
        };
        for (WizardState.Step expected : backward) {
            assertEquals(expected, w.back());
        }
        assertEquals(WizardState.Step.WELCOME, w.back()); // no-op
        assertFalse(w.canGoBack());
    }

    @Test public void progressCameraPathAllStepsExhaustive() {
        WizardState.Step[] steps = WizardState.Step.values();
        float prev = 0f;
        for (int i = 0; i < steps.length; i++) {
            WizardState w = new WizardState(i);
            w.setSource(WizardState.Source.CAMERA);
            assertEquals("total at " + steps[i], 6, w.progressTotal());
            assertEquals("shown at " + steps[i], i + 1, w.progressShown());
            assertEquals("fraction at " + steps[i], (float) (i + 1) / 6f, w.progressFraction(), 0.001f);
            assertTrue("monotonic at " + steps[i], w.progressFraction() >= prev);
            prev = w.progressFraction();
        }
        assertEquals(1.0f, new WizardState(WizardState.Step.DONE.ordinal()).progressFraction(), 0.001f);
        WizardState cameraDone = new WizardState(WizardState.Step.DONE.ordinal());
        cameraDone.setSource(WizardState.Source.CAMERA);
        assertEquals(1.0f, cameraDone.progressFraction(), 0.001f);
    }

    @Test public void progressDemoPathAllReachableStepsExhaustive() {
        // UI-reachable DEMO path: PAIRING skipped via goTo(TEST) from SOURCE.
        WizardState.Step[] reachable = {
            WizardState.Step.WELCOME, WizardState.Step.PERMISSIONS,
            WizardState.Step.SOURCE, WizardState.Step.TEST, WizardState.Step.DONE
        };
        int[] expectedTotal = {6, 6, 6, 5, 5}; // 5 only once step >= TEST
        int[] expectedShown = {1, 2, 3, 4, 5};
        float[] expectedFraction = {1f / 6f, 2f / 6f, 3f / 6f, 4f / 5f, 1.0f};
        float prev = 0f;
        for (int i = 0; i < reachable.length; i++) {
            WizardState w = new WizardState(reachable[i].ordinal());
            w.setSource(WizardState.Source.DEMO);
            assertEquals("demo total at " + reachable[i], expectedTotal[i], w.progressTotal());
            assertEquals("demo shown at " + reachable[i], expectedShown[i], w.progressShown());
            assertEquals("demo fraction at " + reachable[i],
                    expectedFraction[i], w.progressFraction(), 0.001f);
            assertTrue("demo monotonic at " + reachable[i], w.progressFraction() >= prev);
            prev = w.progressFraction();
        }
        assertEquals(1.0f, prev, 0.001f);

        // Same path walked in order: DEMO chosen at SOURCE, then jump to TEST.
        WizardState walk = new WizardState(0);
        walk.setSource(WizardState.Source.DEMO);
        assertEquals(1, walk.progressShown());
        assertEquals(6, walk.progressTotal());
        assertEquals(WizardState.Step.PERMISSIONS, walk.next());
        assertEquals(2, walk.progressShown());
        assertEquals(WizardState.Step.SOURCE, walk.next());
        assertEquals(3, walk.progressShown());
        assertEquals(6, walk.progressTotal()); // still pre-TEST
        assertEquals(WizardState.Step.TEST, walk.goTo(WizardState.Step.TEST));
        assertEquals(5, walk.progressTotal());
        assertEquals(4, walk.progressShown());
        assertEquals(4f / 5f, walk.progressFraction(), 0.001f);
        assertEquals(WizardState.Step.DONE, walk.next());
        assertEquals(5, walk.progressTotal());
        assertEquals(5, walk.progressShown());
        assertEquals(1.0f, walk.progressFraction(), 0.001f);

        // PAIRING is goTo()-reachable under DEMO but off the normal UI path:
        // pre-TEST, so impl still counts the full six (4/6).
        WizardState pairing = new WizardState(WizardState.Step.PAIRING.ordinal());
        pairing.setSource(WizardState.Source.DEMO);
        assertEquals(6, pairing.progressTotal());
        assertEquals(4, pairing.progressShown());
        assertEquals(4f / 6f, pairing.progressFraction(), 0.001f);
    }

    @Test public void finishFromEveryStepLandsDoneWithFractionOne() {
        for (WizardState.Step s : WizardState.Step.values()) {
            WizardState w = new WizardState(s.ordinal());
            assertEquals("finish() return from " + s, WizardState.Step.DONE, w.finish());
            assertEquals(WizardState.Step.DONE, w.step());
            assertEquals(WizardState.Step.DONE.ordinal(), w.stepIndex());
            assertEquals(6, w.progressTotal());
            assertEquals(6, w.progressShown());
            assertEquals("fraction after finish from " + s, 1.0f, w.progressFraction(), 0.001f);
            assertFalse(w.canSkip());
            assertFalse(w.canGoBack());
            assertEquals(WizardState.Step.DONE, w.finish()); // idempotent at DONE
            assertEquals(1.0f, w.progressFraction(), 0.001f);

            WizardState demo = new WizardState(s.ordinal());
            demo.setSource(WizardState.Source.DEMO);
            assertEquals(WizardState.Step.DONE, demo.finish());
            assertEquals(WizardState.Step.DONE, demo.step());
            assertEquals("demo total after finish from " + s, 5, demo.progressTotal());
            assertEquals(5, demo.progressShown());
            assertEquals("demo fraction after finish from " + s,
                    1.0f, demo.progressFraction(), 0.001f);
        }
    }

    @Test public void sourceSwitchDemoToCameraResetsTestDone() {
        WizardState w = new WizardState(0);
        w.markTestDone();
        assertTrue(w.testDone());
        w.setSource(WizardState.Source.DEMO);
        assertEquals(WizardState.Source.DEMO, w.source());
        assertTrue(w.testDone()); // DEMO preserves (per impl)
        w.setSource(WizardState.Source.CAMERA);
        assertEquals(WizardState.Source.CAMERA, w.source());
        assertFalse(w.testDone()); // DEMO -> CAMERA resets

        // Re-selecting CAMERA resets again, unconditionally.
        w.markTestDone();
        assertTrue(w.testDone());
        w.setSource(WizardState.Source.CAMERA);
        assertFalse(w.testDone());

        // False stays false across DEMO -> CAMERA.
        WizardState untouched = new WizardState(0);
        untouched.setSource(WizardState.Source.DEMO);
        assertFalse(untouched.testDone());
        untouched.setSource(WizardState.Source.CAMERA);
        assertFalse(untouched.testDone());
    }

    @Test public void sourceSwitchCameraToDemoPreservesTestDonePerImpl() {
        // Impl: setSource(DEMO) branch is empty; only CAMERA clears testDone.
        WizardState w = new WizardState(0);
        w.setSource(WizardState.Source.CAMERA);
        assertEquals(WizardState.Source.CAMERA, w.source());
        assertFalse(w.testDone());
        w.markTestDone();
        assertTrue(w.testDone());
        w.setSource(WizardState.Source.DEMO);
        assertEquals(WizardState.Source.DEMO, w.source());
        assertTrue(w.testDone()); // CAMERA -> DEMO preserves true

        WizardState notDone = new WizardState(0);
        notDone.setSource(WizardState.Source.CAMERA);
        notDone.setSource(WizardState.Source.DEMO);
        assertFalse(notDone.testDone()); // preserves false

        // DEMO -> DEMO preserves; a later CAMERA in the chain still resets.
        w.setSource(WizardState.Source.DEMO);
        assertTrue(w.testDone());
        w.setSource(WizardState.Source.CAMERA);
        assertFalse(w.testDone());
        w.setSource(WizardState.Source.DEMO);
        assertFalse(w.testDone());

        // Null (UNSET) likewise preserves; only explicit CAMERA clears.
        WizardState unset = new WizardState(0);
        unset.markTestDone();
        unset.setSource(null);
        assertEquals(WizardState.Source.UNSET, unset.source());
        assertTrue(unset.testDone());
    }
}
