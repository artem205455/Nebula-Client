package com.nebula.client.integrity;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.nebula.client.core.Log;
import java.io.File;
import java.nio.charset.Charset;
import java.nio.file.Files;
import net.minecraft.client.Minecraft;

/**
 * What the launcher put on disk, read back.
 *
 * <p>The launcher installs and updates this jar, so it is the launcher's record
 * that matters: {@code <game dir>/.nebula/client.json}, holding the version, the
 * jar and its SHA-256. The installer's older record
 * ({@code .nebula/install.json}) is still understood, because a copy installed by
 * an earlier build should keep working rather than report "not installed".</p>
 *
 * <p>Discovery is a search, not a guess: the game directory and the folders this
 * jar lives in are tried, a few levels up, for a folder holding either record. A
 * development run has neither and therefore reports "not installed", which is the
 * truth.</p>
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
    private final String jar;
    private final String jarSha256;
    private final String source;

    private InstallRecord(File root, String product, String version, String channel, String sha256,
            String entrypoint, String installerVersion, String installedAt, String jar, String jarSha256,
            String source) {
        this.root = root;
        this.product = product;
        this.version = version;
        this.channel = channel;
        this.sha256 = sha256;
        this.entrypoint = entrypoint;
        this.installerVersion = installerVersion;
        this.installedAt = installedAt;
        this.jar = jar;
        this.jarSha256 = jarSha256;
        this.source = source;
    }

    /** The record for the running installation, or null when there is none. */
    public static InstallRecord discover() {
        File root = findRoot();
        if (root == null) {
            return null;
        }
        InstallRecord fromLauncher = readLauncherRecord(root);
        if (fromLauncher != null) {
            return fromLauncher;
        }
        return readInstallerRecord(root);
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
            File metadata = new File(current, ".nebula");
            if (new File(metadata, "client.json").isFile() || new File(metadata, "install.json").isFile()) {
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

    /** <root>/.nebula/client.json — written by Nebula Launcher. */
    private static InstallRecord readLauncherRecord(File root) {
        File record = new File(new File(root, ".nebula"), "client.json");
        if (!record.isFile()) {
            return null;
        }
        try {
            String text = new String(Files.readAllBytes(record.toPath()), Charset.forName("UTF-8"));
            JsonObject json = new JsonParser().parse(text).getAsJsonObject();
            return new InstallRecord(root,
                    string(json, "product"),
                    string(json, "version"),
                    string(json, "channel"),
                    string(json, "sha256"),
                    "Nebula.exe",
                    string(json, "launcherVersion"),
                    string(json, "installedAt"),
                    string(json, "jar"),
                    string(json, "jarSha256"),
                    "launcher");
        } catch (Exception error) {
            Log.error("[nebula] the launcher's client record could not be read", error);
            return null;
        }
    }

    /** <root>/.nebula/install.json — written by an older Nebula Installer. */
    private static InstallRecord readInstallerRecord(File root) {
        File record = new File(new File(root, ".nebula"), "install.json");
        if (!record.isFile()) {
            return null;
        }
        try {
            String text = new String(Files.readAllBytes(record.toPath()), Charset.forName("UTF-8"));
            JsonObject json = new JsonParser().parse(text).getAsJsonObject();
            return new InstallRecord(root,
                    string(json, "product"),
                    string(json, "version"),
                    string(json, "channel"),
                    string(json, "sha256"),
                    string(json, "entrypoint"),
                    string(json, "installerVersion"),
                    string(json, "installedAt"),
                    "",
                    "",
                    "installer");
        } catch (Exception error) {
            Log.error("[nebula] the installation record could not be read", error);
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

    /** The jar this build was installed as, relative to the game directory. */
    public String getJar() {
        return jar;
    }

    /** The digest the launcher recorded for that jar. */
    public String getJarSha256() {
        return jarSha256;
    }

    /** "launcher" or "installer", for the settings screen. */
    public String getSource() {
        return source;
    }
}
