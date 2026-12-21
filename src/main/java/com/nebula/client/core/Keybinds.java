package com.nebula.client.core;

import com.nebula.client.hud.HudEditorScreen;
import com.nebula.client.ui.NebulaMenuScreen;
import dev.xavier.stein.loader.api.Keys;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import org.lwjgl.input.Keyboard;

/**
 * The two global key binds.
 *
 * <p>They are real controls on the game's Controls screen, registered through
 * Stein's {@link Keys#bind} with the names and category from
 * {@code assets/nebula/lang/en_US.lang}. The Loader adds them to options.txt
 * after the game has read it and saves the player's choice there, so rebinding
 * them works the way every other key in the game does. The Loader requires the
 * registration after {@code GameStarted}; registering earlier would let the next
 * save overwrite the player's choice with the default.</p>
 *
 * <p>The key state is polled rather than read from a click counter: polling
 * gives an exact press/release edge, which is what "hold to edit the HUD"
 * needs. A screen owns the keyboard while it is open: no bind fires, but every
 * key still down is remembered as held. Without that, closing the menu with the
 * key that opened it would leave the key counted as a fresh press on the next
 * tick, and the menu would reopen behind itself.</p>
 */
public final class Keybinds {

    public static final String CATEGORY = "key.categories.nebula";

    private static final String OPEN_MENU_NAME = "key.nebula.menu";
    private static final String OPEN_HUD_NAME = "key.nebula.hud";

    private final Set<Integer> held = new HashSet<Integer>();

    private Keys.Binding openClickGui;
    private Keys.Binding openHudEditor;

    public void register() {
        if (openClickGui != null) {
            return;
        }
        openClickGui = Keys.bind(OPEN_MENU_NAME, Keys.KEY_RSHIFT, CATEGORY);
        openHudEditor = Keys.bind(OPEN_HUD_NAME, Keys.KEY_RCONTROL, CATEGORY);
    }

    public void poll() {
        Minecraft mc = Minecraft.getMinecraft();
        if (openClickGui == null || openHudEditor == null) {
            return;
        }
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
    private void synchronise(Keys.Binding binding) {
        int code = binding.key();
        if (code <= 0) {
            return;
        }
        Integer key = Integer.valueOf(code);
        if (binding.isDown()) {
            held.add(key);
        } else {
            held.remove(key);
        }
    }

    private boolean pressed(Keys.Binding binding) {
        int code = binding.key();
        if (code <= 0) {
            return false;
        }
        Integer key = Integer.valueOf(code);
        boolean down = binding.isDown();
        if (down && held.add(key)) {
            return true;
        }
        if (!down) {
            held.remove(key);
        }
        return false;
    }

    public String clickGuiKeyName() {
        return openClickGui == null ? "" : nameOf(openClickGui.key());
    }

    /** The code the player bound to the menu; RSHIFT until it is rebound. */
    public int clickGuiKeyCode() {
        return openClickGui == null ? Keys.KEY_RSHIFT : openClickGui.key();
    }

    public String hudEditorKeyName() {
        return openHudEditor == null ? "" : nameOf(openHudEditor.key());
    }

    public int hudEditorKeyCode() {
        return openHudEditor == null ? Keys.KEY_RCONTROL : openHudEditor.key();
    }

    private static String nameOf(int code) {
        if (code <= 0) {
            return "";
        }
        String name = Keyboard.getKeyName(code);
        return name == null ? "" : name;
    }
}
