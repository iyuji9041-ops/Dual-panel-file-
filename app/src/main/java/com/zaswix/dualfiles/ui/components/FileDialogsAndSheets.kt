package com.zaswix.dualfiles.ui.components

import android.content.ComponentName
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.graphics.drawable.toBitmap
import com.zaswix.dualfiles.R
import com.zaswix.dualfiles.model.ApkInstallPrompt
import com.zaswix.dualfiles.model.ApkInstallerApp
import com.zaswix.dualfiles.model.ConflictDecision
import com.zaswix.dualfiles.model.ConflictPrompt
import com.zaswix.dualfiles.model.ConflictResolution
import com.zaswix.dualfiles.model.DockBehaviorMode
import com.zaswix.dualfiles.model.DropActionMode
import com.zaswix.dualfiles.model.FileDetailsInfo
import com.zaswix.dualfiles.model.FileItem
import com.zaswix.dualfiles.model.ItemTransferResult
import com.zaswix.dualfiles.model.ItemTransferStatus
import com.zaswix.dualfiles.model.NewFileTemplate
import com.zaswix.dualfiles.model.OperationProgress
import com.zaswix.dualfiles.model.PaneId
import com.zaswix.dualfiles.model.PendingDropRequest
import com.zaswix.dualfiles.model.RecentDownloadEntry
import com.zaswix.dualfiles.model.TransferRecord
import com.zaswix.dualfiles.model.formatBytes
import com.zaswix.dualfiles.ui.theme.JetBrainsMono
import com.zaswix.dualfiles.ui.theme.LocalPillUiColors
import com.zaswix.dualfiles.ui.theme.MaterialPaletteStyle

/**
 * Frosted Matte "Copy or Move?" Dialog shown immediately when a user drops dragged file(s)
 * onto a folder or opposite pane.
 */
@Composable
fun DropCopyOrMovePromptDialog(
    pendingDrop: PendingDropRequest,
    onConfirmAction: (DropActionMode) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(22.dp)
                )
                .testTag("drop_copy_move_dialog")
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Copy or Move File${if (pendingDrop.items.size > 1) "s" else ""}?",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Cancel drop")
                    }
                }

                // Item Summary Card
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant,
                            RoundedCornerShape(14.dp)
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val firstItem = pendingDrop.items.first()
                        Text(
                            text = if (pendingDrop.items.size == 1) {
                                firstItem.name
                            } else {
                                "${firstItem.name} + ${pendingDrop.items.size - 1} more item(s)"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Destination: ${pendingDrop.targetDisplayName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Text(
                    text = "Choose how you want to drop the item(s) into the target folder:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Move Here & Copy Here Primary Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = { onConfirmAction(DropActionMode.COPY) },
                        shape = RoundedCornerShape(13.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("drop_choose_copy_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy Here", fontWeight = FontWeight.SemiBold)
                    }

                    Button(
                        onClick = { onConfirmAction(DropActionMode.MOVE) },
                        shape = RoundedCornerShape(13.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("drop_choose_move_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.DriveFileMove,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Move Here", fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Cancel")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileInspectorModalSheet(
    details: FileDetailsInfo,
    activePane: PaneId,
    onDismiss: () -> Unit,
    onSaveTextContent: (String, String) -> Unit,
    onOpenInExternalApp: (String) -> Unit,
    onExtractZip: (FileItem, Boolean) -> Unit,
    onInstallApk: ((FileItem) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var editedText by remember(details.item.path) {
        mutableStateOf(details.readableTextContent ?: "")
    }
    var isEditing by remember(details.item.path) { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val tint = fileCategoryTint(details.item.category)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(tint.copy(alpha = 0.16f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = fileCategoryIcon(details.item.category),
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = details.item.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${details.item.category.label} • ${details.mimeType} • ${details.item.formattedSize()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close inspector")
                }
            }

            if (!details.item.isDirectory) {
                if (details.item.extension.equals("apk", ignoreCase = true) && onInstallApk != null) {
                    Button(
                        onClick = {
                            onDismiss()
                            onInstallApk(details.item)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.InstallMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.action_install_apk))
                    }
                }
                FilledTonalButton(
                    onClick = { onOpenInExternalApp(details.item.path) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open with Phone System App / Gallery")
                }
            }

            // Metadata & Checksum Card
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(16.dp)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "File Metadata & Integrity Checksums",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    MetadataRow(label = "Modified", value = details.item.formattedDate())
                    MetadataRow(label = "Permissions", value = details.item.permissions)
                    MetadataRow(label = "MD5", value = details.md5Checksum)
                    MetadataRow(label = "SHA-256", value = details.sha256Checksum)
                    MetadataRow(label = "Path", value = details.item.path)
                }
            }

            // ZIP Archive Contents Preview & Extract Buttons
            if (details.archiveEntries.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "ZIP Archive Contents (${details.archiveEntries.size} entries)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        details.archiveEntries.take(12).forEach { entryLine ->
                            Text(
                                text = entryLine,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    onExtractZip(details.item, false)
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Unarchive, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Extract Here")
                            }
                            Button(
                                onClick = {
                                    onExtractZip(details.item, true)
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Unarchive, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Extract to ${activePane.opposite().title}")
                            }
                        }
                    }
                }
            }

            // Built-in Text / Code Viewer & Editor (files > 64 KB are read-only to prevent truncation)
            if (details.readableTextContent != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when {
                                    isEditing -> "Editing File Content"
                                    details.isEditableText -> "Built-in File Preview"
                                    else -> "Read-Only Preview"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (details.isEditableText) {
                                if (!isEditing) {
                                    FilledTonalButton(
                                        onClick = { isEditing = true },
                                        modifier = Modifier.testTag("edit_file_content_button")
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Edit File")
                                    }
                                } else {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(onClick = {
                                            editedText = details.readableTextContent ?: ""
                                            isEditing = false
                                        }) {
                                            Text("Cancel")
                                        }
                                        Button(
                                            onClick = {
                                                onSaveTextContent(details.item.path, editedText)
                                                isEditing = false
                                            },
                                            modifier = Modifier.testTag("save_file_content_button")
                                        ) {
                                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Save")
                                        }
                                    }
                                }
                            }
                        }

                        if (!details.isEditableText) {
                            Text(
                                text = stringResource(R.string.readonly_large_text_notice),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }

                        if (isEditing && details.isEditableText) {
                            OutlinedTextField(
                                value = editedText,
                                onValueChange = { editedText = it },
                                textStyle = TextStyle(
                                    fontFamily = JetBrainsMono,
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 180.dp, max = 340.dp)
                                    .testTag("file_editor_textfield")
                            )
                        } else {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = editedText.ifEmpty { "(Empty file)" },
                                    style = TextStyle(
                                        fontFamily = JetBrainsMono,
                                        fontSize = 12.sp,
                                        lineHeight = 18.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetadataRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(86.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransferHistoryModalSheet(
    history: List<TransferRecord>,
    onUndoRecord: (TransferRecord) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Drag & Drop Transfer Log",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close")
                }
            }

            if (history.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "No transfers yet",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Drag any file or folder between Pane A and Pane B to copy or move it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.heightIn(max = 380.dp)
                ) {
                    items(history, key = { it.id }) { record ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${record.actionMode.verb}: ${record.itemNames.joinToString(", ")}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${record.sourceDir} → ${record.targetDir} • ${formatBytes(record.totalBytes)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (record.canUndo) {
                                    FilledTonalButton(
                                        onClick = { onUndoRecord(record) },
                                        modifier = Modifier.padding(start = 8.dp)
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.Undo,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Undo")
                                    }
                                } else {
                                    Text(
                                        text = "Reverted",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.outline
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CreateFolderDialog(
    paneTitle: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var folderName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.CreateNewFolder, contentDescription = null) },
        title = { Text("Create Folder in $paneTitle") },
        text = {
            OutlinedTextField(
                value = folderName,
                onValueChange = { folderName = it },
                placeholder = { Text("Enter folder name") },
                label = { Text("Folder name") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_folder_input")
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalName = folderName.trim().ifBlank { "New_Folder" }
                    onConfirm(finalName)
                    onDismiss()
                },
                modifier = Modifier.testTag("confirm_create_folder")
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun CreateFileFromTemplateDialog(
    paneTitle: String,
    onDismiss: () -> Unit,
    onConfirm: (NewFileTemplate, String) -> Unit
) {
    var selectedTemplate by remember { mutableStateOf(NewFileTemplate.PLAIN_TEXT) }
    var fileName by remember { mutableStateOf(NewFileTemplate.PLAIN_TEXT.defaultName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.NoteAdd, contentDescription = null) },
        title = { Text("New File in $paneTitle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = fileName,
                    onValueChange = { fileName = it },
                    label = { Text("File name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_file_input")
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "File Type",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                NewFileTemplate.entries.forEach { template ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                selectedTemplate = template
                                fileName = template.defaultName
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedTemplate == template,
                            onClick = {
                                selectedTemplate = template
                                fileName = template.defaultName
                            }
                        )
                        Text(
                            text = template.title,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(selectedTemplate, fileName.trim())
                    onDismiss()
                },
                modifier = Modifier.testTag("confirm_create_file")
            ) {
                Text("Create File")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun RenameItemDialog(
    item: FileItem,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var newName by remember(item.name) { mutableStateOf(item.name) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename Item") },
        text = {
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                label = { Text("New name") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rename_input")
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    if (newName.isNotBlank()) {
                        onConfirm(newName.trim())
                        onDismiss()
                    }
                },
                modifier = Modifier.testTag("confirm_rename")
            ) {
                Text("Rename")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun CompressZipDialog(
    sourcePane: PaneId,
    itemCount: Int,
    defaultArchiveName: String,
    onDismiss: () -> Unit,
    onConfirm: (archiveName: String, toOppositePane: Boolean) -> Unit
) {
    var archiveName by remember { mutableStateOf(defaultArchiveName) }
    var sendToOpposite by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Archive, contentDescription = null) },
        title = { Text("Compress $itemCount Item${if (itemCount == 1) "" else "s"} to ZIP") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = archiveName,
                    onValueChange = { archiveName = it },
                    label = { Text("Archive name (.zip)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("zip_name_input")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { sendToOpposite = !sendToOpposite }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = sendToOpposite,
                        onCheckedChange = { sendToOpposite = it }
                    )
                    Text(
                        text = "Save ZIP directly into ${sourcePane.opposite().title}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(archiveName.trim().ifBlank { "Archive_Bundle.zip" }, sendToOpposite)
                    onDismiss()
                },
                modifier = Modifier.testTag("confirm_zip_button")
            ) {
                Text("Create ZIP")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun OperationProgressCard(
    progress: OperationProgress,
    queuedCount: Int,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pct = (progress.fraction * 100).toInt().coerceIn(0, 100)
    val speedLabel = if (progress.speedBytesPerSec > 0L) {
        "${formatBytes(progress.speedBytesPerSec)}/s"
    } else "Calculating…"
    val etaLabel = progress.etaSeconds?.let { secs ->
        when {
            secs < 60 -> "${secs}s left"
            secs < 3600 -> "${secs / 60}m ${secs % 60}s left"
            else -> "${secs / 3600}h ${(secs % 3600) / 60}m left"
        }
    } ?: ""

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(16.dp),
        tonalElevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(16.dp)
            )
            .testTag("operation_progress_card")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val queueText = if (queuedCount > 0) " (+$queuedCount queued)" else ""
                    Text(
                        text = "${progress.title}$queueText",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (progress.currentFileName.isNotBlank()) {
                        Text(
                            text = progress.currentFileName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier.testTag("cancel_operation_button")
                ) {
                    Text("Cancel", color = MaterialTheme.colorScheme.error)
                }
            }

            if (progress.totalBytes > 0L) {
                LinearProgressIndicator(
                    progress = { progress.fraction },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "$pct% • $speedLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = listOfNotNull(
                        if (progress.totalFiles > 0) "${progress.filesDone}/${progress.totalFiles} files" else null,
                        etaLabel.takeIf { it.isNotBlank() }
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun ConflictResolutionDialog(
    conflict: ConflictPrompt,
    onResolve: (ConflictDecision) -> Unit
) {
    var applyToAll by remember(conflict.id) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { onResolve(ConflictDecision(ConflictResolution.SKIP, applyToAll)) },
        title = { Text(stringResource(R.string.conflict_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.conflict_message, conflict.sourceName),
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { applyToAll = !applyToAll }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = applyToAll,
                        onCheckedChange = { applyToAll = it }
                    )
                    Text(
                        text = stringResource(R.string.conflict_apply_all),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(
                    onClick = { onResolve(ConflictDecision(ConflictResolution.SKIP, applyToAll)) }
                ) {
                    Text(stringResource(R.string.action_skip))
                }
                FilledTonalButton(
                    onClick = { onResolve(ConflictDecision(ConflictResolution.KEEP_BOTH, applyToAll)) }
                ) {
                    Text(stringResource(R.string.action_keep_both))
                }
                Button(
                    onClick = { onResolve(ConflictDecision(ConflictResolution.REPLACE, applyToAll)) }
                ) {
                    Text(stringResource(R.string.action_replace))
                }
            }
        }
    )
}

@Composable
fun OperationDetailsDialog(
    details: List<ItemTransferResult>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.operation_details_title)) },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(details) { entry ->
                    val statusLabel = when (entry.status) {
                        ItemTransferStatus.DONE -> "Done"
                        ItemTransferStatus.SKIPPED -> "Skipped"
                        ItemTransferStatus.FAILED -> "Failed"
                    }
                    val statusColor = when (entry.status) {
                        ItemTransferStatus.DONE -> MaterialTheme.colorScheme.primary
                        ItemTransferStatus.SKIPPED -> MaterialTheme.colorScheme.tertiary
                        ItemTransferStatus.FAILED -> MaterialTheme.colorScheme.error
                    }
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "${entry.itemName} — $statusLabel",
                            style = MaterialTheme.typography.titleSmall,
                            color = statusColor
                        )
                        if (!entry.reason.isNullOrBlank()) {
                            Text(
                                text = entry.reason,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        }
    )
}

@Composable
fun ApkInstallDialog(
    prompt: ApkInstallPrompt,
    onLaunchInstaller: (ApkInstallerApp?) -> Unit,
    onOpenUnknownSourcesSettings: () -> Unit,
    onInspectDetails: (FileItem) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val pillColors = LocalPillUiColors.current

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = pillColors.menu,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, pillColors.borderStrong),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("apk_install_dialog")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(pillColors.amberBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Android,
                            contentDescription = null,
                            tint = pillColors.amberFg,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = prompt.metadata.appLabel ?: prompt.item.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val metaLine = buildString {
                            append(prompt.item.formattedSize())
                            if (!prompt.metadata.versionName.isNullOrBlank()) {
                                append(" • v${prompt.metadata.versionName}")
                            }
                            if (prompt.metadata.versionCode != null) {
                                append(" (${prompt.metadata.versionCode})")
                            }
                        }
                        Text(
                            text = metaLine,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!prompt.metadata.packageName.isNullOrBlank()) {
                            Text(
                                text = prompt.metadata.packageName,
                                style = TextStyle(fontFamily = JetBrainsMono, fontSize = 11.sp),
                                color = pillColors.accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_close))
                    }
                }

                if (!prompt.canRequestPackageInstalls) {
                    Surface(
                        color = pillColors.amberBg,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, pillColors.amberFg.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.apk_permission_required_title),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = pillColors.amberFg
                            )
                            Text(
                                text = stringResource(R.string.apk_permission_required_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            FilledTonalButton(
                                onClick = onOpenUnknownSourcesSettings,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.apk_allow_install_button))
                            }
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.apk_choose_installer),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (prompt.installers.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 220.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(prompt.installers, key = { "${it.packageName}/${it.activityName}" }) { installer ->
                            val iconBitmap = remember(installer.packageName, installer.activityName) {
                                runCatching {
                                    context.packageManager
                                        .getActivityIcon(ComponentName(installer.packageName, installer.activityName))
                                        .toBitmap(96, 96)
                                        .asImageBitmap()
                                }.getOrNull()
                            }
                            Surface(
                                color = pillColors.pill,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, pillColors.borderSubtle),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onLaunchInstaller(installer) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (iconBitmap != null) {
                                        Image(
                                            bitmap = iconBitmap,
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.InstallMobile,
                                            contentDescription = null,
                                            tint = pillColors.accent,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = installer.displayName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = installer.packageName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = null,
                                        tint = pillColors.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = { onLaunchInstaller(null) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.InstallMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.apk_system_chooser))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = {
                        onDismiss()
                        onInspectDetails(prompt.item)
                    }) {
                        Text(stringResource(R.string.action_file_details))
                    }
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            }
        }
    }
}

@Composable
fun ThemePickerDialog(
    currentStyle: MaterialPaletteStyle,
    onSelectStyle: (MaterialPaletteStyle) -> Unit,
    onDismiss: () -> Unit
) {
    val pillColors = LocalPillUiColors.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = pillColors.menu,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, pillColors.borderStrong),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("theme_picker_dialog")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Palette, contentDescription = null, tint = pillColors.accent)
                    Text(
                        text = stringResource(R.string.themes_picker_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                MaterialPaletteStyle.entries.forEach { style ->
                    val selected = style == currentStyle
                    Surface(
                        color = if (selected) pillColors.accent.copy(alpha = 0.16f) else pillColors.pill,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (selected) pillColors.accent else pillColors.borderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                onSelectStyle(style)
                                onDismiss()
                            }
                            .testTag("theme_option_${style.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(style.previewColor)
                            )
                            Text(
                                text = style.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (style.isLight) "Light" else "Dark",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = pillColors.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
                }
            }
        }
    }
}

@Composable
fun DockBehaviorDialog(
    currentMode: DockBehaviorMode,
    onSelectMode: (DockBehaviorMode) -> Unit,
    onDismiss: () -> Unit
) {
    val pillColors = LocalPillUiColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = pillColors.menu,
        title = { Text(stringResource(R.string.dock_mode_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                DockBehaviorMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSelectMode(mode)
                                onDismiss()
                            }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = mode == currentMode,
                            onClick = {
                                onSelectMode(mode)
                                onDismiss()
                            }
                        )
                        Column(modifier = Modifier.padding(start = 6.dp)) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = mode.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecentDownloadsModalSheet(
    entries: List<RecentDownloadEntry>,
    onJumpToFolder: (RecentDownloadEntry) -> Unit,
    onOpenOrInstallEntry: (RecentDownloadEntry) -> Unit,
    onMarkAllSeen: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val pillColors = LocalPillUiColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = pillColors.menu
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.recent_downloads_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                if (entries.isNotEmpty()) {
                    TextButton(onClick = {
                        onMarkAllSeen()
                        onDismiss()
                    }) {
                        Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.recent_downloads_mark_seen))
                    }
                }
            }

            if (entries.isEmpty()) {
                Text(
                    text = stringResource(R.string.recent_downloads_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                val uniqueEntries = remember(entries) { entries.distinctBy { it.filePath } }
                LazyColumn(
                    modifier = Modifier.heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uniqueEntries, key = { it.filePath }) { entry ->
                        Surface(
                            color = pillColors.pill,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, pillColors.borderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onOpenOrInstallEntry(entry) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(pillColors.amberBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = fileCategoryIcon(entry.category),
                                        contentDescription = null,
                                        tint = fileCategoryTint(entry.category),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.fileName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Folder: ${entry.folderName} • ${formatBytes(entry.sizeBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                FilledTonalButton(
                                    onClick = { onJumpToFolder(entry) },
                                    shape = CircleShape
                                ) {
                                    Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(stringResource(R.string.recent_downloads_open_folder), fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

