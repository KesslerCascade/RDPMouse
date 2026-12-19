package kesslercascade.rdpmouse;

import com.mojang.blaze3d.platform.InputConstants;
import kesslercascade.rdpmouse.mixin.MouseHandlerAccess;
import net.minecraft.client.InputType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Client tick logic. Instead of mixins on grabMouse/releaseMouse, a per-tick state machine checks whether the
 * mouse is grabbed and applies/removes the SDL absolute-cursor mode idempotently.
 */
public final class RDPMouseClient {

    public static final RDPMouseClient INSTANCE = new RDPMouseClient();

    public static final KeyMapping.Category RDPMOUSE_CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath("rdpmouse", "category"));

    public static final KeyMapping TOGGLE_KEY = new KeyMapping("key.rdpmouse.toggle", InputConstants.KEY_F8, RDPMOUSE_CATEGORY);
    public static final KeyMapping FREE_MOUSE_KEY = new KeyMapping("key.rdpmouse.freemouse", InputConstants.KEY_LALT, RDPMOUSE_CATEGORY);
    public static final KeyMapping PAN_LEFT = new KeyMapping("key.rdpmouse.pan_left", InputConstants.KEY_LEFT, RDPMOUSE_CATEGORY);
    public static final KeyMapping PAN_RIGHT = new KeyMapping("key.rdpmouse.pan_right", InputConstants.KEY_RIGHT, RDPMOUSE_CATEGORY);
    public static final KeyMapping PAN_UP = new KeyMapping("key.rdpmouse.pan_up", InputConstants.KEY_UP, RDPMOUSE_CATEGORY);
    public static final KeyMapping PAN_DOWN = new KeyMapping("key.rdpmouse.pan_down", InputConstants.KEY_DOWN, RDPMOUSE_CATEGORY);

    private boolean wasFreeMouse = false;
    private boolean releasedForFree = false;
    private boolean sdlChecked = false;
    private int panLeftTicks, panRightTicks, panUpTicks, panDownTicks;

    private RDPMouseClient() {}

    private static double panSpeed(int ticks) {
        return Math.min(2.0 + ticks * 0.5, 25.0);
    }

    public void onClientTick(Minecraft mc) {
        long window = mc.getWindow().handle();

        // One-time sanity check: Window#handle() must be a valid SDL window
        if (!sdlChecked) {
            sdlChecked = true;
            if (!RDPMouseSdl.isValidWindow(window)) {
                RDPMouseState.broken = true;
                RDPMouse.LOGGER.error("RDPMouse: window handle is not a valid SDL window; mod disabled");
            }
        }
        if (RDPMouseState.broken) return;

        while (TOGGLE_KEY.consumeClick()) {
            RDPMouseState.enabled = !RDPMouseState.enabled;
            RDPMouseState.reset();
            if (mc.player != null) {
                String key = RDPMouseState.enabled ? "rdpmouse.status.on" : "rdpmouse.status.off";
                mc.player.sendOverlayMessage(Component.translatable(key));
            }
        }

        // Free mouse (hold to release the grab)
        boolean holdingFree = FREE_MOUSE_KEY.isDown();
        if (holdingFree && !wasFreeMouse) {
            if (mc.mouseHandler.isMouseGrabbed()) {
                mc.mouseHandler.releaseMouse();
                releasedForFree = true;
            }
        } else if (!holdingFree && wasFreeMouse && releasedForFree) {
            mc.mouseHandler.grabMouse();
            releasedForFree = false;
        }
        wasFreeMouse = holdingFree;

        syncAbsoluteMode(mc, window);
        tickPan(mc, window);
    }

    /** Applies the absolute mode while enabled and the mouse is grabbed. */
    private void syncAbsoluteMode(Minecraft mc, long window) {
        boolean grabbed = mc.mouseHandler.isMouseGrabbed();
        boolean want = RDPMouseState.enabled && grabbed;

        if (want && !RDPMouseState.applied) {
            RDPMouseSdl.enterAbsoluteMode(window);
            RDPMouseState.reset();
            RDPMouseState.applied = true;
            hideCursorViaVanilla(mc);
        } else if (want) {
            RDPMouseSdl.keepAbsolute(window);
            RDPMouseSdl.confineToWindow(window); // window size may change
            if (mc.getLastInputType().isMouse()) { // a click switches vanilla back to "mouse"; hide again
                hideCursorViaVanilla(mc);
            }
        } else if (!want && RDPMouseState.applied) {
            if (grabbed) {
                RDPMouseSdl.restoreRelativeMode(window); // toggled off, mouse stays grabbed
            } else {
                RDPMouseSdl.clearConfinement(window);    // vanilla already released the mouse
            }
            RDPMouseState.reset();
            RDPMouseState.applied = false;
            mc.setLastInputType(InputType.MOUSE); // vanilla shows the cursor again
        }
    }

    /**
     * Hides the cursor through vanilla's own input-type handling (keyboard input type = cursor hidden) instead of
     * calling SDL_HideCursor directly, so vanilla's cursor state stays consistent and it can show it again itself.
     */
    private static void hideCursorViaVanilla(Minecraft mc) {
        mc.setLastInputType(InputType.KEYBOARD_ARROW);
    }

    /** Arrow keys -> synthetic mouse movement through onMove (bypassed by the mixin wrapper). */
    private void tickPan(Minecraft mc, long window) {
        double sens = mc.options.sensitivity().get();
        double d = sens * 0.6 + 0.2;
        double factor = d * d * d * 8.0; // vanilla sensitivity formula

        if (PAN_LEFT.isDown())  RDPMouseState.panDX -= panSpeed(panLeftTicks++)  * 2.5 / factor; else panLeftTicks = 0;
        if (PAN_RIGHT.isDown()) RDPMouseState.panDX += panSpeed(panRightTicks++) * 2.5 / factor; else panRightTicks = 0;
        if (PAN_UP.isDown())    RDPMouseState.panDY -= panSpeed(panUpTicks++)    * 2.5 / factor; else panUpTicks = 0;
        if (PAN_DOWN.isDown())  RDPMouseState.panDY += panSpeed(panDownTicks++)  * 2.5 / factor; else panDownTicks = 0;

        double px = RDPMouseState.panDX, py = RDPMouseState.panDY;
        if (px == 0 && py == 0) return;
        RDPMouseState.panDX = 0;
        RDPMouseState.panDY = 0;
        if (!mc.mouseHandler.isMouseGrabbed()) return;

        MouseHandlerAccess access = (MouseHandlerAccess) mc.mouseHandler;
        RDPMouseState.bypass = true;
        try {
            access.rdpmouse$invokeOnMove(window, access.rdpmouse$getXpos() + px, access.rdpmouse$getYpos() + py, px, py);
        } finally {
            RDPMouseState.bypass = false;
        }
    }
}
