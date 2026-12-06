package com.zaswix.dualfiles.data

import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import com.zaswix.dualfiles.model.ApkInstallerApp
import com.zaswix.dualfiles.model.ApkPackageMetadata
import java.io.File
import java.util.Locale

/**
 * Stateless helpers for sharing, opening, and installing files with other apps.
 * Fully offline: only local FileProvider content:// URIs are created.
 */
object FileActions {

    private const val MIME_APK = "application/vnd.android.package-archive"
    private const val TRASH_DIR_NAME = ".dualfiles_trash"

    private fun isAllowedUserFile(context: Context, file: File): Boolean {
        val canonical = runCatching { file.canonicalPath }.getOrNull() ?: return false
        val appPrivateDirs = listOfNotNull(
            context.dataDir,
            context.filesDir,
            context.cacheDir
        ).mapNotNull { runCatching { it.canonicalPath }.getOrNull() }
        val inPrivate = appPrivateDirs.any { base ->
            canonical == base || canonical.startsWith(if (base.endsWith("/")) base else "$base/")
        }
        val inTrash = canonical.split('/').any { it == TRASH_DIR_NAME }
        return !inPrivate && !inTrash
    }

    private fun uriFor(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun mimeOf(file: File): String {
        val ext = file.extension.lowercase(Locale.ROOT)
        if (ext == "apk") return MIME_APK
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
    }

    /** Share one or many FILES (folders are skipped because Android cannot share a directory). */
    fun share(context: Context, paths: Collection<String>) {
        val files = paths.map { File(it) }.filter { it.isFile && it.canRead() && isAllowedUserFile(context, it) }
        if (files.isEmpty()) {
            Toast.makeText(context, "Nothing to share (folders can't be shared)", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val uris = ArrayList(files.map { uriFor(context, it) })
            val intent = if (uris.size == 1) {
                Intent(Intent.ACTION_SEND).apply {
                    type = mimeOf(files.first())
                    putExtra(Intent.EXTRA_STREAM, uris.first())
                }
            } else {
                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    val mimes = files.map { mimeOf(it) }.distinct()
                    type = if (mimes.size == 1) mimes.first() else "*/*"
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                }
            }
            val clip = ClipData.newRawUri(files.first().name, uris.first())
            uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
            intent.clipData = clip
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

            val chooser = Intent.createChooser(intent, "Share")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        } catch (e: Exception) {
            Toast.makeText(context, "Share failed: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    /** "Open with…" -> system app chooser for this file type. */
    fun openWith(context: Context, path: String) {
        val file = File(path)
        if (!file.isFile || !isAllowedUserFile(context, file)) return
        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uriFor(context, file), mimeOf(file))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Open with")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        } catch (e: Exception) {
            Toast.makeText(context, "No app can open this file", Toast.LENGTH_SHORT).show()
        }
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(true)
        } else {
            true
        }
    }

    fun openUnknownSourcesSettings(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "Open Settings -> Apps -> DualFiles -> Install unknown apps", Toast.LENGTH_LONG).show()
        }
    }

    fun readApkMetadata(context: Context, apkPath: String): ApkPackageMetadata {
        val file = File(apkPath)
        if (!file.isFile || !file.canRead()) return ApkPackageMetadata()
        val pm = context.packageManager
        val pkgInfo = runCatching {
            if (Build.VERSION.SDK_INT >= 33) {
                pm.getPackageArchiveInfo(apkPath, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkPath, 0)
            }
        }.getOrNull() ?: return ApkPackageMetadata()

        val appInfo = pkgInfo.applicationInfo
        val label = if (appInfo != null) {
            appInfo.sourceDir = apkPath
            appInfo.publicSourceDir = apkPath
            runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrNull()
        } else {
            null
        }
        return ApkPackageMetadata(
            appLabel = label?.takeIf { it.isNotBlank() },
            packageName = pkgInfo.packageName,
            versionName = pkgInfo.versionName,
            versionCode = PackageInfoCompat.getLongVersionCode(pkgInfo)
        )
    }

    fun discoverApkInstallers(context: Context): List<ApkInstallerApp> {
        val pm = context.packageManager
        val probes = listOf(
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse("content://${context.packageName}.fileprovider/probe.apk"), MIME_APK)
            },
            Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
                setDataAndType(Uri.parse("content://${context.packageName}.fileprovider/probe.apk"), MIME_APK)
            }
        )
        val seen = linkedMapOf<String, ApkInstallerApp>()
        for (probe in probes) {
            val resolved = runCatching {
                if (Build.VERSION.SDK_INT >= 33) {
                    pm.queryIntentActivities(
                        probe,
                        PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
                    )
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(probe, PackageManager.MATCH_DEFAULT_ONLY)
                }
            }.getOrDefault(emptyList())

            for (ri in resolved) {
                val ai = ri.activityInfo ?: continue
                if (!ai.exported || ai.packageName == context.packageName) continue
                val key = "${ai.packageName}/${ai.name}"
                if (key in seen) continue
                val label = runCatching { ri.loadLabel(pm).toString() }
                    .getOrDefault(ai.packageName)
                    .ifBlank { ai.packageName }
                val isSystem = ai.packageName.contains("packageinstaller", ignoreCase = true)
                seen[key] = ApkInstallerApp(
                    packageName = ai.packageName,
                    activityName = ai.name,
                    displayName = label,
                    isSystemDefault = isSystem
                )
            }
        }
        return seen.values.sortedByDescending { it.isSystemDefault }
    }

    fun launchApkInstaller(
        context: Context,
        apkPath: String,
        targetInstaller: ApkInstallerApp?
    ): Result<Unit> = runCatching {
        val file = File(apkPath)
        require(file.isFile && file.canRead()) { "APK file cannot be read." }
        if (!isAllowedUserFile(context, file)) {
            throw SecurityException("Installing internal app or recycle bin files is not permitted.")
        }
        val uri = uriFor(context, file)
        val baseIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, MIME_APK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (targetInstaller != null) {
                component = ComponentName(targetInstaller.packageName, targetInstaller.activityName)
            }
        }
        val launchIntent = if (targetInstaller != null) {
            baseIntent
        } else {
            Intent.createChooser(baseIntent, "Install APK with")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(launchIntent)
    }
}

/** Favorites that survive app restarts (plain SharedPreferences, no extra dependency). */
object FavoritesStore {
    private const val PREFS = "dualfiles_favorites"
    private const val KEY = "paths"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun all(context: Context): Set<String> =
        prefs(context).getStringSet(KEY, emptySet()) ?: emptySet()

    fun isFavorite(context: Context, path: String): Boolean = all(context).contains(path)

    /** @return the NEW state (true = now a favorite). */
    fun toggle(context: Context, path: String): Boolean {
        // getStringSet's result must never be mutated in place, so copy first.
        val set = all(context).toMutableSet()
        val nowFav = if (set.contains(path)) { set.remove(path); false } else { set.add(path); true }
        prefs(context).edit().putStringSet(KEY, set).apply()
        return nowFav
    }
}
