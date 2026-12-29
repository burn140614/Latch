package com.burn140614.latch.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
fun PinDialog(
    hasPin: Boolean,
    onSave: (String) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var step by remember { mutableStateOf(0) }
    var firstPin by remember { mutableStateOf("") }
    var entered by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }

    fun pressDigit(digit: String) {
        if (entered.length >= 4) return
        error = false
        entered += digit
        if (entered.length == 4) {
            val code = entered
            if (step == 0) {
                firstPin = code
                entered = ""
                step = 1
            } else if (code == firstPin) {
                onSave(code)
            } else {
                error = true
                step = 0
                firstPin = ""
                entered = ""
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = colors.surface,
            contentColor = colors.onSurface,
            modifier = Modifier
                .padding(horizontal = 22.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = when {
                                step == 1 -> "Confirm passcode"
                                hasPin -> "Change passcode"
                                else -> "Set passcode"
                            },
                            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 22.sp),
                            color = colors.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (step == 0) {
                                "Enter a 4-digit code to leave a session."
                            } else {
                                "Enter the same 4 digits again."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    OneUiCloseButton(
                        onClick = onDismiss,
                        modifier = Modifier.semantics { contentDescription = "Close passcode dialog" }
                    )
                }
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    repeat(4) { index ->
                        val filled = index < entered.length
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        error && step == 0 -> colors.error
                                        filled -> colors.primary
                                        else -> Color.Transparent
                                    }
                                )
                                .border(
                                    width = 1.6.dp,
                                    color = when {
                                        error && step == 0 -> colors.error
                                        filled -> colors.primary
                                        else -> colors.outline
                                    },
                                    shape = CircleShape
                                )
                        )
                    }
                }
                if (error) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "The codes did not match. Try again.",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.error,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(Modifier.height(14.dp))
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("", "0", "⌫")
                )
                rows.forEach { row ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        row.forEach { key ->
                            if (key.isEmpty()) {
                                Spacer(Modifier.weight(1f).height(58.dp))
                            } else {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(58.dp)
                                        .clip(CircleShape)
                                        .clickable(role = Role.Button) {
                                            if (key == "⌫") {
                                                entered = entered.dropLast(1)
                                                error = false
                                            } else {
                                                pressDigit(key)
                                            }
                                        }
                                        .semantics {
                                            contentDescription = if (key == "⌫") "Backspace" else "Digit $key"
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = key,
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontSize = if (key == "⌫") 21.sp else 27.sp,
                                            fontWeight = if (key == "⌫") FontWeight.Normal else FontWeight.Medium
                                        ),
                                        color = if (key == "⌫") colors.onSurfaceVariant else colors.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
                if (hasPin) {
                    Spacer(Modifier.height(4.dp))
                    OneUiTextButton(
                        text = "Remove passcode",
                        onClick = onRemove,
                        color = colors.error
                    )
                }
                OneUiTextButton(
                    text = "Cancel",
                    onClick = onDismiss,
                    color = colors.onSurfaceVariant
                )
            }
        }
    }
}
