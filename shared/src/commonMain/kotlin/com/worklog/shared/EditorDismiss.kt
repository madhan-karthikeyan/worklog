package com.worklog.shared

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable

/** The explicit Save/Skip action is separate from accidental editor dismissal. */
@Composable internal fun rememberEditorDismiss(
    dirty: Boolean,
    busy: Boolean = false,
    dismiss: () -> Unit,
): () -> Unit {
    var confirm by rememberSaveable { mutableStateOf(false) }
    val currentDismiss by rememberUpdatedState(dismiss)
    val currentDirty by rememberUpdatedState(dirty)
    val currentBusy by rememberUpdatedState(busy)
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Discard changes?") },
        text = { Text("Your edits have not been saved. Keep editing or discard these changes.") },
        confirmButton = { WorklogActionButton(onClick = { confirm = false; currentDismiss() }) { Text("Discard changes") } },
        dismissButton = { WorklogActionButton(onClick = { confirm = false }) { Text("Keep editing") } },
    )
    return remember { {
        if (!currentBusy) {
            if (currentDirty) confirm = true else currentDismiss()
        }
    } }
}
