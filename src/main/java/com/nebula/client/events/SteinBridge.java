package com.nebula.client.events;

import com.nebula.client.rendering.Animations;
import com.nebula.client.ui.NebulaMainMenu;
import dev.xavier.stein.loader.api.Render;
import dev.xavier.stein.loader.api.event.ChatReceived;
import dev.xavier.stein.loader.api.event.ClientTick;
import dev.xavier.stein.loader.api.event.Events;
import dev.xavier.stein.loader.api.event.HudDraw;
import dev.xavier.stein.loader.api.event.ScreenOpen;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;

/**
 * The only class that listens to Stein Loader directly.
 *
 * <p>It translates the four Loader events the client needs into the client's own
 * events, so nothing else in the codebase imports
 * {@code dev.xavier.stein.loader.api.event}. If the Loader's event contract
 * changes, this file changes alone.</p>
 *
 * <p>The bridge is registered from {@link com.nebula.client.core.Client} after
 * the client is assembled and before the game's first tick: a listener registered
 * earlier would post into a half-built client.</p>
 */
public final class SteinBridge {

    private final EventBus bus;
    private int ticks;

    public SteinBridge(EventBus bus) {
        this.bus = bus;
    }

    public void register() {
        Events.on(ClientTick.End.class, e -> bus.post(new GameTickEvent(++ticks)));

        // Above the game's HUD, before any screen: the same point the old
        // Forge overlay event had, so a ClickGUI still draws over the HUD.
        Events.on(
                HudDraw.Top.class,
                e -> {
                    // One sample per rendered HUD frame, even when F1 hides the
                    // HUD: animations and the frame clock must keep moving.
                    Animations.frame();
                    bus.post(new Render2DEvent(Render.guiWidth(), Render.guiHeight()));
                });

        Events.on(
                ChatReceived.class,
                e -> {
                    if (e.message() == null) {
                        return;
                    }
                    ChatEvent translated = bus.post(new ChatEvent(e.message()));
                    if (translated.getMessage() != e.message()) {
                        e.message(translated.getMessage());
                    }
                });

        // Replaces the vanilla main menu with the client's own. ScreenOpen is
        // cancellable in the Loader, but the screen setter is the value the game
        // goes on to display; it is ignored when it is already ours, so this
        // cannot recurse.
        Events.on(
                ScreenOpen.class,
                e -> {
                    GuiScreen target = e.screen();
                    if (target == null) {
                        return;
                    }
                    if (target.getClass() == GuiMainMenu.class) {
                        e.screen(new NebulaMainMenu());
                    }
                });
    }
}
