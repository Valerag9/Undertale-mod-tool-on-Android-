package com.example

import com.example.modlib.BuiltinScriptId
import com.example.modlib.GmlDisassembler
import com.example.modlib.ModScriptRunner
import com.example.modlib.SampleDataWinFactory
import com.example.modlib.UndertaleIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UndertaleModLibTest {

    // Minimal valid 1x1 PNG header + IEND for pure JVM verification without Android Bitmap
    private val minimalPng = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
        0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
        0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x00, 0x80.toByte(),
        0x08, 0x06, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
        0x00, 0x00, 0x00, 0x00, 0x49, 0x45, 0x4E, 0x44, 0xAE.toByte(), 0x42, 0x60, 0x82.toByte()
    )

    @Test
    fun demoDataWin_roundTripReadEditDisassembleWriteRead() {
        val raw = SampleDataWinFactory.buildDemoDataWin(overrideAtlasPng = minimalPng)
        val data = UndertaleIO.read(raw, "undermod_demo.win", isDemo = true)

        val gen8 = data.generalInfo
        assertNotNull(gen8)
        assertEquals("UnderMod: Underground Ruins", gen8!!.displayName)
        assertEquals(16, gen8.bytecodeVersion)
        assertTrue(gen8.isDebuggerDisabled)
        assertEquals(640, gen8.defaultWindowWidth)
        assertEquals(480, gen8.defaultWindowHeight)
        assertEquals(60f, gen8.fps, 0.01f)

        assertEquals(15, data.chunks.size)
        assertEquals(2, data.sprites.size)
        assertEquals("spr_soul_heart", data.sprites[0].name)
        assertEquals(4, data.sprites[0].textureItemIndices.size)

        assertEquals(1, data.textures.size)
        assertEquals("PNG", data.textures[0].format)

        assertEquals(2, data.sounds.size)
        assertEquals(2, data.audioBlobs.size)
        assertEquals("WAV", data.audioBlobs[0].formatLabel)

        assertEquals(4, data.objects.size)
        assertEquals(2, data.rooms.size)
        assertEquals(5, data.rooms[0].instances.size)

        assertEquals(4, data.codeEntries.size)
        val createGml = GmlDisassembler.decompileToGml(data.codeEntries[0], data)
        assertTrue("Expected hp assignment in decompiled GML:\n$createGml", createGml.contains("hp = 20;"))
        assertTrue("Expected show_debug_message call:\n$createGml", createGml.contains("show_debug_message("))

        val stepGml = GmlDisassembler.decompileToGml(data.codeEntries[1], data)
        assertTrue("Expected conditional if in decompiled Step GML:\n$stepGml", stepGml.contains("if (global.debug_mode == 1)"))

        // Run EnableDebugMode + PatchFPS + FindReplaceStrings scripts, write back to binary, and re-read
        val debugRes = ModScriptRunner.run(BuiltinScriptId.ENABLE_DEBUG_MODE, data)
        val fpsRes = ModScriptRunner.run(BuiltinScriptId.PATCH_FPS, debugRes.updatedData, targetFps = 120)
        val strRes = ModScriptRunner.run(
            BuiltinScriptId.FIND_REPLACE_STRINGS,
            fpsRes.updatedData,
            findQuery = "РЕШИМОСТЬЮ",
            replaceText = "СИЛОЙ"
        )
        val written = UndertaleIO.write(strRes.updatedData)
        val reloaded = UndertaleIO.read(written, "mod_demo.win")

        val reloadedGen8 = reloaded.generalInfo!!
        assertFalse(reloadedGen8.isDebuggerDisabled)
        assertEquals(120f, reloadedGen8.fps, 0.01f)
        assertEquals(120, reloaded.rooms[0].speed)
        assertEquals(reloaded.sprites.size, data.sprites.size)
        assertEquals(reloaded.codeEntries.size, data.codeEntries.size)
        assertTrue(reloaded.strings.any { it.value.contains("СИЛОЙ") })
    }
}
