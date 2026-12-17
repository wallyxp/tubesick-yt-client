package com.wally.musesicktube.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

private val QUICK_METRO_COLORS = listOf(
    Color(0xFF1BA1E2),
    Color(0xFFFFA000),
    Color(0xFF6750A4),
    Color(0xFF00A86B),
    Color(0xFFE51400),
    Color(0xFFD80073),
    Color(0xFF6A00FF),
    Color(0xFF00ABA9),
    Color(0xFF007AFF),
    Color(0xFFFF6F00)
)

@Composable
fun RgbColorPalettePicker(
    selectedColor: Color,
    onColorSelected: (Color) -> Unit,
    modifier: Modifier = Modifier,
    title: String = "custom accent color"
) {
    val hsv = remember { FloatArray(3) }
    var hue by remember {
        android.graphics.Color.colorToHSV(selectedColor.toArgb(), hsv)
        mutableFloatStateOf(hsv[0].coerceIn(0f, 360f))
    }
    var saturation by remember {
        android.graphics.Color.colorToHSV(selectedColor.toArgb(), hsv)
        mutableFloatStateOf(hsv[1].coerceIn(0f, 1f))
    }
    var brightness by remember {
        android.graphics.Color.colorToHSV(selectedColor.toArgb(), hsv)
        mutableFloatStateOf(hsv[2].coerceIn(0f, 1f))
    }

    LaunchedEffect(selectedColor) {
        if (Color.hsv(hue, saturation, brightness).toArgb() != selectedColor.toArgb()) {
            val next = FloatArray(3)
            android.graphics.Color.colorToHSV(selectedColor.toArgb(), next)
            if (next[1] > 0.001f) hue = next[0].coerceIn(0f, 360f)
            saturation = next[1].coerceIn(0f, 1f)
            brightness = next[2].coerceIn(0f, 1f)
        }
    }

    val currentColor = Color.hsv(hue.coerceIn(0f, 360f), saturation.coerceIn(0f, 1f), brightness.coerceIn(0f, 1f))
    val redInt = (currentColor.red * 255f).roundToInt().coerceIn(0, 255)
    val greenInt = (currentColor.green * 255f).roundToInt().coerceIn(0, 255)
    val blueInt = (currentColor.blue * 255f).roundToInt().coerceIn(0, 255)
    val hexString = remember(redInt, greenInt, blueInt) {
        String.format("#%02X%02X%02X", redInt, greenInt, blueInt)
    }

    var showHexDialog by remember { mutableStateOf(false) }
    var hexInput by remember(hexString) { mutableStateOf(hexString.removePrefix("#")) }

    if (showHexDialog) {
        AlertDialog(
            onDismissRequest = { showHexDialog = false },
            shape = RectangleShape,
            containerColor = Color(0xFF0C0C0C),
            title = { Text("enter hex color", color = Color.White, fontWeight = FontWeight.Light) },
            text = {
                OutlinedTextField(
                    value = hexInput,
                    onValueChange = { raw -> hexInput = raw.uppercase().filter { it in '0'..'9' || it in 'A'..'F' }.take(6) },
                    singleLine = true,
                    prefix = { Text("#", color = Color.White.copy(alpha = 0.7f)) },
                    label = { Text("RRGGBB") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = currentColor,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (hexInput.length == 6) {
                            val picked = Color(android.graphics.Color.parseColor("#$hexInput"))
                            val next = FloatArray(3)
                            android.graphics.Color.colorToHSV(picked.toArgb(), next)
                            hue = next[0].coerceIn(0f, 360f)
                            saturation = next[1].coerceIn(0f, 1f)
                            brightness = next[2].coerceIn(0f, 1f)
                            onColorSelected(picked)
                            showHexDialog = false
                        }
                    }
                ) { Text("apply", color = currentColor) }
            },
            dismissButton = {
                TextButton(onClick = { showHexDialog = false }) { Text("cancel", color = Color.White) }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.76f))
            .border(0.8.dp, Color.White.copy(alpha = 0.24f), RectangleShape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title.lowercase(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
                color = currentColor
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .background(Color.White.copy(alpha = 0.08f), RectangleShape)
                    .border(0.8.dp, Color.White.copy(alpha = 0.25f), RectangleShape)
                    .clickable {
                        hexInput = hexString.removePrefix("#")
                        showHexDialog = true
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .background(currentColor, RectangleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.7f), RectangleShape)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(hexString, color = Color.White, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                Spacer(modifier = Modifier.width(4.dp))
                Icon(Icons.Default.Edit, contentDescription = null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(12.dp))
            }
        }

        var fieldSize by remember { mutableStateOf(IntSize.Zero) }
        val pureHueColor = Color.hsv(hue.coerceIn(0f, 360f), 1f, 1f)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(142.dp)
                .border(0.8.dp, Color.White.copy(alpha = 0.28f), RectangleShape)
                .onSizeChanged { fieldSize = it }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        if (fieldSize.width > 0 && fieldSize.height > 0) {
                            saturation = (offset.x / fieldSize.width).coerceIn(0f, 1f)
                            brightness = (1f - offset.y / fieldSize.height).coerceIn(0f, 1f)
                            onColorSelected(Color.hsv(hue, saturation, brightness))
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        if (fieldSize.width > 0 && fieldSize.height > 0) {
                            saturation = (change.position.x / fieldSize.width).coerceIn(0f, 1f)
                            brightness = (1f - change.position.y / fieldSize.height).coerceIn(0f, 1f)
                            onColorSelected(Color.hsv(hue, saturation, brightness))
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(Brush.horizontalGradient(listOf(Color.White, pureHueColor)))
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                val cx = (saturation * size.width).coerceIn(0f, size.width)
                val cy = ((1f - brightness) * size.height).coerceIn(0f, size.height)
                drawCircle(Color.Black.copy(alpha = 0.7f), radius = 9.dp.toPx(), center = Offset(cx, cy), style = Stroke(2.dp.toPx()))
                drawCircle(Color.White, radius = 7.dp.toPx(), center = Offset(cx, cy), style = Stroke(2.dp.toPx()))
            }
        }

        var hueBarSize by remember { mutableStateOf(IntSize.Zero) }
        val spectrum = remember { listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red) }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .border(0.8.dp, Color.White.copy(alpha = 0.28f), RectangleShape)
                .onSizeChanged { hueBarSize = it }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        if (hueBarSize.width > 0) {
                            hue = ((offset.x / hueBarSize.width) * 360f).coerceIn(0f, 360f)
                            onColorSelected(Color.hsv(hue, saturation, brightness))
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        if (hueBarSize.width > 0) {
                            hue = ((change.position.x / hueBarSize.width) * 360f).coerceIn(0f, 360f)
                            onColorSelected(Color.hsv(hue, saturation, brightness))
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(Brush.horizontalGradient(spectrum))
                val x = ((hue / 360f) * size.width).coerceIn(0f, size.width)
                drawLine(Color.Black, Offset(x, 0f), Offset(x, size.height), strokeWidth = 4.dp.toPx())
                drawLine(Color.White, Offset(x, 0f), Offset(x, size.height), strokeWidth = 2.dp.toPx())
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            RgbChannelSliderRow("R", redInt, Color(0xFFFF453A)) { newR ->
                val c = Color(newR, greenInt, blueInt)
                val next = FloatArray(3)
                android.graphics.Color.colorToHSV(c.toArgb(), next)
                if (next[1] > 0.001f) hue = next[0]
                saturation = next[1]
                brightness = next[2]
                onColorSelected(c)
            }
            RgbChannelSliderRow("G", greenInt, Color(0xFF32D74B)) { newG ->
                val c = Color(redInt, newG, blueInt)
                val next = FloatArray(3)
                android.graphics.Color.colorToHSV(c.toArgb(), next)
                if (next[1] > 0.001f) hue = next[0]
                saturation = next[1]
                brightness = next[2]
                onColorSelected(c)
            }
            RgbChannelSliderRow("B", blueInt, Color(0xFF0A84FF)) { newB ->
                val c = Color(redInt, greenInt, newB)
                val next = FloatArray(3)
                android.graphics.Color.colorToHSV(c.toArgb(), next)
                if (next[1] > 0.001f) hue = next[0]
                saturation = next[1]
                brightness = next[2]
                onColorSelected(c)
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            items(QUICK_METRO_COLORS) { swatch ->
                val isMatch = swatch.toArgb() == selectedColor.toArgb()
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(swatch, RectangleShape)
                        .border(if (isMatch) 2.dp else 0.8.dp, if (isMatch) Color.White else Color.White.copy(alpha = 0.35f), RectangleShape)
                        .clickable {
                            val next = FloatArray(3)
                            android.graphics.Color.colorToHSV(swatch.toArgb(), next)
                            hue = next[0].coerceIn(0f, 360f)
                            saturation = next[1].coerceIn(0f, 1f)
                            brightness = next[2].coerceIn(0f, 1f)
                            onColorSelected(swatch)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (isMatch) {
                        val luma = 0.299f * swatch.red + 0.587f * swatch.green + 0.114f * swatch.blue
                        Icon(Icons.Default.Check, null, tint = if (luma >= 0.55f) Color.Black else Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun RgbChannelSliderRow(
    label: String,
    value: Int,
    trackColor: Color,
    onValueChange: (Int) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = trackColor, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, modifier = Modifier.width(16.dp))
        MetroPhoneSlider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt().coerceIn(0, 255)) },
            valueRange = 0f..255f,
            accentColor = trackColor,
            modifier = Modifier.weight(1f).height(28.dp)
        )
        Text(value.toString().padStart(3, ' '), color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.width(34.dp))
    }
}
