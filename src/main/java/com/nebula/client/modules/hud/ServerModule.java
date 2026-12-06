package com.nebula.client.modules.hud;

import com.nebula.client.modules.HudModule;
import com.nebula.client.modules.setting.Setting;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Fonts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

/**
 * The server being played on, by the name the player knows it by or by the
 * address it answers on — their choice, and singleplayer is named as
 * singleplayer rather than left blank.
 */
public final class ServerModule extends HudModule {

    private final Setting.Option show =
            add(new Setting.Option("show", "Show",
                    new String[]{"Address", "Name", "Both"}));

    private String text = "";

    public ServerModule() {
        super("server", "Server", "The address of the current server.", 16, 108);
    }

    @Override
    public void onTick() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null) {
            text = "";
            return;
        }
        ServerData data = mc.getCurrentServerData();
        if (data == null) {
            text = "Singleplayer";
            return;
        }
        String address = data.serverIP == null ? "Singleplayer" : data.serverIP;
        String name = data.serverName == null || data.serverName.isEmpty() ? address
                : data.serverName;
        if (show.getIndex() == 1) {
            text = name;
        } else if (show.getIndex() == 2 && !address.equals(name)) {
            text = name + "  " + address;
        } else {
            text = address;
        }
    }

    @Override
    public int getWidth() {
        return HudText.width("SERVER", text);
    }

    @Override
    public int getHeight() {
        return 14;
    }

    @Override
    public void renderHud(int x, int y) {
        HudText.draw("SERVER", text, x, y, shadow());
    }
}