package com.nebula.client.events;

import com.nebula.client.ui.NebulaMainMenu;
import com.nebula.client.rendering.Animations;
import com.nebula.client.rendering.Render2D;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * The only class that listens to Forge directly.
 *
 * <p>It translates the four Forge events the client needs into the client's own
 * events, so nothing else in the codebase imports
 * {@code net.minecraftforge.fml.common.eventhandler}. If Forge ever changes, this
 * file changes alone.</p>
 */
public final class ForgeBridge {

    private final EventBus bus;
    private final Minecraft mc = Minecraft.getMinecraft();
    private int ticks;

    public ForgeBridge(EventBus bus) {
        this.bus = bus;
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        bus.post(new GameTickEvent(++ticks));
    }

    @SubscribeEvent
    public void onOverlay(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.ALL) {
            return;
        }
        // The scaled size comes from Render2D's own cache: a fresh
        // ScaledResolution every frame was an object per frame for a number
        // that only changes when the window does.
        // Sample exactly once for every rendered overlay frame, even when F1
        // hides the HUD or the HUD renderer elects to skip drawing.
        Animations.frame();
        bus.post(new Render2DEvent(Render2D.scaledWidth(), Render2D.scaledHeight()));
    }

    @SubscribeEvent
    public void onChatReceived(ClientChatReceivedEvent event) {
        if (event.message == null) {
            return;
        }
        ChatEvent translated = bus.post(new ChatEvent(event.message));
        if (translated.getMessage() != event.message) {
            event.message = translated.getMessage();
        }
    }

    /**
     * Replaces the vanilla main menu with the client's own. The event's field is
     * the value the game goes on to display, and the replacement is ignored when
     * it is already ours, so this cannot recurse.
     */
    @SubscribeEvent
    public void onGuiOpen(GuiOpenEvent event) {
        GuiScreen target = event.gui;
        if (target == null) {
            return;
        }
        if (target.getClass() == GuiMainMenu.class) {
            event.gui = new NebulaMainMenu();
        }
    }
}
