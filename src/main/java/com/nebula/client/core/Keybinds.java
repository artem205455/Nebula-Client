package com.nebula.client.core;

import com.nebula.client.clickgui.ClickGuiScreen;
import com.nebula.client.hud.HudEditorScreen;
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
 * Options → Controls → Nebula and rebinding them works the way every other key
 * in the game does. The state is polled rather than read from
 * {@code isPressed()}: polling gives an exact press/release edge, which is what
 * "hold to edit the HUD" needs.</p>
 */
public final class Keybinds {

    public static final String CATEGORY = "Nebula";

    private final Set<Integer> held = new HashSet<Integer>();

    private KeyBinding openClickGui;
    private KeyBinding openHudEditor;

    public void register() {
        openClickGui = new KeyBinding("Open ClickGUI", Keyboard.KEY_RSHIFT, CATEGORY);
        openHudEditor = new KeyBinding("Edit HUD", Keyboard.KEY_RCONTROL, CATEGORY);
        ClientRegistry.registerKeyBinding(openClickGui);
        ClientRegistry.registerKeyBinding(openHudEditor);
    }

    public void poll() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.currentScreen != null) {
            held.clear();
            return;
        }
        if (pressed(openClickGui)) {
            mc.displayGuiScreen(new ClickGuiScreen());
        }
        if (pressed(openHudEditor)) {
            mc.displayGuiScreen(new HudEditorScreen());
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

    /** The code the player bound to the ClickGUI; RSHIFT until it is rebound. */
    public int clickGuiKeyCode() {
        return openClickGui == null ? Keyboard.KEY_RSHIFT : openClickGui.getKeyCode();
    }

    public String hudEditorKeyName() {
        return openHudEditor == null ? "" : Keyboard.getKeyName(openHudEditor.getKeyCode());
    }
}
