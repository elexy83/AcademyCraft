package cn.lambdalib2.event.forge;

import cn.lambdalib2.event.Event;

/**
 * Stand-in for Forge 1.12's InputEvent (client): fired on the {@link cn.lambdalib2.event.MinecraftForge#EVENT_BUS}
 * for each keyboard / mouse event, whether a screen is open or not (FMLCommonHandler#fireKeyInput / fireMouseInput).
 * <p>
 * 1.12 handlers read the event from LWJGL2's Keyboard / Mouse (getEventKey, getEventCharacter, getEventButton...);
 * the events carry that data here. GLFW reports the typed characters separately from the keys: a key event has
 * {@code character == 0}, a character event has {@code key == 0}. Posted by KeyboardMixin / MouseMixin.
 */
public class InputEvent extends Event {

    public static class KeyInputEvent extends InputEvent {
        /** Keyboard.getEventKey (GLFW key code), 0 for a typed character. */
        public final int key;
        /** Keyboard.getEventCharacter, 0 for a key event. */
        public final char character;
        /** Keyboard.getEventKeyState (pressed or repeated). */
        public final boolean pressed;

        public KeyInputEvent(int key, char character, boolean pressed) {
            this.key = key;
            this.character = character;
            this.pressed = pressed;
        }
    }

    public static class MouseInputEvent extends InputEvent {
        /** Mouse.getEventButton (0 left, 1 right, 2 middle). */
        public final int button;
        /** Mouse.getEventButtonState */
        public final boolean pressed;
        /** Mouse.getEventDWheel: 120 per notch of a wheel event (button -1), 0 for a button event. */
        public final int dwheel;

        public MouseInputEvent(int button, boolean pressed) {
            this(button, pressed, 0);
        }

        public MouseInputEvent(int button, boolean pressed, int dwheel) {
            this.button = button;
            this.pressed = pressed;
            this.dwheel = dwheel;
        }
    }

}
