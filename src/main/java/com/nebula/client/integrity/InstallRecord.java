package com.nebula.client.integrity;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.nebula.client.core.Log;
import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;
import net.minecraft.client.Minecraft;

/**
 * The installation record Nebula Installer writes, read back.
 *
 * <p>The installer commits {@code <install dir>/.nebula/install.json} with the
 * product, version, channel, package digest and entrypoint. The client reads the
 * same document so it can say which build is running and where the folder is —
 * without a second source of truth. The format is the installer's
 * {@code internal/installer/state.go}; nothing is invented here.</p>
 *
 * <p>Discovery is a search, not a guess: the game directory and the folders the
 * client jar lives in are tried, a few levels up, for a folder holding that
 * marker. A development run has no marker and therefore reports "not
 * installed", which is the truth.</p>
 */
public final class InstallRecord {

    private static final int JAR_DEPTH = 4;
    private static final int GAME_DEPTH = 3;

    private final File root;
    private final String product;
    private final String version;
    private final String channel;
    private final String sha256;
    private final String entrypoint;
    private final String installerVersion;
    private final String installedAt;

    private InstallRecord(File root, String product, String version, String channel, String sha256,
            String entrypoint, String installerVersion, String installedAt) {
        this.root = root;
        this.product = product;
        this.version = version;
        this.channel = channel;
        this.sha256 = sha256;
        this.entrypoint = entrypoint;
        this.installerVersion = installerVersion;
        this.installedAt = installedAt;
    }

    /** The record for the running installation, or null when there is none. */
    public static InstallRecord discover() {
        File root = findRoot();
        if (root == null) {
            return null;
        }
        return read(root);
    }

    private static File findRoot() {
        File game = Minecraft.getMinecraft().mcDataDir;
        if (game != null) {
            File found = searchUp(game, GAME_DEPTH);
            if (found != null) {
                return found;
            }
        }
        File jarDirectory = jarDirectory();
        if (jarDirectory != null) {
            return searchUp(jarDirectory, JAR_DEPTH);
        }
        return null;
    }

    private static File searchUp(File start, int depth) {
        File current = start;
        for (int i = 0; i <= depth && current != null; i++) {
            if (new File(new File(current, ".nebula"), "install.json").isFile()) {
                return current;
            }
            current = current.getParentFile();
        }
        return null;
    }

    private static File jarDirectory() {
        try {
            if (InstallRecord.class.getProtectionDomain() == null
                    || InstallRecord.class.getProtectionDomain().getCodeSource() == null) {
                return null;
            }
            File location = new File(InstallRecord.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI());
            return location.isDirectory() ? location : location.getParentFile();
        } catch (Exception error) {
            return null;
        }
    }

    private static InstallRecord read(File root) {
        try {
            File marker = new File(new File(root, ".nebula"), "install.json");
            String text = new String(Files.readAllBytes(marker.toPath()), Charset.forName("UTF-8"));
            JsonObject json = new JsonParser().parse(text).getAsJsonObject();
            return new InstallRecord(root,
                    string(json, "product"),
                    string(json, "version"),
                    string(json, "channel"),
                    string(json, "sha256"),
                    string(json, "entrypoint"),
                    string(json, "installerVersion"),
                    string(json, "installedAt"));
        } catch (Exception error) {
            Log.error("[nebula] installation record could not be read", error);
            return null;
        }
    }

    private static String string(JsonObject json, String key) {
        return json.has(key) && !json.get(key).isJsonNull() ? json.get(key).getAsString() : "";
    }

    public File getRoot() {
        return root;
    }

    public String getProduct() {
        return product;
    }

    public String getVersion() {
        return version;
    }

    public String getChannel() {
        return channel;
    }

    public String getSha256() {
        return sha256;
    }

    public String getEntrypoint() {
        return entrypoint;
    }

    public String getInstallerVersion() {
        return installerVersion;
    }

    public String getInstalledAt() {
        return installedAt;
    }
}
