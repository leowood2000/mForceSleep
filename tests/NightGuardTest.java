package io.github.leowood2000.mforcesleep;

public class NightGuardTest {
    public static void main(String[] args) {
        int[] states = {3, 0, 0};
        NightGuard guard = new NightGuard(states, 0);
        // 22:00 manual sleep, 23:00 scheduled enter_night (and a retry).
        assert guard.skip(6, 1048576, false);
        assert guard.skip(6, 1048576, false);
        assert !guard.skip(6, 1048576, true);  // module's own initialization
        assert !guard.skip(6, 16777216, false); // controller startup
        for (int what : new int[]{-8, -7, -6, -5, -4, 7, 8, 9, 11, 12})
            assert !guard.skip(what, 1048576, false);

        // Wake before 23:00, then sleep automatically in a different slot.
        states[0] = 4;
        assert !guard.skip(6, 1048576, false);
        states[1] = 3;
        assert !guard.skip(6, 1048576, false);
        NightGuard next = new NightGuard(states, 1);
        assert next.skip(6, 1048576, false);
        for (int state : new int[]{0, 1, 2, 4}) {
            states[1] = state;
            assert !next.skip(6, 1048576, false);
        }
        System.out.println("NightGuardTest OK");
    }
}
