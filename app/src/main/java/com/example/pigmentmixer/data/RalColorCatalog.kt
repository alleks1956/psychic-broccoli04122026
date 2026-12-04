package com.example.pigmentmixer.data

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

data class RalColor(
    val code: String,
    val nameRu: String,
    val r: Int,
    val g: Int,
    val b: Int
) {
    fun toTriple(): Triple<Int, Int, Int> = Triple(r, g, b)
}

object RalColorCatalog {
    val colors = listOf(
        RalColor("RAL 1003", "Сигнальный желтый", 249, 168, 0),
        RalColor("RAL 1013", "Жемчужно-белый", 234, 230, 202),
        RalColor("RAL 1015", "Светлая слоновая кость", 230, 214, 144),
        RalColor("RAL 1018", "Цинково-желтый", 248, 243, 53),
        RalColor("RAL 1021", "Рапсово-желтый", 243, 218, 11),
        RalColor("RAL 1023", "Транспортный желтый", 250, 210, 1),
        RalColor("RAL 2004", "Чистый оранжевый", 244, 70, 17),
        RalColor("RAL 2009", "Транспортный оранжевый", 245, 64, 33),
        RalColor("RAL 3000", "Огненно-красный", 175, 43, 30),
        RalColor("RAL 3002", "Карминово-красный", 162, 35, 29),
        RalColor("RAL 3003", "Рубиново-красный", 155, 17, 30),
        RalColor("RAL 3005", "Винно-красный", 94, 33, 41),
        RalColor("RAL 3020", "Транспортный красный", 204, 6, 5),
        RalColor("RAL 4003", "Вересково-фиолетовый", 222, 76, 138),
        RalColor("RAL 4008", "Сигнальный фиолетовый", 146, 78, 125),
        RalColor("RAL 5002", "Ультрамариново-синий", 32, 33, 79),
        RalColor("RAL 5005", "Сигнальный синий", 30, 45, 110),
        RalColor("RAL 5010", "Горечавково-синий", 14, 41, 75),
        RalColor("RAL 5012", "Голубой", 59, 131, 189),
        RalColor("RAL 5015", "Небесно-синий", 34, 113, 179),
        RalColor("RAL 5017", "Транспортный синий", 6, 57, 113),
        RalColor("RAL 5018", "Бирюзово-синий", 63, 136, 143),
        RalColor("RAL 6001", "Изумрудно-зеленый", 40, 114, 51),
        RalColor("RAL 6002", "Лиственно-зеленый", 45, 87, 44),
        RalColor("RAL 6005", "Зеленый мох", 47, 69, 56),
        RalColor("RAL 6018", "Желто-зеленый", 87, 166, 57),
        RalColor("RAL 6024", "Транспортный зеленый", 48, 132, 70),
        RalColor("RAL 6029", "Мятно-зеленый", 32, 96, 61),
        RalColor("RAL 7001", "Серебристо-серый", 140, 150, 157),
        RalColor("RAL 7016", "Антрацитово-серый", 41, 49, 51),
        RalColor("RAL 7024", "Графитовый серый", 71, 74, 81),
        RalColor("RAL 7035", "Светло-серый", 215, 215, 215),
        RalColor("RAL 7040", "Оконный серый", 157, 161, 170),
        RalColor("RAL 8017", "Шоколадно-коричневый", 69, 50, 46),
        RalColor("RAL 9003", "Сигнальный белый", 244, 244, 244),
        RalColor("RAL 9005", "Глубокий черный", 10, 10, 10),
        RalColor("RAL 9010", "Чисто-белый", 247, 247, 247),
        RalColor("RAL 9016", "Транспортный белый", 246, 246, 246)
    )
}

@Composable
fun RalPalettePickerDialog(
    onDismiss: () -> Unit,
    onColorSelected: (RalColor) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }

    val filteredColors = remember(searchQuery) {
        if (searchQuery.isBlank()) {
            RalColorCatalog.colors
        } else {
            RalColorCatalog.colors.filter {
                it.code.contains(searchQuery, ignoreCase = true) ||
                        it.nameRu.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Каталог цветов RAL", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Поиск (например, 5015 или синий)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                )

                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filteredColors) { ral ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { onColorSelected(ral) }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(Color(ral.r, ral.g, ral.b), CircleShape)
                                    .border(1.dp, Color.Gray, CircleShape)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = ral.code,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = ral.nameRu,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Закрыть")
            }
        }
    )
}
