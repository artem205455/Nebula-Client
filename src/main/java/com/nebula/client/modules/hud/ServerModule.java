package com.nebula.client.modules.hud;

import com.nebula.client.modules.HudModule;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Fonts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

/** The address of the server being played on. */
public final class ServerModule extends HudModule {

    private String text = "";

    public ServerModule() {
        super("server", "Server", "The address of the current server.", 4, 54);
    }

    @Override
    public void onTick() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) {
            text = "";
            return;
        }
        ServerData data = mc.getCurrentServerData();
        text = data == null || data.serverIP == null ? "Singleplayer" : data.serverIP;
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
        Fonts.text(text, x, y, Colors.DIM, shadow());
    }
}
