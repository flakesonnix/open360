// SPDX-License-Identifier: Apache-2.0
package app.panolite;

/** Pure first-setup wizard state machine. Steps are skippable and resumable. */
public final class WizardState {
    public enum Step { WELCOME, PERMISSIONS, SOURCE, PAIRING, TEST, DONE }

    public enum Source { UNSET, CAMERA, DEMO }

    private Step step;
    private Source source = Source.UNSET;
    private boolean testDone = false;

    public WizardState(int savedStepIndex) {
        Step[] all = Step.values();
        int i = Math.max(0, Math.min(all.length - 1, savedStepIndex));
        this.step = all[i];
    }

    public Step step() { return step; }
    public int stepIndex() { return step.ordinal(); }
    public Source source() { return source; }
    public boolean testDone() { return testDone; }

    public void setSource(Source s) {
        this.source = s == null ? Source.UNSET : s;
        if (s == Source.DEMO) {
            // Switching demo -> camera later resets camera-bound progress.
        }
        if (s == Source.CAMERA) { testDone = false; }
    }

    public void markTestDone() { testDone = true; }

    public boolean canGoBack() { return step != Step.WELCOME && step != Step.DONE; }

    public boolean canSkip() { return step != Step.DONE; }

    public Step next() {
        Step[] all = Step.values();
        int i = Math.min(all.length - 1, step.ordinal() + 1);
        step = all[i];
        return step;
    }

    public Step back() {
        int i = Math.max(0, step.ordinal() - 1);
        step = Step.values()[i];
        return step;
    }

    /** Jump to a step (e.g. SOURCE -> PAIRING or TEST). */
    public Step goTo(Step target) {
        if (target != null) step = target;
        return step;
    }

    /** Skip whole wizard: jump to DONE (caller persists onboarded). */
    public Step finish() {
        step = Step.DONE;
        return step;
    }
}
