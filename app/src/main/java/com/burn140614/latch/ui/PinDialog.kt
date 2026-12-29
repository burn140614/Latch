package com.burn140614.latch.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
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
            shape = RoundedCornerShape(28.dp),
            color = Paper,
            contentColor = PaperInk,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "EXIT PASSCODE",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberDeep
                        )
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = if (step == 0) {
                                if (hasPin) "Change your code" else "Set a 4-digit code"
                            } else "Type it once more",
                            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 23.sp),
                            color = PaperInk
                        )
                    }
                    Text(
                        text = "×",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 25.sp),
                        color = PaperMuted,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 9.dp, vertical = 1.dp)
                            .semantics { contentDescription = "Close passcode dialog" }
                    )
                }
                Spacer(Modifier.height(7.dp))
                Text(
                    text = if (step == 0) {
                        "You will enter this code after holding Vol ↑ + Vol ↓ to leave a session."
                    } else {
                        "Enter the same four digits to confirm."
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                    color = PaperMuted
                )
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                    repeat(4) { index ->
                        val filled = index < entered.length
                        Box(
                            modifier = Modifier
                                .size(15.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        error && step == 0 -> CoralDeep
                                        filled -> PaperInk
                                        else -> Color.Transparent
                                    }
                                )
                                .border(
                                    width = 1.5.dp,
                                    color = when {
                                        error && step == 0 -> CoralDeep
                                        filled -> PaperInk
                                        else -> Color(0xFFB5AA98)
                                    },
                                    shape = CircleShape
                                )
                        )
                    }
                }
                if (error) {
                    Spacer(Modifier.height(9.dp))
                    Text(
                        "Those digits did not match. Start again.",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                        color = CoralDeep,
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        row.forEach { key ->
                            if (key.isEmpty()) {
                                Spacer(Modifier.weight(1f).height(52.dp))
                            } else {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(52.dp)
                                        .clip(RoundedCornerShape(15.dp))
                                        .background(if (key == "⌫") Color.Transparent else Color(0x0D16201D))
                                        .clickable {
                                            if (key == "⌫") {
                                                entered = entered.dropLast(1)
                                                error = false
                                            } else {
                                                pressDigit(key)
                                            }
                                        }
                                        .then(
                                            if (key == "⌫") Modifier.semantics { contentDescription = "Backspace" }
                                            else Modifier
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = key,
                                        fontFamily = if (key == "⌫") FontFamily.SansSerif else FontFamily.Serif,
                                        fontWeight = if (key == "⌫") FontWeight.Normal else FontWeight.Bold,
                                        fontSize = 23.sp,
                                        color = if (key == "⌫") PaperMuted else PaperInk
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (hasPin) {
                    Text(
                        text = "Remove current passcode",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp),
                        color = CoralDeep,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onRemove)
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    )
                }
                Text(
                    text = "Cancel",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
                    color = PaperMuted,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }
}
