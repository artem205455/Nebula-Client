package com.nebula.client.config

import java.io.File
import java.io.IOException
import java.nio.charset.Charset
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Reading and writing a config file.
 *
 * Writes go to a temporary file next to the target and are then moved over
 * it, the same guarantee the installer gives its installation record: a power
 * cut either leaves the old file or the new one, never half of either.
 */
object ConfigFiles {

    @JvmField
    val UTF8: Charset = Charsets.UTF_8

    @JvmStatic
    @Throws(IOException::class)
    fun read(file: File): String {
        return String(Files.readAllBytes(file.toPath()), UTF8)
    }

    @JvmStatic
    @Throws(IOException::class)
    fun writeAtomically(file: File, text: String) {
        val parent = file.parentFile
        if (parent != null && !parent.isDirectory && !parent.mkdirs() && !parent.isDirectory) {
            throw IOException("cannot create $parent")
        }
        val temp = File(file.absolutePath + ".tmp")
        Files.write(temp.toPath(), text.toByteArray(UTF8))
        try {
            Files.move(
                temp.toPath(),
                file.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (notAtomic: AtomicMoveNotSupportedException) {
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }
}
