package com.gymtracker.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gymtracker.app.ui.theme.*
import com.gymtracker.app.util.PlateCalculator

/** « 20 », « 2,5 », « 1,25 » */
private fun plateKg(value: Float): String {
    val text = if (value % 1f == 0f) value.toInt().toString() else value.toString().trimEnd('0')
    return text.replace('.', ',')
}

/** Libellé d'une barre : « Barre 20 kg » ou « Sans barre » */
fun barLabel(bar: Float): String = if (bar > 0f) "Barre ${plateKg(bar)} kg" else "Sans barre"

/** Couleurs de disques façon compétition, pour repérer d'un coup d'œil */
private fun plateColor(plate: Float): Color = when (plate) {
    20f -> Color(0xFF1E5BD8)
    15f -> Color(0xFFE8B500)
    10f -> Color(0xFF2E9E4F)
    5f -> Color(0xFFE0E0E0)
    2.5f -> Color(0xFFD63A3A)
    else -> Color(0xFF9E9E9E)
}

private fun plateHeight(plate: Float) = when (plate) {
    20f -> 64.dp
    15f -> 56.dp
    10f -> 48.dp
    5f -> 38.dp
    2.5f -> 30.dp
    else -> 24.dp
}

private fun plateTextColor(plate: Float): Color =
    if (plate == 5f || plate == 15f) Color.Black else Color.White

/**
 * Calculateur de disques : charge totale → disques à mettre.
 * [initialWeight] est la charge de la série en cours, [defaultBar] la barre des réglages.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PlateCalculatorDialog(
    exerciseName: String,
    initialWeight: Float,
    defaultBar: Float,
    onDismiss: () -> Unit
) {
    var weightText by remember { mutableStateOf(if (initialWeight > 0f) plateKg(initialWeight) else "") }
    var bar by remember { mutableStateOf(defaultBar) }
    val target = weightText.replace(',', '.').toFloatOrNull()
    val result = target?.let { PlateCalculator.calculate(it, bar) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface,
        title = {
            Column {
                Text("Disques à charger")
                Text(exerciseName, style = MaterialTheme.typography.bodyMedium, color = OnSurfaceVariant)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = weightText,
                    onValueChange = { input ->
                        weightText = input.filter { it.isDigit() || it == ',' || it == '.' }.take(6)
                    },
                    label = { Text("Charge totale (kg)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PlateCalculator.BAR_CHOICES.forEach { choice ->
                        FilterChip(
                            selected = bar == choice,
                            onClick = { bar = choice },
                            label = { Text(barLabel(choice)) }
                        )
                    }
                }

                when {
                    result == null -> Text("Entre une charge", color = OnSurfaceVariant)
                    result.belowBar -> Text(
                        "Moins lourd que la barre (${plateKg(bar)} kg)",
                        color = MaterialTheme.colorScheme.error
                    )
                    result.plates.isEmpty() -> Text(
                        if (result.perSide) "Barre seule" else "Aucun disque",
                        style = MaterialTheme.typography.titleMedium
                    )
                    else -> PlateResultView(result)
                }

                if (result != null && !result.belowBar && !result.isExact) {
                    Text(
                        "Pas faisable exactement avec ces disques : ${plateKg(result.achievedWeight)} kg au plus proche en dessous",
                        style = MaterialTheme.typography.bodySmall,
                        color = InProgress
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("OK") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun PlateResultView(result: PlateCalculator.Result) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            if (result.perSide) "De chaque côté :" else "Au total :",
            style = MaterialTheme.typography.labelLarge,
            color = OnSurfaceVariant
        )

        // Disques dessinés, du plus lourd (contre la barre) au plus léger
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            result.plates.forEach { plate ->
                Box(
                    modifier = Modifier
                        .height(plateHeight(plate))
                        .widthIn(min = 30.dp)
                        .background(plateColor(plate), RoundedCornerShape(6.dp))
                        .border(1.dp, Color.Black.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        plateKg(plate),
                        color = plateTextColor(plate),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }

        // Résumé compté : « 2 × 20 + 1 × 2,5 »
        val summary = result.plates
            .groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.key }
            .joinToString(" + ") { (plate, count) -> "$count × ${plateKg(plate)}" }
        Text(summary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            "Total : ${plateKg(result.achievedWeight)} kg",
            style = MaterialTheme.typography.bodyMedium,
            color = OnSurfaceVariant
        )
    }
}
