package com.example.modlib

/**
 * Domain models representing GameMaker IFF FORM data.win structures,
 * ported from UndertaleModLib into idiomatic Kotlin.
 */
data class RawChunk(
    val name: String,
    val fileOffset: Int,
    val payloadOffset: Int,
    val size: Int,
    val data: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is RawChunk) return false
        return name == other.name && fileOffset == other.fileOffset &&
            size == other.size && data.contentEquals(other.data)
    }

    override fun hashCode(): Int {
        var result = name.hashCode()
        result = 31 * result + fileOffset
        result = 31 * result + size
        result = 31 * result + data.contentHashCode()
        return result
    }
}

data class GeneralInfo(
    val isDebuggerDisabled: Boolean,
    val bytecodeVersion: Int,
    val fileName: String,
    val config: String,
    val lastObj: Int,
    val lastTile: Int,
    val gameId: Int,
    val name: String,
    val major: Int,
    val minor: Int,
    val release: Int,
    val build: Int,
    val defaultWindowWidth: Int,
    val defaultWindowHeight: Int,
    val infoFlags: Int,
    val fps: Float,
    val displayName: String,
    val roomOrderCount: Int,
    // Relative offsets inside GEN8 payload for lossless binary patching
    val debugFlagRelOffset: Int = 0,
    val windowWidthRelOffset: Int = -1,
    val windowHeightRelOffset: Int = -1,
    val fpsRelOffset: Int = -1
)

data class GmString(
    val index: Int,
    val entryFileOffset: Int,
    val contentFileOffset: Int,
    val value: String,
    val originalByteLength: Int
)

data class TexturePage(
    val index: Int,
    val scaled: Int,
    val generatedMips: Int,
    val blobFileOffset: Int,
    val blobSize: Int,
    val width: Int,
    val height: Int,
    val format: String,
    val imageBytes: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TexturePage) return false
        return index == other.index && width == other.width && height == other.height &&
            format == other.format && imageBytes.contentEquals(other.imageBytes)
    }

    override fun hashCode(): Int {
        var result = index
        result = 31 * result + width
        result = 31 * result + height
        result = 31 * result + imageBytes.contentHashCode()
        return result
    }
}

data class TexturePageItem(
    val index: Int,
    val fileOffset: Int,
    val sourceX: Int,
    val sourceY: Int,
    val sourceWidth: Int,
    val sourceHeight: Int,
    val targetX: Int,
    val targetY: Int,
    val targetWidth: Int,
    val targetHeight: Int,
    val boundingWidth: Int,
    val boundingHeight: Int,
    val texturePageId: Int
)

data class GmSprite(
    val index: Int,
    val entryRelOffset: Int,
    val name: String,
    val width: Int,
    val height: Int,
    val marginLeft: Int,
    val marginRight: Int,
    val marginBottom: Int,
    val marginTop: Int,
    val transparent: Boolean,
    val smooth: Boolean,
    val preload: Boolean,
    val bboxMode: Int,
    val sepMasks: Int,
    val originX: Int,
    val originY: Int,
    val textureItemIndices: List<Int>,
    val isSpecialType: Boolean = false
)

data class GmBackground(
    val index: Int,
    val name: String,
    val transparent: Boolean,
    val smooth: Boolean,
    val preload: Boolean,
    val textureItemIndex: Int
)

data class GmSound(
    val index: Int,
    val entryRelOffset: Int,
    val name: String,
    val flags: Int,
    val fileType: String,
    val fileName: String,
    val effects: Int,
    val volume: Float,
    val pitch: Float,
    val groupId: Int,
    val audioId: Int
)

data class GmAudioBlob(
    val index: Int,
    val formatLabel: String,
    val audioBytes: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is GmAudioBlob) return false
        return index == other.index && formatLabel == other.formatLabel &&
            audioBytes.contentEquals(other.audioBytes)
    }

    override fun hashCode(): Int = 31 * index + audioBytes.contentHashCode()
}

data class GmFont(
    val index: Int,
    val name: String,
    val displayName: String,
    val emSize: Int,
    val bold: Boolean,
    val italic: Boolean,
    val rangeStart: Int,
    val rangeEnd: Int,
    val glyphCount: Int,
    val textureItemIndex: Int
)

data class GmObject(
    val index: Int,
    val entryRelOffset: Int,
    val name: String,
    val spriteId: Int,
    val visible: Boolean,
    val solid: Boolean,
    val depth: Int,
    val persistent: Boolean,
    val parentId: Int,
    val textureMaskId: Int,
    val usesPhysics: Boolean,
    val eventCounts: Map<String, Int>
)

data class GmRoomInstance(
    val x: Int,
    val y: Int,
    val objectId: Int,
    val instanceId: Int,
    val creationCodeId: Int,
    val scaleX: Float,
    val scaleY: Float,
    val color: Int,
    val rotation: Float
)

data class GmRoom(
    val index: Int,
    val entryRelOffset: Int,
    val name: String,
    val caption: String,
    val width: Int,
    val height: Int,
    val speed: Int,
    val persistent: Boolean,
    val backgroundColor: Int,
    val drawBackgroundColor: Boolean,
    val flags: Int,
    val instances: List<GmRoomInstance>,
    val tileCount: Int
)

data class GmScript(
    val index: Int,
    val name: String,
    val codeId: Int
)

data class GmCode(
    val index: Int,
    val name: String,
    val length: Int,
    val localsCount: Int,
    val argsCount: Int,
    val bytecodeFileOffset: Int,
    val bytecode: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is GmCode) return false
        return index == other.index && name == other.name && bytecode.contentEquals(other.bytecode)
    }

    override fun hashCode(): Int = 31 * name.hashCode() + bytecode.contentHashCode()
}

data class GmVariable(
    val index: Int,
    val name: String,
    val instanceType: Int,
    val varId: Int,
    val occurrences: Int
)

data class GmFunction(
    val index: Int,
    val name: String,
    val occurrences: Int
)

data class UndertaleData(
    val sourceFileName: String,
    val totalFileSize: Int,
    val isDemoSandbox: Boolean,
    val chunks: List<RawChunk>,
    val generalInfo: GeneralInfo?,
    val strings: List<GmString>,
    val textures: List<TexturePage>,
    val textureItems: List<TexturePageItem>,
    val sprites: List<GmSprite>,
    val backgrounds: List<GmBackground>,
    val sounds: List<GmSound>,
    val audioBlobs: List<GmAudioBlob>,
    val fonts: List<GmFont>,
    val objects: List<GmObject>,
    val rooms: List<GmRoom>,
    val scripts: List<GmScript>,
    val codeEntries: List<GmCode>,
    val variables: List<GmVariable>,
    val functions: List<GmFunction>,
    val parseWarnings: List<String> = emptyList(),
    val hasUnsavedChanges: Boolean = false,
    val modifiedStringIndices: Set<Int> = emptySet(),
    val replacedTextureIndices: Set<Int> = emptySet()
) {
    fun spriteName(spriteId: Int): String =
        sprites.getOrNull(spriteId)?.name ?: if (spriteId < 0) "<нет>" else "spr_$spriteId"

    fun objectName(objectId: Int): String =
        objects.getOrNull(objectId)?.name ?: if (objectId < 0) "<нет>" else "obj_$objectId"

    fun codeName(codeId: Int): String =
        codeEntries.getOrNull(codeId)?.name ?: if (codeId < 0) "<нет>" else "code_$codeId"
}
