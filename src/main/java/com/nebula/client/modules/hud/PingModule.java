package com.nebula.client.modules.hud;

import com.nebula.client.modules.HudModule;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Fonts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.player.EntityPlayer;

/** Round-trip time reported by the server, zero in singleplayer. */
public final class PingModule extends HudModule {

    private String text = "";

    public PingModule() {
        super("ping", "Ping", "Round-trip time to the server.", 4, 42);
    }

    @Override
    public void onTick() {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayer player = mc.thePlayer;
        NetHandlerPlayClient connection = mc.getNetHandler();
        if (player == null || connection == null) {
            text = "";
            return;
        }
        NetworkPlayerInfo info = connection.getPlayerInfo(player.getUniqueID());
        int ping = info == null ? 0 : info.getResponseTime();
        text = ping + " ms";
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
