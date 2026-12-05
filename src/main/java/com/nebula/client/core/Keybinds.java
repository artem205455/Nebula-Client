package com.nebula.client.core;

import com.nebula.client.hud.HudEditorScreen;
import com.nebula.client.ui.NebulaMenuScreen;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import org.lwjgl.input.Keyboard;

/**
 * The two global key binds.
 *
 * <p>They are real {@link KeyBinding}s, registered with Forge, so they appear in
 * Options → Controls → Nebula and rebinding them works the way every other key in
 * the game does. The state is polled rather than read from {@code isPressed()}:
 * polling gives an exact press/release edge, which is what "hold to edit the HUD"
 * needs.</p>
 *
 * <p>A screen owns the keyboard while it is open: no bind fires, but every key
 * still down is remembered as held. Without that, closing the menu with the key
 * that opened it would leave the key counted as a fresh press on the next tick,
 * and the menu would reopen behind itself.</p>
 */
public final class Keybinds {

    public static final String CATEGORY = "Nebula";

    private final Set<Integer> held = new HashSet<Integer>();

    private KeyBinding openClickGui;
    private KeyBinding openHudEditor;

    public void register() {
        openClickGui = new KeyBinding("Open Nebula menu", Keyboard.KEY_RSHIFT, CATEGORY);
        openHudEditor = new KeyBinding("Edit HUD", Keyboard.KEY_RCONTROL, CATEGORY);
        ClientRegistry.registerKeyBinding(openClickGui);
        ClientRegistry.registerKeyBinding(openHudEditor);
    }

    public void poll() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.currentScreen != null) {
            synchronise(openClickGui);
            synchronise(openHudEditor);
            return;
        }
        if (pressed(openClickGui)) {
            // Right Shift opens the compact menu, not the module list: the menu
            // is the one place with both ways in.
            mc.displayGuiScreen(new NebulaMenuScreen());
        }
        if (pressed(openHudEditor)) {
            mc.displayGuiScreen(new HudEditorScreen());
        }
    }

    /** Records the key's real state while a screen owns the keyboard. */
    private void synchronise(KeyBinding binding) {
        if (binding == null) {
            return;
        }
        int code = binding.getKeyCode();
        if (code <= 0 || code >= Keyboard.KEYBOARD_SIZE) {
            return;
        }
        Integer key = Integer.valueOf(code);
        if (Keyboard.isKeyDown(code)) {
            held.add(key);
        } else {
            held.remove(key);
        }
    }

    private boolean pressed(KeyBinding binding) {
        if (binding == null) {
            return false;
        }
        int code = binding.getKeyCode();
        if (code <= 0 || code >= Keyboard.KEYBOARD_SIZE) {
            return false;
        }
        Integer key = Integer.valueOf(code);
        boolean down = Keyboard.isKeyDown(code);
        if (down && held.add(key)) {
            return true;
        }
        if (!down) {
            held.remove(key);
        }
        return false;
    }

    public String clickGuiKeyName() {
        return openClickGui == null ? "" : Keyboard.getKeyName(openClickGui.getKeyCode());
    }

    /** The code the player bound to the menu; RSHIFT until it is rebound. */
    public int clickGuiKeyCode() {
        return openClickGui == null ? Keyboard.KEY_RSHIFT : openClickGui.getKeyCode();
    }

    public String hudEditorKeyName() {
        return openHudEditor == null ? "" : Keyboard.getKeyName(openHudEditor.getKeyCode());
    }
}
