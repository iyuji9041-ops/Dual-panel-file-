package com.zaswix.dualfiles

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.zaswix.dualfiles.data.FileRepository
import com.zaswix.dualfiles.model.ListingResult
import com.zaswix.dualfiles.model.SortOption
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class ListingAndSearchTest {

    private lateinit var context: Context
    private lateinit var tempDir: File
    private lateinit var repo: FileRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        tempDir = File(context.cacheDir, "listing_test_${UUID.randomUUID()}").apply { mkdirs() }
        repo = FileRepository(context, extraVolumeRoots = listOf(tempDir))
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    @Test
    fun `listDirectory distinguishes empty folder from missing or unreadable folder`() = runBlocking {
        val emptyDir = File(tempDir, "empty_folder").apply { mkdirs() }
        val emptyRes = repo.listDirectory(emptyDir.absolutePath, SortOption.NAME_ASC, "", false)
        assertTrue(emptyRes is ListingResult.Success)
        assertTrue((emptyRes as ListingResult.Success).items.isEmpty())

        val missingDir = File(tempDir, "does_not_exist")
        val missingRes = repo.listDirectory(missingDir.absolutePath, SortOption.NAME_ASC, "", false)
        assertTrue(missingRes is ListingResult.Missing)

        // Pass a regular file as dirPath or simulate Android/data unreadable path check
        val androidDataMock = File(tempDir, "Android/data/com.other.app").apply { mkdirs() }
        // In Linux non-root tests chmod 000 makes listFiles() return null (unless running as root).
        val readableChanged = androidDataMock.setReadable(false, false)
        try {
            if (readableChanged && androidDataMock.listFiles() == null) {
                val res = repo.listDirectory(androidDataMock.absolutePath, SortOption.NAME_ASC, "", false)
                assertTrue(res is ListingResult.Unreadable)
                assertTrue((res as ListingResult.Unreadable).isAndroidRestricted)
            }
        } finally {
            androidDataMock.setReadable(true, false)
        }
    }

    @Test
    fun `collectLatest cancels slower earlier listing request so stale list never overwrites`() = runBlocking {
        val dirSlow = File(tempDir, "slow_dir").apply { mkdirs() }
        val dirFast = File(tempDir, "fast_dir").apply { mkdirs() }
        File(dirSlow, "stale_item.txt").writeText("old")
        File(dirFast, "fresh_item.txt").writeText("new")

        val pathTrigger = MutableStateFlow(dirSlow.absolutePath)
        val observed = mutableListOf<List<String>>()

        val collectorJob = launch {
            pathTrigger.collectLatest { path ->
                if (path == dirSlow.absolutePath) {
                    delay(250) // slow earlier request
                }
                val res = repo.listDirectory(path, SortOption.NAME_ASC, "", false) as ListingResult.Success
                observed.add(res.items.map { it.name })
            }
        }

        delay(40) // Slow request is mid-flight
        pathTrigger.value = dirFast.absolutePath // Newer request cancels slow request
        delay(300)
        collectorJob.cancel()

        assertEquals(1, observed.size)
        assertEquals(listOf("fresh_item.txt"), observed.first())
    }

    @Test
    fun `listDirectory computes childCount lazily and search respects hidden toggle`() = runBlocking {
        val root = File(tempDir, "lazy_root").apply { mkdirs() }
        val sub = File(root, "SubFolder").apply { mkdirs() }
        File(sub, "a.txt").writeText("a")
        File(sub, "b.txt").writeText("b")
        File(root, ".secret_notes.txt").writeText("hidden")

        val resNoHidden = repo.listDirectory(root.absolutePath, SortOption.NAME_ASC, "", false) as ListingResult.Success
        assertEquals(1, resNoHidden.items.size)
        val folderItem = resNoHidden.items.first()
        assertEquals(-1, folderItem.childCount) // Not computed eagerly
        assertEquals("Folder", folderItem.formattedSize())

        val lazyCount = repo.countDirectChildren(sub.absolutePath)
        assertEquals(2, lazyCount)

        val searchVisible = repo.listDirectory(root.absolutePath, SortOption.NAME_ASC, "secret", false) as ListingResult.Success
        assertTrue(searchVisible.items.isEmpty())

        val searchHidden = repo.listDirectory(root.absolutePath, SortOption.NAME_ASC, "secret", true) as ListingResult.Success
        assertEquals(1, searchHidden.items.size)
        assertFalse(searchHidden.items.first().isDirectory)
    }
}
