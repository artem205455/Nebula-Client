package com.nebula.client.rendering;

import java.util.HashMap;
import java.util.Map;

/**
 * The marks the client draws: the ClickGUI's categories and cards, the small
 * menu's buttons and the HUD's own icons.
 *
 * <p>Each icon is an 8 × 8 bitmap written as text, so it is reviewable in a diff
 * and needs no texture file: Minecraft 1.8.9 can draw a texture, but a mod that
 * ships nine PNGs for nine icons is nine files to keep in step with the cards.
 * One pixel of the bitmap is one GUI pixel; at the card's 12 px the icon is
 * scaled by repeating each pixel, which keeps it crisp instead of blurred.</p>
 *
 * <p>The bitmap is parsed once per icon, not once per frame: an icon drawn in
 * every frame used to walk seven strings and their characters to find the same
 * pixels again.</p>
 */
public final class Glyphs {

    public static final int SIZE = 8;

    private static final Map<String, int[]> ICONS = new HashMap<String, int[]>();

    static {
        put("all", new String[]{
            "########", "#......#", "#..##..#", "#......#",
            "#......#", "#..##..#", "#......#", "########"});
        put("hud", new String[]{
            "########", "#......#", "#......#", "########",
            "#......#", "#......#", "#......#", "########"});
        put("visual", new String[]{
            "........", "..####..", ".#....#.", "#..##..#",
            "#..##..#", ".#....#.", "..####..", "........"});
        put("utility", new String[]{
            "......##", ".....##.", "....##..", "...##...",
            "..##....", ".##.....", "##......", "........"});
        put("performance", new String[]{
            "...##...", "..#..#..", ".#....#.", "#..##..#",
            "#..##..#", "#......#", ".#....#.", "..####.."});
        put("wave", new String[]{
            "........", "..##....", ".#..##..", "#....##.",
            "#.....##", "........", "........", "........"});
        put("monitor", new String[]{
            "########", "#......#", "#..##..#", "#......#",
            "########", "...#....", "..###...", "........"});
        put("crosshair", new String[]{
            "........", "...##...", "...##...", ".######.",
            ".######.", "...##...", "...##...", "........"});
        put("signal", new String[]{
            "#.......", "#.......", "##......", "##......",
            "###.....", "###.....", "####....", "####...."});
        put("server", new String[]{
            "########", "#.#.#..#", "########", "#......#",
            "########", "#......#", "########", "........"});
        put("clock", new String[]{
            "..####..", ".#....#.", "#...#..#", "#...#..#",
            "#...####", ".#....#.", "..####..", "........"});
        put("chip", new String[]{
            "..#..#..", "########", "#.#..#.#", "#......#",
            "#.#..#.#", "########", "..#..#..", "........"});
        put("keyboard", new String[]{
            "########", "#.#.#..#", "#......#", "#.##.#.#",
            "#......#", "#.#..#.#", "########", "........"});
        put("magnifier", new String[]{
            "..####..", ".#....#.", "#......#", "#......#",
            ".#....#.", "..####..", "....##..", "......##"});
        put("mouse", new String[]{
            "..####..", ".#....#.", "#..#...#", "#..#...#",
            ".#....#.", "..####..", "........", "........"});
        put("bolt", new String[]{
            ".....#..", "....##..", "...##...", "..####..",
            "....##..", "...##...", "..#.....", "........"});
        put("key", new String[]{
            "........", "..####..", ".#....#.", ".#....#.",
            ".#....#.", "..####..", "........", "........"});
        put("gear", new String[]{
            "..#..#..", ".######.", "#.#..#.#", "#......#",
            "#.#..#.#", ".######.", "..#..#..", "........"});
        put("pencil", new String[]{
            ".....##.", "....###.", "...###..", "..###...",
            ".###....", "###.....", "##......", "#......."});
        put("modules", new String[]{
            "########", "#......#", "#.####.#", "#......#",
            "#.####.#", "#......#", "#.####.#", "########"});
        put("dot", new String[]{
            "........", "........", "..####..", ".######.",
            ".######.", "..####..", "........", "........"});
        put("bookmark", new String[]{
            ".######.", ".#....#.", ".#....#.", ".#....#.",
            ".#....#.", ".#.##.#.", ".#.##.#.", "..####.."});
        put("user", new String[]{
            "..####..", ".#....#.", ".#....#.", ".#....#.",
            "..####..", "........", "..####..", ".#....#."});
        put("shirt", new String[]{
            "..#..#..", ".#....#.", ".######.", ".#....#.",
            ".#....#.", ".#....#.", ".#....#.", ".######."});
        put("search", new String[]{
            ".####...", "#....#..", "#....#..", ".####...",
            ".....##.", "......#.", "........", "........"});
        put("sword", new String[]{
            "......##", ".....##.", "....##..", "..##....",
            "..##....", ".##.....", "#.......", "##......"});
        put("boot", new String[]{
            "###.....", "###.....", "#..#....", "#..#....",
            "#..###..", "#......#", ".#####..", ".######."});
        put("world", new String[]{
            ".######.", ".#....#.", ".#.##.#.", ".#....#.",
            ".#.##.#.", ".#....#.", ".######.", "..####.."});
        put("hamburger", new String[]{
            ".#.###..", "#.###.#.", "#.#.#...", "#.#..###",
            "#...#.#.", "#.###.#.", "#..#...#", ".###...."});
        put("speed", new String[]{
            "........", "..##....", ".###....", ".##.....",
            "##......", ".##.....", ".###....", "..##...."});
        put("block", new String[]{
            ".#....#.", ".#.##.#.", ".#....#.", ".#.##.#.",
            ".#....#.", ".#.##.#.", ".#....#.", ".######."});
        put("star", new String[]{
            "...#....", "...#....", "#..#..#", ".#.#.#..",
            "..###...", ".#####..", "#..#..#.", "........"});
        put("eye", new String[]{
            "........", "..####..", ".#....#.", "#..##..#",
            "#..##..#", "#..##..#", ".#....#.", "..####.."});
    }

    private Glyphs() {
    }

    /** Stores an icon as flat pixel pairs, which is what a frame reads. */
    private static void put(String id, String[] rows) {
        int total = 0;
        for (int row = 0; row < rows.length; row++) {
            String line = rows[row];
            for (int column = 0; column < line.length(); column++) {
                if (line.charAt(column) == '#') {
                    total++;
                }
            }
        }
        int[] pixels = new int[total * 2];
        int index = 0;
        for (int row = 0; row < rows.length; row++) {
            String line = rows[row];
            for (int column = 0; column < line.length(); column++) {
                if (line.charAt(column) == '#') {
                    pixels[index] = column;
                    pixels[index + 1] = row;
                    index += 2;
                }
            }
        }
        ICONS.put(id, pixels);
    }

    /** Draws the icon for an id at (x, y), {@link #SIZE} pixels square. */
    public static void draw(String id, int x, int y, int colour) {
        int[] pixels = icon(id);
        for (int i = 0; i < pixels.length; i += 2) {
            Render2D.rect(x + pixels[i], y + pixels[i + 1], 1, 1, colour);
        }
    }

    /**
     * Draws an 8x8 icon into the exact requested bounds using nearest-neighbour
     * pixel coverage. Integer-only scaling used to silently turn 12px and 18px
     * icons into 8px and 16px icons, making controls look misaligned.
     */
    public static void draw(String id, int x, int y, int size, int colour) {
        if (size <= 0) {
            return;
        }
        int[] pixels = icon(id);
        for (int i = 0; i < pixels.length; i += 2) {
            int left = (pixels[i] * size) / SIZE;
            int top = (pixels[i + 1] * size) / SIZE;
            int right = ((pixels[i] + 1) * size) / SIZE;
            int bottom = ((pixels[i + 1] + 1) * size) / SIZE;
            Render2D.rect(x + left, y + top,
                    Math.max(1, right - left), Math.max(1, bottom - top), colour);
        }
    }

    private static int[] icon(String id) {
        int[] pixels = id == null ? null : ICONS.get(id);
        return pixels == null ? ICONS.get("dot") : pixels;
    }
}
