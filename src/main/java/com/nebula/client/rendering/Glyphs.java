package com.nebula.client.rendering;

import java.util.HashMap;
import java.util.Map;

/**
 * The marks on the ClickGUI's cards and rail, drawn on the game's pixel grid.
 *
 * <p>Each icon is an 8 × 8 bitmap written as text, so it is reviewable in a
 * diff and needs no texture file: Minecraft 1.8.9 can draw a texture, but a mod
 * that ships nine PNGs for nine icons is nine files to keep in step with the
 * cards. One pixel of the bitmap is one GUI pixel; at the card's 12 px the icon
 * is scaled by repeating each pixel, which keeps it crisp instead of blurred.</p>
 */
public final class Glyphs {

    public static final int SIZE = 8;

    private static final Map<String, String[]> ICONS = new HashMap<String, String[]>();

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
        put("dot", new String[]{
            "........", "........", "..####..", ".######.",
            ".######.", "..####..", "........", "........"});
    }

    private Glyphs() {
    }

    private static void put(String id, String[] rows) {
        ICONS.put(id, rows);
    }

    /** Draws the icon for an id at (x, y), {@link #SIZE} pixels square. */
    public static void draw(String id, int x, int y, int colour) {
        paint(icon(id), x, y, colour);
    }

    /** Draws the same icon at an arbitrary size, as whole pixel blocks. */
    public static void draw(String id, int x, int y, int size, int colour) {
        int scale = Math.max(1, size / SIZE);
        String[] rows = icon(id);
        for (int row = 0; row < rows.length; row++) {
            String line = rows[row];
            for (int column = 0; column < line.length(); column++) {
                if (line.charAt(column) != '#') {
                    continue;
                }
                Render2D.rect(x + (column * scale), y + (row * scale), scale, scale, colour);
            }
        }
    }

    private static void paint(String[] rows, int x, int y, int colour) {
        for (int row = 0; row < rows.length; row++) {
            String line = rows[row];
            for (int column = 0; column < line.length(); column++) {
                if (line.charAt(column) != '#') {
                    continue;
                }
                Render2D.rect(x + column, y + row, 1, 1, colour);
            }
        }
    }

    private static String[] icon(String id) {
        String[] rows = id == null ? null : ICONS.get(id);
        return rows == null ? ICONS.get("dot") : rows;
    }
}
