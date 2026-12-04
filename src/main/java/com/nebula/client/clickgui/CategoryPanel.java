package com.nebula.client.clickgui;

import com.nebula.client.core.Client;
import com.nebula.client.core.Dirty;
import com.nebula.client.modules.Category;
import com.nebula.client.modules.Module;
import com.nebula.client.modules.setting.Setting;
import com.nebula.client.rendering.Animations;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Fonts;
import com.nebula.client.rendering.Render2D;
import com.nebula.client.ui.SettingsList;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.lwjgl.input.Keyboard;

/**
 * One ClickGUI column: a header that drags, a scrollable list of modules, and
 * the settings of any module the player opened.
 *
 * <p>Rows are laid out once into a list of {@link Row}s and both drawing and
 * clicking read that list, so a click can never land somewhere the eye did not
 * see. The layout is rebuilt when the panel moves, scrolls, or a module is
 * opened or closed — not every frame.</p>
 */
public final class CategoryPanel {

    static final int WIDTH = 168;

    private static final int HEADER = 24;
    private static final int ROW = 17;
    private static final int PAD = 6;
    private final int maxView;

    private final Category category;
    private final Set<String> expanded = new HashSet<String>();
    private final List<Row> rows = new ArrayList<Row>();

    private int x;
    private int y;
    private float scroll;
    private boolean layoutDirty = true;

    private boolean dragging;
    private int dragOffsetX;
    private int dragOffsetY;

    private Setting draggedSlider;
    private int draggedSliderX;
    private int draggedSliderWidth;

    private Module keyRequest;

    CategoryPanel(Category category, int x, int y, int maxView) {
        this.category = category;
        this.x = x;
        this.y = y;
        this.maxView = Math.max(64, maxView);
    }

    void draw(int mouseX, int mouseY, float dt) {
        layout();
        int view = viewHeight();
        int height = HEADER + view;

        Render2D.rect(x, y, WIDTH, height, Colors.PANEL);
        Render2D.outline(x, y, WIDTH, height, Colors.LINE);

        Render2D.rect(x, y, WIDTH, HEADER, Colors.SURFACE);
        Fonts.label(category.getLabel(), x + PAD, y + 8, Colors.TEXT);
        Fonts.right(Integer.toString(Client.get().modules().in(category).size()),
                (x + WIDTH) - PAD, y + 8, Colors.DIM, false);
        Render2D.rect(x, y + HEADER - 1, WIDTH, 1, Colors.alpha(Colors.accent(), 0x66));

        Render2D.scissorStart(x, y + HEADER, WIDTH, view);
        for (int i = 0; i < rows.size(); i++) {
            drawRow(rows.get(i), mouseX, mouseY, dt);
        }
        Render2D.scissorEnd();
    }

    private void drawRow(Row row, int mouseX, int mouseY, float dt) {
        if (row.keyRow) {
            boolean over = row.contains(mouseX, mouseY);
            Fonts.label("Key", row.x, row.y + 3, Colors.DIM);
            String name = row.module.getKey() > 0
                    ? Keyboard.getKeyName(row.module.getKey()) : "None";
            chip(name, row.x + row.width, row.y + 2, over);
            return;
        }
        if (row.setting != null) {
            SettingsList.draw(row.setting, row.x, row.y, row.width, mouseX, mouseY, dt);
            return;
        }

        boolean over = row.contains(mouseX, mouseY);
        if (over) {
            Render2D.rect(row.x, row.y, row.width, ROW - 2, Colors.SURFACE);
        }
        Fonts.text(row.module.getName(), row.x + 2, row.y + 4,
                row.module.isEnabled() ? Colors.TEXT : Colors.DIM, false);

        int pillX = (row.x + row.width) - 22;
        if (row.module.getKey() > 0) {
            Fonts.right(Keyboard.getKeyName(row.module.getKey()), pillX - 8, row.y + 4,
                    Colors.DIM, false);
        }
        if (!row.module.getSettings().isEmpty()) {
            chevron(pillX - 9, row.y + 6, expanded.contains(row.module.getId()));
        }
        SettingsList.switchPill(pillX, row.y + 4, row.module.isEnabled() ? 1.0F : 0.0F);
    }

    private void chip(String text, int rightX, int y, boolean over) {
        int chipWidth = Fonts.width(text) + 10;
        int chipX = rightX - chipWidth;
        Render2D.rect(chipX, y, chipWidth, 12, over ? Colors.SURFACE_HOVER : Colors.SURFACE);
        Fonts.centered(text, chipX + (chipWidth / 2), y + 2,
                over ? Colors.TEXT : Colors.DIM, false);
    }

    /** Three stacked lines, the installer's way of saying "there is more here". */
    private void chevron(int x, int y, boolean open) {
        int colour = open ? Colors.accent() : Colors.DIM;
        for (int i = 0; i < 3; i++) {
            Render2D.rect(x + i, y + i, 5 - (i * 2), 1, colour);
        }
    }

    boolean click(int mouseX, int mouseY, int button) {
        layout();
        if (mouseX < x || mouseX > x + WIDTH || mouseY < y || mouseY > y + HEADER + viewHeight()) {
            return false;
        }
        if (mouseY <= y + HEADER) {
            if (button == 0) {
                dragging = true;
                dragOffsetX = mouseX - x;
                dragOffsetY = mouseY - y;
            }
            return true;
        }
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            if (!row.contains(mouseX, mouseY)) {
                continue;
            }
            if (row.keyRow) {
                if (button == 0) {
                    keyRequest = row.module;
                }
                return true;
            }
            if (row.setting != null) {
                if (SettingsList.click(row.setting, row.x, row.y, row.width, mouseX, mouseY)
                        && row.setting instanceof Setting.Num) {
                    draggedSlider = row.setting;
                    draggedSliderX = row.x;
                    draggedSliderWidth = row.width;
                }
                return true;
            }
            if (button == 0 && mouseX >= (row.x + row.width) - 24) {
                row.module.toggle();
                return true;
            }
            if (button == 1) {
                toggleExpanded(row.module);
                return true;
            }
            if (button == 0) {
                row.module.toggle();
                return true;
            }
        }
        return true;
    }

    void drag(int mouseX, int mouseY) {
        if (dragging) {
            x = mouseX - dragOffsetX;
            y = mouseY - dragOffsetY;
            clampToScreen();
            layoutDirty = true;
        }
        if (draggedSlider != null) {
            SettingsList.drag(draggedSlider, draggedSliderX, draggedSliderWidth, mouseX);
        }
    }

    void release() {
        if (dragging) {
            dragging = false;
            Dirty.mark();
        }
        if (draggedSlider != null) {
            draggedSlider = null;
            Dirty.mark();
        }
    }

    void scroll(int direction) {
        float max = Math.max(0, contentHeight() + (PAD * 2) - maxView);
        scroll = Animations.clamp(scroll + (direction * 18.0F), 0.0F, max);
        layoutDirty = true;
    }

    boolean contains(int mouseX, int mouseY) {
        return mouseX >= x && mouseX <= x + WIDTH
                && mouseY >= y && mouseY <= y + HEADER + viewHeight();
    }

    Module consumeKeyRequest() {
        Module request = keyRequest;
        keyRequest = null;
        return request;
    }

    private void toggleExpanded(Module module) {
        if (!expanded.remove(module.getId())) {
            expanded.add(module.getId());
        }
        layoutDirty = true;
    }

    /**
     * Keeps the whole panel on screen, not just its header: a column whose list
     * would run past the bottom edge would be clipped by the scissor instead.
     */
    private void clampToScreen() {
        int screenWidth = Render2D.scaledWidth();
        int screenHeight = Render2D.scaledHeight();
        int height = HEADER + viewHeight();
        x = Math.max(0, Math.min(Math.max(0, screenWidth - WIDTH), x));
        y = Math.max(0, Math.min(Math.max(0, screenHeight - height), y));
    }

    private int viewHeight() {
        return Math.min(contentHeight() + (PAD * 2), maxView);
    }

    private int contentHeight() {
        int total = 0;
        List<Module> modules = Client.get().modules().in(category);
        for (int i = 0; i < modules.size(); i++) {
            Module module = modules.get(i);
            total += ROW;
            if (expanded.contains(module.getId())) {
                total += SettingsList.ROW_HEIGHT * (module.getSettings().size() + 1) + 2;
            }
        }
        return total;
    }

    private void layout() {
        if (!layoutDirty) {
            return;
        }
        layoutDirty = false;
        rows.clear();

        int rowX = x + PAD;
        int rowWidth = WIDTH - (PAD * 2);
        int cursor = y + HEADER + PAD - (int) scroll;

        List<Module> modules = Client.get().modules().in(category);
        for (int i = 0; i < modules.size(); i++) {
            Module module = modules.get(i);
            rows.add(new Row(module, null, false, rowX, cursor, rowWidth));
            cursor += ROW;
            if (!expanded.contains(module.getId())) {
                continue;
            }
            rows.add(new Row(module, null, true, rowX + 4, cursor, rowWidth - 8));
            cursor += SettingsList.ROW_HEIGHT;
            List<Setting> settings = module.getSettings();
            for (int s = 0; s < settings.size(); s++) {
                rows.add(new Row(module, settings.get(s), false, rowX + 4, cursor, rowWidth - 8));
                cursor += SettingsList.ROW_HEIGHT;
            }
            cursor += 2;
        }
    }

    private static final class Row {

        private final Module module;
        private final Setting setting;
        private final boolean keyRow;
        private final int x;
        private final int y;
        private final int width;

        Row(Module module, Setting setting, boolean keyRow, int x, int y, int width) {
            this.module = module;
            this.setting = setting;
            this.keyRow = keyRow;
            this.x = x;
            this.y = y;
            this.width = width;
        }

        int height() {
            return keyRow || setting != null ? SettingsList.ROW_HEIGHT : ROW - 2;
        }

        boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height();
        }
    }
}
