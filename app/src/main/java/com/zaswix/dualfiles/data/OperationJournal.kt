package com.zaswix.dualfiles.data

import android.content.Context
import com.zaswix.dualfiles.model.OperationKind
import java.io.File
import java.nio.charset.StandardCharsets

/**
 * Small per-operation on-disk journal stored in app-private filesDir.
 * Tracks active `.part` staging files/folders so if the process is killed mid-operation,
 * the next app launch deletes leftover `.part` artifacts and notifies the user.
 */
class OperationJournal(context: Context) {

    private val journalDir: File = File(context.filesDir, "op_journal").apply { mkdirs() }
    private val lock = Any()

    data class JournalEntry(
        val operationId: String,
        val kind: OperationKind,
        val title: String,
        val partPaths: MutableSet<String> = linkedSetOf()
    )

    private val entries = mutableMapOf<String, JournalEntry>()

    fun registerOperation(operationId: String, kind: OperationKind, title: String) {
        synchronized(lock) {
            val entry = JournalEntry(operationId = operationId, kind = kind, title = title)
            entries[operationId] = entry
            writeEntryAtomically(entry)
        }
    }

    fun addPartPath(operationId: String, partFile: File) {
        synchronized(lock) {
            val entry = entries[operationId] ?: return
            if (entry.partPaths.add(partFile.absolutePath)) {
                writeEntryAtomically(entry)
            }
        }
    }

    fun removePartPath(operationId: String, partFile: File) {
        synchronized(lock) {
            val entry = entries[operationId] ?: return
            if (entry.partPaths.remove(partFile.absolutePath)) {
                writeEntryAtomically(entry)
            }
        }
    }

    fun completeOperation(operationId: String) {
        synchronized(lock) {
            entries.remove(operationId)
            File(journalDir, "$operationId.journal").delete()
            File(journalDir, "$operationId.journal.tmp").delete()
        }
    }

    /**
     * Scans for leftover journals from a killed process, deletes any `.part` files/folders
     * recorded in them, removes the stale journals, and returns titles of interrupted ops.
     */
    fun recoverInterruptedOperations(): List<String> {
        synchronized(lock) {
            val recoveredTitles = mutableListOf<String>()
            val files = journalDir.listFiles().orEmpty()
            for (file in files) {
                if (file.name.endsWith(".tmp")) {
                    file.delete()
                    continue
                }
                if (!file.name.endsWith(".journal")) continue

                val lines = runCatching { file.readLines(StandardCharsets.UTF_8) }.getOrDefault(emptyList())
                val title = lines.getOrNull(1)?.takeIf { it.isNotBlank() } ?: "File operation"
                val partPaths = lines.drop(2)
                var restored = 0
                // Backups ('.replace_bak_') are the user's ORIGINAL files. Restore them first,
                // then clean the '.part' staging leftovers. Never delete an original blindly.
                for (rawPath in partPaths.sortedByDescending { it.contains(REPLACE_BAK_MARKER) }) {
                    val part = File(rawPath)
                    if (part.exists() && isPartArtifact(part)) {
                        if (recoverArtifact(part)) restored++
                    }
                }
                recoveredTitles.add(if (restored > 0) "$title ($restored original item(s) restored)" else title)
                file.delete()
            }
            return recoveredTitles
        }
    }

    private fun isPartArtifact(file: File): Boolean {
        val name = file.name
        return name.endsWith(".part") || name.startsWith(REPLACE_BAK_MARKER)
    }

    /**
     * Recovers one leftover artifact. Returns true if an original file was restored.
     * Backup name format: ".replace_bak_<8hex>_<originalName>".
     */
    private fun recoverArtifact(part: File): Boolean {
        if (!part.name.startsWith(REPLACE_BAK_MARKER)) {
            part.deleteRecursively()
            return false
        }
        val originalName = part.name.removePrefix(REPLACE_BAK_MARKER).substringAfter('_', "")
        val parent = part.parentFile
        if (originalName.isEmpty() || parent == null) return false // unknown layout: keep it, never delete
        val dest = File(parent, originalName)
        return if (!dest.exists()) {
            // The replacement never finished: put the original back.
            part.renameTo(dest)
        } else {
            // The new file is already in place; only the leftover backup remains.
            part.deleteRecursively()
            false
        }
    }

    private companion object {
        const val REPLACE_BAK_MARKER = ".replace_bak_"
    }

    private fun writeEntryAtomically(entry: JournalEntry) {
        if (!journalDir.exists()) journalDir.mkdirs()
        val tmp = File(journalDir, "${entry.operationId}.journal.tmp")
        val target = File(journalDir, "${entry.operationId}.journal")
        val payload = buildString {
            append(entry.kind.name).append('\n')
            append(entry.title.replace('\n', ' ')).append('\n')
            entry.partPaths.forEach { append(it).append('\n') }
        }
        runCatching {
            tmp.writeText(payload, StandardCharsets.UTF_8)
            if (target.exists()) target.delete()
            tmp.renameTo(target)
        }
    }
}
