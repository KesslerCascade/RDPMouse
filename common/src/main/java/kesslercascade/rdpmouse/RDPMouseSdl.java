package kesslercascade.rdpmouse;

import java.nio.IntBuffer;

import org.lwjgl.sdl.SDL_Rect;
import org.lwjgl.sdl.SDLMouse;
import org.lwjgl.sdl.SDLVideo;
import org.lwjgl.system.MemoryStack;

/**
 * SDL helpers for Minecraft 26.3+, which no longer ships GLFW. Replaces the GLFW cursor calls and the
 * Win32 ClipCursor workaround of the 26.2 version.
 *
 * Assumes Window#handle() is the SDL_Window pointer (checked at runtime via {@link #isValidWindow}).
 */
public final class RDPMouseSdl {
    private RDPMouseSdl() {}

    /** SDL_GetWindowID returns 0 for an invalid window. */
    public static boolean isValidWindow(long window) {
        try {
            return window != 0L && SDLVideo.SDL_GetWindowID(window) != 0;
        } catch (Throwable t) {
            RDPMouse.LOGGER.warn("RDPMouse: SDL window check failed", t);
            return false;
        }
    }

    /** Leaves relative mode (raw input, unusable over RDP) and tracks the absolute cursor position instead. */
    public static void enterAbsoluteMode(long window) {
        SDLMouse.SDL_SetWindowRelativeMouseMode(window, false);
        SDLMouse.SDL_HideCursor();
        confineToWindow(window);
    }

    /** Keeps the cursor inside the window (replaces Win32 ClipCursor, platform independent). */
    public static void confineToWindow(long window) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer w = stack.mallocInt(1);
            IntBuffer h = stack.mallocInt(1);
            SDLVideo.SDL_GetWindowSize(window, w, h);
            SDL_Rect rect = SDL_Rect.malloc(stack);
            rect.set(0, 0, w.get(0), h.get(0));
            SDLVideo.SDL_SetWindowMouseRect(window, rect);
        }
    }

    public static void clearConfinement(long window) {
        SDLVideo.SDL_SetWindowMouseRect(window, null);
    }

    /** Back to vanilla behaviour while the mouse is still grabbed. */
    public static void restoreRelativeMode(long window) {
        clearConfinement(window);
        SDLMouse.SDL_SetWindowRelativeMouseMode(window, true);
    }

    /** Vanilla/SDL may re-enable relative mode (e.g. on focus change); switch it off again. */
    public static void keepAbsolute(long window) {
        if (SDLMouse.SDL_GetWindowRelativeMouseMode(window)) {
            SDLMouse.SDL_SetWindowRelativeMouseMode(window, false);
        }
    }
}
