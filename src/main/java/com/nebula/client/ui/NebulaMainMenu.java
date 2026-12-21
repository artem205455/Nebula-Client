package com.nebula.client.ui;

import com.nebula.client.core.Brand;
import com.nebula.client.core.Client;
import com.nebula.client.core.Keybinds;
import com.nebula.client.rendering.BrandMark;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Fonts;
import com.nebula.client.rendering.Render2D;
import dev.xavier.stein.loader.api.Panel;
import java.util.List;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.gui.GuiSelectWorld;

/**
 * Nebula's main menu. The left side is the product overview; the right side
 * keeps the familiar Minecraft actions in one compact, predictable column.
 * Every button opens a real screen: Singleplayer, Multiplayer, Options and
 * Quit Game are the game's own, Profiles and Client are the client's, and Mods
 * opens the Stein Loader panel where it lists the loaded mods.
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
        int actualWidth = Math.min(BUTTON_WIDTH, Math.max(120, width - (MARGIN * 2)));
        int buttonHeight = height < 360 ? 19 : (height < 460 ? 21 : BUTTON_HEIGHT);
        int gap = height < 360 ? 4 : (height < 460 ? 5 : GAP);
        int x = Math.max(MARGIN, width - actualWidth - MARGIN);
        int count = 7;
        int totalHeight = (count * buttonHeight) + ((count - 1) * gap);
        int y = Math.max(66, height - 12 - totalHeight);
        if (y + totalHeight > height - 12) {
            y = Math.max(42, height - 12 - totalHeight);
        }

        buttons.add(new NebulaButton("SINGLEPLAYER",
                () -> minecraft().displayGuiScreen(new GuiSelectWorld(this)))
                .at(x, y, actualWidth).height(buttonHeight).primary());
        y += buttonHeight + gap;
        buttons.add(new NebulaButton("MULTIPLAYER",
                () -> minecraft().displayGuiScreen(new GuiMultiplayer(this)))
                .at(x, y, actualWidth).height(buttonHeight));
        y += buttonHeight + gap;
        buttons.add(new NebulaButton("PROFILES",
                () -> minecraft().displayGuiScreen(new ProfilesScreen(this)))
                .at(x, y, actualWidth).height(buttonHeight));
        y += buttonHeight + gap;
        buttons.add(new NebulaButton("CLIENT",
                () -> minecraft().displayGuiScreen(new SettingsScreen(this)))
                .at(x, y, actualWidth).height(buttonHeight));
        y += buttonHeight + gap;
        buttons.add(new NebulaButton("OPTIONS",
                () -> minecraft().displayGuiScreen(new GuiOptions(this, minecraft().gameSettings)))
                .at(x, y, actualWidth).height(buttonHeight));
        y += buttonHeight + gap;
        buttons.add(new NebulaButton("MODS",
                () -> Panel.open(this))
                .at(x, y, actualWidth).height(buttonHeight));
        y += buttonHeight + gap;
        buttons.add(new NebulaButton("QUIT GAME",
                () -> minecraft().shutdown())
                .at(x, y, actualWidth).height(buttonHeight));
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        float dt = frameDelta();
        drawBackdrop();

        int brandX = MARGIN;
        int brandY = 22;
        BrandMark.draw(brandX, brandY, 42);
        Fonts.text("NEBULA", brandX + 54, brandY + 5, Colors.TEXT, false);
        Render2D.gradient(brandX + 54, brandY + 19, 48, 2,
                Colors.accent(), Colors.accentStrong());
        Fonts.label("MINECRAFT 1.8.9  /  STEIN", brandX + 54, brandY + 29, Colors.DIM);

        if (width >= 620 && height >= 360) {
            drawOverview(mouseX, mouseY);
        } else {
            Fonts.label("NEBULA CLIENT", MARGIN, height - 24, Colors.DIM);
        }

        for (int i = 0; i < buttons.size(); i++) {
            buttons.get(i).draw(mouseX, mouseY, dt);
        }
    }

    private void drawOverview(int mouseX, int mouseY) {
        int rightEdge = Math.max(190, width - BUTTON_WIDTH - MARGIN - 18);
        int panelX = MARGIN;
        int panelY = 96;
        int panelWidth = Math.max(120, rightEdge - panelX);
        int panelHeight = Math.max(150, height - panelY - 24);

        Render2D.panel(panelX, panelY, panelWidth, panelHeight, 6, Colors.PANEL, Colors.LINE);

        int innerX = panelX + 18;
        int y = panelY + 20;
        Fonts.label("WELCOME BACK", innerX, y, Colors.DIM);
        y += 19;
        Fonts.text("Your Minecraft.", innerX, y, Colors.TEXT, false);
        y += 15;
        Fonts.text("Your Nebula.", innerX, y, Colors.accentSoft(), false);

        y += 30;
        Render2D.rect(innerX, y, Math.max(70, panelWidth - 36), 1, Colors.LINE);
        y += 16;

        Client client = Client.get();
        String profile = client.profiles() == null ? "Default" : client.profiles().getActiveName();
        Fonts.label("ACTIVE PROFILE", innerX, y, Colors.DIM);
        y += 13;
        Fonts.text(Fonts.truncate(profile, Math.max(70, panelWidth - 42)),
                innerX, y, Colors.TEXT, false);

        y += 25;
        Fonts.label("CLIENT MODULES", innerX, y, Colors.DIM);
        y += 13;
        int moduleCount = client.modules() == null ? 0 : client.modules().all().size();
        int enabledCount = 0;
        if (client.modules() != null) {
            for (com.nebula.client.modules.Module module : client.modules().all()) {
                if (module.isEnabled()) enabledCount++;
            }
        }
        Fonts.text(enabledCount + " / " + moduleCount + " enabled",
                innerX, y, Colors.TEXT, false);

        y += 25;
        Fonts.label("CONTROLS", innerX, y, Colors.DIM);
        y += 13;
        Keybinds keys = client.keybinds();
        String clickGui = keys == null ? "?" : keys.clickGuiKeyName();
        String hudEditor = keys == null ? "?" : keys.hudEditorKeyName();
        Fonts.text("Menu  " + clickGui, innerX, y, Colors.TEXT, false);
        y += 12;
        Fonts.text("HUD editor  " + hudEditor, innerX, y, Colors.DIM, false);

        Fonts.label("NEBULA CLIENT  ·  " + Brand.VERSION, innerX,
                panelY + panelHeight - 18, Colors.DIM);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        // The main menu is the root screen and has no parent to return to.
    }
}
