package com.zaswix.dualfiles.ui.components

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zaswix.dualfiles.R
import com.zaswix.dualfiles.data.TrashEntry
import java.io.File
import java.text.DateFormat
import java.util.Date

/** Recycle Bin: restore, delete forever, or empty everything (with confirmation). */
@Composable
fun RecycleBinDialog(
    entries: List<TrashEntry>,
    onRestore: (String) -> Unit,
    onDeleteForever: (String) -> Unit,
    onEmptyBin: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var pendingDeleteForever by remember { mutableStateOf<TrashEntry?>(null) }
    var showEmptyBinConfirm by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(stringResource(R.string.recycle_bin_title)) },
        text = {
            if (entries.isEmpty()) {
                Text(
                    stringResource(R.string.recycle_bin_empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val totalBinBytes = entries.sumOf { it.sizeBytes }
                Column {
                    Text(
                        stringResource(
                            R.string.recycle_bin_space_warning,
                            Formatter.formatShortFileSize(context, totalBinBytes)
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                        items(entries, key = { it.id }) { entry ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (entry.isDirectory) Icons.Default.Folder
                                    else Icons.AutoMirrored.Filled.InsertDriveFile,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        entry.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        "${Formatter.formatShortFileSize(context, entry.sizeBytes)} • " +
                                            DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(entry.deletedAt)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "From: ${File(entry.originalPath).parent ?: entry.originalPath}",
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onRestore(entry.id) }) {
                                    Icon(
                                        Icons.Default.Restore,
                                        contentDescription = stringResource(R.string.cd_restore_item, entry.name),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(onClick = { pendingDeleteForever = entry }) {
                                    Icon(
                                        Icons.Default.DeleteForever,
                                        contentDescription = stringResource(R.string.cd_delete_forever, entry.name),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { showEmptyBinConfirm = true }, enabled = entries.isNotEmpty()) {
                Text(
                    stringResource(R.string.action_empty_bin),
                    color = if (entries.isNotEmpty()) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } }
    )

    pendingDeleteForever?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteForever = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.confirm_delete_forever_title)) },
            text = { Text(stringResource(R.string.confirm_delete_forever_body, target.name)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingDeleteForever = null
                    onDeleteForever(target.id)
                }) {
                    Text(
                        stringResource(R.string.action_delete_forever),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteForever = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showEmptyBinConfirm) {
        val totalBinBytes = entries.sumOf { it.sizeBytes }
        AlertDialog(
            onDismissRequest = { showEmptyBinConfirm = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.confirm_empty_bin_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.confirm_empty_bin_body,
                        entries.size,
                        Formatter.formatShortFileSize(context, totalBinBytes)
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showEmptyBinConfirm = false
                    onEmptyBin()
                }) {
                    Text(
                        stringResource(R.string.action_empty_bin),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showEmptyBinConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
