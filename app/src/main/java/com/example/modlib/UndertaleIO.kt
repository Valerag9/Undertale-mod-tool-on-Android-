package com.example.modlib

import java.nio.charset.StandardCharsets

/**
 * Pure Kotlin reader and writer for GameMaker IFF FORM binary files
 * (data.win, game.droid, game.unx, game.ios).
 */
object UndertaleIO {

    private val PNG_SIGNATURE = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    )
    private val IEND_MARKER = byteArrayOf(
        0x00, 0x00, 0x00, 0x00, 0x49, 0x45, 0x4E, 0x44, 0xAE.toByte(), 0x42, 0x60, 0x82.toByte()
    )
    private val EVENT_CATEGORY_NAMES = listOf(
        "Create", "Destroy", "Alarm", "Step", "Collision", "Keyboard",
        "Mouse", "Other", "Draw", "KeyPress", "KeyRelease", "Trigger",
        "CleanUp", "Gesture", "PreCreate"
    )

    fun read(bytes: ByteArray, fileName: String, isDemo: Boolean = false): UndertaleData {
        require(bytes.size >= 16) { "Файл слишком мал для формата GameMaker data.win" }
        val reader = BinaryReader(bytes)
        val rootMagic = reader.readAscii(4)
        require(rootMagic == "FORM") {
            "Неверный заголовок файла: ожидался 'FORM', получено '$rootMagic'"
        }
        val declaredFormSize = reader.readInt()
        val formEnd = (8 + declaredFormSize).coerceAtMost(bytes.size)

        val chunks = mutableListOf<RawChunk>()
        val warnings = mutableListOf<String>()

        while (reader.position + 8 <= formEnd) {
            val chunkStart = reader.position
            val tag = reader.readAscii(4)
            val chunkSize = reader.readInt()
            val payloadStart = reader.position
            if (chunkSize < 0 || payloadStart + chunkSize > bytes.size) {
                warnings.add("Чанк '$tag' имеет некорректный размер ($chunkSize байт) — чтение усечено")
                val safeSize = (bytes.size - payloadStart).coerceAtLeast(0)
                chunks.add(RawChunk(tag, chunkStart, payloadStart, safeSize, reader.readBytes(safeSize)))
                break
            }
            val payload = reader.readBytes(chunkSize)
            chunks.add(RawChunk(tag, chunkStart, payloadStart, chunkSize, payload))
        }

        val chunkMap = chunks.associateBy { it.name }

        val strings = parseStrg(reader, chunkMap["STRG"], warnings)
        val generalInfo = parseGen8(reader, chunkMap["GEN8"], warnings)
        val bytecodeVer = generalInfo?.bytecodeVersion ?: 16
        val textures = parseTxtr(reader, chunkMap["TXTR"], warnings)
        val textureItems = parseTpag(reader, chunkMap["TPAG"], warnings)
        val tpagByOffset = textureItems.associateBy { it.fileOffset }
        val sprites = parseSprt(reader, chunkMap["SPRT"], tpagByOffset, warnings)
        val backgrounds = parseBgnd(reader, chunkMap["BGND"], tpagByOffset, warnings)
        val sounds = parseSond(reader, chunkMap["SOND"], warnings)
        val audioBlobs = parseAudo(reader, chunkMap["AUDO"], warnings)
        val fonts = parseFont(reader, chunkMap["FONT"], tpagByOffset, warnings)
        val objects = parseObjt(reader, chunkMap["OBJT"], warnings)
        val rooms = parseRoom(reader, chunkMap["ROOM"], warnings)
        val scripts = parseScpt(reader, chunkMap["SCPT"], warnings)
        val codeEntries = parseCode(reader, chunkMap["CODE"], bytecodeVer, warnings)
        val variables = parseVari(reader, chunkMap["VARI"], bytecodeVer, warnings)
        val functions = parseFunc(reader, chunkMap["FUNC"], bytecodeVer, warnings)

        return UndertaleData(
            sourceFileName = fileName,
            totalFileSize = bytes.size,
            isDemoSandbox = isDemo,
            chunks = chunks,
            generalInfo = generalInfo,
            strings = strings,
            textures = textures,
            textureItems = textureItems,
            sprites = sprites,
            backgrounds = backgrounds,
            sounds = sounds,
            audioBlobs = audioBlobs,
            fonts = fonts,
            objects = objects,
            rooms = rooms,
            scripts = scripts,
            codeEntries = codeEntries,
            variables = variables,
            functions = functions,
            parseWarnings = warnings,
            hasUnsavedChanges = false
        )
    }

    /**
     * Rebuilds the IFF FORM binary file with all in-memory modifications applied.
     * Untouched chunks are preserved losslessly.
     */
    fun write(data: UndertaleData): ByteArray {
        // Prepare mutable copies of chunk payloads so we can apply edits safely
        val updatedChunks = data.chunks.map { chunk ->
            val payload = chunk.data.copyOf()
            when (chunk.name) {
                "GEN8" -> patchGen8(payload, data.generalInfo)
                "SPRT" -> patchSprt(payload, data.sprites)
                "SOND" -> patchSond(payload, data.sounds)
                "OBJT" -> patchObjt(payload, data.objects)
                "ROOM" -> patchRoom(payload, data.rooms)
            }
            chunk.copy(data = payload)
        }.toMutableList()

        // Patch STRG entries (in-place when length fits, appended with pointer update when longer)
        if (data.modifiedStringIndices.isNotEmpty()) {
            val strgIdx = updatedChunks.indexOfFirst { it.name == "STRG" }
            if (strgIdx >= 0) {
                val origChunk = updatedChunks[strgIdx]
                val patchedStrg = patchStrgChunk(origChunk, data.strings, data.modifiedStringIndices)
                updatedChunks[strgIdx] = origChunk.copy(data = patchedStrg, size = patchedStrg.size)
            }
        }

        // Patch replaced TXTR PNG blobs when size fits or rewrite TXTR block cleanly
        if (data.replacedTextureIndices.isNotEmpty()) {
            val txtrIdx = updatedChunks.indexOfFirst { it.name == "TXTR" }
            if (txtrIdx >= 0) {
                val origChunk = updatedChunks[txtrIdx]
                val patchedTxtr = patchTxtrChunk(origChunk, data.textures, data.replacedTextureIndices)
                updatedChunks[txtrIdx] = origChunk.copy(data = patchedTxtr, size = patchedTxtr.size)
            }
        }

        val totalBodySize = updatedChunks.sumOf { 8 + it.data.size }
        val writer = BinaryWriter(8 + totalBodySize)
        writer.writeAscii("FORM")
        writer.writeInt(totalBodySize)
        for (chunk in updatedChunks) {
            writer.writeAscii(chunk.name.padEnd(4, ' ').take(4))
            writer.writeInt(chunk.data.size)
            writer.writeBytes(chunk.data)
        }
        return writer.toByteArray()
    }

    private fun patchGen8(payload: ByteArray, info: GeneralInfo?) {
        if (info == null) return
        if (info.debugFlagRelOffset in payload.indices) {
            putByteAt(payload, info.debugFlagRelOffset, if (info.isDebuggerDisabled) 1 else 0)
        }
        if (info.windowWidthRelOffset >= 0) {
            putIntLe(payload, info.windowWidthRelOffset, info.defaultWindowWidth)
        }
        if (info.windowHeightRelOffset >= 0) {
            putIntLe(payload, info.windowHeightRelOffset, info.defaultWindowHeight)
        }
        if (info.fpsRelOffset >= 0) {
            putFloatLe(payload, info.fpsRelOffset, info.fps)
        }
    }

    private fun patchSprt(payload: ByteArray, sprites: List<GmSprite>) {
        for (s in sprites) {
            val base = s.entryRelOffset
            if (base < 0 || base + 56 > payload.size) continue
            putIntLe(payload, base + 4, s.width)
            putIntLe(payload, base + 8, s.height)
            putIntLe(payload, base + 12, s.marginLeft)
            putIntLe(payload, base + 16, s.marginRight)
            putIntLe(payload, base + 20, s.marginBottom)
            putIntLe(payload, base + 24, s.marginTop)
            putIntLe(payload, base + 48, s.originX)
            putIntLe(payload, base + 52, s.originY)
        }
    }

    private fun patchSond(payload: ByteArray, sounds: List<GmSound>) {
        for (s in sounds) {
            val base = s.entryRelOffset
            if (base < 0 || base + 36 > payload.size) continue
            putFloatLe(payload, base + 20, s.volume)
            putFloatLe(payload, base + 24, s.pitch)
        }
    }

    private fun patchObjt(payload: ByteArray, objects: List<GmObject>) {
        for (obj in objects) {
            val base = obj.entryRelOffset
            if (base < 0 || base + 32 > payload.size) continue
            putIntLe(payload, base + 8, if (obj.visible) 1 else 0)
            putIntLe(payload, base + 12, if (obj.solid) 1 else 0)
            putIntLe(payload, base + 16, obj.depth)
            putIntLe(payload, base + 20, if (obj.persistent) 1 else 0)
        }
    }

    private fun patchRoom(payload: ByteArray, rooms: List<GmRoom>) {
        for (r in rooms) {
            val base = r.entryRelOffset
            if (base < 0 || base + 32 > payload.size) continue
            putIntLe(payload, base + 8, r.width)
            putIntLe(payload, base + 12, r.height)
            putIntLe(payload, base + 16, r.speed)
            putIntLe(payload, base + 20, if (r.persistent) 1 else 0)
            putIntLe(payload, base + 24, r.backgroundColor)
        }
    }

    private fun patchStrgChunk(
        chunk: RawChunk,
        strings: List<GmString>,
        modifiedIndices: Set<Int>
    ): ByteArray {
        val basePayload = chunk.data.copyOf()
        val extraWriter = BinaryWriter()
        val strMap = strings.associateBy { it.index }

        for (idx in modifiedIndices) {
            val item = strMap[idx] ?: continue
            val utf8 = item.value.toByteArray(StandardCharsets.UTF_8)
            val entryRel = item.entryFileOffset - chunk.payloadOffset
            val contentRel = item.contentFileOffset - chunk.payloadOffset
            if (entryRel >= 0 && contentRel >= 4 && utf8.size <= item.originalByteLength &&
                contentRel + item.originalByteLength < basePayload.size
            ) {
                // Safe in-place update: preserves every file pointer in the entire data.win!
                putIntLe(basePayload, entryRel, utf8.size)
                System.arraycopy(utf8, 0, basePayload, contentRel, utf8.size)
                for (pad in utf8.size..item.originalByteLength) {
                    if (contentRel + pad < basePayload.size) {
                        basePayload[contentRel + pad] = 0
                    }
                }
            } else {
                // Append new string entry at end of STRG and update its pointer table slot
                val newEntryFileOffset = chunk.payloadOffset + basePayload.size + extraWriter.size
                extraWriter.writeInt(utf8.size)
                extraWriter.writeBytes(utf8)
                extraWriter.writeByte(0)
                val ptrSlotRel = 4 + idx * 4
                if (ptrSlotRel + 4 <= basePayload.size) {
                    putIntLe(basePayload, ptrSlotRel, newEntryFileOffset)
                }
            }
        }
        val extra = extraWriter.toByteArray()
        return if (extra.isEmpty()) basePayload else basePayload + extra
    }

    private fun patchTxtrChunk(
        chunk: RawChunk,
        textures: List<TexturePage>,
        replacedIndices: Set<Int>
    ): ByteArray {
        val basePayload = chunk.data.copyOf()
        val extraWriter = BinaryWriter()
        val texMap = textures.associateBy { it.index }

        for (idx in replacedIndices) {
            val tex = texMap[idx] ?: continue
            val relBlob = tex.blobFileOffset - chunk.payloadOffset
            if (relBlob >= 0 && tex.imageBytes.size <= tex.blobSize && relBlob + tex.blobSize <= basePayload.size) {
                System.arraycopy(tex.imageBytes, 0, basePayload, relBlob, tex.imageBytes.size)
            } else {
                // Append replaced PNG at end of TXTR and update texture header pointer if detectable
                extraWriter.align(128)
                val newBlobFileOffset = chunk.payloadOffset + basePayload.size + extraWriter.size
                extraWriter.writeBytes(tex.imageBytes)
                // Locate original blob pointer inside TXTR header region
                val headerLimit = (basePayload.size).coerceAtMost(4 + textures.size * 64)
                var scan = 4
                while (scan + 4 <= headerLimit) {
                    val v = ((basePayload[scan + 3].toInt() and 0xFF) shl 24) or
                        ((basePayload[scan + 2].toInt() and 0xFF) shl 16) or
                        ((basePayload[scan + 1].toInt() and 0xFF) shl 8) or
                        (basePayload[scan].toInt() and 0xFF)
                    if (v == tex.blobFileOffset) {
                        putIntLe(basePayload, scan, newBlobFileOffset)
                        break
                    }
                    scan += 4
                }
            }
        }
        val extra = extraWriter.toByteArray()
        return if (extra.isEmpty()) basePayload else basePayload + extra
    }

    // ---- Individual Chunk Parsers ----

    private fun parseStrg(
        reader: BinaryReader,
        chunk: RawChunk?,
        warnings: MutableList<String>
    ): List<GmString> {
        if (chunk == null || chunk.size < 4) return emptyList()
        val out = mutableListOf<GmString>()
        try {
            reader.position = chunk.payloadOffset
            val count = reader.readInt().coerceIn(0, 200_000)
            val offsets = IntArray(count) { reader.readInt() }
            for (i in 0 until count) {
                val entryOff = offsets[i]
                val parsed = reader.readStrgEntryAt(entryOff)
                if (parsed != null) {
                    val (contentOff, text) = parsed
                    out.add(
                        GmString(
                            index = i,
                            entryFileOffset = entryOff,
                            contentFileOffset = contentOff,
                            value = text,
                            originalByteLength = text.toByteArray(StandardCharsets.UTF_8).size
                        )
                    )
                }
            }
        } catch (e: Exception) {
            warnings.add("STRG: ${e.message}")
        }
        return out
    }

    private fun parseGen8(
        reader: BinaryReader,
        chunk: RawChunk?,
        warnings: MutableList<String>
    ): GeneralInfo? {
        if (chunk == null || chunk.size < 76) return null
        return try {
            val base = chunk.payloadOffset
            reader.position = base
            val isDebuggerDisabled = reader.readUByte() != 0
            val bytecodeVersion = reader.readUByte()
            reader.readUShort() // padding
            val fileName = reader.readGmStringAt(reader.readInt())
            val config = reader.readGmStringAt(reader.readInt())
            val lastObj = reader.readInt()
            val lastTile = reader.readInt()
            val gameId = reader.readInt()
            reader.position += 16 // DirectPlay GUID
            val name = reader.readGmStringAt(reader.readInt())
            val major = reader.readInt()
            val minor = reader.readInt()
            val release = reader.readInt()
            val build = reader.readInt()
            val winWRel = reader.position - base
            val windowWidth = reader.readInt()
            val winHRel = reader.position - base
            val windowHeight = reader.readInt()
            val infoFlags = reader.readInt()
            reader.position += 16 // licenseMD5
            reader.readInt() // licenseCRC32
            reader.readLong() // timestamp
            val displayName = reader.readGmStringAt(reader.readInt())
            reader.readLong() // activeTargets
            reader.readInt() // functionClassifications
            reader.readInt() // steamAppId
            if (bytecodeVersion >= 14 && reader.position + 4 <= base + chunk.size) {
                reader.readInt() // debuggerPort
            }
            var roomOrderCount = 0
            if (reader.position + 4 <= base + chunk.size) {
                roomOrderCount = reader.readInt().coerceIn(0, 10_000)
                val skipRooms = roomOrderCount * 4
                if (reader.position + skipRooms <= base + chunk.size) {
                    reader.position += skipRooms
                }
            }
            var fps = 30f
            var fpsRel = -1
            if (major >= 2 && reader.position + 44 <= base + chunk.size) {
                reader.position += 40 // GMS2 random UIDs (5 * 8 bytes)
                fpsRel = reader.position - base
                val parsedFps = reader.readFloat()
                if (parsedFps in 1f..1000f) fps = parsedFps
            } else if (reader.position + 4 <= base + chunk.size) {
                // Check if our demo or extended GEN8 stores a trailing FPS float
                val candidateRel = reader.position - base
                val candidateFps = reader.readFloat()
                if (candidateFps in 1f..500f) {
                    fps = candidateFps
                    fpsRel = candidateRel
                }
            }
            GeneralInfo(
                isDebuggerDisabled = isDebuggerDisabled,
                bytecodeVersion = bytecodeVersion,
                fileName = fileName,
                config = config,
                lastObj = lastObj,
                lastTile = lastTile,
                gameId = gameId,
                name = name,
                major = major,
                minor = minor,
                release = release,
                build = build,
                defaultWindowWidth = windowWidth,
                defaultWindowHeight = windowHeight,
                infoFlags = infoFlags,
                fps = fps,
                displayName = displayName.ifBlank { name },
                roomOrderCount = roomOrderCount,
                debugFlagRelOffset = 0,
                windowWidthRelOffset = winWRel,
                windowHeightRelOffset = winHRel,
                fpsRelOffset = fpsRel
            )
        } catch (e: Exception) {
            warnings.add("GEN8: ${e.message}")
            null
        }
    }

    private fun parseTxtr(
        reader: BinaryReader,
        chunk: RawChunk?,
        warnings: MutableList<String>
    ): List<TexturePage> {
        if (chunk == null || chunk.size < 4) return emptyList()
        val out = mutableListOf<TexturePage>()
        try {
            reader.position = chunk.payloadOffset
            val count = reader.readInt().coerceIn(0, 4096)
            val entryOffsets = IntArray(count) { reader.readInt() }
            val chunkEnd = chunk.payloadOffset + chunk.size

            // Detect blob pointers from entry headers
            val blobInfos = mutableListOf<Triple<Int, Int, Int>>() // (scaled, mips, blobOffset)
            for (i in 0 until count) {
                val off = entryOffsets[i]
                val nextOff = if (i + 1 < count) entryOffsets[i + 1] else chunkEnd
                if (off < chunk.payloadOffset || off + 8 > chunkEnd) continue
                reader.position = off
                val scaled = reader.readInt()
                val second = reader.readInt()
                val entrySize = nextOff - off
                val blobOffset = when {
                    entrySize >= 12 && off + 12 <= chunkEnd -> {
                        val third = reader.readInt()
                        if (third in chunk.payloadOffset until chunkEnd) third
                        else if (second in chunk.payloadOffset until chunkEnd) second
                        else -1
                    }
                    second in chunk.payloadOffset until chunkEnd -> second
                    else -> -1
                }
                val mips = if (blobOffset != second) second else 0
                if (blobOffset > 0) {
                    blobInfos.add(Triple(scaled, mips, blobOffset))
                }
            }

            // Fallback: scan PNG signatures directly inside TXTR if pointer layout differs (GMS 2022+)
            if (blobInfos.isEmpty()) {
                var pos = chunk.payloadOffset
                while (pos + 8 < chunkEnd) {
                    if (matchesBytes(reader.data, pos, PNG_SIGNATURE)) {
                        blobInfos.add(Triple(1, 0, pos))
                        pos += 8
                    } else {
                        pos++
                    }
                }
            }

            val sortedOffsets = blobInfos.map { it.third }.sorted()
            for ((idx, triple) in blobInfos.withIndex()) {
                val (scaled, mips, startOff) = triple
                val nextStart = sortedOffsets.firstOrNull { it > startOff } ?: chunkEnd
                val maxSlice = (nextStart - startOff).coerceAtLeast(0)
                if (maxSlice < 8) continue

                val isPng = matchesBytes(reader.data, startOff, PNG_SIGNATURE)
                val actualLen = if (isPng) {
                    findPngEnd(reader.data, startOff, startOff + maxSlice) - startOff
                } else {
                    maxSlice
                }
                val bytes = reader.data.copyOfRange(startOff, (startOff + actualLen).coerceAtMost(chunkEnd))
                var w = 0
                var h = 0
                if (isPng && bytes.size >= 24) {
                    w = ((bytes[16].toInt() and 0xFF) shl 24) or
                        ((bytes[17].toInt() and 0xFF) shl 16) or
                        ((bytes[18].toInt() and 0xFF) shl 8) or
                        (bytes[19].toInt() and 0xFF)
                    h = ((bytes[20].toInt() and 0xFF) shl 24) or
                        ((bytes[21].toInt() and 0xFF) shl 16) or
                        ((bytes[22].toInt() and 0xFF) shl 8) or
                        (bytes[23].toInt() and 0xFF)
                }
                val fmt = when {
                    isPng -> "PNG"
                    bytes.size >= 4 && String(bytes, 0, 4, StandardCharsets.US_ASCII) == "qoif" -> "QOI"
                    bytes.size >= 4 && String(bytes, 0, 4, StandardCharsets.US_ASCII) == "2zoq" -> "BZ2+QOI"
                    else -> "RAW"
                }
                out.add(
                    TexturePage(
                        index = idx,
                        scaled = scaled,
                        generatedMips = mips,
                        blobFileOffset = startOff,
                        blobSize = bytes.size,
                        width = w,
                        height = h,
                        format = fmt,
                        imageBytes = bytes
                    )
                )
            }
        } catch (e: Exception) {
            warnings.add("TXTR: ${e.message}")
        }
        return out
    }

    private fun parseTpag(
        reader: BinaryReader,
        chunk: RawChunk?,
        warnings: MutableList<String>
    ): List<TexturePageItem> {
        if (chunk == null || chunk.size < 4) return emptyList()
        val out = mutableListOf<TexturePageItem>()
        try {
            reader.position = chunk.payloadOffset
            val count = reader.readInt().coerceIn(0, 100_000)
            val offsets = IntArray(count) { reader.readInt() }
            for (i in 0 until count) {
                val off = offsets[i]
                if (off < chunk.payloadOffset || off + 22 > chunk.payloadOffset + chunk.size) continue
                reader.position = off
                out.add(
                    TexturePageItem(
                        index = i,
                        fileOffset = off,
                        sourceX = reader.readUShort(),
                        sourceY = reader.readUShort(),
                        sourceWidth = reader.readUShort(),
                        sourceHeight = reader.readUShort(),
                        targetX = reader.readUShort(),
                        targetY = reader.readUShort(),
                        targetWidth = reader.readUShort(),
                        targetHeight = reader.readUShort(),
                        boundingWidth = reader.readUShort(),
                        boundingHeight = reader.readUShort(),
                        texturePageId = reader.readUShort()
                    )
                )
            }
        } catch (e: Exception) {
            warnings.add("TPAG: ${e.message}")
        }
        return out
    }

    private fun parseSprt(
        reader: BinaryReader,
        chunk: RawChunk?,
        tpagByOffset: Map<Int, TexturePageItem>,
        warnings: MutableList<String>
    ): List<GmSprite> {
        if (chunk == null || chunk.size < 4) return emptyList()
        val out = mutableListOf<GmSprite>()
        try {
            reader.position = chunk.payloadOffset
            val count = reader.readInt().coerceIn(0, 50_000)
            val offsets = IntArray(count) { reader.readInt() }
            val chunkEnd = chunk.payloadOffset + chunk.size

            for (i in 0 until count) {
                val off = offsets[i]
                if (off < chunk.payloadOffset || off + 60 > chunkEnd) continue
                reader.position = off
                val name = reader.readGmStringAt(reader.readInt())
                val width = reader.readInt()
                val height = reader.readInt()
                val marginLeft = reader.readInt()
                val marginRight = reader.readInt()
                val marginBottom = reader.readInt()
                val marginTop = reader.readInt()
                val transparent = reader.readInt() != 0
                val smooth = reader.readInt() != 0
                val preload = reader.readInt() != 0
                val bboxMode = reader.readInt()
                val sepMasks = reader.readInt()
                val originX = reader.readInt()
                val originY = reader.readInt()

                val nextWord = reader.readInt()
                val frameIndices = mutableListOf<Int>()
                var isSpecial = false
                if (nextWord == -1) {
                    // GMS 2+ special sprite header
                    isSpecial = true
                    val specialVer = reader.readInt()
                    val spriteType = reader.readInt()
                    reader.readFloat() // playbackSpeed
                    reader.readInt() // playbackSpeedType
                    val seqOffset = if (specialVer >= 2) reader.readInt() else 0
                    val nineSliceOffset = if (specialVer >= 3) reader.readInt() else 0
                    if (spriteType == 0 && reader.position + 4 <= chunkEnd) {
                        val texCount = reader.readInt().coerceIn(0, 2048)
                        repeat(texCount) {
                            val ptr = reader.readInt()
                            tpagByOffset[ptr]?.let { frameIndices.add(it.index) }
                        }
                    }
                    // suppress unused vars cleanly
                    if (seqOffset < -1 && nineSliceOffset < -1) frameIndices.clear()
                } else {
                    val texCount = nextWord.coerceIn(0, 2048)
                    repeat(texCount) {
                        if (reader.position + 4 <= chunkEnd) {
                            val ptr = reader.readInt()
                            tpagByOffset[ptr]?.let { frameIndices.add(it.index) }
                        }
                    }
                }

                out.add(
                    GmSprite(
                        index = i,
                        entryRelOffset = off - chunk.payloadOffset,
                        name = name.ifBlank { "sprite_$i" },
                        width = width,
                        height = height,
                        marginLeft = marginLeft,
                        marginRight = marginRight,
                        marginBottom = marginBottom,
                        marginTop = marginTop,
                        transparent = transparent,
                        smooth = smooth,
                        preload = preload,
                        bboxMode = bboxMode,
                        sepMasks = sepMasks,
                        originX = originX,
                        originY = originY,
                        textureItemIndices = frameIndices,
                        isSpecialType = isSpecial
                    )
                )
            }
        } catch (e: Exception) {
            warnings.add("SPRT: ${e.message}")
        }
        return out
    }

    private fun parseBgnd(
        reader: BinaryReader,
        chunk: RawChunk?,
        tpagByOffset: Map<Int, TexturePageItem>,
        warnings: MutableList<String>
    ): List<GmBackground> {
        if (chunk == null || chunk.size < 4) return emptyList()
        val out = mutableListOf<GmBackground>()
        try {
            reader.position = chunk.payloadOffset
            val count = reader.readInt().coerceIn(0, 20_000)
            val offsets = IntArray(count) { reader.readInt() }
            val chunkEnd = chunk.payloadOffset + chunk.size
            for (i in 0 until count) {
                val off = offsets[i]
                if (off < chunk.payloadOffset || off + 20 > chunkEnd) continue
                reader.position = off
                val name = reader.readGmStringAt(reader.readInt())
                val transparent = reader.readInt() != 0
                val smooth = reader.readInt() != 0
                val preload = reader.readInt() != 0
                val texPtr = reader.readInt()
                val tpagIdx = tpagByOffset[texPtr]?.index ?: -1
                out.add(
                    GmBackground(
                        index = i,
                        name = name.ifBlank { "bg_$i" },
                        transparent = transparent,
                        smooth = smooth,
                        preload = preload,
                        textureItemIndex = tpagIdx
                    )
                )
            }
        } catch (e: Exception) {
            warnings.add("BGND: ${e.message}")
        }
        return out
    }

    private fun parseSond(
        reader: BinaryReader,
        chunk: RawChunk?,
        warnings: MutableList<String>
    ): List<GmSound> {
        if (chunk == null || chunk.size < 4) return emptyList()
        val out = mutableListOf<GmSound>()
        try {
            reader.position = chunk.payloadOffset
            val count = reader.readInt().coerceIn(0, 20_000)
            val offsets = IntArray(count) { reader.readInt() }
            val chunkEnd = chunk.payloadOffset + chunk.size
            for (i in 0 until count) {
                val off = offsets[i]
                if (off < chunk.payloadOffset || off + 36 > chunkEnd) continue
                reader.position = off
                val name = reader.readGmStringAt(reader.readInt())
                val flags = reader.readInt()
                val fileType = reader.readGmStringAt(reader.readInt())
                val fileName = reader.readGmStringAt(reader.readInt())
                val effects = reader.readInt()
                val volume = reader.readFloat()
                val pitch = reader.readFloat()
                val groupId = reader.readInt()
                val audioId = reader.readInt()
                out.add(
                    GmSound(
                        index = i,
                        entryRelOffset = off - chunk.payloadOffset,
                        name = name.ifBlank { "sound_$i" },
                        flags = flags,
                        fileType = fileType,
                        fileName = fileName,
                        effects = effects,
                        volume = volume.coerceIn(0f, 2f),
                        pitch = pitch.coerceIn(0.1f, 4f),
                        groupId = groupId,
                        audioId = audioId
                    )
                )
            }
        } catch (e: Exception) {
            warnings.add("SOND: ${e.message}")
        }
        return out
    }

    private fun parseAudo(
        reader: BinaryReader,
        chunk: RawChunk?,
        warnings: MutableList<String>
    ): List<GmAudioBlob> {
        if (chunk == null || chunk.size < 4) return emptyList()
        val out = mutableListOf<GmAudioBlob>()
        try {
            reader.position = chunk.payloadOffset
            val count = reader.readInt().coerceIn(0, 10_000)
            val offsets = IntArray(count) { reader.readInt() }
            val chunkEnd = chunk.payloadOffset + chunk.size
            for (i in 0 until count) {
                val off = offsets[i]
                if (off < chunk.payloadOffset || off + 4 > chunkEnd) continue
                reader.position = off
                val len = reader.readInt()
                if (len <= 0 || reader.position + len > chunkEnd) continue
                val bytes = reader.readBytes(len)
                val fmt = detectAudioFormat(bytes)
                out.add(GmAudioBlob(index = i, formatLabel = fmt, audioBytes = bytes))
            }
        } catch (e: Exception) {
            warnings.add("AUDO: ${e.message}")
        }
        return out
    }

    private fun parseFont(
        reader: BinaryReader,
        chunk: RawChunk?,
        tpagByOffset: Map<Int, TexturePageItem>,
        warnings: MutableList<String>
    ): List<GmFont> {
        if (chunk == null || chunk.size < 4) return emptyList()
        val out = mutableListOf<GmFont>()
        try {
            reader.position = chunk.payloadOffset
            val count = reader.readInt().coerceIn(0, 5_000)
            val offsets = IntArray(count) { reader.readInt() }
            val chunkEnd = chunk.payloadOffset + chunk.size
            for (i in 0 until count) {
                val off = offsets[i]
                if (off < chunk.payloadOffset || off + 44 > chunkEnd) continue
                reader.position = off
                val name = reader.readGmStringAt(reader.readInt())
                val displayName = reader.readGmStringAt(reader.readInt())
                val emSize = reader.readInt() and 0x7FFFFFFF
                val bold = reader.readInt() != 0
                val italic = reader.readInt() != 0
                val rangeStart = reader.readUShort()
                reader.readUByte() // charset
                reader.readUByte() // antiAliasing
                val rangeEnd = reader.readInt()
                val texPtr = reader.readInt()
                reader.readFloat() // scaleX
                reader.readFloat() // scaleY
                val glyphCount = if (reader.position + 4 <= chunkEnd) reader.readInt().coerceIn(0, 65535) else 0
                out.add(
                    GmFont(
                        index = i,
                        name = name.ifBlank { "font_$i" },
                        displayName = displayName.ifBlank { name },
                        emSize = emSize,
                        bold = bold,
                        italic = italic,
                        rangeStart = rangeStart,
                        rangeEnd = rangeEnd,
                        glyphCount = glyphCount,
                        textureItemIndex = tpagByOffset[texPtr]?.index ?: -1
                    )
                )
            }
        } catch (e: Exception) {
            warnings.add("FONT: ${e.message}")
        }
        return out
    }

    private fun parseObjt(
        reader: BinaryReader,
        chunk: RawChunk?,
        warnings: MutableList<String>
    ): List<GmObject> {
        if (chunk == null || chunk.size < 4) return emptyList()
        val out = mutableListOf<GmObject>()
        try {
            reader.position = chunk.payloadOffset
            val count = reader.readInt().coerceIn(0, 30_000)
            val offsets = IntArray(count) { reader.readInt() }
            val chunkEnd = chunk.payloadOffset + chunk.size
            for (i in 0 until count) {
                val off = offsets[i]
                if (off < chunk.payloadOffset || off + 36 > chunkEnd) continue
                reader.position = off
                val name = reader.readGmStringAt(reader.readInt())
                val spriteId = reader.readInt()
                val visible = reader.readInt() != 0
                val solid = reader.readInt() != 0
                val depth = reader.readInt()
                val persistent = reader.readInt() != 0
                val parentId = reader.readInt()
                val textureMaskId = reader.readInt()
                val usesPhysics = reader.readInt() != 0

                val eventCounts = linkedMapOf<String, Int>()
                // Skip physics header (11 fields = 44 bytes + shape vertices count)
                if (reader.position + 48 <= chunkEnd) {
                    reader.position += 36 // sensor, shape, density, restitution, group, linearDamp, angularDamp, vertexCount?
                    val vertexCount = reader.readInt().coerceIn(0, 1024)
                    reader.position += 12 // friction, awake, kinematic
                    val vertexBytes = vertexCount * 8
                    if (reader.position + vertexBytes <= chunkEnd) {
                        reader.position += vertexBytes
                        if (reader.position + 4 <= chunkEnd) {
                            val listCount = reader.readInt().coerceIn(0, 15)
                            val listOffsets = IntArray(listCount) {
                                if (reader.position + 4 <= chunkEnd) reader.readInt() else 0
                            }
                            for (catIdx in 0 until listCount) {
                                val listOff = listOffsets[catIdx]
                                if (listOff in chunk.payloadOffset until chunkEnd - 4) {
                                    reader.position = listOff
                                    val evCount = reader.readInt().coerceIn(0, 256)
                                    if (evCount > 0) {
                                        val catName = EVENT_CATEGORY_NAMES.getOrElse(catIdx) { "Event_$catIdx" }
                                        eventCounts[catName] = evCount
                                    }
                                }
                            }
                        }
                    }
                }

                out.add(
                    GmObject(
                        index = i,
                        entryRelOffset = off - chunk.payloadOffset,
                        name = name.ifBlank { "obj_$i" },
                        spriteId = spriteId,
                        visible = visible,
                        solid = solid,
                        depth = depth,
                        persistent = persistent,
                        parentId = parentId,
                        textureMaskId = textureMaskId,
                        usesPhysics = usesPhysics,
                        eventCounts = eventCounts
                    )
                )
            }
        } catch (e: Exception) {
            warnings.add("OBJT: ${e.message}")
        }
        return out
    }

    private fun parseRoom(
        reader: BinaryReader,
        chunk: RawChunk?,
        warnings: MutableList<String>
    ): List<GmRoom> {
        if (chunk == null || chunk.size < 4) return emptyList()
        val out = mutableListOf<GmRoom>()
        try {
            reader.position = chunk.payloadOffset
            val count = reader.readInt().coerceIn(0, 10_000)
            val offsets = IntArray(count) { reader.readInt() }
            val chunkEnd = chunk.payloadOffset + chunk.size
            for (i in 0 until count) {
                val off = offsets[i]
                if (off < chunk.payloadOffset || off + 56 > chunkEnd) continue
                reader.position = off
                val name = reader.readGmStringAt(reader.readInt())
                val caption = reader.readGmStringAt(reader.readInt())
                val width = reader.readInt()
                val height = reader.readInt()
                val speed = reader.readInt()
                val persistent = reader.readInt() != 0
                val bgColor = reader.readInt()
                val drawBgColor = reader.readInt() != 0
                reader.readInt() // creationCodeId
                val flags = reader.readInt()
                reader.readInt() // backgrounds pointer
                reader.readInt() // views pointer
                val gameObjectsPtr = reader.readInt()
                val tilesPtr = reader.readInt()

                val instances = mutableListOf<GmRoomInstance>()
                if (gameObjectsPtr in chunk.payloadOffset until chunkEnd - 4) {
                    reader.position = gameObjectsPtr
                    val instCount = reader.readInt().coerceIn(0, 4096)
                    val instOffsets = IntArray(instCount) {
                        if (reader.position + 4 <= chunkEnd) reader.readInt() else 0
                    }
                    for (io in instOffsets) {
                        if (io in chunk.payloadOffset until chunkEnd - 36) {
                            reader.position = io
                            instances.add(
                                GmRoomInstance(
                                    x = reader.readInt(),
                                    y = reader.readInt(),
                                    objectId = reader.readInt(),
                                    instanceId = reader.readInt(),
                                    creationCodeId = reader.readInt(),
                                    scaleX = reader.readFloat(),
                                    scaleY = reader.readFloat(),
                                    color = reader.readInt(),
                                    rotation = reader.readFloat()
                                )
                            )
                        }
                    }
                }
                var tileCount = 0
                if (tilesPtr in chunk.payloadOffset until chunkEnd - 4) {
                    reader.position = tilesPtr
                    tileCount = reader.readInt().coerceIn(0, 100_000)
                }

                out.add(
                    GmRoom(
                        index = i,
                        entryRelOffset = off - chunk.payloadOffset,
                        name = name.ifBlank { "room_$i" },
                        caption = caption,
                        width = width.coerceAtLeast(1),
                        height = height.coerceAtLeast(1),
                        speed = speed.coerceIn(1, 500),
                        persistent = persistent,
                        backgroundColor = bgColor,
                        drawBackgroundColor = drawBgColor,
                        flags = flags,
                        instances = instances,
                        tileCount = tileCount
                    )
                )
            }
        } catch (e: Exception) {
            warnings.add("ROOM: ${e.message}")
        }
        return out
    }

    private fun parseScpt(
        reader: BinaryReader,
        chunk: RawChunk?,
        warnings: MutableList<String>
    ): List<GmScript> {
        if (chunk == null || chunk.size < 4) return emptyList()
        val out = mutableListOf<GmScript>()
        try {
            reader.position = chunk.payloadOffset
            val count = reader.readInt().coerceIn(0, 50_000)
            val offsets = IntArray(count) { reader.readInt() }
            val chunkEnd = chunk.payloadOffset + chunk.size
            for (i in 0 until count) {
                val off = offsets[i]
                if (off < chunk.payloadOffset || off + 8 > chunkEnd) continue
                reader.position = off
                val name = reader.readGmStringAt(reader.readInt())
                val codeId = reader.readInt() and 0x7FFFFFFF
                out.add(GmScript(index = i, name = name.ifBlank { "script_$i" }, codeId = codeId))
            }
        } catch (e: Exception) {
            warnings.add("SCPT: ${e.message}")
        }
        return out
    }

    private fun parseCode(
        reader: BinaryReader,
        chunk: RawChunk?,
        bytecodeVersion: Int,
        warnings: MutableList<String>
    ): List<GmCode> {
        if (chunk == null || chunk.size < 4) return emptyList()
        val out = mutableListOf<GmCode>()
        try {
            reader.position = chunk.payloadOffset
            val count = reader.readInt().coerceIn(0, 60_000)
            val offsets = IntArray(count) { reader.readInt() }
            val chunkEnd = chunk.payloadOffset + chunk.size
            for (i in 0 until count) {
                val off = offsets[i]
                if (off < chunk.payloadOffset || off + 8 > chunkEnd) continue
                reader.position = off
                val name = reader.readGmStringAt(reader.readInt())
                val length = reader.readInt().coerceAtLeast(0)
                var localsCount = 0
                var argsCount = 0
                val bytecodeOffset: Int
                if (bytecodeVersion >= 15 && reader.position + 12 <= chunkEnd) {
                    localsCount = reader.readUShort()
                    argsCount = reader.readUShort() and 0x7FFF
                    val relAddrPos = reader.position
                    val relAddr = reader.readInt()
                    reader.readInt() // child offset
                    bytecodeOffset = (relAddrPos + relAddr).coerceIn(chunk.payloadOffset, chunkEnd)
                } else {
                    bytecodeOffset = reader.position
                }
                val safeLen = length.coerceAtMost((chunkEnd - bytecodeOffset).coerceAtLeast(0))
                val bytes = if (safeLen > 0) {
                    reader.data.copyOfRange(bytecodeOffset, bytecodeOffset + safeLen)
                } else {
                    ByteArray(0)
                }
                out.add(
                    GmCode(
                        index = i,
                        name = name.ifBlank { "code_$i" },
                        length = safeLen,
                        localsCount = localsCount,
                        argsCount = argsCount,
                        bytecodeFileOffset = bytecodeOffset,
                        bytecode = bytes
                    )
                )
            }
        } catch (e: Exception) {
            warnings.add("CODE: ${e.message}")
        }
        return out
    }

    private fun parseVari(
        reader: BinaryReader,
        chunk: RawChunk?,
        bytecodeVersion: Int,
        warnings: MutableList<String>
    ): List<GmVariable> {
        if (chunk == null || chunk.size < 12) return emptyList()
        val out = mutableListOf<GmVariable>()
        try {
            val chunkEnd = chunk.payloadOffset + chunk.size
            reader.position = chunk.payloadOffset
            if (bytecodeVersion >= 15) {
                reader.readInt() // varCount1
                reader.readInt() // varCount2
                reader.readInt() // maxLocalVarCount
            }
            val stride = if (bytecodeVersion >= 15) 20 else 12
            var idx = 0
            while (reader.position + stride <= chunkEnd && idx < 100_000) {
                val name = reader.readGmStringAt(reader.readInt())
                val instType = if (bytecodeVersion >= 15) reader.readInt() else 0
                val varId = if (bytecodeVersion >= 15) reader.readInt() else idx
                val occurrences = reader.readInt()
                reader.readInt() // firstAddress
                if (name.isNotBlank()) {
                    out.add(GmVariable(idx, name, instType, varId, occurrences))
                }
                idx++
            }
        } catch (e: Exception) {
            warnings.add("VARI: ${e.message}")
        }
        return out
    }

    private fun parseFunc(
        reader: BinaryReader,
        chunk: RawChunk?,
        bytecodeVersion: Int,
        warnings: MutableList<String>
    ): List<GmFunction> {
        if (chunk == null || chunk.size < 4) return emptyList()
        val out = mutableListOf<GmFunction>()
        try {
            val chunkEnd = chunk.payloadOffset + chunk.size
            reader.position = chunk.payloadOffset
            val count = if (bytecodeVersion >= 15) {
                reader.readInt().coerceIn(0, 100_000)
            } else {
                chunk.size / 12
            }
            for (i in 0 until count) {
                if (reader.position + 12 > chunkEnd) break
                val name = reader.readGmStringAt(reader.readInt())
                val occurrences = reader.readInt()
                reader.readInt() // firstAddress
                if (name.isNotBlank()) {
                    out.add(GmFunction(i, name, occurrences))
                }
            }
        } catch (e: Exception) {
            warnings.add("FUNC: ${e.message}")
        }
        return out
    }

    private fun matchesBytes(data: ByteArray, offset: Int, pattern: ByteArray): Boolean {
        if (offset < 0 || offset + pattern.size > data.size) return false
        for (i in pattern.indices) {
            if (data[offset + i] != pattern[i]) return false
        }
        return true
    }

    private fun findPngEnd(data: ByteArray, start: Int, limit: Int): Int {
        var pos = start + 8
        while (pos + IEND_MARKER.size <= limit) {
            if (matchesBytes(data, pos, IEND_MARKER)) {
                return pos + IEND_MARKER.size
            }
            pos++
        }
        return limit
    }

    private fun detectAudioFormat(bytes: ByteArray): String {
        if (bytes.size < 4) return "RAW"
        val hdr = String(bytes, 0, 4, StandardCharsets.US_ASCII)
        return when {
            hdr == "RIFF" -> "WAV"
            hdr == "OggS" -> "OGG"
            hdr.startsWith("ID3") || (bytes[0] == 0xFF.toByte() && (bytes[1].toInt() and 0xE0) == 0xE0) -> "MP3"
            else -> "BIN"
        }
    }
}
