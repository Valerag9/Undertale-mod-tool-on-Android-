package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.modlib.GmBackground
import com.example.modlib.GmFont
import com.example.modlib.GmSound
import com.example.modlib.GmSprite
import com.example.modlib.TextureDecoder
import com.example.modlib.TexturePage
import com.example.modlib.UndertaleData
import com.example.modlib.formatByteSize
import com.example.ui.theme.BytecodeCyan
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.SaveGold
import com.example.ui.theme.SoulCrimson
import com.example.ui.theme.TerminalMint
import kotlinx.coroutines.delay
import java.io.ByteArrayOutputStream
import kotlin.math.min
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InspectorScaffold(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    actions: @Composable () -> Unit = {},
    content: @Composable (Modifier) -> Unit
) {
    BackHandler(onBack = onBack)
    Scaffold(
        containerColor = ObsidianBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ObsidianSurface),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("inspector_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                title = {
                    Column {
                        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                },
                actions = { actions() }
            )
        }
    ) { innerPadding ->
        content(Modifier.padding(innerPadding))
    }
}

@Composable
fun SpriteInspectorScreen(
    sprite: GmSprite,
    data: UndertaleData,
    onBack: () -> Unit,
    onSaveSprite: (originX: Int, originY: Int, l: Int, r: Int, t: Int, b: Int) -> Unit,
    onExportFramePng: (String, ByteArray) -> Unit
) {
    val frames: List<Bitmap> = remember(sprite.index, data.replacedTextureIndices) {
        sprite.textureItemIndices.mapNotNull { idx ->
            data.textureItems.getOrNull(idx)?.let { TextureDecoder.decodeTextureItem(it, data) }
        }
    }
    var frameIndex by remember(sprite.index) { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(frames.size > 1) }
    var showBbox by remember { mutableStateOf(true) }
    var showOrigin by remember { mutableStateOf(true) }

    var originXText by remember(sprite.originX) { mutableStateOf(sprite.originX.toString()) }
    var originYText by remember(sprite.originY) { mutableStateOf(sprite.originY.toString()) }
    var marginLText by remember(sprite.marginLeft) { mutableStateOf(sprite.marginLeft.toString()) }
    var marginRText by remember(sprite.marginRight) { mutableStateOf(sprite.marginRight.toString()) }
    var marginTText by remember(sprite.marginTop) { mutableStateOf(sprite.marginTop.toString()) }
    var marginBText by remember(sprite.marginBottom) { mutableStateOf(sprite.marginBottom.toString()) }

    LaunchedEffect(isPlaying, frames.size) {
        while (isPlaying && frames.size > 1) {
            delay(220L)
            frameIndex = (frameIndex + 1) % frames.size
        }
    }

    InspectorScaffold(
        title = sprite.name,
        subtitle = "SPRT #${sprite.index} • ${sprite.width}×${sprite.height} • Кадров: ${frames.size}",
        onBack = onBack
    ) { mod ->
        Column(
            modifier = mod
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Animated Pixel-Art Canvas with checkerboard & overlays
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianOutline)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val activeBmp = frames.getOrNull(frameIndex.coerceIn(0, (frames.size - 1).coerceAtLeast(0)))
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Draw subtle dark checkerboard
                        val cell = 14.dp.toPx()
                        var y = 0f
                        var row = 0
                        while (y < size.height) {
                            var x = 0f
                            var col = 0
                            while (x < size.width) {
                                drawRect(
                                    color = if ((row + col) % 2 == 0) Color(0xFF181C28) else Color(0xFF11141E),
                                    topLeft = Offset(x, y),
                                    size = Size(cell, cell)
                                )
                                x += cell
                                col++
                            }
                            y += cell
                            row++
                        }

                        if (activeBmp != null) {
                            val sprW = sprite.width.coerceAtLeast(1).toFloat()
                            val sprH = sprite.height.coerceAtLeast(1).toFloat()
                            val scale = min((size.width * 0.8f) / sprW, (size.height * 0.8f) / sprH)
                            val drawW = sprW * scale
                            val drawH = sprH * scale
                            val left = (size.width - drawW) / 2f
                            val top = (size.height - drawH) / 2f

                            drawImage(
                                image = activeBmp.asImageBitmap(),
                                dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                                dstSize = IntSize(drawW.roundToInt().coerceAtLeast(1), drawH.roundToInt().coerceAtLeast(1)),
                                filterQuality = FilterQuality.None
                            )

                            if (showBbox) {
                                val bl = left + (marginLText.toFloatOrNull() ?: sprite.marginLeft.toFloat()) * scale
                                val bt = top + (marginTText.toFloatOrNull() ?: sprite.marginTop.toFloat()) * scale
                                val br = left + (marginRText.toFloatOrNull() ?: sprite.marginRight.toFloat()) * scale
                                val bb = top + (marginBText.toFloatOrNull() ?: sprite.marginBottom.toFloat()) * scale
                                drawRect(
                                    color = SaveGold,
                                    topLeft = Offset(bl, bt),
                                    size = Size((br - bl).coerceAtLeast(2f), (bb - bt).coerceAtLeast(2f)),
                                    style = Stroke(width = 2.dp.toPx())
                                )
                            }

                            if (showOrigin) {
                                val ox = left + (originXText.toFloatOrNull() ?: sprite.originX.toFloat()) * scale
                                val oy = top + (originYText.toFloatOrNull() ?: sprite.originY.toFloat()) * scale
                                val arm = 10.dp.toPx()
                                drawLine(BytecodeCyan, Offset(ox - arm, oy), Offset(ox + arm, oy), strokeWidth = 2.dp.toPx())
                                drawLine(BytecodeCyan, Offset(ox, oy - arm), Offset(ox, oy + arm), strokeWidth = 2.dp.toPx())
                            }
                        }
                    }
                    if (frames.isEmpty()) {
                        Text("Нет декодируемых PNG-кадров", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // Playback & Overlay Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (frames.size > 1) {
                    OutlinedButton(
                        onClick = { isPlaying = !isPlaying },
                        modifier = Modifier.testTag("sprite_play_toggle")
                    ) {
                        Icon(if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Кадр ${frameIndex + 1}/${frames.size}")
                    }
                }
                FilterChip(
                    selected = showBbox,
                    onClick = { showBbox = !showBbox },
                    label = { Text("BBox") }
                )
                FilterChip(
                    selected = showOrigin,
                    onClick = { showOrigin = !showOrigin },
                    label = { Text("Origin") }
                )
            }

            if (frames.size > 1) {
                Slider(
                    value = frameIndex.toFloat(),
                    onValueChange = {
                        isPlaying = false
                        frameIndex = it.roundToInt().coerceIn(0, frames.lastIndex)
                    },
                    valueRange = 0f..frames.lastIndex.toFloat(),
                    steps = (frames.size - 2).coerceAtLeast(0)
                )
            }

            // Export Active Frame PNG
            frames.getOrNull(frameIndex)?.let { activeBmp ->
                OutlinedButton(
                    onClick = {
                        val baos = ByteArrayOutputStream()
                        activeBmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
                        onExportFramePng("${sprite.name}_frame_$frameIndex.png", baos.toByteArray())
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("export_sprite_png_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.action_export_png))
                }
            }

            // Editable Origin & Collision Bounding Box
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianSurfaceElevated,
                border = BorderStroke(1.dp, ObsidianOutline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Точка привязки (Origin) и коллизия (BBox)", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = originXText,
                            onValueChange = { originXText = it.filter { c -> c.isDigit() || c == '-' } },
                            label = { Text("Origin X") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = originYText,
                            onValueChange = { originYText = it.filter { c -> c.isDigit() || c == '-' } },
                            label = { Text("Origin Y") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = marginLText,
                            onValueChange = { marginLText = it.filter(Char::isDigit) },
                            label = { Text("Left") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = marginRText,
                            onValueChange = { marginRText = it.filter(Char::isDigit) },
                            label = { Text("Right") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = marginTText,
                            onValueChange = { marginTText = it.filter(Char::isDigit) },
                            label = { Text("Top") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = marginBText,
                            onValueChange = { marginBText = it.filter(Char::isDigit) },
                            label = { Text("Bottom") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Button(
                        onClick = {
                            onSaveSprite(
                                originXText.toIntOrNull() ?: sprite.originX,
                                originYText.toIntOrNull() ?: sprite.originY,
                                marginLText.toIntOrNull() ?: sprite.marginLeft,
                                marginRText.toIntOrNull() ?: sprite.marginRight,
                                marginTText.toIntOrNull() ?: sprite.marginTop,
                                marginBText.toIntOrNull() ?: sprite.marginBottom
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_sprite_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = SoulCrimson)
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_apply))
                    }
                }
            }
        }
    }
}

@Composable
fun TextureInspectorScreen(
    texture: TexturePage,
    data: UndertaleData,
    onBack: () -> Unit,
    onExportPng: (String, ByteArray) -> Unit,
    onReplacePng: () -> Unit
) {
    val bmp = remember(texture.index, texture.imageBytes.size, data.replacedTextureIndices) {
        TextureDecoder.decodeTexturePage(texture)
    }
    val uvItems = remember(texture.index, data.textureItems) {
        data.textureItems.filter { it.texturePageId == texture.index }
    }
    var showUvOverlay by remember { mutableStateOf(true) }

    InspectorScaffold(
        title = "Texture Page #${texture.index}",
        subtitle = "${texture.width}×${texture.height} • ${texture.format} • ${formatByteSize(texture.blobSize.toLong())} • UV: ${uvItems.size}",
        onBack = onBack
    ) { mod ->
        Column(
            modifier = mod
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianOutline)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(
                            if (texture.width > 0 && texture.height > 0) {
                                (texture.width.toFloat() / texture.height.toFloat()).coerceIn(0.6f, 2.2f)
                            } else 1.5f
                        )
                        .padding(10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (bmp != null) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val scale = min(size.width / bmp.width.toFloat(), size.height / bmp.height.toFloat())
                            val dw = bmp.width * scale
                            val dh = bmp.height * scale
                            val left = (size.width - dw) / 2f
                            val top = (size.height - dh) / 2f

                            drawRect(Color(0xFF151926), Offset(left, top), Size(dw, dh))
                            drawImage(
                                image = bmp.asImageBitmap(),
                                dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                                dstSize = IntSize(dw.roundToInt().coerceAtLeast(1), dh.roundToInt().coerceAtLeast(1)),
                                filterQuality = FilterQuality.None
                            )
                            if (showUvOverlay) {
                                for (uv in uvItems) {
                                    drawRect(
                                        color = BytecodeCyan.copy(alpha = 0.85f),
                                        topLeft = Offset(left + uv.sourceX * scale, top + uv.sourceY * scale),
                                        size = Size(uv.sourceWidth * scale, uv.sourceHeight * scale),
                                        style = Stroke(width = 1.5.dp.toPx())
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            "Сжатый формат ${texture.format} (${formatByteSize(texture.blobSize.toLong())}) — предпросмотр доступен для PNG.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }

            FilterChip(
                selected = showUvOverlay,
                onClick = { showUvOverlay = !showUvOverlay },
                label = { Text("Показать сетку TPAG UV (${uvItems.size})") }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onExportPng("txtr_page_${texture.index}.png", texture.imageBytes) },
                    enabled = texture.format == "PNG" && texture.imageBytes.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("export_texture_png_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_export_png))
                }
                Button(
                    onClick = onReplacePng,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("replace_texture_png_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SoulCrimson)
                ) {
                    Icon(Icons.Filled.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_replace_png))
                }
            }
        }
    }
}

@Composable
fun SoundInspectorScreen(
    sound: GmSound,
    data: UndertaleData,
    isPlayingThis: Boolean,
    onBack: () -> Unit,
    onTogglePlay: () -> Unit,
    onSaveSound: (volume: Float, pitch: Float) -> Unit,
    onExportAudio: (String, ByteArray) -> Unit
) {
    val blob = data.audioBlobs.getOrNull(sound.audioId)
    var volume by remember(sound.volume) { mutableFloatStateOf(sound.volume) }
    var pitch by remember(sound.pitch) { mutableFloatStateOf(sound.pitch) }

    InspectorScaffold(
        title = sound.name,
        subtitle = "SOND #${sound.index} • AUDO #${sound.audioId} • ${blob?.formatLabel ?: "Внешний"}",
        onBack = onBack
    ) { mod ->
        Column(
            modifier = mod
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurfaceElevated,
                border = BorderStroke(1.dp, ObsidianOutline)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = sound.fileName.ifBlank { sound.name },
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = MonoFontFamily
                    )
                    Text(
                        text = if (blob != null) {
                            "Встроенный поток ${blob.formatLabel} • ${formatByteSize(blob.audioBytes.size.toLong())}"
                        } else {
                            "Внешний аудиофайл (не встроен в AUDO)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (blob != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onTogglePlay,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("play_audio_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isPlayingThis) SoulCrimson else TerminalMint,
                                    contentColor = if (isPlayingThis) Color.White else Color(0xFF032016)
                                )
                            ) {
                                Icon(
                                    if (isPlayingThis) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                    contentDescription = null
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (isPlayingThis) "Остановить" else "Воспроизвести")
                            }
                            OutlinedButton(
                                onClick = {
                                    val ext = blob.formatLabel.lowercase()
                                    onExportAudio("${sound.name}.$ext", blob.audioBytes)
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("export_audio_button")
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null)
                            }
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianSurfaceElevated,
                border = BorderStroke(1.dp, ObsidianOutline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Громкость (Volume): ${(volume * 100).roundToInt()}%", style = MaterialTheme.typography.titleSmall)
                    Slider(value = volume, onValueChange = { volume = it }, valueRange = 0f..1.5f)

                    Text("Тональность (Pitch): ${String.format("%.2f", pitch)}x", style = MaterialTheme.typography.titleSmall)
                    Slider(value = pitch, onValueChange = { pitch = it }, valueRange = 0.25f..2.5f)

                    Button(
                        onClick = { onSaveSound(volume, pitch) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_sound_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = SoulCrimson)
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_apply))
                    }
                }
            }
        }
    }
}

@Composable
fun FontInspectorScreen(
    font: GmFont,
    onBack: () -> Unit
) {
    InspectorScaffold(
        title = font.name,
        subtitle = "FONT #${font.index} • ${font.displayName}",
        onBack = onBack
    ) { mod ->
        Column(
            modifier = mod
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            InfoKeyValueRow("Отображаемый шрифт", font.displayName)
            InfoKeyValueRow("Размер Em", "${font.emSize} px")
            InfoKeyValueRow("Начертание", buildString {
                if (font.bold) append("Bold ")
                if (font.italic) append("Italic")
                if (!font.bold && !font.italic) append("Regular")
            }.trim())
            InfoKeyValueRow("Диапазон символов", "${font.rangeStart} .. ${font.rangeEnd}")
            InfoKeyValueRow("Количество глифов", font.glyphCount.toString())
            InfoKeyValueRow("TPAG индекс", "#${font.textureItemIndex}")
        }
    }
}

@Composable
fun BackgroundInspectorScreen(
    bg: GmBackground,
    data: UndertaleData,
    onBack: () -> Unit
) {
    val bmp = remember(bg.index, data.replacedTextureIndices) {
        data.textureItems.getOrNull(bg.textureItemIndex)?.let { TextureDecoder.decodeTextureItem(it, data) }
    }
    InspectorScaffold(
        title = bg.name,
        subtitle = "BGND #${bg.index} • TPAG #${bg.textureItemIndex}",
        onBack = onBack
    ) { mod ->
        Column(
            modifier = mod
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianOutline)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = bg.name,
                            filterQuality = FilterQuality.None,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text("Текстура фона не найдена", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            InfoKeyValueRow("Прозрачность", if (bg.transparent) "Да" else "Нет")
            InfoKeyValueRow("Сглаживание", if (bg.smooth) "Да" else "Нет")
            InfoKeyValueRow("Предзагрузка", if (bg.preload) "Да" else "Нет")
        }
    }
}

@Composable
fun InfoKeyValueRow(label: String, value: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ObsidianSurfaceElevated,
        border = BorderStroke(1.dp, ObsidianOutline.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleSmall, fontFamily = MonoFontFamily)
        }
    }
}
