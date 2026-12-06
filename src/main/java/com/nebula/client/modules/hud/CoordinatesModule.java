package com.nebula.client.modules.hud;

import com.nebula.client.modules.HudModule;
import com.nebula.client.modules.setting.Setting;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Fonts;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;

/**
 * The player's position, one decimal place by default — enough to stand where
 * you stood. Which axes are shown, how many decimals they carry and whether
 * the axis letters are spelled out are settings, because a coordinates element
 * that shows only what it happens to show is a wider element than the player
 * asked for.
 */
public final class CoordinatesModule extends HudModule {

    private final Setting.Bool showX = add(new Setting.Bool("x", "Axis X", true));
    private final Setting.Bool showY = add(new Setting.Bool("y", "Axis Y", true));
    private final Setting.Bool showZ = add(new Setting.Bool("z", "Axis Z", true));
    private final Setting.Option decimals =
            add(new Setting.Option("decimals", "Decimals", new String[]{"0", "1", "2"}));
    private final Setting.Bool axes =
            add(new Setting.Bool("axes", "Axis letters", true));

    private String text = "";

    public CoordinatesModule() {
        super("coordinates", "Coordinates", "X, Y and Z of the player.", 8, 40);
    }

    @Override
    public void onTick() {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayer player = mc.thePlayer;
        if (player == null) {
            text = "";
            return;
        }
        int places = decimals.getIndex();
        String pattern = "%." + places + "f";
        StringBuilder row = new StringBuilder();
        append(row, showX.getValue(), "X", pattern, Double.valueOf(player.posX));
        append(row, showY.getValue(), "Y", pattern, Double.valueOf(player.posY));
        append(row, showZ.getValue(), "Z", pattern, Double.valueOf(player.posZ));
        text = row.toString();
    }

    private void append(StringBuilder row, boolean show, String axis, String pattern,
            Double value) {
        if (!show) {
            return;
        }
        if (row.length() > 0) {
            row.append("  ");
        }
        if (axes.getValue()) {
            row.append(axis).append(' ');
        }
        row.append(String.format(Locale.ROOT, pattern, value));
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