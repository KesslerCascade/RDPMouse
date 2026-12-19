package kesslercascade.rdpmouse.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(MouseHandler.class)
public interface MouseHandlerAccess {
    @Accessor("xpos") double rdpmouse$getXpos();
    @Accessor("ypos") double rdpmouse$getYpos();

    @Invoker("onMove")
    void rdpmouse$invokeOnMove(long window, double x, double y, double deltaX, double deltaY);
}
