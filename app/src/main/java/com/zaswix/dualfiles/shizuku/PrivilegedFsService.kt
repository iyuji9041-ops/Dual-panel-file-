package com.zaswix.dualfiles.shizuku

import android.os.Build
import android.system.Os
import android.system.OsConstants
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.file.Files
import java.security.MessageDigest
import java.util.UUID
import kotlin.system.exitProcess

/**
 * Runs inside the Shizuku shell process (uid 2000), NOT inside the app process.
 * Because of that it can use plain java.io.File on <storage>/Android/data and Android/obb.
 *
 * Safety rules (this code can touch other apps' data, so it is deliberately strict):
 *  - every path is canonicalised and must live under /storage/ (internal + SD card only);
 *  - DESTRUCTIVE operations (delete, move-source, rename, mkdirs) are only allowed inside
 *    Android/data|obb/<package>/... or inside our own ".dualfiles_trash" folders;
 *  - copies are staged in a ".part" file/folder, verified, and only then renamed into place;
 *  - a source is NEVER removed unless the copy was fully verified.
 *
 * Shizuku requires a public no-arg (or Context) constructor.
 */
class PrivilegedFsService() : IPrivilegedFs.Stub() {

    override fun destroy() {
        exitProcess(0)
    }

    // ----------------------------------------------------------------- read-only

    override fun list(dirPath: String?): String? {
        val dir = canonical(dirPath) ?: return null
        if (!isRestrictedAndroidPath(dir)) return null
        val kids = runCatching { dir.listFiles() }.getOrNull() ?: return null
        val sb = StringBuilder()
        var count = 0
        for (kid in kids) {
            if (count >= MAX_LIST_ENTRIES) break // keeps the reply far below the ~1 MB Binder limit
            val name = kid.name
            if (name.contains(REC) || name.contains(FLD)) continue
            if (count > 0) sb.append(REC)
            sb.append(if (kid.isDirectory) 'D' else 'F').append(FLD)
                .append(if (kid.isDirectory) 0L else kid.length()).append(FLD)
                .append(kid.lastModified()).append(FLD)
                .append(name)
            count++
        }
        return sb.toString()
    }

    override fun exists(path: String?): Boolean = canonical(path)?.exists() == true

    override fun sizeOf(path: String?): Long {
        val f = canonical(path) ?: return -1L
        if (!f.exists()) return -1L
        return treeSize(f)
    }

    // ----------------------------------------------------------------- mutating

    override fun copy(src: String?, dst: String?): Int {
        val s = canonical(src) ?: return CODE_NOT_ALLOWED
        val d = canonical(dst) ?: return CODE_NOT_ALLOWED
        if (!isRestrictedAndroidPath(s) && !isRestrictedAndroidPath(d)) return CODE_NOT_ALLOWED
        if (isRestrictedAndroidPath(d) && !PACKAGE_DIR_REGEX.matches(d.path)) return CODE_NOT_ALLOWED
        if (!s.exists()) return CODE_NOT_FOUND
        if (d.exists()) return CODE_EXISTS
        if (isInside(d, s)) return CODE_NOT_ALLOWED // never copy a folder into itself
        return copyStaged(s, d, verifyFull = false)
    }

    override fun move(src: String?, dst: String?): Int {
        if (!src.isNullOrBlank() && isSymlink(File(src))) return CODE_NOT_ALLOWED
        val s = canonical(src) ?: return CODE_NOT_ALLOWED
        val d = canonical(dst) ?: return CODE_NOT_ALLOWED
        if (!isDestructiveAllowed(s)) return CODE_NOT_ALLOWED
        if (!isRestrictedAndroidPath(s) && !isRestrictedAndroidPath(d)) return CODE_NOT_ALLOWED
        if (isRestrictedAndroidPath(d) && !PACKAGE_DIR_REGEX.matches(d.path)) return CODE_NOT_ALLOWED
        if (!s.exists()) return CODE_NOT_FOUND
        if (d.exists()) return CODE_EXISTS
        if (isInside(d, s)) return CODE_NOT_ALLOWED
        d.parentFile?.mkdirs()
        // Same volume: a rename is atomic and moves no data at all.
        if (s.renameTo(d)) return CODE_OK
        // Otherwise copy + FULL verification (also big files), and only then remove the source.
        val copied = copyStaged(s, d, verifyFull = true)
        if (copied != CODE_OK) return copied
        return if (deleteTree(s)) CODE_OK else CODE_PARTIAL_SOURCE
    }

    override fun delete(path: String?): Int {
        if (!path.isNullOrBlank() && isSymlink(File(path))) return CODE_NOT_ALLOWED
        val f = canonical(path) ?: return CODE_NOT_ALLOWED
        if (!isDestructiveAllowed(f)) return CODE_NOT_ALLOWED
        if (!f.exists()) return CODE_NOT_FOUND
        return if (deleteTree(f)) CODE_OK else CODE_IO
    }

    override fun mkdirs(path: String?): Int {
        val f = canonical(path) ?: return CODE_NOT_ALLOWED
        if (!isDestructiveAllowed(f)) return CODE_NOT_ALLOWED
        if (f.exists()) return CODE_EXISTS
        return if (f.mkdirs()) CODE_OK else CODE_IO
    }

    override fun rename(path: String?, newName: String?): Int {
        if (!path.isNullOrBlank() && isSymlink(File(path))) return CODE_NOT_ALLOWED
        val f = canonical(path) ?: return CODE_NOT_ALLOWED
        if (!isDestructiveAllowed(f)) return CODE_NOT_ALLOWED
        val name = newName?.trim().orEmpty()
        if (name.isEmpty() ||
            name == "." ||
            name == ".." ||
            name.endsWith('.') ||
            name.endsWith(' ') ||
            name.any { it.code < 0x20 || it in ILLEGAL_NAME_CHARS } ||
            name.toByteArray(Charsets.UTF_8).size > 255
        ) {
            return CODE_NOT_ALLOWED
        }
        if (!f.exists()) return CODE_NOT_FOUND
        val parent = f.parentFile ?: return CODE_NOT_ALLOWED
        val target = File(parent, name)
        if (target.exists()) return CODE_EXISTS
        return if (f.renameTo(target)) CODE_OK else CODE_IO
    }

    // ----------------------------------------------------------------- path rules

    /** Canonical path, only accepted when it is on internal storage or an SD card volume. */
    private fun canonical(raw: String?): File? {
        if (raw.isNullOrBlank() || raw.contains('\u0000')) return null
        val file = runCatching { File(raw).canonicalFile }.getOrNull() ?: return null
        val path = file.path
        if (!path.startsWith("/storage/")) return null
        return file
    }

    /** Android/data|obb/<package>[/...] or volume-root ".dualfiles_trash/<entry-id>[/...]" only. */
    private fun isDestructiveAllowed(file: File): Boolean {
        val path = file.path
        return PACKAGE_DIR_REGEX.matches(path) || VOLUME_TRASH_REGEX.matches(path)
    }

    private fun isRestrictedAndroidPath(file: File): Boolean = RESTRICTED_ROOT_REGEX.matches(file.path)

    private fun isInside(child: File, parent: File): Boolean {
        val p = parent.path.trimEnd('/') + "/"
        return child.path == parent.path || child.path.startsWith(p)
    }

    // ----------------------------------------------------------------- copy / delete engines

    /** Copy into a hidden ".part" sibling, verify, then rename into place. */
    private fun copyStaged(src: File, dst: File, verifyFull: Boolean): Int {
        val parent = dst.parentFile ?: return CODE_IO
        if (!parent.exists() && !parent.mkdirs()) return CODE_IO
        val part = File(parent, "${dst.name}.${UUID.randomUUID().toString().take(8)}.part")
        return try {
            if (!copyTree(src, part, verifyFull)) {
                part.deleteRecursively()
                return CODE_VERIFY
            }
            if (treeSize(part) != treeSize(src)) {
                // Symlinks are skipped on purpose, so compare against what was really copied.
                if (!sameCopiedSize(src, part)) {
                    part.deleteRecursively()
                    return CODE_VERIFY
                }
            }
            if (!part.renameTo(dst)) {
                part.deleteRecursively()
                CODE_IO
            } else CODE_OK
        } catch (_: Throwable) {
            part.deleteRecursively()
            CODE_IO
        }
    }

    private fun sameCopiedSize(src: File, copy: File): Boolean = treeSize(copy) == treeSizeSkippingLinks(src)

    private fun copyTree(src: File, dst: File, verifyFull: Boolean): Boolean {
        if (isSymlink(src)) return true // same rule as the app: symlinks are not copied
        if (src.isDirectory) {
            if (!dst.mkdirs() && !dst.isDirectory) return false
            val kids = src.listFiles() ?: return false
            for (kid in kids) {
                if (!copyTree(kid, File(dst, kid.name), verifyFull)) return false
            }
            dst.setLastModified(src.lastModified())
            return true
        }
        return copyFileVerified(src, dst, verifyFull)
    }

    private fun copyFileVerified(src: File, dst: File, verifyFull: Boolean): Boolean {
        val expected = src.length()
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(src).use { input ->
            FileOutputStream(dst).use { output ->
                val buffer = ByteArray(BUFFER_BYTES)
                var read = input.read(buffer)
                while (read > 0) {
                    digest.update(buffer, 0, read)
                    output.write(buffer, 0, read)
                    read = input.read(buffer)
                }
                output.fd.sync()
            }
        }
        if (dst.length() != expected) return false
        if (expected <= SMALL_FILE_BYTES || verifyFull) {
            val wanted = digest.digest()
            val actual = MessageDigest.getInstance("SHA-256")
            FileInputStream(dst).use { input ->
                val buffer = ByteArray(BUFFER_BYTES)
                var read = input.read(buffer)
                while (read > 0) {
                    actual.update(buffer, 0, read)
                    read = input.read(buffer)
                }
            }
            if (!MessageDigest.isEqual(wanted, actual.digest())) return false
        }
        dst.setLastModified(src.lastModified())
        return true
    }

    /** Deletes everything except nested symlinks (they were never copied, so they stay). */
    private fun deleteTree(file: File): Boolean {
        if (!file.exists() && !isSymlink(file)) return true
        if (!file.isDirectory || isSymlink(file)) return file.delete()
        val kids = file.listFiles() ?: return false
        var ok = true
        for (kid in kids) {
            if (isSymlink(kid)) continue
            if (!deleteTree(kid)) ok = false
        }
        if (!ok) return false
        val left = file.listFiles()
        return if (left == null || left.isEmpty()) file.delete() else left.all { isSymlink(it) }
    }

    private fun treeSize(file: File): Long {
        if (!file.isDirectory) return file.length()
        var total = 0L
        file.listFiles()?.forEach { total += treeSize(it) }
        return total
    }

    private fun treeSizeSkippingLinks(file: File): Long {
        if (isSymlink(file)) return 0L
        if (!file.isDirectory) return file.length()
        var total = 0L
        file.listFiles()?.forEach { total += treeSizeSkippingLinks(it) }
        return total
    }

    private fun isSymlink(file: File): Boolean {
        val lstatMode = runCatching { Os.lstat(file.absolutePath).st_mode }.getOrNull()
        if (lstatMode != null) {
            return OsConstants.S_ISLNK(lstatMode)
        }
        if (Build.VERSION.SDK_INT >= 26) {
            return runCatching { Files.isSymbolicLink(file.toPath()) }.getOrDefault(false)
        }
        return runCatching {
            val canonParent = file.parentFile?.canonicalFile ?: return@runCatching false
            val fileInCanonParent = File(canonParent, file.name)
            fileInCanonParent.canonicalFile != fileInCanonParent.absoluteFile
        }.getOrDefault(false)
    }

    private companion object {
        const val REC = '\u001E'
        const val FLD = '\u001F'
        const val MAX_LIST_ENTRIES = 5000
        const val BUFFER_BYTES = 64 * 1024
        const val SMALL_FILE_BYTES = 32L * 1024 * 1024
        const val TRASH_DIR_NAME = ".dualfiles_trash"

        const val CODE_OK = 0
        const val CODE_NOT_ALLOWED = 1
        const val CODE_NOT_FOUND = 2
        const val CODE_EXISTS = 3
        const val CODE_IO = 4
        const val CODE_VERIFY = 5
        const val CODE_PARTIAL_SOURCE = 6
        val ILLEGAL_NAME_CHARS = setOf('/', '\\', ':', '*', '?', '"', '<', '>', '|')

        /** /storage/emulated/0/Android/data/<pkg>/<entry...> or /storage/ABCD-1234/Android/obb/<pkg>/<entry...> */
        val PACKAGE_DIR_REGEX = Regex("^/storage/[^/]+/(?:\\d+/)?Android/(?:data|obb)/[^/]+/.+$")
        val RESTRICTED_ROOT_REGEX = Regex("^/storage/[^/]+/(?:\\d+/)?Android/(?:data|obb)(?:/.*)?$")
        val VOLUME_TRASH_REGEX = Regex("^/storage/[^/]+/(?:\\d+/)?\\.dualfiles_trash/[^/]+(?:/.*)?$")
    }
}
