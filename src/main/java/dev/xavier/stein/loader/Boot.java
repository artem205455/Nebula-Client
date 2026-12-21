package dev.xavier.stein.loader;

import dev.xavier.stein.loader.launch.BootMod;
import dev.xavier.stein.loader.launch.ModSource;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Stein Loader's boot for the Nebula runtime.
 *
 * <p>Nebula Client is not a file in the game's {@code mods} folder: it is installed
 * inside the Stein runtime, {@code versions/1.8.9-SteinLoader/nebula/NebulaClient.steinmod},
 * and added here as a built-in mod. This class takes the place of the Loader's own
 * {@code dev.xavier.stein.loader.Boot} on the runtime class path; the launcher extracts
 * it from the client package before the game starts. The Loader's own discovery, its
 * adaptation to the Bridge and the Bridge's failure checks still do the real work: this
 * only finds the embedded package and puts it into the Loader's list.</p>
 *
 * <p>When the client is in {@code mods/} instead (a development run), the Loader's
 * own Boot is the one loaded and this class is not used.</p>
 */
public final class Boot implements ModSource {

    /** What the launch decided, for {@code Loader#loadMods}. */
    record Result(List<ModInfo> all, List<ModInfo> enabled, List<BootMod> boot) {}

    private static volatile Result result;

    private static final String ID = "nebula";
    private static final String PROFILE = "1.8.9-SteinLoader";
    private static final String CLIENT = "NebulaClient.steinmod";

    @Override
    public List<BootMod> discover(File gameDir) {
        Set<String> disabled = DisabledMods.read(new File(gameDir, "config/steinloader.json"));
        File dir = new File(gameDir, "mods");
        dir.mkdirs();
        List<ModInfo> all = new ArrayList<>();
        List<ModInfo> enabled = ModDiscovery.scanAndFilter(dir, all, disabled, LoaderVersion.get());

        ModInfo embedded = embedded(gameDir);
        if (embedded != null) {
            // An older copy left in mods/ is the same mod: the embedded client is the one
            // that runs now, and the file in mods/ is shown as a duplicate.
            for (Iterator<ModInfo> it = enabled.iterator(); it.hasNext(); ) {
                ModInfo m = it.next();
                if (embedded.id.equals(m.id)) {
                    m.reject("steinloader.reject.duplicate", m.id);
                    it.remove();
                }
            }
            for (ModInfo m : all) {
                if (m != embedded && embedded.id.equals(m.id) && !m.rejected()) {
                    m.reject("steinloader.reject.duplicate", m.id);
                }
            }
            all.add(0, embedded);
            enabled.add(0, embedded);
        }

        enabled = Dependencies.resolve(enabled, all);
        List<URL> urls = ModDiscovery.urls(enabled, gameDir);
        List<BootMod> boot = new ArrayList<>();
        for (int i = 0; i < enabled.size(); i++) {
            ModInfo m = enabled.get(i);
            BootMod b =
                    new BootMod(
                            m.id,
                            urls.get(i),
                            m.mixins,
                            m.priority,
                            new ArrayList<>(m.depends.keySet()));
            m.boot = b;
            boot.add(b);
        }
        result = new Result(all, enabled, Collections.unmodifiableList(boot));
        return boot;
    }

    /** The launch's decision, once (null when the game did not start through the launch). */
    static Result take() {
        Result r = result;
        result = null;
        return r;
    }

    /**
     * Called by the client once the Loader has started the mods: the embedded client is a
     * built-in component, like the Bridge and the Loader, so the player cannot turn it off.
     * The Loader marks every started entry LOADED while it constructs it; the state goes
     * back to BUILTIN here, before the game draws its first menu.
     */
    public static void markBuiltIn() {
        ModInfo m = ModList.byId(ID);
        if (m != null) {
            m.state = ModInfo.State.BUILTIN;
        }
    }

    /** The embedded client inside the runtime, or null when the launcher did not install it. */
    private static ModInfo embedded(File gameDir) {
        File file =
                new File(
                        new File(new File(new File(gameDir, "versions"), PROFILE), "nebula"),
                        CLIENT);
        if (!file.isFile()) {
            return null;
        }
        try (ZipFile zip = new ZipFile(file)) {
            ZipEntry manifest = zip.getEntry("steinmod.json");
            if (manifest == null) {
                return null;
            }
            String json;
            try (InputStream in = zip.getInputStream(manifest)) {
                json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
            String id = field(json, "id");
            if (!ID.equals(id)) {
                return null;
            }
            String entry = field(json, "entry");
            if (entry.isEmpty()) {
                return null;
            }
            String name = field(json, "name");
            if (name.isEmpty()) {
                name = id;
            }
            String version = field(json, "version");
            if (version.isEmpty()) {
                version = "?";
            }
            List<String> entries = new ArrayList<>();
            entries.add(entry);
            ModInfo m =
                    new ModInfo(
                            id,
                            name,
                            version,
                            field(json, "author"),
                            field(json, "description"),
                            file,
                            entries,
                            true);
            // The client comes out of javac as the SDK packed it; the Loader adapts it to
            // the Bridge (ModPatch), like every mod that asks for Loader 0.2.0 or newer.
            m.patch = true;
            m.state = ModInfo.State.BUILTIN;
            return m;
        } catch (IOException | RuntimeException error) {
            return null;
        }
    }

    /**
     * A string field from the client's own {@code steinmod.json}. The document is small and
     * fixed; the parser only has to read a string value without a JSON library.
     */
    private static String field(String json, String key) {
        String needle = "\"" + key + "\"";
        int at = json.indexOf(needle);
        while (at >= 0) {
            int i = at + needle.length();
            while (i < json.length() && Character.isWhitespace(json.charAt(i))) {
                i++;
            }
            if (i < json.length() && json.charAt(i) == ':') {
                i++;
                while (i < json.length() && Character.isWhitespace(json.charAt(i))) {
                    i++;
                }
                if (i >= json.length() || json.charAt(i) != '"') {
                    return "";
                }
                StringBuilder out = new StringBuilder();
                i++;
                while (i < json.length()) {
                    char c = json.charAt(i++);
                    if (c == '\\' && i < json.length()) {
                        char escaped = json.charAt(i++);
                        switch (escaped) {
                            case '"' -> out.append('"');
                            case '\\' -> out.append('\\');
                            case 'n' -> out.append('\n');
                            case 'r' -> out.append('\r');
                            case 't' -> out.append('\t');
                            default -> out.append(escaped);
                        }
                    } else if (c == '"') {
                        return out.toString();
                    } else {
                        out.append(c);
                    }
                }
                return "";
            }
            at = json.indexOf(needle, at + needle.length());
        }
        return "";
    }
}
