package kesslercascade.rdpmouse;

public final class RDPMouseState {
    private RDPMouseState() {}

    public static final double UNSET = Double.MIN_VALUE;

    /** RDP Mode switched on by the user (toggle key). */
    public static volatile boolean enabled = false;
    /** Absolute-cursor mode is currently applied to the SDL window (enabled and mouse grabbed). */
    public static volatile boolean applied = false;
    /** Set when the SDL sanity check fails; the mod then stays inactive. */
    public static volatile boolean broken = false;
    /** True while the mod itself calls onMove (keyboard pan), so the mixin wrapper does not interfere. */
    public static volatile boolean bypass = false;

    public static volatile double lastX = UNSET;
    public static volatile double lastY = UNSET;

    /** Camera pan deltas from the keyboard pan keys, injected as a synthetic mouse movement each tick. */
    public static volatile double panDX = 0;
    public static volatile double panDY = 0;

    public static boolean active() {
        return enabled && applied && !broken;
    }

    public static void reset() {
        lastX = UNSET;
        lastY = UNSET;
    }
}
