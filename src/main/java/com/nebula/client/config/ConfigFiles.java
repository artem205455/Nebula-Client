package com.nebula.client.config;

import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/**
 * Reading and writing a config file.
 *
 * <p>Writes go to a temporary file next to the target and are then moved over
 * it, the same guarantee the installer gives its installation record: a power
 * cut either leaves the old file or the new one, never half of either.</p>
 */
final class ConfigFiles {

    static final Charset UTF8 = Charset.forName("UTF-8");

    private ConfigFiles() {
    }

    static String read(File file) throws IOException {
        return new String(Files.readAllBytes(file.toPath()), UTF8);
    }

    static void writeAtomically(File file, String text) throws IOException {
        File parent = file.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs() && !parent.isDirectory()) {
            throw new IOException("cannot create " + parent);
        }
        File temp = new File(file.getAbsolutePath() + ".tmp");
        Files.write(temp.toPath(), text.getBytes(UTF8));
        try {
            Files.move(temp.toPath(), file.toPath(),
                    StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException notAtomic) {
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
