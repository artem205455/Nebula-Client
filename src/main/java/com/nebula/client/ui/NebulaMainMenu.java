package com.nebula.client.ui;

import com.nebula.client.core.Brand;
import com.nebula.client.core.Client;
import com.nebula.client.core.Keybinds;
import com.nebula.client.rendering.BrandMark;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Fonts;
import com.nebula.client.rendering.Render2D;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.gui.GuiSelectWorld;
import net.minecraftforge.fml.client.GuiModList;

/**
 * The client's main menu: the installer's window, with the game's own actions.
 *
 * <p>Layout follows the installer rather than vanilla Minecraft. The mark and the
 * wordmark sit top left, the product version under a short accent rule, and the
 * one thing you came to do is the single accent button in a right-aligned stack
 * at the bottom — the same place an installer puts "Next" and the same place
 * this client puts "Singleplayer".</p>
 *
 * <p>Every action that worked on the vanilla menu still works: worlds, servers,
 * options, the mod list, and quitting.</p>
 */
public final class NebulaMainMenu extends UiScreen {

    private static final int BUTTON_WIDTH = 172;
    private static final int BUTTON_HEIGHT = 24;
    private static final int GAP = 6;
    private static final int MARGIN = 26;

    public NebulaMainMenu() {
        super(null);
    }

    @Override
    protected void build(List<NebulaButton> buttons) {
        int x = width - BUTTON_WIDTH - MARGIN;
        int count = 7;
        int y = height - MARGIN - ((count * BUTTON_HEIGHT) + ((count - 1) * GAP));

        buttons.add(new NebulaButton("SINGLEPLAYER",
                () -> minecraft().displayGuiScreen(new GuiSelectWorld(this)))
                .at(x, y, BUTTON_WIDTH).height(BUTTON_HEIGHT).primary());
        y += BUTTON_HEIGHT + GAP;
        buttons.add(new NebulaButton("MULTIPLAYER",
                () -> minecraft().displayGuiScreen(new GuiMultiplayer(this)))
                .at(x, y, BUTTON_WIDTH).height(BUTTON_HEIGHT));
        y += BUTTON_HEIGHT + GAP;
        buttons.add(new NebulaButton("PROFILES",
                () -> minecraft().displayGuiScreen(new ProfilesScreen(this)))
                .at(x, y, BUTTON_WIDTH).height(BUTTON_HEIGHT));
        y += BUTTON_HEIGHT + GAP;
        buttons.add(new NebulaButton("CLIENT",
                () -> minecraft().displayGuiScreen(new SettingsScreen(this)))
                .at(x, y, BUTTON_WIDTH).height(BUTTON_HEIGHT));
        y += BUTTON_HEIGHT + GAP;
        buttons.add(new NebulaButton("OPTIONS",
                () -> minecraft().displayGuiScreen(new GuiOptions(this, minecraft().gameSettings)))
                .at(x, y, BUTTON_WIDTH).height(BUTTON_HEIGHT));
        y += BUTTON_HEIGHT + GAP;
        buttons.add(new NebulaButton("MODS",
                () -> minecraft().displayGuiScreen(new GuiModList(this)))
                .at(x, y, BUTTON_WIDTH).height(BUTTON_HEIGHT));
        y += BUTTON_HEIGHT + GAP;
        buttons.add(new NebulaButton("QUIT GAME",
                () -> minecraft().shutdown())
                .at(x, y, BUTTON_WIDTH).height(BUTTON_HEIGHT));
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        float dt = frameDelta();
        drawBackdrop();

        int brandX = MARGIN;
        int brandY = MARGIN + 4;
        BrandMark.draw(brandX, brandY, 44);
        Fonts.text(Fonts.uppercase(Brand.SHORT_NAME), brandX + 56, brandY + 9, Colors.TEXT, false);
        Render2D.rect(brandX + 56, brandY + 22, 30, 1, Colors.accent());
        Fonts.text(Brand.VERSION + "  ·  MINECRAFT " + Brand.MINECRAFT_VERSION,
                brandX + 56, brandY + 29, Colors.DIM, false);

        drawStatus();

        for (int i = 0; i < buttons.size(); i++) {
            buttons.get(i).draw(mouseX, mouseY, dt);
        }
    }

    private void drawStatus() {
        if (Client.get().profiles() == null || Client.get().keybinds() == null) {
            return;
        }
        Keybinds keybinds = Client.get().keybinds();
        Fonts.label("PROFILE", MARGIN, height - 58, Colors.DIM);
        Fonts.text(Client.get().profiles().getActiveName(), MARGIN, height - 46,
                Colors.TEXT, false);
        Fonts.label("CLICKGUI " + keybinds.clickGuiKeyName()
                + "   ·   HUD EDITOR " + keybinds.hudEditorKeyName(),
                MARGIN, height - 30, Colors.DIM);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        // The main menu never closes on Esc: there is nowhere to go back to.
    }
}
