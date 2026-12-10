package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.modlib.GmCode
import com.example.modlib.GmObject
import com.example.modlib.GmRoom
import com.example.modlib.GmString
import com.example.modlib.GmlDisassembler
import com.example.modlib.RawChunk
import com.example.modlib.UndertaleData
import com.example.modlib.formatByteSize
import com.example.modlib.formatHexDump
import com.example.ui.theme.BytecodeCyan
import com.example.ui.theme.ChunkViolet
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.SaveGold
import com.example.ui.theme.SoulCrimson
import com.example.ui.theme.TerminalMint
import kotlin.math.min

@Composable
fun ChunkHexInspectorScreen(
    chunk: RawChunk,
    onBack: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val dump = remember(chunk.name, chunk.fileOffset, chunk.size) {
        formatHexDump(chunk.data, chunk.payloadOffset, maxBytes = 8192)
    }

    InspectorScaffold(
        title = "Чанк ${chunk.name}",
        subtitle = String.format("Offset 0x%08X • %s", chunk.fileOffset, formatByteSize(chunk.size.toLong())),
        onBack = onBack,
        actions = {
            IconButton(
                onClick = { clipboard.setText(AnnotatedString(dump)) },
                modifier = Modifier.testTag("copy_hex_button")
            ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.action_copy))
            }
        }
    ) { mod ->
        Box(
            modifier = mod
                .fillMaxSize()
                .padding(12.dp)
                .background(Color(0xFF07080C), RoundedCornerShape(14.dp))
                .padding(12.dp)
                .verticalScroll(rememberScrollState())
                .horizontalScroll(rememberScrollState())
        ) {
            Text(
                text = dump,
                fontFamily = MonoFontFamily,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                color = Color(0xFFCBD5E1)
            )
        }
    }
}

@Composable
fun CodeInspectorScreen(
    code: GmCode,
    data: UndertaleData,
    onBack: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var mode by remember { mutableIntStateOf(0) } // 0=GML, 1=ASM, 2=HEX
    val gmlText = remember(code.index, data.strings) { GmlDisassembler.decompileToGml(code, data) }
    val asmText = remember(code.index, data.strings) {
        GmlDisassembler.formatAssembly(GmlDisassembler.disassemble(code, data))
    }
    val hexText = remember(code.index) { formatHexDump(code.bytecode, code.bytecodeFileOffset, 4096) }

    val activeText = when (mode) {
        0 -> gmlText
        1 -> asmText
        else -> hexText
    }
    val highlighted = remember(mode, activeText) {
        when (mode) {
            0 -> highlightGml(activeText)
            1 -> highlightAsm(activeText)
            else -> AnnotatedString(activeText)
        }
    }

    InspectorScaffold(
        title = code.name,
        subtitle = "CODE #${code.index} • ${code.length} байт • Locals: ${code.localsCount} • Args: ${code.argsCount}",
        onBack = onBack,
        actions = {
            IconButton(
                onClick = { clipboard.setText(AnnotatedString(activeText)) },
                modifier = Modifier.testTag("copy_code_button")
            ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = stringResource(R.string.action_copy))
            }
        }
    ) { mod ->
        Column(
            modifier = mod
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val labels = listOf(
                    stringResource(R.string.mode_gml),
                    stringResource(R.string.mode_asm),
                    stringResource(R.string.mode_hex)
                )
                labels.forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = mode == idx,
                        onClick = { mode = idx },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = labels.size),
                        modifier = Modifier.testTag("code_mode_$idx")
                    ) {
                        Text(label)
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF07080C),
                border = BorderStroke(1.dp, ObsidianOutline)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp)
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                ) {
                    Text(
                        text = highlighted,
                        fontFamily = MonoFontFamily,
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp,
                        color = Color(0xFFE2E8F0)
                    )
                }
            }
        }
    }
}

@Composable
fun StringInspectorScreen(
    str: GmString,
    onBack: () -> Unit,
    onSaveString: (String) -> Unit
) {
    var draft by remember(str.index, str.value) { mutableStateOf(str.value) }
    val byteCount = draft.toByteArray(Charsets.UTF_8).size
    val fitsInPlace = byteCount <= str.originalByteLength

    InspectorScaffold(
        title = "STRG #${str.index}",
        subtitle = String.format("Offset 0x%06X • Исходно %d байт", str.contentFileOffset, str.originalByteLength),
        onBack = onBack
    ) { mod ->
        Column(
            modifier = mod
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (fitsInPlace) TerminalMint.copy(alpha = 0.12f) else SaveGold.copy(alpha = 0.12f),
                border = BorderStroke(
                    1.dp,
                    if (fitsInPlace) TerminalMint.copy(alpha = 0.45f) else SaveGold.copy(alpha = 0.45f)
                )
            ) {
                Text(
                    text = if (fitsInPlace) {
                        "UTF-8: $byteCount / ${str.originalByteLength} байт — безопасная запись на месте (in-place)"
                    } else {
                        "UTF-8: $byteCount > ${str.originalByteLength} байт — строка будет дописана в конец STRG с обновлением указателя"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (fitsInPlace) TerminalMint else SaveGold,
                    modifier = Modifier.padding(12.dp)
                )
            }

            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                label = { Text("Значение строки") },
                minLines = 6,
                maxLines = 14,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("string_editor_input")
            )

            Button(
                onClick = { onSaveString(draft) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_string_button"),
                colors = ButtonDefaults.buttonColors(containerColor = SoulCrimson)
            ) {
                Icon(Icons.Filled.Check, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.action_apply))
            }
        }
    }
}

@Composable
fun ObjectInspectorScreen(
    obj: GmObject,
    data: UndertaleData,
    onBack: () -> Unit,
    onSaveObject: (visible: Boolean, solid: Boolean, persistent: Boolean, depth: Int) -> Unit
) {
    var visible by remember(obj.visible) { mutableStateOf(obj.visible) }
    var solid by remember(obj.solid) { mutableStateOf(obj.solid) }
    var persistent by remember(obj.persistent) { mutableStateOf(obj.persistent) }
    var depthText by remember(obj.depth) { mutableStateOf(obj.depth.toString()) }

    InspectorScaffold(
        title = obj.name,
        subtitle = "OBJT #${obj.index} • Спрайт: ${data.spriteName(obj.spriteId)}",
        onBack = onBack
    ) { mod ->
        Column(
            modifier = mod
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            InfoKeyValueRow("Спрайт", data.spriteName(obj.spriteId))
            InfoKeyValueRow("Родитель (Parent)", data.objectName(obj.parentId))
            InfoKeyValueRow("Физика", if (obj.usesPhysics) "Включена" else "Выключена")

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianSurfaceElevated,
                border = BorderStroke(1.dp, ObsidianOutline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ToggleRow("Видимый (Visible)", visible) { visible = it }
                    ToggleRow("Твёрдый (Solid)", solid) { solid = it }
                    ToggleRow("Постоянный (Persistent)", persistent) { persistent = it }
                    OutlinedTextField(
                        value = depthText,
                        onValueChange = { depthText = it.filter { c -> c.isDigit() || c == '-' } },
                        label = { Text("Глубина (Depth)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onSaveObject(visible, solid, persistent, depthText.toIntOrNull() ?: obj.depth)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_object_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = SoulCrimson)
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_apply))
                    }
                }
            }

            if (obj.eventCounts.isNotEmpty()) {
                Text("Привязанные события", style = MaterialTheme.typography.titleSmall)
                obj.eventCounts.forEach { (cat, count) ->
                    InfoKeyValueRow(cat, "$count обработч.")
                }
            }
        }
    }
}

@Composable
fun RoomInspectorScreen(
    room: GmRoom,
    data: UndertaleData,
    onBack: () -> Unit,
    onSaveRoom: (width: Int, height: Int, speed: Int, persistent: Boolean, bgColor: Int) -> Unit
) {
    var widthText by remember(room.width) { mutableStateOf(room.width.toString()) }
    var heightText by remember(room.height) { mutableStateOf(room.height.toString()) }
    var speedText by remember(room.speed) { mutableStateOf(room.speed.toString()) }
    var persistent by remember(room.persistent) { mutableStateOf(room.persistent) }
    var showGrid by remember { mutableStateOf(true) }

    // Convert GameMaker BGR int to Compose Color
    val bgColorCompose = remember(room.backgroundColor) {
        val r = room.backgroundColor and 0xFF
        val g = (room.backgroundColor ushr 8) and 0xFF
        val b = (room.backgroundColor ushr 16) and 0xFF
        Color(red = r / 255f, green = g / 255f, blue = b / 255f)
    }

    InspectorScaffold(
        title = room.name,
        subtitle = "ROOM #${room.index} • ${room.width}×${room.height} • ${room.instances.size} объектов",
        onBack = onBack
    ) { mod ->
        Column(
            modifier = mod
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 2D Interactive Room Canvas Preview
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianOutline)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp)
                        .padding(12.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val rw = room.width.coerceAtLeast(1).toFloat()
                        val rh = room.height.coerceAtLeast(1).toFloat()
                        val scale = min(size.width / rw, size.height / rh)
                        val dw = rw * scale
                        val dh = rh * scale
                        val left = (size.width - dw) / 2f
                        val top = (size.height - dh) / 2f

                        drawRect(bgColorCompose, Offset(left, top), Size(dw, dh))

                        if (showGrid) {
                            val step = 32f * scale
                            if (step >= 6f) {
                                var gx = left
                                while (gx <= left + dw) {
                                    drawLine(Color.White.copy(alpha = 0.08f), Offset(gx, top), Offset(gx, top + dh))
                                    gx += step
                                }
                                var gy = top
                                while (gy <= top + dh) {
                                    drawLine(Color.White.copy(alpha = 0.08f), Offset(left, gy), Offset(left + dw, gy))
                                    gy += step
                                }
                            }
                        }

                        drawRect(
                            color = BytecodeCyan.copy(alpha = 0.7f),
                            topLeft = Offset(left, top),
                            size = Size(dw, dh),
                            style = Stroke(width = 1.5.dp.toPx())
                        )

                        // Render room object instances
                        for (inst in room.instances) {
                            val ix = left + inst.x * scale
                            val iy = top + inst.y * scale
                            val dotColor = when (inst.objectId % 4) {
                                0 -> SoulCrimson
                                1 -> SaveGold
                                2 -> BytecodeCyan
                                else -> TerminalMint
                            }
                            drawCircle(color = dotColor, radius = 6.dp.toPx(), center = Offset(ix, iy))
                            drawCircle(
                                color = Color.White.copy(alpha = 0.85f),
                                radius = 6.dp.toPx(),
                                center = Offset(ix, iy),
                                style = Stroke(width = 1.2.dp.toPx())
                            )
                        }
                    }
                }
            }

            FilterChip(
                selected = showGrid,
                onClick = { showGrid = !showGrid },
                label = { Text("Сетка 32×32") }
            )

            // Editable Room Parameters
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianSurfaceElevated,
                border = BorderStroke(1.dp, ObsidianOutline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (room.caption.isNotBlank()) {
                        InfoKeyValueRow("Заголовок", room.caption)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = widthText,
                            onValueChange = { widthText = it.filter(Char::isDigit) },
                            label = { Text("Ширина") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = heightText,
                            onValueChange = { heightText = it.filter(Char::isDigit) },
                            label = { Text("Высота") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = speedText,
                            onValueChange = { speedText = it.filter(Char::isDigit) },
                            label = { Text("FPS") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                    ToggleRow("Постоянная комната (Persistent)", persistent) { persistent = it }
                    Button(
                        onClick = {
                            onSaveRoom(
                                widthText.toIntOrNull() ?: room.width,
                                heightText.toIntOrNull() ?: room.height,
                                speedText.toIntOrNull() ?: room.speed,
                                persistent,
                                room.backgroundColor
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_room_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = SoulCrimson)
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_apply))
                    }
                }
            }

            if (room.instances.isNotEmpty()) {
                Text("Объекты в комнате (${room.instances.size})", style = MaterialTheme.typography.titleSmall)
                room.instances.take(50).forEach { inst ->
                    InfoKeyValueRow(
                        label = data.objectName(inst.objectId),
                        value = "(${inst.x}, ${inst.y}) • #${inst.instanceId}"
                    )
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun highlightGml(code: String): AnnotatedString = buildAnnotatedString {
    val keywords = setOf("if", "else", "return", "exit", "goto", "var", "global", "self", "true", "false")
    code.lines().forEachIndexed { idx, line ->
        if (idx > 0) append('\n')
        val trimmed = line.trimStart()
        if (trimmed.startsWith("//")) {
            withStyle(SpanStyle(color = Color(0xFF64748B))) { append(line) }
        } else {
            var i = 0
            while (i < line.length) {
                val ch = line[i]
                when {
                    ch == '"' -> {
                        val end = line.indexOf('"', i + 1).let { if (it == -1) line.length else it + 1 }
                        withStyle(SpanStyle(color = SaveGold)) { append(line.substring(i, end)) }
                        i = end
                    }
                    ch.isLetter() || ch == '_' -> {
                        var end = i + 1
                        while (end < line.length && (line[end].isLetterOrDigit() || line[end] == '_')) end++
                        val token = line.substring(i, end)
                        val isCall = end < line.length && line[end] == '('
                        val color = when {
                            token in keywords -> SoulCrimson
                            isCall -> BytecodeCyan
                            else -> Color(0xFFE2E8F0)
                        }
                        withStyle(SpanStyle(color = color)) { append(token) }
                        i = end
                    }
                    ch.isDigit() -> {
                        var end = i + 1
                        while (end < line.length && (line[end].isDigit() || line[end] == '.')) end++
                        withStyle(SpanStyle(color = TerminalMint)) { append(line.substring(i, end)) }
                        i = end
                    }
                    else -> {
                        append(ch)
                        i++
                    }
                }
            }
        }
    }
}

private fun highlightAsm(asm: String): AnnotatedString = buildAnnotatedString {
    asm.lines().forEachIndexed { idx, line ->
        if (idx > 0) append('\n')
        when {
            line.startsWith(":[") -> withStyle(SpanStyle(color = SaveGold)) { append(line) }
            line.startsWith(";") -> withStyle(SpanStyle(color = Color(0xFF64748B))) { append(line) }
            line.length > 7 && line[5] == ':' -> {
                withStyle(SpanStyle(color = Color(0xFF64748B))) { append(line.substring(0, 6)) }
                val rest = line.substring(6)
                val firstSpace = rest.trimStart().indexOf(' ')
                if (firstSpace > 0) {
                    val leadingSpaces = rest.length - rest.trimStart().length
                    val mnemEnd = leadingSpaces + firstSpace
                    withStyle(SpanStyle(color = BytecodeCyan)) { append(rest.substring(0, mnemEnd)) }
                    withStyle(SpanStyle(color = ChunkViolet)) { append(rest.substring(mnemEnd)) }
                } else {
                    withStyle(SpanStyle(color = BytecodeCyan)) { append(rest) }
                }
            }
            else -> append(line)
        }
    }
}
