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

    /**
     * Steps shown to the user on this path. Camera path walks all six steps;
     * demo path skips PAIRING, so TEST/DONE count one less. Before a source
     * is chosen the full six are assumed.
     */
    public int progressTotal() {
        return (source == Source.DEMO && step.ordinal() >= Step.TEST.ordinal()) ? 5 : Step.values().length;
    }

    /** 1-based position of the current step within progressTotal(). */
    public int progressShown() {
        int i = step.ordinal() + 1;
        if (source == Source.DEMO && step.ordinal() >= Step.TEST.ordinal()) i--;
        return Math.max(1, Math.min(i, progressTotal()));
    }

    public float progressFraction() {
        return progressTotal() == 0 ? 0f : (float) progressShown() / progressTotal();
    }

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
