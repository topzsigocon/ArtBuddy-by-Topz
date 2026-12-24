package com.topz.artbuddy

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.text.input.KeyboardType

/** Returns width and height in millimetres; zero turns the grid off. */
@Composable
fun PaperDialog(onClose: () -> Unit, onPick: (Float, Float) -> Unit) {
    var w by remember { mutableStateOf("") }
    var h by remember { mutableStateOf("") }
    val cmW = w.toFloatOrNull()?.takeIf { it in 5f..200f }
    val cmH = h.toFloatOrNull()?.takeIf { it in 5f..200f }
    val keys = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Paper size") },
        text = {
            Column {
                TextButton({ onPick(148f, 210f) }) { Text("A5") }
                TextButton({ onPick(210f, 297f) }) { Text("A4") }
                TextButton({ onPick(297f, 420f) }) { Text("A3") }
                TextButton({ onPick(0f, 0f) }) { Text("No grid") }
                OutlinedTextField(w, { w = it }, label = { Text("Custom width, cm (5–200)") }, keyboardOptions = keys)
                OutlinedTextField(h, { h = it }, label = { Text("Custom height, cm (5–200)") }, keyboardOptions = keys)
            }
        },
        confirmButton = {
            TextButton({ onPick(cmW!! * 10, cmH!! * 10) }, enabled = cmW != null && cmH != null) { Text("Use custom") }
        },
        dismissButton = { TextButton(onClose) { Text("Cancel") } },
    )
}
