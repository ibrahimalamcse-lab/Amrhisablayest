package com.example.ui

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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.util.AppStrings
import kotlin.math.abs

/**
 * Automatically hides the soft keyboard and clears text field focus
 * only when the user intentionally drags vertically past a 36.dp threshold,
 * preventing accidental collapse from tap jitter or horizontal table scrolling.
 */
fun Modifier.hideKeyboardOnScroll(): Modifier = composed {
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val thresholdPx = with(LocalDensity.current) { 36.dp.toPx() }
    val connection = remember(keyboardController, focusManager, thresholdPx) {
        object : NestedScrollConnection {
            private var accumulatedVertical = 0f
            private var lastSign = 0

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) {
                    val absY = abs(available.y)
                    val absX = abs(available.x)
                    if (absY > absX * 1.5f && absY > 2f) {
                        val sign = if (available.y > 0f) 1 else -1
                        if (lastSign != 0 && sign != lastSign) {
                            accumulatedVertical = 0f
                        }
                        lastSign = sign
                        accumulatedVertical += absY
                        if (accumulatedVertical >= thresholdPx) {
                            keyboardController?.hide()
                            focusManager.clearFocus(force = true)
                            accumulatedVertical = 0f
                        }
                    } else if (absX > absY) {
                        accumulatedVertical = 0f
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                accumulatedVertical = 0f
                lastSign = 0
                return Velocity.Zero
            }
        }
    }
    this.nestedScroll(connection)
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
