package com.zaswix.dualfiles.data

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.zaswix.dualfiles.model.ConflictDecision
import com.zaswix.dualfiles.model.ConflictPrompt
import com.zaswix.dualfiles.model.ConflictResolution
import com.zaswix.dualfiles.model.DropActionMode
import com.zaswix.dualfiles.model.OperationKind
import com.zaswix.dualfiles.model.OperationProgress
import com.zaswix.dualfiles.model.OperationSummaryResult
import com.zaswix.dualfiles.service.FileOperationService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.UUID

interface OperationServiceBridge {
    fun onOperationsStarted()
    fun onOperationsStopped()
}

class AndroidOperationServiceBridge(private val context: Context) : OperationServiceBridge {
    private val appContext = context.applicationContext

    override fun onOperationsStarted() {
        runCatching {
            val intent = Intent(appContext, FileOperationService::class.java).apply {
                action = FileOperationService.ACTION_START
            }
            ContextCompat.startForegroundService(appContext, intent)
        }
    }

    override fun onOperationsStopped() {
        runCatching {
            val intent = Intent(appContext, FileOperationService::class.java).apply {
                action = FileOperationService.ACTION_STOP
            }
            appContext.startService(intent)
        }
    }
}

/**
 * Single-queue operation scheduler for copy, move, compress, and extract.
 * Operations touching overlapping paths run sequentially; disjoint ones run in parallel.
 */
class OperationManager(
    context: Context,
    private val repository: FileRepository,
    private val serviceBridge: OperationServiceBridge = AndroidOperationServiceBridge(context),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val journal: OperationJournal = OperationJournal(context)
) {

    companion object {
        @Volatile
        private var instance: OperationManager? = null

        fun getInstance(context: Context): OperationManager {
            return instance ?: synchronized(this) {
                instance ?: OperationManager(
                    context = context.applicationContext,
                    repository = FileRepository(context.applicationContext)
                ).also { instance = it }
            }
        }

        fun pathsOverlap(a: Set<String>, b: Set<String>): Boolean {
            for (pathA in a) {
                for (pathB in b) {
                    if (isSameOrAncestor(pathA, pathB) || isSameOrAncestor(pathB, pathA)) {
                        return true
                    }
                }
            }
            return false
        }

        private fun isSameOrAncestor(parent: String, child: String): Boolean {
            if (parent == child) return true
            val prefix = if (parent.endsWith(File.separator)) parent else parent + File.separator
            return child.startsWith(prefix)
        }
    }

    private data class QueuedOp(
        val id: String,
        val kind: OperationKind,
        val title: String,
        val touchedPaths: Set<String>,
        val runner: suspend (OperationContext) -> OperationSummaryResult
    )

    private class RunningOp(
        val id: String,
        val touchedPaths: Set<String>,
        val job: Job
    )

    private inner class OperationContext(
        val opId: String,
        val kind: OperationKind,
        val title: String,
        val totalBytes: Long,
        val totalFiles: Int,
        val startTimeMs: Long = System.currentTimeMillis()
    ) {
        private var bytesDone = 0L
        private var filesDone = 0
        private var currentFile = ""
        private var lastEmitMs = 0L
        private var cachedApplyToAll: ConflictResolution? = null
        var partialBeforeCancel: OperationSummaryResult? = null

        fun reportProgress(fileName: String, bytesDelta: Long, filesDelta: Int, force: Boolean = false) {
            currentFile = fileName
            bytesDone += bytesDelta
            filesDone += filesDelta
            val now = System.currentTimeMillis()
            if (!force && filesDelta == 0 && (now - lastEmitMs) < 80L) return
            lastEmitMs = now

            val elapsedSec = ((now - startTimeMs).coerceAtLeast(1L)) / 1000.0
            val speed = if (bytesDone > 0 && elapsedSec > 0.05) (bytesDone / elapsedSec).toLong() else 0L
            val remaining = (totalBytes - bytesDone).coerceAtLeast(0L)
            val eta = if (speed > 0L && totalBytes > 0L) (remaining / speed) else null

            updateProgress(
                OperationProgress(
                    operationId = opId,
                    kind = kind,
                    title = title,
                    currentFileName = currentFile,
                    bytesDone = bytesDone.coerceAtMost(totalBytes.coerceAtLeast(bytesDone)),
                    totalBytes = totalBytes,
                    filesDone = filesDone,
                    totalFiles = totalFiles,
                    speedBytesPerSec = speed,
                    etaSeconds = eta
                )
            )
        }

        suspend fun resolveConflict(src: File, existingDest: File): ConflictResolution {
            cachedApplyToAll?.let { return it }
            return conflictMutex.withLock {
                cachedApplyToAll?.let { return@withLock it }
                val deferred = CompletableDeferred<ConflictDecision>()
                pendingConflictDeferred = deferred
                _activeConflict.value = ConflictPrompt(
                    id = UUID.randomUUID().toString(),
                    sourceName = src.name,
                    destinationPath = existingDest.absolutePath,
                    isDirectory = existingDest.isDirectory
                )
                try {
                    val decision = deferred.await()
                    if (decision.applyToAll) {
                        cachedApplyToAll = decision.resolution
                    }
                    decision.resolution
                } finally {
                    pendingConflictDeferred = null
                    _activeConflict.value = null
                }
            }
        }
    }

    private val queueLock = Any()
    private val pendingQueue = ArrayDeque<QueuedOp>()
    private val runningOps = mutableMapOf<String, RunningOp>()
    private val progressMap = linkedMapOf<String, OperationProgress>()

    private val conflictMutex = Mutex()
    @Volatile
    private var pendingConflictDeferred: CompletableDeferred<ConflictDecision>? = null

    private val _activeOperations = MutableStateFlow<List<OperationProgress>>(emptyList())
    val activeOperations: StateFlow<List<OperationProgress>> = _activeOperations.asStateFlow()

    private val _busyPaths = MutableStateFlow<Set<String>>(emptySet())
    val busyPaths: StateFlow<Set<String>> = _busyPaths.asStateFlow()

    private val _activeConflict = MutableStateFlow<ConflictPrompt?>(null)
    val activeConflict: StateFlow<ConflictPrompt?> = _activeConflict.asStateFlow()

    private val _operationEvents = MutableSharedFlow<OperationSummaryResult>(
        replay = 0,
        extraBufferCapacity = 32
    )
    val operationEvents: SharedFlow<OperationSummaryResult> = _operationEvents.asSharedFlow()

    fun recoverInterruptedOperations(): List<String> = journal.recoverInterruptedOperations()

    fun isPathBusy(path: String): Boolean {
        val canonical = canonicalOf(path)
        return pathsOverlap(setOf(canonical), _busyPaths.value)
    }

    fun resolveConflict(decision: ConflictDecision) {
        pendingConflictDeferred?.complete(decision)
    }

    fun cancelOperation(operationId: String) {
        var cancelledQueued: QueuedOp? = null
        var runningJob: Job? = null
        synchronized(queueLock) {
            val iter = pendingQueue.iterator()
            while (iter.hasNext()) {
                val item = iter.next()
                if (item.id == operationId) {
                    iter.remove()
                    cancelledQueued = item
                    break
                }
            }
            runningJob = runningOps[operationId]?.job
            recomputeBusyPathsLocked()
        }
        cancelledQueued?.let {
            _operationEvents.tryEmit(
                OperationSummaryResult(message = "Cancelled ${it.title}", wasCancelled = true)
            )
        }
        runningJob?.cancel()
    }

    fun cancelAll() {
        val toCancel = mutableListOf<Job>()
        synchronized(queueLock) {
            pendingQueue.clear()
            runningOps.values.forEach { toCancel.add(it.job) }
            recomputeBusyPathsLocked()
        }
        pendingConflictDeferred?.cancel()
        toCancel.forEach { it.cancel() }
    }

    fun submitTransfer(
        sourcePaths: List<String>,
        targetDirPath: String,
        actionMode: DropActionMode,
        onCompleted: ((OperationSummaryResult) -> Unit)? = null
    ): String {
        val opId = UUID.randomUUID().toString()
        val verb = if (actionMode == DropActionMode.MOVE) "Moving" else "Copying"
        val title = "$verb ${sourcePaths.size} item${if (sourcePaths.size == 1) "" else "s"}"
        val touched = (sourcePaths + targetDirPath).map(::canonicalOf).toSet()

        enqueue(
            QueuedOp(
                id = opId,
                kind = if (actionMode == DropActionMode.MOVE) OperationKind.MOVE else OperationKind.COPY,
                title = title,
                touchedPaths = touched
            ) { ctx ->
                val (totalBytes, totalFiles) = repository.computePathsWorkEstimate(sourcePaths)
                val richCtx = OperationContext(opId, ctx.kind, title, totalBytes, totalFiles)
                richCtx.reportProgress(File(sourcePaths.firstOrNull() ?: "").name, 0L, 0, force = true)

                val callbacks = OperationCallbacks(
                    onProgress = { file, bytes, files -> richCtx.reportProgress(file, bytes, files) },
                    onPartCreated = { part -> journal.addPartPath(opId, part) },
                    onPartFinalized = { part -> journal.removePartPath(opId, part) },
                    conflictResolver = { src, dst -> richCtx.resolveConflict(src, dst) },
                    onCancelledWithPartialBatch = { partial ->
                        richCtx.partialBeforeCancel = OperationSummaryResult(
                            message = partial.summaryMessage,
                            undoRecord = partial.record,
                            details = partial.results,
                            wasCancelled = true
                        )
                    }
                )

                try {
                    val result = repository.transferItems(sourcePaths, targetDirPath, actionMode, callbacks)
                    val summary = result.fold(
                        onSuccess = { batch ->
                            OperationSummaryResult(
                                message = batch.summaryMessage,
                                undoRecord = batch.record,
                                details = batch.results
                            )
                        },
                        onFailure = { err ->
                            OperationSummaryResult(message = err.message ?: "Transfer failed")
                        }
                    )
                    onCompleted?.invoke(summary)
                    summary
                } catch (ce: CancellationException) {
                    val cancelResult = richCtx.partialBeforeCancel ?: OperationSummaryResult(
                        message = "Cancelled $title",
                        wasCancelled = true
                    )
                    onCompleted?.invoke(cancelResult)
                    throw ce
                }
            }
        )
        return opId
    }

    fun submitCompress(
        sourcePaths: List<String>,
        destinationDirPath: String,
        archiveName: String,
        onCompleted: ((OperationSummaryResult) -> Unit)? = null
    ): String {
        val opId = UUID.randomUUID().toString()
        val title = "Compressing $archiveName"
        val touched = (sourcePaths + destinationDirPath).map(::canonicalOf).toSet()

        enqueue(
            QueuedOp(
                id = opId,
                kind = OperationKind.COMPRESS,
                title = title,
                touchedPaths = touched
            ) { ctx ->
                val (totalBytes, totalFiles) = repository.computePathsWorkEstimate(sourcePaths)
                val richCtx = OperationContext(opId, ctx.kind, title, totalBytes, totalFiles)
                richCtx.reportProgress(archiveName, 0L, 0, force = true)

                val callbacks = OperationCallbacks(
                    onProgress = { file, bytes, files -> richCtx.reportProgress(file, bytes, files) },
                    onPartCreated = { part -> journal.addPartPath(opId, part) },
                    onPartFinalized = { part -> journal.removePartPath(opId, part) }
                )

                val result = repository.compressToZip(sourcePaths, destinationDirPath, archiveName, callbacks)
                val summary = result.fold(
                    onSuccess = { res ->
                        val skipped = if (res.skippedItems.isNotEmpty()) {
                            " (${res.skippedItems.size} skipped)"
                        } else ""
                        val skippedDetails = res.skippedItems.map { raw ->
                            val itemName = raw.substringBefore(" (").ifBlank { raw }
                            val reason = raw.substringAfter(" (", "").removeSuffix(")").ifBlank { "Skipped" }
                            com.zaswix.dualfiles.model.ItemTransferResult(
                                sourcePath = "",
                                destinationPath = null,
                                itemName = itemName,
                                status = com.zaswix.dualfiles.model.ItemTransferStatus.SKIPPED,
                                reason = reason
                            )
                        }
                        OperationSummaryResult(
                            message = "Created archive '${res.archive.name}' (${res.archive.formattedSize()})$skipped",
                            details = skippedDetails
                        )
                    },
                    onFailure = { err ->
                        OperationSummaryResult(message = err.message ?: "ZIP compression failed.")
                    }
                )
                onCompleted?.invoke(summary)
                summary
            }
        )
        return opId
    }

    fun submitExtract(
        zipPath: String,
        targetDirPath: String,
        targetLabel: String,
        onCompleted: ((OperationSummaryResult) -> Unit)? = null
    ): String {
        val opId = UUID.randomUUID().toString()
        val zipName = File(zipPath).name
        val title = "Extracting $zipName"
        val touched = setOf(canonicalOf(zipPath), canonicalOf(targetDirPath))

        enqueue(
            QueuedOp(
                id = opId,
                kind = OperationKind.EXTRACT,
                title = title,
                touchedPaths = touched
            ) { ctx ->
                val (totalBytes, totalFiles) = repository.computeZipWorkEstimate(zipPath)
                val richCtx = OperationContext(opId, ctx.kind, title, totalBytes, totalFiles)
                richCtx.reportProgress(zipName, 0L, 0, force = true)

                val callbacks = OperationCallbacks(
                    onProgress = { file, bytes, files -> richCtx.reportProgress(file, bytes, files) },
                    onPartCreated = { part -> journal.addPartPath(opId, part) },
                    onPartFinalized = { part -> journal.removePartPath(opId, part) }
                )

                val result = repository.extractZipArchive(zipPath, targetDirPath, callbacks)
                val summary = result.fold(
                    onSuccess = { folder ->
                        OperationSummaryResult(message = "Extracted to '${folder.name}' in $targetLabel")
                    },
                    onFailure = { err ->
                        OperationSummaryResult(message = err.message ?: "Failed to extract ZIP archive.")
                    }
                )
                onCompleted?.invoke(summary)
                summary
            }
        )
        return opId
    }

    private fun enqueue(op: QueuedOp) {
        synchronized(queueLock) {
            pendingQueue.addLast(op)
            recomputeBusyPathsLocked()
        }
        dispatchReadyOperations()
    }

    private fun dispatchReadyOperations() {
        val toStart = mutableListOf<QueuedOp>()
        var becameActive = false

        synchronized(queueLock) {
            val activePathsSnapshot = runningOps.values.flatMap { it.touchedPaths }.toMutableSet()
            val remaining = ArrayDeque<QueuedOp>()

            while (pendingQueue.isNotEmpty()) {
                val candidate = pendingQueue.removeFirst()
                if (!pathsOverlap(candidate.touchedPaths, activePathsSnapshot)) {
                    toStart.add(candidate)
                    activePathsSnapshot.addAll(candidate.touchedPaths)
                } else {
                    remaining.addLast(candidate)
                }
            }
            pendingQueue.addAll(remaining)

            if (toStart.isNotEmpty()) {
                becameActive = runningOps.isEmpty()
                for (op in toStart) {
                    val job = launchOperationJob(op)
                    runningOps[op.id] = RunningOp(op.id, op.touchedPaths, job)
                    progressMap[op.id] = OperationProgress(
                        operationId = op.id,
                        kind = op.kind,
                        title = op.title,
                        currentFileName = "",
                        bytesDone = 0L,
                        totalBytes = 0L,
                        filesDone = 0,
                        totalFiles = 0,
                        speedBytesPerSec = 0L,
                        etaSeconds = null
                    )
                }
                _activeOperations.value = progressMap.values.toList()
            }
            recomputeBusyPathsLocked()
        }

        if (becameActive) {
            serviceBridge.onOperationsStarted()
        }
    }

    private fun launchOperationJob(op: QueuedOp): Job {
        return scope.launch {
            journal.registerOperation(op.id, op.kind, op.title)
            val ctx = OperationContext(op.id, op.kind, op.title, 0L, 0)
            var cancelledSummary: OperationSummaryResult? = null
            var normalSummary: OperationSummaryResult? = null

            try {
                normalSummary = op.runner(ctx)
            } catch (_: CancellationException) {
                cancelledSummary = OperationSummaryResult(
                    message = "Cancelled ${op.title}",
                    wasCancelled = true
                )
            } catch (t: Throwable) {
                normalSummary = OperationSummaryResult(message = t.message ?: "${op.title} failed.")
            } finally {
                journal.completeOperation(op.id)
                var becameIdle = false
                synchronized(queueLock) {
                    runningOps.remove(op.id)
                    progressMap.remove(op.id)
                    _activeOperations.value = progressMap.values.toList()
                    becameIdle = runningOps.isEmpty() && pendingQueue.isEmpty()
                    recomputeBusyPathsLocked()
                }
                val finalEvent = normalSummary ?: cancelledSummary
                if (finalEvent != null) {
                    _operationEvents.tryEmit(finalEvent)
                }
                if (becameIdle) {
                    serviceBridge.onOperationsStopped()
                } else {
                    dispatchReadyOperations()
                }
            }
        }
    }

    private fun updateProgress(progress: OperationProgress) {
        synchronized(queueLock) {
            if (runningOps.containsKey(progress.operationId)) {
                progressMap[progress.operationId] = progress
                _activeOperations.value = progressMap.values.toList()
            }
        }
    }

    private fun recomputeBusyPathsLocked() {
        val paths = linkedSetOf<String>()
        runningOps.values.forEach { paths.addAll(it.touchedPaths) }
        pendingQueue.forEach { paths.addAll(it.touchedPaths) }
        _busyPaths.value = paths
    }

    private fun canonicalOf(path: String): String {
        val normalized = FileRepository.normalizeStoragePath(path)
        return runCatching { File(normalized).canonicalPath }.getOrDefault(normalized)
    }
}
