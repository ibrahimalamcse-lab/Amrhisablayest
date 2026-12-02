package com.example.ui

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.util.AppStrings

/**
 * Consumes unconsumed background taps on full-screen overlays without adding a
 * FocusableNode (unlike Modifier.clickable), so focused text inputs never lose focus.
 */
fun Modifier.blockBackgroundTouches(): Modifier = pointerInput(Unit) {
    detectTapGestures { }
}

@Composable
fun ConfirmDeleteDialog(
    language: AppLanguage,
    itemLabel: String? = null,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = AppStrings.get(language)
    val msg = if (!itemLabel.isNullOrBlank()) {
        if (language == AppLanguage.BN) {
            "আপনি কি নিশ্চিতভাবে \"$itemLabel\" মুছে ফেলতে চান? এটি আর ফিরিয়ে আনা যাবে না।"
        } else {
            "Are you sure you want to delete \"$itemLabel\"? This action cannot be undone."
        }
    } else {
        strings.confirmDeleteMessage
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = {
            Text(
                text = strings.confirmDeleteTitle,
                fontWeight = FontWeight.Bold
            )
        },
        text = { Text(text = msg) },
        shape = RoundedCornerShape(20.dp),
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(strings.delete)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}
