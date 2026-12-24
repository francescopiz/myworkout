package com.myworkout.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myworkout.app.R
import com.myworkout.app.domain.WorkoutMetricsCalculator

@Composable
fun EmptyStateCard(
    title: String,
    primaryLabel: String,
    onPrimaryClick: () -> Unit,
    modifier: Modifier = Modifier,
    secondaryLabel: String? = null,
    onSecondaryClick: (() -> Unit)? = null,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = onPrimaryClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text(primaryLabel, style = MaterialTheme.typography.labelLarge)
            }
            if (secondaryLabel != null && onSecondaryClick != null) {
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onSecondaryClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(secondaryLabel, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

/**
 * Quiet, low-contrast technical note text (no background box, no accent color).
 */
@Composable
fun TechnicalNoteText(
    note: String,
    modifier: Modifier = Modifier,
) {
    if (note.isBlank()) return
    Text(
        text = note,
        style = MaterialTheme.typography.bodyMedium.copy(
            fontSize = 12.sp,
            lineHeight = 16.sp,
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun DeltaChip(
    deltaLabel: String,
    modifier: Modifier = Modifier,
) {
    val isPositive = deltaLabel.startsWith("+")
    val isNegative = deltaLabel.startsWith("-")
    val bg = when {
        isPositive -> MaterialTheme.colorScheme.primaryContainer
        isNegative -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val fg = when {
        isPositive -> MaterialTheme.colorScheme.primary
        isNegative -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Text(
            text = deltaLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
        )
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    isDestructive: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    confirmLabel,
                    color = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annulla") }
        },
    )
}

@Composable
fun DoubleStepperDialog(
    title: String,
    initialValue: Double,
    step: Double,
    unitSuffix: String,
    onConfirm: (Double) -> Unit,
    onDismiss: () -> Unit,
) {
    var fieldValue by remember {
        val initial = WorkoutMetricsCalculator.formatKg(initialValue)
        mutableStateOf(TextFieldValue(initial, selection = TextRange(0, initial.length)))
    }
    val current = fieldValue.text.replace(',', '.').toDoubleOrNull() ?: initialValue

    NumericStepperDialog(
        title = title,
        value = fieldValue,
        onValueChange = { fieldValue = it },
        unitSuffix = unitSuffix,
        keyboardType = KeyboardType.Decimal,
        onDecrement = {
            val next = WorkoutMetricsCalculator.formatKg((current - step).coerceAtLeast(0.0))
            fieldValue = TextFieldValue(next, selection = TextRange(next.length))
        },
        onIncrement = {
            val next = WorkoutMetricsCalculator.formatKg((current + step).coerceAtLeast(0.0))
            fieldValue = TextFieldValue(next, selection = TextRange(next.length))
        },
        onConfirm = {
            onConfirm(fieldValue.text.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: initialValue)
        },
        onDismiss = onDismiss,
    )
}

@Composable
fun IntStepperDialog(
    title: String,
    initialValue: Int,
    step: Int = 1,
    minValue: Int = 0,
    unitSuffix: String,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var fieldValue by remember {
        val initial = initialValue.toString()
        mutableStateOf(TextFieldValue(initial, selection = TextRange(0, initial.length)))
    }
    val current = fieldValue.text.toIntOrNull() ?: initialValue

    NumericStepperDialog(
        title = title,
        value = fieldValue,
        onValueChange = { updated ->
            val digits = updated.text.filter(Char::isDigit)
            fieldValue = updated.copy(text = digits, selection = TextRange(updated.selection.end.coerceAtMost(digits.length)))
        },
        unitSuffix = unitSuffix,
        keyboardType = KeyboardType.Number,
        onDecrement = {
            val next = (current - step).coerceAtLeast(minValue).toString()
            fieldValue = TextFieldValue(next, selection = TextRange(next.length))
        },
        onIncrement = {
            val next = (current + step).coerceAtLeast(minValue).toString()
            fieldValue = TextFieldValue(next, selection = TextRange(next.length))
        },
        onConfirm = {
            onConfirm(fieldValue.text.toIntOrNull()?.coerceAtLeast(minValue) ?: initialValue)
        },
        onDismiss = onDismiss,
    )
}

@Composable
private fun NumericStepperDialog(
    title: String,
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    unitSuffix: String,
    keyboardType: KeyboardType,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalIconButton(onClick = onDecrement, modifier = Modifier.size(50.dp)) {
                    Icon(painterResource(R.drawable.ic_remove), contentDescription = "Diminuisci")
                }
                OutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    suffix = { Text(unitSuffix) },
                    keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                )
                FilledTonalIconButton(onClick = onIncrement, modifier = Modifier.size(50.dp)) {
                    Icon(painterResource(R.drawable.ic_add), contentDescription = "Aumenta")
                }
            }
        },
        confirmButton = { Button(onClick = onConfirm) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } },
    )
}
