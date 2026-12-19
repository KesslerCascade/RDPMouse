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
        // Cursor visibility is deliberately left to vanilla: 26.4 manages it itself (keyboard/mouse input type,
        // custom cursors), and hiding/showing it from here left it invisible in menus.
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

    /** Removes the confinement. LWJGL does not accept null here, so an empty rect (which SDL treats as "none") is used. */
    public static void clearConfinement(long window) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            SDL_Rect empty = SDL_Rect.calloc(stack);
            SDLVideo.SDL_SetWindowMouseRect(window, empty);
        }
    }

    /**
     * Warps the cursor back to the window centre once it has left the central zone (middle half of the window),
     * so the camera can keep turning without the cursor getting stuck at the window edge.
     *
     * @return true if the cursor was warped (the caller must then re-seed its last-position tracking)
     */
    public static boolean recenterIfNeeded(long window, double x, double y) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer w = stack.mallocInt(1);
            IntBuffer h = stack.mallocInt(1);
            SDLVideo.SDL_GetWindowSize(window, w, h);
            float cx = w.get(0) / 2f;
            float cy = h.get(0) / 2f;
            if (Math.abs(x - cx) > w.get(0) * 0.25 || Math.abs(y - cy) > h.get(0) * 0.25) {
                SDLMouse.SDL_WarpMouseInWindow(window, cx, cy);
                return true;
            }
            return false;
        }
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
