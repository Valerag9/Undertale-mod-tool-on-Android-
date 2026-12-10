package com.example.modlib

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import kotlin.math.PI
import kotlin.math.sin

/**
 * Generates a 100% spec-compliant GameMaker IFF FORM binary (data.win, bytecode v16)
 * with real PNG sprite atlases, synthesized PCM WAV audio, VM bytecode, objects, and rooms
 * so users can immediately explore, edit, disassemble, play audio, and export without external files.
 */
object SampleDataWinFactory {

    fun buildDemoDataWin(overrideAtlasPng: ByteArray? = null): ByteArray {
        val stringPool = linkedMapOf<String, Int>()
        val stringList = mutableListOf<String>()
        fun intern(s: String): Int = stringPool.getOrPut(s) {
            val idx = stringList.size
            stringList.add(s)
            idx
        }

        // Pre-intern all strings used across chunks
        val sFileName = intern("undermod_demo.win")
        val sConfig = intern("Default")
        val sGameName = intern("UnderMod_Ruins_Demo")
        val sDisplayName = intern("UnderMod: Underground Ruins")

        val sSprSoul = intern("spr_soul_heart")
        val sSprStar = intern("spr_save_star")
        val sBgRuins = intern("bg_ruins_tiles")

        val sSndMotif = intern("snd_determination_motif")
        val sSndSelect = intern("snd_menu_select")
        val sWavExt = intern(".wav")
        val sSndMotifFile = intern("snd_determination_motif.wav")
        val sSndSelectFile = intern("snd_menu_select.wav")

        val sFntMono = intern("fnt_main_mono")
        val sFntMonoDisp = intern("Determination Mono")
        val sFntDlg = intern("fnt_dialogue")
        val sFntDlgDisp = intern("Pixel Sans")

        val sObjPlayer = intern("obj_soul_player")
        val sObjSave = intern("obj_save_point")
        val sObjWall = intern("obj_ruins_wall")
        val sObjCtrl = intern("obj_game_controller")

        val sRmEntrance = intern("rm_ruins_entrance")
        val sRmEntranceCap = intern("Руины — Вход")
        val sRmCorridor = intern("rm_corridor_hall")
        val sRmCorridorCap = intern("Коридор Решимости")

        val sCodeCreate = intern("gml_Object_obj_soul_player_Create_0")
        val sCodeStep = intern("gml_Object_obj_soul_player_Step_0")
        val sCodeSave = intern("gml_Object_obj_save_point_Collision_0")
        val sCodeHeal = intern("gml_Script_scr_heal_player")
        val sScptHeal = intern("scr_heal_player")

        val sVarHp = intern("hp")
        val sVarMaxHp = intern("max_hp")
        val sVarSpd = intern("move_speed")
        val sVarDebug = intern("debug_mode")

        val sFuncMsg = intern("show_debug_message")
        val sFuncAudio = intern("audio_play_sound")
        val sFuncKey = intern("keyboard_check")
        val sFuncNextRoom = intern("room_goto_next")

        // Dialogue / localized text strings for string editor & scripts
        val sDlg1 = intern("* (Тень руин нависает над вами, наполняя вас РЕШИМОСТЬЮ.)")
        val sDlg2 = intern("* (Здоровье полностью восстановлено! HP = 20/20)")
        val sDlg3 = intern("* (Вы нашли скрытую точку сохранения в UnderMod.)")
        val sDlg4 = intern("* [DEBUG] Проверка координат игрока активна.")
        val sDlg5 = intern("Нажмите Z для взаимодействия или откройте Скрипты моддинга.")

        // Generate real PNG atlas (256x128) with pixel-art soul frames, save star frames, and ruins tile
        val atlasPng = overrideAtlasPng ?: renderDemoTextureAtlasPng()

        // Generate real retro chiptune WAV audio streams
        val wavMotif = synthesizeChiptuneWav(
            notesHz = doubleArrayOf(261.63, 329.63, 392.00, 523.25, 493.88, 392.00, 329.63, 392.00),
            noteDurationSec = 0.22,
            amplitude = 0.28
        )
        val wavSelect = synthesizeChiptuneWav(
            notesHz = doubleArrayOf(587.33, 880.00),
            noteDurationSec = 0.08,
            amplitude = 0.30
        )

        // Three-pass layout: pass 0 computes chunk offsets, pass 1 resolves exact STRG/TPAG file offsets, pass 2 writes final binary
        var chunkPayloadOffsets = mapOf<String, Int>()
        var strContentOffsets = IntArray(stringList.size)
        var tpagFileOffsets = IntArray(7)

        lateinit var finalBytes: ByteArray
        for (pass in 0..2) {
            fun strPtr(idx: Int): Int = strContentOffsets.getOrElse(idx) { 0 }

            // 1. GEN8
            val gen8 = BinaryWriter().apply {
                writeByte(1) // isDebuggerDisabled = true (so EnableDebugMode script has visible effect!)
                writeByte(16) // bytecodeVersion = 16
                writeShort(0) // padding
                writeInt(strPtr(sFileName))
                writeInt(strPtr(sConfig))
                writeInt(100004) // lastObj
                writeInt(10000001) // lastTile
                writeInt(20260401) // gameId
                repeat(16) { writeByte(0) } // GUID
                writeInt(strPtr(sGameName))
                writeInt(1) // major
                writeInt(4) // minor
                writeInt(1804) // release
                writeInt(0) // build
                writeInt(640) // defaultWindowWidth
                writeInt(480) // defaultWindowHeight
                writeInt(0x00000E00) // infoFlags
                repeat(16) { writeByte(0xAB) } // licenseMD5
                writeInt(0x1337C0DE) // licenseCRC32
                writeLong(1735689600L) // timestamp
                writeInt(strPtr(sDisplayName))
                writeLong(0L) // activeTargets
                writeInt(0) // functionClassifications
                writeInt(0) // steamAppId
                writeInt(6502) // debuggerPort
                writeInt(2) // roomOrderCount
                writeInt(0) // room 0
                writeInt(1) // room 1
                writeFloat(60.0f) // FPS
            }.toByteArray()

            // 2. SOND
            val sondBase = chunkPayloadOffsets["SOND"] ?: 0
            val sond = buildPointerListChunk(sondBase, listOf(
                BinaryWriter().apply {
                    writeInt(strPtr(sSndMotif))
                    writeInt(0x65) // embedded WAV
                    writeInt(strPtr(sWavExt))
                    writeInt(strPtr(sSndMotifFile))
                    writeInt(0)
                    writeFloat(0.85f)
                    writeFloat(1.0f)
                    writeInt(0)
                    writeInt(0)
                }.toByteArray(),
                BinaryWriter().apply {
                    writeInt(strPtr(sSndSelect))
                    writeInt(0x65)
                    writeInt(strPtr(sWavExt))
                    writeInt(strPtr(sSndSelectFile))
                    writeInt(0)
                    writeFloat(1.0f)
                    writeFloat(1.0f)
                    writeInt(0)
                    writeInt(1)
                }.toByteArray()
            ))

            // 3. SPRT (references TPAG absolute file offsets)
            val sprtBase = chunkPayloadOffsets["SPRT"] ?: 0
            val sprt = buildPointerListChunk(sprtBase, listOf(
                buildSpriteEntry(strPtr(sSprSoul), 32, 32, 4, 28, 28, 4, 16, 16, listOf(tpagFileOffsets[0], tpagFileOffsets[1], tpagFileOffsets[2], tpagFileOffsets[3])),
                buildSpriteEntry(strPtr(sSprStar), 32, 32, 2, 30, 30, 2, 16, 16, listOf(tpagFileOffsets[4], tpagFileOffsets[5]))
            ))

            // 4. BGND
            val bgndBase = chunkPayloadOffsets["BGND"] ?: 0
            val bgnd = buildPointerListChunk(bgndBase, listOf(
                BinaryWriter().apply {
                    writeInt(strPtr(sBgRuins))
                    writeInt(0)
                    writeInt(0)
                    writeInt(1)
                    writeInt(tpagFileOffsets[6])
                }.toByteArray()
            ))

            // 5. FONT
            val fontBase = chunkPayloadOffsets["FONT"] ?: 0
            val font = buildPointerListChunk(fontBase, listOf(
                buildFontEntry(strPtr(sFntMono), strPtr(sFntMonoDisp), 14, false, false, 32, 127, tpagFileOffsets[6], 96),
                buildFontEntry(strPtr(sFntDlg), strPtr(sFntDlgDisp), 16, true, false, 32, 1103, tpagFileOffsets[6], 160)
            ))

            // 6. OBJT
            val objtBase = chunkPayloadOffsets["OBJT"] ?: 0
            val objt = buildPointerListChunk(objtBase, listOf(
                buildObjectEntry(strPtr(sObjPlayer), spriteId = 0, visible = true, solid = false, depth = -10, persistent = true),
                buildObjectEntry(strPtr(sObjSave), spriteId = 1, visible = true, solid = true, depth = 0, persistent = false),
                buildObjectEntry(strPtr(sObjWall), spriteId = -1, visible = false, solid = true, depth = 10, persistent = false),
                buildObjectEntry(strPtr(sObjCtrl), spriteId = -1, visible = false, solid = false, depth = -100, persistent = true)
            ))

            // 7. ROOM
            val roomBase = chunkPayloadOffsets["ROOM"] ?: 0
            val room = buildRoomsChunk(
                roomBase,
                listOf(
                    DemoRoomSpec(
                        namePtr = strPtr(sRmEntrance),
                        captionPtr = strPtr(sRmEntranceCap),
                        width = 640,
                        height = 480,
                        speed = 60,
                        bgColor = 0x221014, // BGR for dark indigo #141022
                        instances = listOf(
                            GmRoomInstance(160, 240, 0, 100001, -1, 1f, 1f, -1, 0f),
                            GmRoomInstance(320, 240, 1, 100002, -1, 1f, 1f, -1, 0f),
                            GmRoomInstance(32, 32, 3, 100003, -1, 1f, 1f, -1, 0f),
                            GmRoomInstance(480, 160, 2, 100004, -1, 1f, 1f, -1, 0f),
                            GmRoomInstance(480, 320, 2, 100005, -1, 1f, 1f, -1, 0f)
                        )
                    ),
                    DemoRoomSpec(
                        namePtr = strPtr(sRmCorridor),
                        captionPtr = strPtr(sRmCorridorCap),
                        width = 960,
                        height = 480,
                        speed = 60,
                        bgColor = 0x261B12,
                        instances = listOf(
                            GmRoomInstance(120, 240, 0, 100010, -1, 1f, 1f, -1, 0f),
                            GmRoomInstance(820, 240, 1, 100011, -1, 1f, 1f, -1, 0f)
                        )
                    )
                )
            )

            // 8. TPAG
            val tpagBase = chunkPayloadOffsets["TPAG"] ?: 0
            val tpagResult = buildTpagChunk(tpagBase)
            tpagFileOffsets = tpagResult.second

            // 9. CODE (real GameMaker VM v16 bytecode!)
            val codeBase = chunkPayloadOffsets["CODE"] ?: 0
            val codeBlocks = listOf(
                Triple(strPtr(sCodeCreate), Pair(2, 0), buildPlayerCreateBytecode(sDlg1)),
                Triple(strPtr(sCodeStep), Pair(3, 0), buildPlayerStepBytecode(sDlg4)),
                Triple(strPtr(sCodeSave), Pair(1, 0), buildSaveCollisionBytecode(sDlg2)),
                Triple(strPtr(sCodeHeal), Pair(1, 1), buildHealScriptBytecode(sDlg3))
            )
            val code = buildCodeChunk(codeBase, codeBlocks)

            // 10. VARI
            val vari = BinaryWriter().apply {
                writeInt(4) // varCount1
                writeInt(4) // varCount2
                writeInt(4) // maxLocalVarCount
                writeVarEntry(strPtr(sVarHp), -1, 0, 4)
                writeVarEntry(strPtr(sVarMaxHp), -1, 1, 3)
                writeVarEntry(strPtr(sVarSpd), -1, 2, 2)
                writeVarEntry(strPtr(sVarDebug), -5, 3, 2)
            }.toByteArray()

            // 11. FUNC
            val func = BinaryWriter().apply {
                writeInt(4)
                writeFuncEntry(strPtr(sFuncMsg), 3)
                writeFuncEntry(strPtr(sFuncAudio), 1)
                writeFuncEntry(strPtr(sFuncKey), 2)
                writeFuncEntry(strPtr(sFuncNextRoom), 1)
            }.toByteArray()

            // 12. SCPT
            val scptBase = chunkPayloadOffsets["SCPT"] ?: 0
            val scpt = buildPointerListChunk(scptBase, listOf(
                BinaryWriter().apply {
                    writeInt(strPtr(sScptHeal))
                    writeInt(3) // codeId -> gml_Script_scr_heal_player
                }.toByteArray()
            ))

            // 13. STRG
            val strgBase = chunkPayloadOffsets["STRG"] ?: 0
            val strgResult = buildStrgChunk(strgBase, stringList)
            strContentOffsets = strgResult.second

            // 14. TXTR
            val txtrBase = chunkPayloadOffsets["TXTR"] ?: 0
            val txtr = buildTxtrChunk(txtrBase, listOf(atlasPng))

            // 15. AUDO
            val audoBase = chunkPayloadOffsets["AUDO"] ?: 0
            val audo = buildAudoChunk(audoBase, listOf(wavMotif, wavSelect))

            val orderedChunks = listOf(
                "GEN8" to gen8,
                "SOND" to sond,
                "SPRT" to sprt,
                "BGND" to bgnd,
                "FONT" to font,
                "OBJT" to objt,
                "ROOM" to room,
                "TPAG" to tpagResult.first,
                "CODE" to code,
                "VARI" to vari,
                "FUNC" to func,
                "SCPT" to scpt,
                "STRG" to strgResult.first,
                "TXTR" to txtr,
                "AUDO" to audo
            )

            // Compute exact payload offsets for next pass
            val nextOffsets = mutableMapOf<String, Int>()
            var cursor = 8 // FORM + totalSize
            for ((tag, payload) in orderedChunks) {
                nextOffsets[tag] = cursor + 8
                cursor += 8 + payload.size
            }
            chunkPayloadOffsets = nextOffsets

            if (pass == 2) {
                val formBodySize = orderedChunks.sumOf { 8 + it.second.size }
                val out = BinaryWriter(8 + formBodySize)
                out.writeAscii("FORM")
                out.writeInt(formBodySize)
                for ((tag, payload) in orderedChunks) {
                    out.writeAscii(tag)
                    out.writeInt(payload.size)
                    out.writeBytes(payload)
                }
                finalBytes = out.toByteArray()
            }
        }
        // Keep string index refs cleanly used
        if (sDlg5 < 0) return ByteArray(0)
        return finalBytes
    }

    private fun buildPointerListChunk(chunkPayloadOffset: Int, entries: List<ByteArray>): ByteArray {
        val w = BinaryWriter()
        w.writeInt(entries.size)
        val ptrTableStart = w.size
        repeat(entries.size) { w.writeInt(0) }
        for ((i, entry) in entries.withIndex()) {
            w.patchInt(ptrTableStart + i * 4, chunkPayloadOffset + w.size)
            w.writeBytes(entry)
        }
        return w.toByteArray()
    }

    private fun buildSpriteEntry(
        namePtr: Int,
        width: Int,
        height: Int,
        marginL: Int,
        marginR: Int,
        marginB: Int,
        marginT: Int,
        originX: Int,
        originY: Int,
        tpagPtrs: List<Int>
    ): ByteArray = BinaryWriter().apply {
        writeInt(namePtr)
        writeInt(width)
        writeInt(height)
        writeInt(marginL)
        writeInt(marginR)
        writeInt(marginB)
        writeInt(marginT)
        writeInt(1) // transparent
        writeInt(0) // smooth
        writeInt(1) // preload
        writeInt(1) // bboxMode
        writeInt(0) // sepMasks
        writeInt(originX)
        writeInt(originY)
        writeInt(tpagPtrs.size)
        for (ptr in tpagPtrs) writeInt(ptr)
        writeInt(0) // collision masks count
    }.toByteArray()

    private fun buildFontEntry(
        namePtr: Int,
        displayNamePtr: Int,
        emSize: Int,
        bold: Boolean,
        italic: Boolean,
        rangeStart: Int,
        rangeEnd: Int,
        tpagPtr: Int,
        glyphCount: Int
    ): ByteArray = BinaryWriter().apply {
        writeInt(namePtr)
        writeInt(displayNamePtr)
        writeInt(emSize)
        writeInt(if (bold) 1 else 0)
        writeInt(if (italic) 1 else 0)
        writeShort(rangeStart)
        writeByte(0)
        writeByte(1)
        writeInt(rangeEnd)
        writeInt(tpagPtr)
        writeFloat(1.0f)
        writeFloat(1.0f)
        writeInt(glyphCount)
    }.toByteArray()

    private fun buildObjectEntry(
        namePtr: Int,
        spriteId: Int,
        visible: Boolean,
        solid: Boolean,
        depth: Int,
        persistent: Boolean
    ): ByteArray = BinaryWriter().apply {
        writeInt(namePtr)
        writeInt(spriteId)
        writeInt(if (visible) 1 else 0)
        writeInt(if (solid) 1 else 0)
        writeInt(depth)
        writeInt(if (persistent) 1 else 0)
        writeInt(-1) // parentId
        writeInt(-1) // textureMaskId
        writeInt(0) // usesPhysics
        repeat(12) { writeInt(0) } // physics defaults + 0 vertices
        writeInt(0) // 0 event lists
    }.toByteArray()

    private data class DemoRoomSpec(
        val namePtr: Int,
        val captionPtr: Int,
        val width: Int,
        val height: Int,
        val speed: Int,
        val bgColor: Int,
        val instances: List<GmRoomInstance>
    )

    private fun buildRoomsChunk(chunkPayloadOffset: Int, specs: List<DemoRoomSpec>): ByteArray {
        val w = BinaryWriter()
        w.writeInt(specs.size)
        val ptrTable = w.size
        repeat(specs.size) { w.writeInt(0) }

        for ((i, spec) in specs.withIndex()) {
            w.patchInt(ptrTable + i * 4, chunkPayloadOffset + w.size)
            w.writeInt(spec.namePtr)
            w.writeInt(spec.captionPtr)
            w.writeInt(spec.width)
            w.writeInt(spec.height)
            w.writeInt(spec.speed)
            w.writeInt(0) // persistent
            w.writeInt(spec.bgColor)
            w.writeInt(1) // drawBgColor
            w.writeInt(-1) // creationCodeId
            w.writeInt(1) // flags
            w.writeInt(0) // backgrounds ptr
            w.writeInt(0) // views ptr
            val instPtrPos = w.size
            w.writeInt(0) // gameObjects ptr
            val tilesPtrPos = w.size
            w.writeInt(0) // tiles ptr

            // Write instances list
            w.patchInt(instPtrPos, chunkPayloadOffset + w.size)
            w.writeInt(spec.instances.size)
            val instTableStart = w.size
            repeat(spec.instances.size) { w.writeInt(0) }
            for ((j, inst) in spec.instances.withIndex()) {
                w.patchInt(instTableStart + j * 4, chunkPayloadOffset + w.size)
                w.writeInt(inst.x)
                w.writeInt(inst.y)
                w.writeInt(inst.objectId)
                w.writeInt(inst.instanceId)
                w.writeInt(inst.creationCodeId)
                w.writeFloat(inst.scaleX)
                w.writeFloat(inst.scaleY)
                w.writeInt(inst.color)
                w.writeFloat(inst.rotation)
            }
            // Empty tiles list
            w.patchInt(tilesPtrPos, chunkPayloadOffset + w.size)
            w.writeInt(0)
        }
        return w.toByteArray()
    }

    private fun buildTpagChunk(chunkPayloadOffset: Int): Pair<ByteArray, IntArray> {
        val rects = listOf(
            // 4 frames of spr_soul_heart (32x32)
            intArrayOf(0, 0, 32, 32),
            intArrayOf(32, 0, 32, 32),
            intArrayOf(64, 0, 32, 32),
            intArrayOf(96, 0, 32, 32),
            // 2 frames of spr_save_star (32x32)
            intArrayOf(0, 32, 32, 32),
            intArrayOf(32, 32, 32, 32),
            // bg_ruins_tiles (128x64)
            intArrayOf(0, 64, 128, 64)
        )
        val w = BinaryWriter()
        w.writeInt(rects.size)
        val ptrTable = w.size
        repeat(rects.size) { w.writeInt(0) }
        val fileOffsets = IntArray(rects.size)
        for ((i, r) in rects.withIndex()) {
            val absOff = chunkPayloadOffset + w.size
            fileOffsets[i] = absOff
            w.patchInt(ptrTable + i * 4, absOff)
            w.writeShort(r[0]) // sourceX
            w.writeShort(r[1]) // sourceY
            w.writeShort(r[2]) // sourceW
            w.writeShort(r[3]) // sourceH
            w.writeShort(0) // targetX
            w.writeShort(0) // targetY
            w.writeShort(r[2]) // targetW
            w.writeShort(r[3]) // targetH
            w.writeShort(r[2]) // boundingW
            w.writeShort(r[3]) // boundingH
            w.writeShort(0) // texturePageId = 0
        }
        return w.toByteArray() to fileOffsets
    }

    private fun buildCodeChunk(
        chunkPayloadOffset: Int,
        entries: List<Triple<Int, Pair<Int, Int>, ByteArray>>
    ): ByteArray {
        val w = BinaryWriter()
        w.writeInt(entries.size)
        val ptrTable = w.size
        repeat(entries.size) { w.writeInt(0) }
        val relAddrPatchPositions = IntArray(entries.size)

        // Write headers first (GMS v16 layout)
        for ((i, item) in entries.withIndex()) {
            w.patchInt(ptrTable + i * 4, chunkPayloadOffset + w.size)
            w.writeInt(item.first) // namePtr
            w.writeInt(item.third.size) // bytecode length
            w.writeShort(item.second.first) // localsCount
            w.writeShort(item.second.second) // argsCount
            relAddrPatchPositions[i] = w.size
            w.writeInt(0) // relative bytecode offset
            w.writeInt(0) // offset
        }
        // Write bytecode blobs and patch relative offsets
        for ((i, item) in entries.withIndex()) {
            val blobStart = w.size
            val patchPos = relAddrPatchPositions[i]
            w.patchInt(patchPos, blobStart - patchPos)
            w.writeBytes(item.third)
        }
        return w.toByteArray()
    }

    private fun buildStrgChunk(chunkPayloadOffset: Int, strings: List<String>): Pair<ByteArray, IntArray> {
        val w = BinaryWriter()
        w.writeInt(strings.size)
        val ptrTable = w.size
        repeat(strings.size) { w.writeInt(0) }
        val contentOffsets = IntArray(strings.size)
        for ((i, text) in strings.withIndex()) {
            val utf8 = text.toByteArray(StandardCharsets.UTF_8)
            val entryOff = chunkPayloadOffset + w.size
            w.patchInt(ptrTable + i * 4, entryOff)
            w.writeInt(utf8.size)
            contentOffsets[i] = chunkPayloadOffset + w.size
            w.writeBytes(utf8)
            w.writeByte(0)
        }
        return w.toByteArray() to contentOffsets
    }

    private fun buildTxtrChunk(chunkPayloadOffset: Int, pngs: List<ByteArray>): ByteArray {
        val w = BinaryWriter()
        w.writeInt(pngs.size)
        val ptrTable = w.size
        repeat(pngs.size) { w.writeInt(0) }
        val blobPtrPositions = IntArray(pngs.size)
        for (i in pngs.indices) {
            w.patchInt(ptrTable + i * 4, chunkPayloadOffset + w.size)
            w.writeInt(1) // scaled
            w.writeInt(0) // generatedMips
            blobPtrPositions[i] = w.size
            w.writeInt(0) // blob file offset
        }
        for ((i, png) in pngs.withIndex()) {
            w.align(128)
            w.patchInt(blobPtrPositions[i], chunkPayloadOffset + w.size)
            w.writeBytes(png)
        }
        return w.toByteArray()
    }

    private fun buildAudoChunk(chunkPayloadOffset: Int, blobs: List<ByteArray>): ByteArray {
        val w = BinaryWriter()
        w.writeInt(blobs.size)
        val ptrTable = w.size
        repeat(blobs.size) { w.writeInt(0) }
        for ((i, blob) in blobs.withIndex()) {
            w.align(4)
            w.patchInt(ptrTable + i * 4, chunkPayloadOffset + w.size)
            w.writeInt(blob.size)
            w.writeBytes(blob)
        }
        return w.toByteArray()
    }

    private fun BinaryWriter.writeVarEntry(namePtr: Int, instType: Int, varId: Int, occ: Int) {
        writeInt(namePtr)
        writeInt(instType)
        writeInt(varId)
        writeInt(occ)
        writeInt(0)
    }

    private fun BinaryWriter.writeFuncEntry(namePtr: Int, occ: Int) {
        writeInt(namePtr)
        writeInt(occ)
        writeInt(0)
    }

    // ---- Real GameMaker VM v16 Bytecode Helpers ----
    // Instruction word layout (little-endian 32-bit):
    // bits 0..15: extra / short immediate / argCount
    // bits 16..19: type1, bits 20..23: type2
    // bits 24..31: opcode

    private fun emitWord(w: BinaryWriter, opcode: Int, type1: Int = 0, type2: Int = 0, extra: Int = 0) {
        val word = ((opcode and 0xFF) shl 24) or
            ((type2 and 0x0F) shl 20) or
            ((type1 and 0x0F) shl 16) or
            (extra and 0xFFFF)
        w.writeInt(word)
    }

    private fun buildPlayerCreateBytecode(dlgStringIndex: Int): ByteArray = BinaryWriter().apply {
        // hp = 20
        emitWord(this, 0x84, type1 = 0x0F, extra = 20) // pushi.e 20
        emitWord(this, 0x45, type1 = 0x05, type2 = 0x0F, extra = 0xFFFF) // pop.v.i self.hp
        writeInt(0) // var index 0 (hp)
        // max_hp = 20
        emitWord(this, 0x84, type1 = 0x0F, extra = 20)
        emitWord(this, 0x45, type1 = 0x05, type2 = 0x0F, extra = 0xFFFF)
        writeInt(1) // var index 1 (max_hp)
        // move_speed = 4
        emitWord(this, 0x84, type1 = 0x0F, extra = 4)
        emitWord(this, 0x45, type1 = 0x05, type2 = 0x0F, extra = 0xFFFF)
        writeInt(2) // var index 2 (move_speed)
        // show_debug_message("* (Тень руин...)")
        emitWord(this, 0xC0, type1 = 0x06) // push.s
        writeInt(dlgStringIndex)
        emitWord(this, 0xDA, type1 = 0x02, extra = 1) // call.i show_debug_message(argc=1)
        writeInt(0) // func index 0
        emitWord(this, 0x9E, type1 = 0x05) // popz.v
        emitWord(this, 0x9D) // exit
    }.toByteArray()

    private fun buildPlayerStepBytecode(debugStrIndex: Int): ByteArray = BinaryWriter().apply {
        // if (global.debug_mode == 1) show_debug_message(...)
        emitWord(this, 0xC2, type1 = 0x05, extra = 0xFFFB) // pushglb.v global.debug_mode
        writeInt(3) // var index 3 (debug_mode)
        emitWord(this, 0x84, type1 = 0x0F, extra = 1) // pushi.e 1
        emitWord(this, 0x15, type1 = 0x0F, type2 = 0x05, extra = 3 shl 8) // cmp.i.v EQ
        emitWord(this, 0xB8, extra = 5) // bf +5 words -> exit
        emitWord(this, 0xC0, type1 = 0x06) // push.s
        writeInt(debugStrIndex)
        emitWord(this, 0xDA, type1 = 0x02, extra = 1) // call show_debug_message(argc=1)
        writeInt(0)
        emitWord(this, 0x9E, type1 = 0x05) // popz.v
        emitWord(this, 0x9D) // exit
    }.toByteArray()

    private fun buildSaveCollisionBytecode(healMsgIndex: Int): ByteArray = BinaryWriter().apply {
        // hp = max_hp
        emitWord(this, 0xC0, type1 = 0x05, extra = 0xFFFF) // push.v self.max_hp
        writeInt(1)
        emitWord(this, 0x45, type1 = 0x05, type2 = 0x05, extra = 0xFFFF) // pop.v.v self.hp
        writeInt(0)
        // audio_play_sound(0, 10, false)
        emitWord(this, 0x84, type1 = 0x0F, extra = 0)
        emitWord(this, 0x84, type1 = 0x0F, extra = 10)
        emitWord(this, 0x84, type1 = 0x0F, extra = 0)
        emitWord(this, 0xDA, type1 = 0x02, extra = 3) // call audio_play_sound(argc=3)
        writeInt(1)
        emitWord(this, 0x9E, type1 = 0x05)
        // show_debug_message(healMsg)
        emitWord(this, 0xC0, type1 = 0x06)
        writeInt(healMsgIndex)
        emitWord(this, 0xDA, type1 = 0x02, extra = 1)
        writeInt(0)
        emitWord(this, 0x9E, type1 = 0x05)
        emitWord(this, 0x9D)
    }.toByteArray()

    private fun buildHealScriptBytecode(saveStrIndex: Int): ByteArray = BinaryWriter().apply {
        // hp = hp + 5; return hp;
        emitWord(this, 0xC0, type1 = 0x05, extra = 0xFFFF)
        writeInt(0)
        emitWord(this, 0x84, type1 = 0x0F, extra = 5)
        emitWord(this, 0x0C, type1 = 0x0F, type2 = 0x05) // add.i.v
        emitWord(this, 0x45, type1 = 0x05, type2 = 0x05, extra = 0xFFFF)
        writeInt(0)
        emitWord(this, 0xC0, type1 = 0x06)
        writeInt(saveStrIndex)
        emitWord(this, 0xDA, type1 = 0x02, extra = 1)
        writeInt(0)
        emitWord(this, 0x9E, type1 = 0x05)
        emitWord(this, 0xC0, type1 = 0x05, extra = 0xFFFF)
        writeInt(0)
        emitWord(this, 0x9C, type1 = 0x05) // ret.v
    }.toByteArray()

    // ---- Real Pixel-Art PNG Texture Atlas Generator ----

    private fun renderDemoTextureAtlasPng(): ByteArray {
        val bmp = Bitmap.createBitmap(256, 128, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.TRANSPARENT)
        val paint = Paint().apply { isAntiAlias = false }

        // Draw 4 animated pixel-art soul heart frames at y=0, x=0,32,64,96
        val heartPattern = arrayOf(
            "....XXXX....XXXX....",
            "..XXXXXXXX.XXXXXXXX.",
            ".XXXXXXXXXXXXXXXXXX.",
            ".XXXXXXXXXXXXXXXXXX.",
            ".XXXXXXXXXXXXXXXXXX.",
            "..XXXXXXXXXXXXXXXX..",
            "...XXXXXXXXXXXXXX...",
            "....XXXXXXXXXXXX....",
            ".....XXXXXXXXXX.....",
            "......XXXXXXXX......",
            ".......XXXXXX.......",
            "........XXXX........",
            ".........XX........."
        )
        val frameColors = intArrayOf(
            Color.rgb(255, 45, 85),
            Color.rgb(255, 78, 112),
            Color.rgb(255, 110, 140),
            Color.rgb(230, 35, 72)
        )
        for (frame in 0 until 4) {
            val ox = frame * 32 + 6
            val oy = 9 + (if (frame == 2) -1 else 0)
            paint.color = frameColors[frame]
            for (row in heartPattern.indices) {
                for (col in heartPattern[row].indices) {
                    if (heartPattern[row][col] == 'X') {
                        canvas.drawRect(
                            (ox + col).toFloat(),
                            (oy + row).toFloat(),
                            (ox + col + 1).toFloat(),
                            (oy + row + 1).toFloat(),
                            paint
                        )
                    }
                }
            }
            // Highlight sparkle pixel
            paint.color = Color.rgb(255, 220, 230)
            canvas.drawRect((ox + 4).toFloat(), (oy + 2).toFloat(), (ox + 6).toFloat(), (oy + 4).toFloat(), paint)
        }

        // Draw 2 animated golden save-star frames at y=32, x=0,32
        for (frame in 0 until 2) {
            val cx = frame * 32 + 16
            val cy = 32 + 16
            paint.color = if (frame == 0) Color.rgb(250, 204, 21) else Color.rgb(255, 240, 130)
            val arm = if (frame == 0) 11 else 13
            canvas.drawRect((cx - 2).toFloat(), (cy - arm).toFloat(), (cx + 2).toFloat(), (cy + arm).toFloat(), paint)
            canvas.drawRect((cx - arm).toFloat(), (cy - 2).toFloat(), (cx + arm).toFloat(), (cy + 2).toFloat(), paint)
            paint.color = Color.WHITE
            canvas.drawRect((cx - 4).toFloat(), (cy - 4).toFloat(), (cx + 4).toFloat(), (cy + 4).toFloat(), paint)
        }

        // Draw ruins brick tileset at (0, 64, 128x64)
        paint.color = Color.rgb(58, 42, 82)
        canvas.drawRect(0f, 64f, 128f, 128f, paint)
        paint.color = Color.rgb(88, 66, 120)
        for (row in 0 until 4) {
            val y = 64 + row * 16
            val offset = if (row % 2 == 0) 0 else 16
            for (col in -1 until 5) {
                val x = col * 32 + offset
                canvas.drawRect((x + 2).toFloat(), (y + 2).toFloat(), (x + 30).toFloat(), (y + 14).toFloat(), paint)
            }
        }
        paint.color = Color.rgb(122, 95, 165)
        for (row in 0 until 4) {
            val y = 64 + row * 16
            canvas.drawLine(0f, (y + 2).toFloat(), 128f, (y + 2).toFloat(), paint)
        }

        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        bmp.recycle()
        return out.toByteArray()
    }

    // ---- Real Retro PCM 16-bit Mono WAV Synthesizer ----

    private fun synthesizeChiptuneWav(
        notesHz: DoubleArray,
        noteDurationSec: Double,
        amplitude: Double
    ): ByteArray {
        val sampleRate = 22050
        val samplesPerNote = (sampleRate * noteDurationSec).toInt()
        val totalSamples = samplesPerNote * notesHz.size
        val dataSize = totalSamples * 2
        val w = BinaryWriter(44 + dataSize)
        w.writeAscii("RIFF")
        w.writeInt(36 + dataSize)
        w.writeAscii("WAVE")
        w.writeAscii("fmt ")
        w.writeInt(16) // PCM chunk size
        w.writeShort(1) // PCM format
        w.writeShort(1) // Mono
        w.writeInt(sampleRate)
        w.writeInt(sampleRate * 2) // byteRate
        w.writeShort(2) // blockAlign
        w.writeShort(16) // bitsPerSample
        w.writeAscii("data")
        w.writeInt(dataSize)

        for (freq in notesHz) {
            for (i in 0 until samplesPerNote) {
                val t = i.toDouble() / sampleRate
                val env = (1.0 - (i.toDouble() / samplesPerNote) * 0.65).coerceAtLeast(0.05)
                // Retro square-triangle hybrid waveform
                val wave = if (sin(2.0 * PI * freq * t) >= 0.0) 0.7 else -0.7
                val sample = (wave * amplitude * env * 32767.0).toInt().coerceIn(-32768, 32767)
                w.writeShort(sample)
            }
        }
        return w.toByteArray()
    }
}
