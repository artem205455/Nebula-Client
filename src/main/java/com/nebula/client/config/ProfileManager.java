package com.nebula.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.nebula.client.core.Brand;
import com.nebula.client.core.Client;
import com.nebula.client.core.Dirty;
import com.nebula.client.core.Log;
import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Named snapshots of the module set: which modules are on, how they are set, and
 * where the HUD elements sit.
 *
 * <p>A profile is one file under {@code config/nebula/profiles}. Saving captures
 * the live state; loading applies it back. The active name is remembered in
 * {@code settings.json}, so the client comes back the way it was left.</p>
 */
public final class ProfileManager {

    private static final int MAX_NAME = 32;

    private final File directory;
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();

    private String activeName = "default";

    public ProfileManager() {
        this.directory = new File(Client.get().config().directory(), "profiles");
    }

    public File directory() {
        return directory;
    }

    public List<String> list() {
        List<String> names = new ArrayList<String>();
        File[] files = directory.listFiles();
        if (files == null) {
            return names;
        }
        for (int i = 0; i < files.length; i++) {
            File file = files[i];
            String name = file.getName();
            if (file.isFile() && name.endsWith(".json")) {
                names.add(name.substring(0, name.length() - 5));
            }
        }
        Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    public String getActiveName() {
        return activeName;
    }

    public void setActiveName(String name) {
        String sane = sanitise(name);
        this.activeName = sane == null ? "default" : sane;
    }

    public boolean save(String rawName) {
        String name = sanitise(rawName);
        if (name == null) {
            return false;
        }
        try {
            JsonObject root = new JsonObject();
            root.addProperty("name", name);
            root.addProperty("client", Brand.VERSION);
            root.addProperty("savedAt", new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT)
                    .format(new Date()));
            root.add("modules", ModuleState.write());
            ConfigFiles.writeAtomically(new File(directory, name + ".json"), gson.toJson(root));
            activeName = name;
            Dirty.mark();
            Log.info("[nebula] profile saved: {}", name);
            return true;
        } catch (IOException error) {
            Log.error("[nebula] profile could not be saved: " + name, error);
            return false;
        }
    }

    public boolean load(String name) {
        String sane = sanitise(name);
        if (sane == null) {
            return false;
        }
        File file = new File(directory, sane + ".json");
        if (!file.isFile()) {
            return false;
        }
        try {
            JsonObject root = new JsonParser().parse(ConfigFiles.read(file)).getAsJsonObject();
            ModuleState.apply(root.getAsJsonObject("modules"));
            activeName = sane;
            Dirty.mark();
            Log.info("[nebula] profile loaded: {}", sane);
            return true;
        } catch (Exception error) {
            Log.error("[nebula] profile could not be read: " + sane, error);
            return false;
        }
    }

    public boolean delete(String name) {
        String sane = sanitise(name);
        if (sane == null) {
            return false;
        }
        File file = new File(directory, sane + ".json");
        boolean deleted = file.isFile() && file.delete();
        if (deleted) {
            if (sane.equals(activeName)) {
                activeName = "default";
            }
            Dirty.mark();
            Log.info("[nebula] profile deleted: {}", sane);
        }
        return deleted;
    }

    /**
     * A profile name becomes a file name, so it is restricted to letters, digits,
     * spaces, dashes and underscores. Anything else would be a path, and a path
     * from the UI has no business being one.
     */
    public static String sanitise(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty() || trimmed.length() > MAX_NAME) {
            return null;
        }
        for (int i = 0; i < trimmed.length(); i++) {
            char c = trimmed.charAt(i);
            boolean allowed = Character.isLetterOrDigit(c) || c == ' ' || c == '-' || c == '_';
            if (!allowed) {
                return null;
            }
        }
        return trimmed;
    }
}
