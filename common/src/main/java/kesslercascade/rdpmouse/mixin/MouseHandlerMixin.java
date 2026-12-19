package kesslercascade.rdpmouse.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import kesslercascade.rdpmouse.RDPMouseSdl;
import kesslercascade.rdpmouse.RDPMouseState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Wraps MouseHandler#onMove(long, x, y, deltaX, deltaY). In RDP mode the deltas are computed from the absolute
 * cursor positions instead of the relative-mode values (unreliable over RDP); jumps of at least a sixth of the
 * window height are dropped, as in the 26.2 version. No @Shadow on private fields is needed.
 */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {

    @WrapMethod(method = "onMove")
    private void rdpmouse$onMove(long window, double x, double y, double deltaX, double deltaY,
                                 Operation<Void> original) {
        if (!RDPMouseState.active() || RDPMouseState.bypass) {
            original.call(window, x, y, deltaX, deltaY);
            return;
        }
        double dx = 0, dy = 0;
        if (RDPMouseState.lastX != RDPMouseState.UNSET) {
            dx = x - RDPMouseState.lastX;
            dy = y - RDPMouseState.lastY;
            double limit = Minecraft.getInstance().getWindow().getHeight() / 6.0;
            if (Math.abs(dx) >= limit || Math.abs(dy) >= limit) {
                dx = 0;
                dy = 0;
            }
        }
        RDPMouseState.lastX = x;
        RDPMouseState.lastY = y;
        original.call(window, x, y, dx, dy);
        // Keep the cursor away from the window edge (ASSUMPTION: x/y are SDL window coordinates).
        if (RDPMouseSdl.recenterIfNeeded(window, x, y)) {
            RDPMouseState.reset();
        }
    }
}
