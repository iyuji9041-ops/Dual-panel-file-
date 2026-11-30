package com.zaswix.dualfiles

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.zaswix.dualfiles.data.FileRepository
import com.zaswix.dualfiles.data.OperationJournal
import com.zaswix.dualfiles.data.OperationManager
import com.zaswix.dualfiles.data.OperationServiceBridge
import com.zaswix.dualfiles.model.ConflictDecision
import com.zaswix.dualfiles.model.ConflictResolution
import com.zaswix.dualfiles.model.DropActionMode
import com.zaswix.dualfiles.model.OperationKind
import com.zaswix.dualfiles.model.OperationSummaryResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OperationManagerTest {

    private lateinit var context: Context
    private lateinit var tempDir: File
    private lateinit var repo: FileRepository
    private var startedCount = 0
    private var stoppedCount = 0

    private val testBridge = object : OperationServiceBridge {
        override fun onOperationsStarted() { startedCount++ }
        override fun onOperationsStopped() { stoppedCount++ }
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        tempDir = File(context.cacheDir, "op_mgr_test_${UUID.randomUUID()}").apply { mkdirs() }
        repo = FileRepository(context, extraVolumeRoots = listOf(tempDir))
        startedCount = 0
        stoppedCount = 0
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    @Test
    fun `path overlap detects ancestor, descendant, and same paths accurately`() {
        val dirA = File(tempDir, "folderA").canonicalPath
        val childA = File(tempDir, "folderA/sub/file.txt").canonicalPath
        val siblingA = File(tempDir, "folderA_other/file.txt").canonicalPath

        assertTrue(OperationManager.pathsOverlap(setOf(dirA), setOf(childA)))
        assertTrue(OperationManager.pathsOverlap(setOf(childA), setOf(dirA)))
        assertTrue(OperationManager.pathsOverlap(setOf(dirA), setOf(dirA)))
        assertFalse(OperationManager.pathsOverlap(setOf(dirA), setOf(siblingA)))
    }

    @Test
    fun `conflict policies handle keep both, skip, replace, and apply to all`() = runBlocking {
        val src = File(tempDir, "src").apply { mkdirs() }
        val dst = File(tempDir, "dst").apply { mkdirs() }
        val f1 = File(src, "one.txt").apply { writeText("new-one") }
        val f2 = File(src, "two.txt").apply { writeText("new-two") }
        File(dst, "one.txt").writeText("old-one")
        File(dst, "two.txt").writeText("old-two")

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val mgr = OperationManager(context, repo, testBridge, scope)

        // 1. REPLACE with applyToAll = true
        val resolverJob = launch {
            val conflict = withTimeout(5000) {
                mgr.activeConflict.first { it != null }!!
            }
            assertEquals("one.txt", conflict.sourceName)
            mgr.resolveConflict(ConflictDecision(ConflictResolution.REPLACE, applyToAll = true))
        }

        val completed = CompletableDeferred<OperationSummaryResult>()
        mgr.submitTransfer(
            sourcePaths = listOf(f1.absolutePath, f2.absolutePath),
            targetDirPath = dst.absolutePath,
            actionMode = DropActionMode.COPY
        ) { completed.complete(it) }

        val res = withTimeout(10000) { completed.await() }
        resolverJob.join()

        assertEquals("new-one", File(dst, "one.txt").readText())
        assertEquals("new-two", File(dst, "two.txt").readText())
        assertTrue(dst.listFiles().orEmpty().none { it.name.endsWith(".part") })
        assertNotNull(res.undoRecord)
        assertEquals(2, res.undoRecord!!.movedPairs.size)

        // 2. SKIP conflict
        val f3 = File(src, "three.txt").apply { writeText("new-three") }
        val existing3 = File(dst, "three.txt").apply { writeText("keep-existing-three") }
        val skipResolver = launch {
            withTimeout(5000) { mgr.activeConflict.first { it != null } }
            mgr.resolveConflict(ConflictDecision(ConflictResolution.SKIP, applyToAll = false))
        }
        val skipDone = CompletableDeferred<OperationSummaryResult>()
        mgr.submitTransfer(
            sourcePaths = listOf(f3.absolutePath),
            targetDirPath = dst.absolutePath,
            actionMode = DropActionMode.COPY
        ) { skipDone.complete(it) }
        val skipRes = withTimeout(10000) { skipDone.await() }
        skipResolver.join()

        assertEquals("keep-existing-three", existing3.readText())
        assertTrue(skipRes.message.contains("1 skipped", ignoreCase = true))

        // 3. KEEP_BOTH conflict
        val keepResolver = launch {
            withTimeout(5000) { mgr.activeConflict.first { it != null } }
            mgr.resolveConflict(ConflictDecision(ConflictResolution.KEEP_BOTH, applyToAll = false))
        }
        val keepDone = CompletableDeferred<OperationSummaryResult>()
        mgr.submitTransfer(
            sourcePaths = listOf(f3.absolutePath),
            targetDirPath = dst.absolutePath,
            actionMode = DropActionMode.COPY
        ) { keepDone.complete(it) }
        withTimeout(10000) { keepDone.await() }
        keepResolver.join()

        assertEquals("keep-existing-three", existing3.readText())
        assertEquals("new-three", File(dst, "three_1.txt").readText())
    }

    @Test
    fun `cancel mid batch cleans part files and preserves completed items with undo`() = runBlocking {
        val src = File(tempDir, "cancel_src").apply { mkdirs() }
        val dst = File(tempDir, "cancel_dst").apply { mkdirs() }
        val f1 = File(src, "first.txt").apply { writeText("first-data") }
        val f2 = File(src, "second.txt").apply { writeText("second-data") }
        // Make second.txt hit a conflict so we can deterministically cancel while paused after first.txt completes!
        File(dst, "second.txt").writeText("existing-second")

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val mgr = OperationManager(context, repo, testBridge, scope)

        val doneDeferred = CompletableDeferred<OperationSummaryResult>()
        val opId = mgr.submitTransfer(
            sourcePaths = listOf(f1.absolutePath, f2.absolutePath),
            targetDirPath = dst.absolutePath,
            actionMode = DropActionMode.MOVE
        ) { doneDeferred.complete(it) }

        withTimeout(5000) { mgr.activeConflict.first { it != null } }
        mgr.cancelOperation(opId)

        val summary = withTimeout(5000) { doneDeferred.await() }
        assertTrue(summary.wasCancelled)
        val undoRecord = requireNotNull(summary.undoRecord) {
            "First completed item must still have an undo record"
        }
        assertEquals(1, undoRecord.movedPairs.size)
        assertTrue(File(dst, "first.txt").exists())
        assertFalse(f1.exists())
        assertTrue("Second item must remain untouched at source", f2.exists())
        assertTrue(dst.listFiles().orEmpty().none { it.name.endsWith(".part") })

        // Verify undo works on the partial batch
        repo.undoTransfer(undoRecord).getOrThrow()
        assertTrue(f1.exists())
        assertFalse(File(dst, "first.txt").exists())
    }

    @Test
    fun `journal recovers interrupted part files on startup`() {
        val journal = OperationJournal(context)
        val leftoverPart = File(tempDir, "bigfile.bin.part").apply { writeText("partial") }
        journal.registerOperation("op-crashed", OperationKind.COPY, "Copying bigfile.bin")
        journal.addPartPath("op-crashed", leftoverPart)

        val recovered = journal.recoverInterruptedOperations()
        assertTrue(recovered.contains("Copying bigfile.bin"))
        assertFalse(leftoverPart.exists())
        assertTrue(journal.recoverInterruptedOperations().isEmpty())
    }

    @Test
    fun `overlapping queued operations execute sequentially and disjoint ones run cleanly`() = runBlocking {
        val src = File(tempDir, "queue_src").apply { mkdirs() }
        val dst = File(tempDir, "queue_dst").apply { mkdirs() }
        val f1 = File(src, "item1.txt").apply { writeText("one") }
        val f2 = File(src, "item2.txt").apply { writeText("two") }

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val mgr = OperationManager(context, repo, testBridge, scope)

        val d1 = CompletableDeferred<OperationSummaryResult>()
        val d2 = CompletableDeferred<OperationSummaryResult>()

        mgr.submitTransfer(listOf(f1.absolutePath), dst.absolutePath, DropActionMode.COPY) { d1.complete(it) }
        mgr.submitTransfer(listOf(f2.absolutePath), dst.absolutePath, DropActionMode.COPY) { d2.complete(it) }

        val r1 = withTimeout(10000) { d1.await() }
        val r2 = withTimeout(10000) { d2.await() }
        assertNotNull(r1.undoRecord)
        assertNotNull(r2.undoRecord)
        delay(50)
        assertTrue(startedCount >= 1)
        assertTrue(stoppedCount >= 1)
        assertTrue(mgr.activeOperations.value.isEmpty())
    }
}
