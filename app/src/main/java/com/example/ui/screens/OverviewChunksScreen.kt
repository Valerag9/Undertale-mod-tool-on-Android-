package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.modlib.RawChunk
import com.example.modlib.UndertaleData
import com.example.modlib.formatByteSize
import com.example.ui.theme.BytecodeCyan
import com.example.ui.theme.ChunkViolet
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.SaveGold
import com.example.ui.theme.SoulCrimson
import com.example.ui.theme.TerminalMint

@Composable
fun OverviewChunksScreen(
    data: UndertaleData,
    onApplyGen8: (isDebuggerDisabled: Boolean, width: Int, height: Int, fps: Float) -> Unit,
    onInspectChunkHex: (Int) -> Unit
) {
    val gen8 = data.generalInfo
    var debugEnabled by remember(gen8?.isDebuggerDisabled) {
        mutableStateOf(!(gen8?.isDebuggerDisabled ?: true))
    }
    var widthInput by remember(gen8?.defaultWindowWidth) {
        mutableStateOf((gen8?.defaultWindowWidth ?: 640).toString())
    }
    var heightInput by remember(gen8?.defaultWindowHeight) {
        mutableStateOf((gen8?.defaultWindowHeight ?: 480).toString())
    }
    var fpsInput by remember(gen8?.fps) {
        mutableStateOf((gen8?.fps?.toInt() ?: 60).toString())
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Quick Metric Ribbon
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatChipCard(
                    label = "Размер",
                    value = formatByteSize(data.totalFileSize.toLong()),
                    accent = SoulCrimson,
                    modifier = Modifier.weight(1f)
                )
                StatChipCard(
                    label = "Чанки",
                    value = data.chunks.size.toString(),
                    accent = BytecodeCyan,
                    modifier = Modifier.weight(1f)
                )
                StatChipCard(
                    label = "VM",
                    value = "v${gen8?.bytecodeVersion ?: "?"}",
                    accent = SaveGold,
                    modifier = Modifier.weight(1f)
                )
                StatChipCard(
                    label = "Строки",
                    value = data.strings.size.toString(),
                    accent = TerminalMint,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // GEN8 General Info Editor Card
        if (gen8 != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ObsidianSurfaceElevated,
                    border = BorderStroke(1.dp, ObsidianOutline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Memory, contentDescription = null, tint = SoulCrimson)
                            Text(
                                text = stringResource(R.string.section_general_info),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        // Read-only metadata summary
                        Surface(
                            color = ObsidianSurface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ObsidianOutline.copy(alpha = 0.6f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = gen8.displayName.ifBlank { gen8.name },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "ID: ${gen8.gameId} • ${gen8.fileName} • GMS ${gen8.major}.${gen8.minor}.${gen8.release}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Debug Mode Toggle
                        Surface(
                            color = if (debugEnabled) TerminalMint.copy(alpha = 0.12f) else ObsidianSurface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (debugEnabled) TerminalMint.copy(alpha = 0.5f) else ObsidianOutline.copy(alpha = 0.6f)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Filled.BugReport,
                                        contentDescription = null,
                                        tint = if (debugEnabled) TerminalMint else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Column {
                                        Text(
                                            text = stringResource(R.string.field_debug_mode),
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = if (debugEnabled) "Отладчик активен (isDebuggerDisabled = false)" else "Отладчик выключен",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = debugEnabled,
                                    onCheckedChange = { debugEnabled = it },
                                    modifier = Modifier.testTag("gen8_debug_switch"),
                                    colors = SwitchDefaults.colors(checkedTrackColor = TerminalMint)
                                )
                            }
                        }

                        // Window Width / Height / FPS inputs
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = widthInput,
                                onValueChange = { widthInput = it.filter(Char::isDigit) },
                                label = { Text("Ширина") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("gen8_width_input")
                            )
                            OutlinedTextField(
                                value = heightInput,
                                onValueChange = { heightInput = it.filter(Char::isDigit) },
                                label = { Text("Высота") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("gen8_height_input")
                            )
                            OutlinedTextField(
                                value = fpsInput,
                                onValueChange = { fpsInput = it.filter(Char::isDigit) },
                                label = { Text("FPS") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(0.8f)
                                    .testTag("gen8_fps_input")
                            )
                        }

                        Button(
                            onClick = {
                                val w = widthInput.toIntOrNull() ?: gen8.defaultWindowWidth
                                val h = heightInput.toIntOrNull() ?: gen8.defaultWindowHeight
                                val f = fpsInput.toFloatOrNull() ?: gen8.fps
                                onApplyGen8(!debugEnabled, w, h, f)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("gen8_apply_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SoulCrimson)
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.action_apply))
                        }
                    }
                }
            }
        }

        // Parse warnings if any
        if (data.parseWarnings.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SaveGold.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, SaveGold.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = SaveGold, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Замечания парсера (${data.parseWarnings.size})", style = MaterialTheme.typography.titleSmall, color = SaveGold)
                        }
                        data.parseWarnings.take(4).forEach { w ->
                            Text("• $w", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // Chunk Map Section Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.DataObject, contentDescription = null, tint = BytecodeCyan)
                    Text(
                        text = stringResource(R.string.section_chunk_map),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Text(
                    text = "HEX",
                    style = MaterialTheme.typography.labelMedium,
                    color = BytecodeCyan
                )
            }
            Text(
                text = stringResource(R.string.hint_tap_chunk_hex),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Chunk Rows
        itemsIndexed(data.chunks) { index, chunk ->
            ChunkMapRow(
                chunk = chunk,
                totalFileSize = data.totalFileSize,
                onClick = { onInspectChunkHex(index) }
            )
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun StatChipCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = ObsidianSurfaceElevated,
        border = BorderStroke(1.dp, ObsidianOutline.copy(alpha = 0.8f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ChunkMapRow(
    chunk: RawChunk,
    totalFileSize: Int,
    onClick: () -> Unit
) {
    val accent = chunkColor(chunk.name)
    val fraction = (chunk.size.toFloat() / totalFileSize.coerceAtLeast(1).toFloat()).coerceIn(0.01f, 1f)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("chunk_row_${chunk.name}"),
        shape = RoundedCornerShape(14.dp),
        color = ObsidianSurfaceElevated,
        border = BorderStroke(1.dp, ObsidianOutline.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = accent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = chunk.name,
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = MonoFontFamily,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = chunkDescription(chunk.name),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatByteSize(chunk.size.toLong()),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = String.format("0x%06X", chunk.fileOffset),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(ObsidianSurface)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(4.dp)
                        .background(accent)
                )
            }
        }
    }
}

private fun chunkColor(name: String): Color = when (name) {
    "GEN8" -> SoulCrimson
    "CODE", "SCPT", "VARI", "FUNC" -> BytecodeCyan
    "STRG" -> SaveGold
    "TXTR", "TPAG", "SPRT", "BGND" -> ChunkViolet
    "SOND", "AUDO" -> TerminalMint
    else -> Color(0xFF94A3B8)
}

private fun chunkDescription(name: String): String = when (name) {
    "GEN8" -> "Общие настройки"
    "OPTN" -> "Параметры сборки"
    "LANG" -> "Языки"
    "EXTN" -> "Расширения"
    "SOND" -> "Звуки"
    "AGRP" -> "Аудиогруппы"
    "SPRT" -> "Спрайты"
    "BGND" -> "Фоны / Тайлсеты"
    "PATH" -> "Пути"
    "SCPT" -> "Скрипты"
    "GLOB" -> "Глобальные скрипты"
    "SHDR" -> "Шейдеры"
    "FONT" -> "Шрифты"
    "TMLN" -> "Таймлайны"
    "OBJT" -> "Игровые объекты"
    "ROOM" -> "Комнаты / Уровни"
    "DAFL" -> "Файлы данных"
    "TPAG" -> "UV-элементы атласа"
    "CODE" -> "Байт-код GML"
    "VARI" -> "Переменные"
    "FUNC" -> "Функции"
    "STRG" -> "Таблица строк"
    "TXTR" -> "Текстурные атласы"
    "AUDO" -> "Аудиопотоки"
    else -> "Системный чанк"
}
