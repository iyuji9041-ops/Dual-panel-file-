package com.zaswix.dualfiles.data

import android.os.Build
import android.os.FileObserver
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.debounce
import java.io.File

/**
 * Emits debounced directory change notifications for a single folder using [FileObserver].
 * Covers external file additions, deletions, renames/moves, and finished writes.
 */
object DirectoryWatcher {
    private const val WATCH_MASK =
        FileObserver.CREATE or
            FileObserver.DELETE or
            FileObserver.MOVED_FROM or
            FileObserver.MOVED_TO or
            FileObserver.CLOSE_WRITE

    @OptIn(FlowPreview::class)
    fun observeDirectory(dirPath: String, debounceMs: Long = 300L): Flow<Unit> = callbackFlow {
        val dir = File(dirPath)
        if (!dir.exists() || !dir.isDirectory || !dir.canRead()) {
            awaitClose {}
            return@callbackFlow
        }

        val observer: FileObserver? = runCatching {
            if (Build.VERSION.SDK_INT >= 29) {
                object : FileObserver(dir, WATCH_MASK) {
                    override fun onEvent(event: Int, path: String?) {
                        trySend(Unit)
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                object : FileObserver(dir.absolutePath, WATCH_MASK) {
                    override fun onEvent(event: Int, path: String?) {
                        trySend(Unit)
                    }
                }
            }
        }.getOrNull()

        runCatching { observer?.startWatching() }

        awaitClose {
            runCatching { observer?.stopWatching() }
        }
    }.debounce(debounceMs)
}
