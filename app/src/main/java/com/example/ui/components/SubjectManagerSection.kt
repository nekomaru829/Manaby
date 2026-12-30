package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.CustomSubject
import com.example.data.SubjectColorDefaults

@Composable
fun SubjectManagerSection(
    subjects: List<CustomSubject>,
    onAddSubject: (name: String, colorHex: Long) -> Unit,
    onUpdateSubject: (id: String, name: String, colorHex: Long) -> Unit,
    onDeleteSubject: (id: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var editingSubject by remember { mutableStateOf<CustomSubject?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "教科・ワークのカスタマイズ",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "名前や色分けを変更できます",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = CircleShape,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { showAddDialog = true }
                    .testTag("settings_add_subject_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "教科やワークを追加",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            subjects.forEach { subject ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { editingSubject = subject }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Color(subject.colorHex))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = subject.name,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { editingSubject = subject }) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "${subject.name}を編集",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (subjects.size > 1) {
                        IconButton(onClick = { onDeleteSubject(subject.id) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "${subject.name}を削除",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            }
        }
    }

    if (showAddDialog) {
        SubjectEditorDialog(
            title = "教科・ワークを追加",
            initialName = "",
            initialColorHex = SubjectColorDefaults.palette.first(),
            onDismiss = { showAddDialog = false },
            onSave = { name, colorHex ->
                onAddSubject(name, colorHex)
                showAddDialog = false
            }
        )
    }

    val target = editingSubject
    if (target != null) {
        SubjectEditorDialog(
            title = "教科・ワークを編集",
            initialName = target.name,
            initialColorHex = target.colorHex,
            onDismiss = { editingSubject = null },
            onSave = { name, colorHex ->
                onUpdateSubject(target.id, name, colorHex)
                editingSubject = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubjectEditorDialog(
    title: String,
    initialName: String,
    initialColorHex: Long,
    onDismiss: () -> Unit,
    onSave: (name: String, colorHex: Long) -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    var selectedColorHex by remember(initialColorHex) { mutableLongStateOf(initialColorHex) }
    val isPreset = SubjectColorDefaults.palette.contains(selectedColorHex)
    var showCustomPicker by remember(initialColorHex) { mutableStateOf(!isPreset) }

    val initialHsv = remember(initialColorHex) {
        val arr = FloatArray(3)
        android.graphics.Color.colorToHSV(initialColorHex.toInt(), arr)
        arr
    }
    var hue by remember(initialColorHex) { mutableFloatStateOf(initialHsv[0]) }
    var saturation by remember(initialColorHex) { mutableFloatStateOf(initialHsv[1].coerceAtLeast(0.45f)) }
    var brightness by remember(initialColorHex) { mutableFloatStateOf(initialHsv[2].coerceAtLeast(0.55f)) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 420.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(24) },
                    label = { Text("名称（例：数学ワーク、英単語）") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("subject_name_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "色を選ぶ",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(Color(selectedColorHex))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                    )
                }

                // Harmoniously ordered preset grid + custom color button
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    SubjectColorDefaults.palette.forEach { hex ->
                        val active = hex == selectedColorHex && !showCustomPicker
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable {
                                    selectedColorHex = hex
                                    showCustomPicker = false
                                    val arr = FloatArray(3)
                                    android.graphics.Color.colorToHSV(hex.toInt(), arr)
                                    hue = arr[0]
                                    saturation = arr[1]
                                    brightness = arr[2]
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .then(
                                        if (active) Modifier.border(
                                            width = 2.5.dp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            shape = CircleShape
                                        ) else Modifier
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (active) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "選択中",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Custom color toggle button
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable {
                                showCustomPicker = !showCustomPicker
                                if (showCustomPicker) {
                                    selectedColorHex = Color.hsv(hue, saturation, brightness).toArgb().toLong() and 0xFFFFFFFFL
                                }
                            }
                            .testTag("subject_custom_color_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .then(
                                    if (showCustomPicker) Modifier.border(
                                        width = 2.5.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = CircleShape
                                    ) else Modifier
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = "カスタム色",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                if (showCustomPicker) {
                    val rainbowColors = remember {
                        listOf(
                            Color.hsv(0f, 0.85f, 0.9f),
                            Color.hsv(60f, 0.85f, 0.9f),
                            Color.hsv(120f, 0.85f, 0.9f),
                            Color.hsv(180f, 0.85f, 0.9f),
                            Color.hsv(240f, 0.85f, 0.9f),
                            Color.hsv(300f, 0.85f, 0.9f),
                            Color.hsv(360f, 0.85f, 0.9f)
                        )
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "色合い",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(Brush.horizontalGradient(rainbowColors))
                        )
                        Slider(
                            value = hue,
                            onValueChange = {
                                hue = it
                                selectedColorHex = Color.hsv(hue, saturation, brightness).toArgb().toLong() and 0xFFFFFFFFL
                            },
                            valueRange = 0f..360f,
                            colors = SliderDefaults.colors(
                                thumbColor = Color(selectedColorHex),
                                activeTrackColor = Color.Transparent,
                                inactiveTrackColor = Color.Transparent
                            ),
                            modifier = Modifier.height(32.dp)
                        )

                        Text(
                            text = "明るさ",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = brightness,
                            onValueChange = {
                                brightness = it
                                selectedColorHex = Color.hsv(hue, saturation, brightness).toArgb().toLong() and 0xFFFFFFFFL
                            },
                            valueRange = 0.25f..0.95f,
                            colors = SliderDefaults.colors(
                                thumbColor = Color(selectedColorHex),
                                activeTrackColor = Color(selectedColorHex)
                            ),
                            modifier = Modifier.height(32.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("キャンセル")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onSave(name.trim(), selectedColorHex) },
                        enabled = name.trim().isNotEmpty(),
                        modifier = Modifier.testTag("subject_save_button")
                    ) {
                        Text("保存")
                    }
                }
            }
        }
    }
}
