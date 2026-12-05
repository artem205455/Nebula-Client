package com.nebula.client.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.nebula.client.core.Brand;
import com.nebula.client.core.Client;
import com.nebula.client.core.Dirty;
import com.nebula.client.core.Log;
import com.nebula.client.modules.setting.Setting;
import java.io.File;
import java.io.IOException;
import net.minecraft.client.Minecraft;

/**
 * Settings on disk, written at most every couple of seconds.
 *
 * <p>Layout, under the game directory the launcher chose:</p>
 *
 * <pre>
 * config/nebula/settings.json          modules, HUD positions, interface, active profile
 * config/nebula/profiles/&lt;name&gt;.json    one saved profile each
 * </pre>
 *
 * <p>The launcher's default game directory is the installation folder, so these
 * files usually sit inside it. That is safe because a Nebula package never
 * contains {@code config/}: an update replaces the files it carries and deletes
 * nothing, so a profile is never a target — see
 * {@code docs/INSTALL-LAYOUT.md}.</p>
 */
public final class ConfigManager {

    private static final long SAVE_DELAY_MS = 2000L;

    private final File directory;
    private final File file;
    private final InterfaceSettings interfaceSettings = new InterfaceSettings();

    private long dirtySince = -1L;

    public ConfigManager() {
        File gameDirectory = Minecraft.getMinecraft().mcDataDir;
        this.directory = new File(new File(gameDirectory, "config"), "nebula");
        this.file = new File(directory, "settings.json");
    }

    public File directory() {
        return directory;
    }

    public File settingsFile() {
        return file;
    }

    /** True before the first save: nothing has been configured yet. */
    public boolean isFirstRun() {
        return !file.isFile();
    }

    public InterfaceSettings interfaceSettings() {
        return interfaceSettings;
    }

    public void load() {
        if (!file.isFile()) {
            Log.info("[nebula] no settings yet, starting from defaults");
            return;
        }
        try {
            JsonObject root = new JsonParser().parse(ConfigFiles.read(file)).getAsJsonObject();

            if (root.has("schema")) {
                int schema = root.get("schema").getAsInt();
                if (schema > Brand.CONFIG_SCHEMA) {
                    Log.warn("[nebula] settings.json is schema {} but this build understands {};"
                            + " unknown values are ignored", Integer.valueOf(schema),
                            Integer.valueOf(Brand.CONFIG_SCHEMA));
                }
            }

            ModuleState.apply(root.getAsJsonObject("modules"));

            JsonObject interfaceJson = root.getAsJsonObject("interface");
            if (interfaceJson != null) {
                for (Setting setting : interfaceSettings.getSettings()) {
                    JsonElement value = interfaceJson.get(setting.getId());
                    if (value != null) {
                        setting.load(value);
                    }
                }
            }
            interfaceSettings.applyAccent();
            interfaceSettings.applyFont();

            if (root.has("activeProfile")) {
                Client.get().profiles().setActiveName(root.get("activeProfile").getAsString());
            }
            Log.info("[nebula] settings loaded from {}", file.getAbsolutePath());
        } catch (Exception error) {
            Log.error("[nebula] settings.json could not be read; using defaults", error);
        }
        // Loading is not an edit; there is nothing to write back.
        Dirty.consume();
    }

    /** Debounced autosave, called from the client tick. */
    public void tick() {
        if (!Dirty.isDirty()) {
            dirtySince = -1L;
            return;
        }
        long now = System.currentTimeMillis();
        if (dirtySince < 0L) {
            dirtySince = now;
            return;
        }
        if (now - dirtySince >= SAVE_DELAY_MS) {
            dirtySince = -1L;
            save();
        }
    }

    /** Writes now, for a change that must survive closing the game immediately. */
    public void flush() {
        save();
    }

    public void save() {
        try {
            JsonObject root = new JsonObject();
            root.addProperty("schema", Integer.valueOf(Brand.CONFIG_SCHEMA));
            root.addProperty("client", Brand.VERSION);
            root.addProperty("activeProfile", Client.get().profiles().getActiveName());
            root.add("modules", ModuleState.write());

            JsonObject interfaceJson = new JsonObject();
            for (Setting setting : interfaceSettings.getSettings()) {
                interfaceJson.add(setting.getId(), setting.save());
            }
            root.add("interface", interfaceJson);

            ConfigFiles.writeAtomically(file, root.toString());
            Dirty.consume();
        } catch (IOException error) {
            Log.error("[nebula] settings could not be saved to " + file.getAbsolutePath(), error);
        }
    }
}
