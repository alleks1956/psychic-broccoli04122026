package com.example.pigmentmixer.ui

import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.pigmentmixer.camera.ColorCameraController
import kotlinx.coroutines.delay

@Composable
fun ColorScannerScreen(
    onColorCaptured: (Triple<Int, Int, Int>) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val cameraController = remember { ColorCameraController(context) }
    var isCalibrated by remember { mutableStateOf(false) }
    var liveColor by remember { mutableStateOf(Color.Gray) }
    var liveRgbText by remember { mutableStateOf("RGB: ---, ---, ---") }

    LaunchedEffect(isCalibrated) {
        while (true) {
            val rgb = if (isCalibrated) {
                cameraController.captureCalibratedRgb()
            } else {
                cameraController.currentRawRgb
            }
            liveColor = Color(rgb.first, rgb.second, rgb.third)
            liveRgbText = "RGB: ${rgb.first}, ${rgb.second}, ${rgb.third}"
            delay(100)
        }
    }

    DisposableEffect(Unit) {
        onDispose { cameraController.shutdown() }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PreviewView(ctx).apply {
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    cameraController.startCamera(lifecycleOwner, this.surfaceProvider)
                }
            }
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            val boxPx = 60.dp.toPx()
            val topLeft = Offset(
                x = (size.width - boxPx) / 2f,
                y = (size.height - boxPx) / 2f
            )
            drawRect(
                color = Color.White,
                topLeft = topLeft,
                size = Size(boxPx, boxPx),
                style = Stroke(width = 3.dp.toPx())
            )
            drawRect(
                color = Color.Black.copy(alpha = 0.5f),
                topLeft = Offset(topLeft.x + 3.dp.toPx(), topLeft.y + 3.dp.toPx()),
                size = Size(boxPx - 6.dp.toPx(), boxPx - 6.dp.toPx()),
                style = Stroke(width = 1.dp.toPx())
            )
        }

        Card(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 48.dp, start = 16.dp, end = 16.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color.Black.copy(alpha = 0.7f)
            )
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .background(liveColor, CircleShape)
                        .border(2.dp, Color.White, CircleShape)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = if (isCalibrated) "Камера откалибрована (LOCKED)" else "Шаг 1: Наведите на БЕЛЫЙ лист",
                        color = if (isCalibrated) Color(0xFF4CAF50) else Color(0xFFFFC107),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = liveRgbText,
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!isCalibrated) {
                Button(
                    onClick = {
                        cameraController.calibrateOnWhiteSheet()
                        isCalibrated = true
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2196F3))
                ) {
                    Text("Откалибровать по белому", fontWeight = FontWeight.Bold)
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            cameraController.resetCalibration()
                            isCalibrated = false
                        },
                        modifier = Modifier.weight(1f).height(52.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                    ) {
                        Text("Сброс")
                    }

                    Button(
                        onClick = {
                            val capturedRgb = cameraController.captureCalibratedRgb()
                            onColorCaptured(capturedRgb)
                        },
                        modifier = Modifier.weight(2f).height(52.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50))
                    ) {
                        Text("Захватить цвет", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
