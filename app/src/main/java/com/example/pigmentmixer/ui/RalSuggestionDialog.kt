package com.example.pigmentmixer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.pigmentmixer.engine.MixResult

@Composable
fun RalSuggestionDialog(
    targetRgb: Triple<Int, Int, Int>,
    targetLabel: String,
    maxPigments: Int,
    suggestions: List<MixResult>,
    isLoading: Boolean,
    onMaxChange: (Int) -> Unit,
    onApply: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Подбор пигментов из RAL") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ColorDot(targetRgb, 32)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Цель: $targetLabel",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text("Максимум пигментов:", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (n in 2..5) {
                        FilterChip(
                            selected = maxPigments == n,
                            onClick = { onMaxChange(n) },
                            label = { Text("$n") }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (isLoading) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Подбираю…")
                    }
                } else if (suggestions.isEmpty()) {
                    Text("Не удалось подобрать пигменты.")
                } else {
                    suggestions.forEachIndexed { index, suggestion ->
                        SuggestionCard(
                            suggestion = suggestion,
                            targetRgb = targetRgb,
                            onApply = { onApply(index) }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    Text(
                        text = "ΔE считается по формуле CIEDE2000. Цвета RAL здесь приблизительные, " +
                            "точную смесь подтвердите пробным выкрасом.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Закрыть") }
        }
    )
}

@Composable
private fun SuggestionCard(
    suggestion: MixResult,
    targetRgb: Triple<Int, Int, Int>,
    onApply: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${suggestion.recipe.size} пигм. · ΔE2000 ${suggestion.deltaE}",
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                ColorDot(suggestion.predictedRgb, 28)
                Spacer(modifier = Modifier.width(6.dp))
                ColorDot(targetRgb, 28)
            }
            Text(
                text = "слева: получится, справа: цель",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.align(Alignment.End)
            )
            Spacer(modifier = Modifier.height(8.dp))

            suggestion.recipe.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ColorDot(Triple(item.pigment.r, item.pigment.g, item.pigment.b), 20)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = item.pigment.name,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${item.percentage}% · ${item.weightGrams} г",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            FilledTonalButton(onClick = onApply, modifier = Modifier.fillMaxWidth()) {
                Text("Добавить в пигменты")
            }
        }
    }
}

@Composable
private fun ColorDot(rgb: Triple<Int, Int, Int>, sizeDp: Int) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .background(Color(rgb.first, rgb.second, rgb.third), CircleShape)
            .border(1.dp, Color.Gray, CircleShape)
    )
}
