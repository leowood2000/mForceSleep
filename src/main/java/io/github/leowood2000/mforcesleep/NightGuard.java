package io.github.leowood2000.mforcesleep;

/** PowerKeeper 4.2.00, accessed only on the phone sleep handler thread. */
final class NightGuard {
    static final int ENTER_NIGHT = 6;
    static final int CLOCK_REASON = 1 << 20;
    private static final int ASLEEP = 3;

    // Keep the live slot, not a copy. On wake PowerKeeper marks it awake (4)
    // before advancing to the next slot. Only ENTER_NIGHT resets the slots.
    private final int[] states;
    private final int slot;

    NightGuard(int[] states, int slot) {
        this.states = states;
        this.slot = slot;
    }

    boolean skip(int what, int reason, boolean manual) {
        return what == ENTER_NIGHT && reason == CLOCK_REASON && !manual
                && states[slot] == ASLEEP;
    }
}
