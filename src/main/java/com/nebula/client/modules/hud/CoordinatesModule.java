package com.nebula.client.modules.hud;

import com.nebula.client.modules.HudModule;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Fonts;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;

/** The player's position, one decimal place — enough to stand where you stood. */
public final class CoordinatesModule extends HudModule {

    private String text = "";

    public CoordinatesModule() {
        super("coordinates", "Coordinates", "X, Y and Z of the player.", 4, 30);
    }

    @Override
    public void onTick() {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayer player = mc.thePlayer;
        if (player == null) {
            text = "";
            return;
        }
        text = String.format(Locale.ROOT, "X %.1f  Y %.1f  Z %.1f",
                Double.valueOf(player.posX), Double.valueOf(player.posY), Double.valueOf(player.posZ));
    }

    @Override
    public int getWidth() {
        return textWidth(text);
    }

    @Override
    public int getHeight() {
        return textHeight();
    }

    @Override
    public void renderHud(int x, int y) {
        Fonts.text(text, x, y, Colors.TEXT, shadow());
    }
}
