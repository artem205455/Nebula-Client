package com.nebula.client.ui;

import com.nebula.client.core.Client;
import com.nebula.client.core.Dirty;
import com.nebula.client.rendering.Colors;
import com.nebula.client.rendering.Fonts;
import com.nebula.client.rendering.Render2D;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;

/**
 * Saved setups: everything the ClickGUI can change, under a name.
 *
 * <p>Clicking a profile loads it; clicking DELETE removes it; the field at the
 * bottom saves the live setup under a new name. A profile only holds module
 * state and HUD positions — interface preferences stay with the client, so
 * switching a profile never changes how the client looks while doing it.</p>
 */
public final class ProfilesScreen extends UiScreen {

    private static final int PANEL_WIDTH = 300;
    private static final int ROW_HEIGHT = 20;
    private static final long NOTICE_MS = 4000L;

    private final List<String> names = new ArrayList<String>();
    private final TextField nameField =
            new TextField().placeholder("Name for the current setup");

    private final StringBuilder notice = new StringBuilder();
    private long noticeAt;
    private boolean editing;

    private int left;
    private int top;
    private int listTop;

    public ProfilesScreen(GuiScreen parent) {
        super(parent);
    }

    @Override
    protected void build(List<NebulaButton> buttons) {
        refresh();
        left = (width - PANEL_WIDTH) / 2;
        top = 52;
        listTop = top + 14;

        buttons.add(new NebulaButton("SAVE", () -> saveCurrent())
                .at((left + PANEL_WIDTH) - 64, fieldTop(), 64).height(18));
        buttons.add(new NebulaButton("DONE",
                () -> minecraft().displayGuiScreen(parent))
                .at((width / 2) - 42, height - 34, 84).primary());
    }

    private int fieldTop() {
        return height - 64;
    }

    private void refresh() {
        names.clear();
        names.addAll(Client.get().profiles().list());
    }

    private void saveCurrent() {
        String name = nameField.getText().trim();
        if (Client.get().profiles().save(name)) {
            show("Saved \"" + name + "\"");
            nameField.clear();
            refresh();
            Client.get().config().flush();
        } else {
            show("Letters, digits, spaces, - and _ only");
        }
    }

    private void show(String message) {
        notice.setLength(0);
        notice.append(message);
        noticeAt = System.currentTimeMillis();
    }

    /** Rows that fit between the header and the field, so nothing overlaps. */
    private int visibleRows() {
        int available = Math.max(0, fieldTop() - 46 - listTop);
        return Math.min(names.size(), Math.max(1, available / ROW_HEIGHT));
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        float dt = frameDelta();
        drawBackdrop();

        Fonts.label("PROFILES", left, top - 16, Colors.TEXT);
        Fonts.right("ACTIVE " + Fonts.uppercase(Client.get().profiles().getActiveName()),
                left + PANEL_WIDTH, top - 16, Colors.accentSoft(), false);
        Render2D.hairline(left, top - 6, PANEL_WIDTH);

        if (names.isEmpty()) {
            Fonts.text("Nothing saved yet.", left, listTop + 4, Colors.DIM, false);
        }

        int visible = visibleRows();
        for (int i = 0; i < visible; i++) {
            String name = names.get(i);
            int rowY = listTop + (i * ROW_HEIGHT);
            boolean active = name.equals(Client.get().profiles().getActiveName());
            boolean over = mouseX >= left && mouseX <= left + PANEL_WIDTH
                    && mouseY >= rowY && mouseY <= rowY + ROW_HEIGHT - 2;
            if (over) {
                Render2D.rect(left, rowY, PANEL_WIDTH, ROW_HEIGHT - 2, Colors.SURFACE);
            }
            Fonts.text(name, left + 8, rowY + 5, active ? Colors.TEXT : Colors.DIM, false);
            if (active) {
                Fonts.right("ACTIVE", left + PANEL_WIDTH - 10, rowY + 5, Colors.accentSoft(), false);
            } else {
                Fonts.right("DELETE", left + PANEL_WIDTH - 10, rowY + 5,
                        over ? Colors.DANGER : Colors.DIM, false);
            }
        }

        Fonts.label("SAVE CURRENT SETUP AS", left, fieldTop() - 12, Colors.DIM);
        nameField.draw(left, fieldTop(), PANEL_WIDTH - 72, editing);

        if (notice.length() > 0 && System.currentTimeMillis() - noticeAt < NOTICE_MS) {
            Fonts.text(Fonts.truncate(notice.toString(), PANEL_WIDTH), left, fieldTop() - 26,
                    Colors.DIM, false);
        }

        for (int i = 0; i < buttons.size(); i++) {
            buttons.get(i).draw(mouseX, mouseY, dt);
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (mouseButton == 0) {
            int fieldY = fieldTop();
            if (mouseX >= left && mouseX <= left + PANEL_WIDTH - 72
                    && mouseY >= fieldY && mouseY <= fieldY + 18) {
                editing = true;
                return;
            }
            editing = false;

            if (mouseX >= left && mouseX <= left + PANEL_WIDTH) {
                int visible = visibleRows();
                for (int i = 0; i < visible; i++) {
                    int rowY = listTop + (i * ROW_HEIGHT);
                    if (mouseY < rowY || mouseY > rowY + ROW_HEIGHT - 2) {
                        continue;
                    }
                    String name = names.get(i);
                    boolean active = name.equals(Client.get().profiles().getActiveName());
                    if (!active && mouseX >= left + PANEL_WIDTH - 48) {
                        Client.get().profiles().delete(name);
                        show("Deleted \"" + name + "\"");
                    } else if (Client.get().profiles().load(name)) {
                        show("Loaded \"" + name + "\"");
                    } else {
                        show("Could not load \"" + name + "\"");
                    }
                    refresh();
                    Client.get().config().flush();
                    return;
                }
            }
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (editing) {
            if (keyCode == Keyboard.KEY_RETURN) {
                saveCurrent();
                return;
            }
            if (keyCode == Keyboard.KEY_ESCAPE) {
                editing = false;
                return;
            }
            nameField.keyTyped(typedChar, keyCode);
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public void onGuiClosed() {
        Dirty.mark();
    }
}
