package com.nebula.client.integrity;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.nebula.client.core.Log;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.security.MessageDigest;

/**
 * Checks the files this client was installed with.
 *
 * <p>Two documents can describe them, and the launcher writes the first:</p>
 *
 * <ol>
 *   <li>{@code <root>/.nebula/client-files.json} — the checksum manifest that
 *       came inside the signed client package, kept by the launcher beside its
 *       record;</li>
 *   <li>{@code <root>/nebula-files.json} — the same document at the top of the
 *       game directory, for a copy installed by an older build.</li>
 * </ol>
 *
 * <p>When neither is present but the launcher's record names a jar and a digest,
 * that digest is checked instead. If there is no record at all, the client is
 * running from a development build and says so.</p>
 *
 * <p>This is deliberately a plain SHA-256 pass rather than a second trust chain:
 * the launcher verified the Ed25519 signature over the client manifest and the
 * SHA-256 of the package before writing anything. What this answers is a
 * different question — "are the files on this disk still the files that were
 * installed?" — which is the one quarantine, a partial copy or a hand-edited
 * installation makes interesting.</p>
 *
 * <p>The check runs off the game thread, once, and is repeated when the player
 * asks for it on the client settings screen.</p>
 */
public final class IntegrityChecker {

    private static final int MAX_ENTRIES = 8192;

    private static volatile Report cached;
    private static volatile boolean running;

    private IntegrityChecker() {
    }

    public static Report last() {
        return cached;
    }

    public static boolean isRunning() {
        return running;
    }

    public static void refreshAsync() {
        if (running) {
            return;
        }
        running = true;
        Thread worker = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    cached = check();
                } catch (Throwable error) {
                    cached = new Report(Status.ERROR, "the check failed: " + error, 0, 0);
                    Log.error("[nebula] integrity check failed", error);
                } finally {
                    running = false;
                }
            }
        }, "nebula-integrity");
        worker.setDaemon(true);
        worker.start();
    }

    public static Report check() {
        InstallRecord record = InstallRecord.discover();
        if (record == null) {
            return new Report(Status.NOT_INSTALLED,
                    "no installation record was found above the game directory", 0, 0);
        }

        File root = record.getRoot();
        File manifest = new File(new File(root, ".nebula"), "client-files.json");
        if (!manifest.isFile()) {
            manifest = new File(root, "nebula-files.json");
        }
        if (!manifest.isFile()) {
            return checkRecordedJar(record);
        }

        try {
            String text = new String(Files.readAllBytes(manifest.toPath()), Charset.forName("UTF-8"));
            JsonObject json = new JsonParser().parse(text).getAsJsonObject();
            if (!json.has("files") || !json.get("files").isJsonArray()) {
                return new Report(Status.MISSING_MANIFEST,
                        "the checksum manifest has no file list", 0, 0);
            }

            String rootPath = root.getCanonicalPath();
            JsonArray files = json.getAsJsonArray("files");
            int checked = 0;
            int mismatched = 0;
            String firstProblem = null;

            for (int i = 0; i < files.size() && i < MAX_ENTRIES; i++) {
                JsonElement element = files.get(i);
                if (!element.isJsonObject()) {
                    continue;
                }
                JsonObject entry = element.getAsJsonObject();
                String relative = entry.has("path") ? entry.get("path").getAsString() : "";
                long size = entry.has("size") ? entry.get("size").getAsLong() : -1L;
                String digest = entry.has("sha256") ? entry.get("sha256").getAsString() : "";

                File target = new File(root, relative);
                String problem = verify(target, rootPath, size, digest);
                checked++;
                if (problem != null) {
                    mismatched++;
                    if (firstProblem == null) {
                        firstProblem = problem;
                    }
                }
            }

            if (mismatched == 0) {
                Log.info("[nebula] integrity: {} files verified in {}", Integer.valueOf(checked), rootPath);
                return new Report(Status.OK, "all " + checked + " files match", checked, 0);
            }
            Log.warn("[nebula] integrity: {} of {} files differ, first: {}",
                    Integer.valueOf(mismatched), Integer.valueOf(checked), firstProblem);
            return new Report(Status.MISMATCH, firstProblem, checked, mismatched);
        } catch (Exception error) {
            Log.error("[nebula] integrity manifest could not be read", error);
            return new Report(Status.ERROR, "the manifest could not be read", 0, 0);
        }
    }

    /**
     * Fallback for an installation that has a record but no checksum manifest:
     * the launcher's record names the jar and its digest, which is enough to
     * answer the same question.
     */
    private static Report checkRecordedJar(InstallRecord record) {
        String relative = record.getJar();
        String digest = record.getJarSha256();
        if (relative == null || relative.isEmpty() || digest == null || digest.isEmpty()) {
            return new Report(Status.MISSING_MANIFEST,
                    "no checksum manifest and no recorded jar digest", 0, 0);
        }
        try {
            File root = record.getRoot();
            File target = new File(root, relative);
            String problem = verify(target, root.getCanonicalPath(), -1L, digest);
            if (problem == null) {
                return new Report(Status.OK, "1 file verified", 1, 0);
            }
            return new Report(Status.MISMATCH, problem, 1, 1);
        } catch (Exception error) {
            Log.error("[nebula] recorded jar could not be verified", error);
            return new Report(Status.ERROR, "the recorded jar could not be verified", 0, 0);
        }
    }

    /** Returns null when the file is fine, or a short description of the first problem. */
    private static String verify(File target, String rootPath, long size, String digest)
            throws Exception {
        String canonical = target.getCanonicalPath();
        if (!canonical.equals(rootPath) && !canonical.startsWith(rootPath + File.separator)) {
            return "a manifest entry points outside the installation: " + target.getName();
        }
        if (!target.isFile()) {
            return "missing: " + target.getName();
        }
        if (size >= 0L && target.length() != size) {
            return "wrong size: " + target.getName();
        }
        if (digest == null || digest.isEmpty()) {
            return null;
        }
        String actual = sha256(target);
        return actual.equalsIgnoreCase(digest) ? null : "wrong checksum: " + target.getName();
    }

    private static String sha256(File file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        InputStream input = Files.newInputStream(file.toPath());
        try {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) > 0) {
                digest.update(buffer, 0, read);
            }
        } finally {
            input.close();
        }
        byte[] sum = digest.digest();
        StringBuilder hex = new StringBuilder(sum.length * 2);
        for (int i = 0; i < sum.length; i++) {
            hex.append(Character.forDigit((sum[i] >> 4) & 0xF, 16));
            hex.append(Character.forDigit(sum[i] & 0xF, 16));
        }
        return hex.toString();
    }

    public enum Status {
        OK,
        NOT_INSTALLED,
        MISSING_MANIFEST,
        MISMATCH,
        ERROR
    }

    /** The outcome, in words a player can act on. */
    public static final class Report {

        private final Status status;
        private final String detail;
        private final int checked;
        private final int mismatched;

        Report(Status status, String detail, int checked, int mismatched) {
            this.status = status;
            this.detail = detail;
            this.checked = checked;
            this.mismatched = mismatched;
        }

        public Status getStatus() {
            return status;
        }

        public String getDetail() {
            return detail;
        }

        public int getChecked() {
            return checked;
        }

        public int getMismatched() {
            return mismatched;
        }

        public String summary() {
            switch (status) {
                case OK:
                    return checked + " files verified";
                case MISMATCH:
                    return mismatched + " of " + checked + " files differ";
                case MISSING_MANIFEST:
                    return "no checksum manifest";
                case NOT_INSTALLED:
                    return "not an installed copy";
                default:
                    return "check failed";
            }
        }
    }
}
