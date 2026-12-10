package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.modlib.BuiltinScriptId
import com.example.modlib.ModScriptRunner
import com.example.modlib.SampleDataWinFactory
import com.example.modlib.TextureDecoder
import com.example.modlib.UndertaleData
import com.example.modlib.UndertaleIO
import com.example.modlib.formatByteSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class WorkbenchTab {
    OVERVIEW, ASSETS, CODE, SCRIPTS
}

enum class AssetCategory {
    SPRITES, TEXTURES, STRINGS, SOUNDS, OBJECTS, ROOMS, FONTS, BACKGROUNDS
}

enum class CodeSubTab {
    CODE, SCRIPTS, VARIABLES, FUNCTIONS
}

sealed interface InspectorTarget {
    data class ChunkHex(val chunkIndex: Int) : InspectorTarget
    data class Sprite(val spriteIndex: Int) : InspectorTarget
    data class Texture(val textureIndex: Int) : InspectorTarget
    data class StringItem(val stringIndex: Int) : InspectorTarget
    data class Sound(val soundIndex: Int) : InspectorTarget
    data class ObjectItem(val objectIndex: Int) : InspectorTarget
    data class Room(val roomIndex: Int) : InspectorTarget
    data class Font(val fontIndex: Int) : InspectorTarget
    data class Background(val bgIndex: Int) : InspectorTarget
    data class CodeBlock(val codeIndex: Int) : InspectorTarget
}

data class UnderModUiState(
    val data: UndertaleData? = null,
    val isLoading: Boolean = false,
    val loadingMessage: String = "",
    val selectedTab: WorkbenchTab = WorkbenchTab.OVERVIEW,
    val selectedAssetCategory: AssetCategory = AssetCategory.SPRITES,
    val selectedCodeSubTab: CodeSubTab = CodeSubTab.CODE,
    val assetSearchQuery: String = "",
    val codeSearchQuery: String = "",
    val inspectorTarget: InspectorTarget? = null,
    val consoleLogs: List<String> = emptyList(),
    val statusBanner: String? = null,
    val errorMessage: String? = null,
    // Pending export payloads for SAF CreateDocument callbacks
    val pendingPngExport: Pair<String, ByteArray>? = null,
    val pendingAudioExport: Pair<String, ByteArray>? = null,
    val pendingReplaceTextureIndex: Int? = null
)

class UnderModViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(UnderModUiState())
    val uiState: StateFlow<UnderModUiState> = _uiState.asStateFlow()

    val audioPlayer = AudioPreviewPlayer()

    private fun timestamp(): String =
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())

    fun loadDemoSandbox() {
        viewModelScope.launch {
            audioPlayer.stop()
            TextureDecoder.clear()
            _uiState.update {
                it.copy(
                    isLoading = true,
                    loadingMessage = "Сборка тестового FORM data.win…",
                    errorMessage = null
                )
            }
            val result = withContext(Dispatchers.Default) {
                runCatching {
                    val raw = SampleDataWinFactory.buildDemoDataWin()
                    UndertaleIO.read(raw, "undermod_demo.win", isDemo = true)
                }
            }
            result.onSuccess { parsed ->
                _uiState.update {
                    it.copy(
                        data = parsed,
                        isLoading = false,
                        selectedTab = WorkbenchTab.OVERVIEW,
                        inspectorTarget = null,
                        consoleLogs = listOf(
                            "[${timestamp()}] Загружен тестовый файл ${parsed.sourceFileName} (${formatByteSize(parsed.totalFileSize.toLong())}).",
                            "[${timestamp()}] Найдено чанков: ${parsed.chunks.size}, спрайтов: ${parsed.sprites.size}, строк: ${parsed.strings.size}, блоков CODE: ${parsed.codeEntries.size}."
                        ),
                        statusBanner = "Тестовый data.win готов к редактированию"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Ошибка создания демо-файла: ${err.message}"
                    )
                }
            }
        }
    }

    fun loadFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            audioPlayer.stop()
            TextureDecoder.clear()
            val fileName = resolveDisplayName(context, uri) ?: "data.win"
            _uiState.update {
                it.copy(
                    isLoading = true,
                    loadingMessage = "Чтение и разбор $fileName…",
                    errorMessage = null
                )
            }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("Не удалось открыть поток файла")
                    UndertaleIO.read(bytes, fileName, isDemo = false)
                }
            }
            result.onSuccess { parsed ->
                _uiState.update {
                    it.copy(
                        data = parsed,
                        isLoading = false,
                        selectedTab = WorkbenchTab.OVERVIEW,
                        inspectorTarget = null,
                        consoleLogs = listOf(
                            "[${timestamp()}] Открыт файл ${parsed.sourceFileName} (${formatByteSize(parsed.totalFileSize.toLong())}).",
                            "[${timestamp()}] Чанков: ${parsed.chunks.size} | SPRT: ${parsed.sprites.size} | TXTR: ${parsed.textures.size} | STRG: ${parsed.strings.size} | CODE: ${parsed.codeEntries.size}"
                        ),
                        statusBanner = "Открыт ${parsed.sourceFileName}"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = err.message ?: "Не удалось разобрать выбранный файл"
                    )
                }
            }
        }
    }

    fun saveDataWinToUri(context: Context, uri: Uri) {
        val current = _uiState.value.data ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, loadingMessage = "Сборка и сохранение data.win…") }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val outBytes = UndertaleIO.write(current)
                    context.contentResolver.openOutputStream(uri)?.use { os ->
                        os.write(outBytes)
                        os.flush()
                    } ?: error("Не удалось открыть файл для записи")
                    outBytes.size
                }
            }
            result.onSuccess { writtenBytes ->
                _uiState.update { st ->
                    st.copy(
                        data = st.data?.copy(
                            hasUnsavedChanges = false,
                            totalFileSize = writtenBytes
                        ),
                        isLoading = false,
                        statusBanner = "Сохранено (${formatByteSize(writtenBytes.toLong())})",
                        consoleLogs = st.consoleLogs + "[${timestamp()}] Файл успешно сохранён (${formatByteSize(writtenBytes.toLong())})."
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Ошибка сохранения: ${err.message}"
                    )
                }
            }
        }
    }

    fun closeProject() {
        audioPlayer.stop()
        TextureDecoder.clear()
        _uiState.value = UnderModUiState()
    }

    fun selectTab(tab: WorkbenchTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun selectAssetCategory(cat: AssetCategory) {
        _uiState.update { it.copy(selectedAssetCategory = cat, assetSearchQuery = "") }
    }

    fun selectCodeSubTab(subTab: CodeSubTab) {
        _uiState.update { it.copy(selectedCodeSubTab = subTab) }
    }

    fun updateAssetSearch(q: String) {
        _uiState.update { it.copy(assetSearchQuery = q) }
    }

    fun updateCodeSearch(q: String) {
        _uiState.update { it.copy(codeSearchQuery = q) }
    }

    fun openInspector(target: InspectorTarget) {
        _uiState.update { it.copy(inspectorTarget = target) }
    }

    fun closeInspector() {
        audioPlayer.stop()
        _uiState.update { it.copy(inspectorTarget = null) }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(statusBanner = null, errorMessage = null) }
    }

    // ---- Asset & Chunk Editors ----

    fun updateGeneralInfo(
        isDebuggerDisabled: Boolean,
        windowWidth: Int,
        windowHeight: Int,
        fps: Float
    ) {
        val current = _uiState.value.data ?: return
        val info = current.generalInfo ?: return
        val updated = info.copy(
            isDebuggerDisabled = isDebuggerDisabled,
            defaultWindowWidth = windowWidth.coerceIn(64, 7680),
            defaultWindowHeight = windowHeight.coerceIn(64, 4320),
            fps = fps.coerceIn(1f, 500f)
        )
        _uiState.update { st ->
            st.copy(
                data = current.copy(generalInfo = updated, hasUnsavedChanges = true),
                statusBanner = "Параметры GEN8 обновлены",
                consoleLogs = st.consoleLogs + "[${timestamp()}] Обновлён GEN8: ${updated.defaultWindowWidth}x${updated.defaultWindowHeight} @ ${updated.fps.toInt()} FPS, Debug=${!updated.isDebuggerDisabled}"
            )
        }
    }

    fun updateString(index: Int, newValue: String) {
        val current = _uiState.value.data ?: return
        val list = current.strings.map { if (it.index == index) it.copy(value = newValue) else it }
        _uiState.update { st ->
            st.copy(
                data = current.copy(
                    strings = list,
                    modifiedStringIndices = current.modifiedStringIndices + index,
                    hasUnsavedChanges = true
                ),
                statusBanner = "Строка #$index обновлена",
                consoleLogs = st.consoleLogs + "[${timestamp()}] Изменена строка STRG[$index]"
            )
        }
    }

    fun updateSprite(
        spriteIndex: Int,
        originX: Int,
        originY: Int,
        marginL: Int,
        marginR: Int,
        marginT: Int,
        marginB: Int
    ) {
        val current = _uiState.value.data ?: return
        val list = current.sprites.map { s ->
            if (s.index == spriteIndex) {
                s.copy(
                    originX = originX,
                    originY = originY,
                    marginLeft = marginL,
                    marginRight = marginR,
                    marginTop = marginT,
                    marginBottom = marginB
                )
            } else s
        }
        _uiState.update { st ->
            st.copy(
                data = current.copy(sprites = list, hasUnsavedChanges = true),
                statusBanner = "Спрайт #$spriteIndex обновлён"
            )
        }
    }

    fun updateSound(soundIndex: Int, volume: Float, pitch: Float) {
        val current = _uiState.value.data ?: return
        val list = current.sounds.map { s ->
            if (s.index == soundIndex) s.copy(volume = volume, pitch = pitch) else s
        }
        _uiState.update { st ->
            st.copy(
                data = current.copy(sounds = list, hasUnsavedChanges = true),
                statusBanner = "Звук #$soundIndex обновлён"
            )
        }
    }

    fun updateObject(
        objectIndex: Int,
        visible: Boolean,
        solid: Boolean,
        persistent: Boolean,
        depth: Int
    ) {
        val current = _uiState.value.data ?: return
        val list = current.objects.map { o ->
            if (o.index == objectIndex) {
                o.copy(visible = visible, solid = solid, persistent = persistent, depth = depth)
            } else o
        }
        _uiState.update { st ->
            st.copy(
                data = current.copy(objects = list, hasUnsavedChanges = true),
                statusBanner = "Объект #$objectIndex обновлён"
            )
        }
    }

    fun updateRoom(
        roomIndex: Int,
        width: Int,
        height: Int,
        speed: Int,
        persistent: Boolean,
        bgColor: Int
    ) {
        val current = _uiState.value.data ?: return
        val list = current.rooms.map { r ->
            if (r.index == roomIndex) {
                r.copy(
                    width = width.coerceIn(64, 32768),
                    height = height.coerceIn(64, 32768),
                    speed = speed.coerceIn(1, 500),
                    persistent = persistent,
                    backgroundColor = bgColor
                )
            } else r
        }
        _uiState.update { st ->
            st.copy(
                data = current.copy(rooms = list, hasUnsavedChanges = true),
                statusBanner = "Комната #$roomIndex обновлена"
            )
        }
    }

    fun prepareTextureReplacement(textureIndex: Int) {
        _uiState.update { it.copy(pendingReplaceTextureIndex = textureIndex) }
    }

    fun replaceTextureFromUri(context: Context, uri: Uri) {
        val texIdx = _uiState.value.pendingReplaceTextureIndex ?: return
        val current = _uiState.value.data ?: return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("Не удалось прочитать изображение")
                    val bmp = BitmapFactory.decodeByteArray(raw, 0, raw.size)
                        ?: error("Формат изображения не поддерживается")
                    val baos = ByteArrayOutputStream()
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
                    val pngBytes = baos.toByteArray()
                    val w = bmp.width
                    val h = bmp.height
                    bmp.recycle()
                    Triple(pngBytes, w, h)
                }
            }
            result.onSuccess { (pngBytes, w, h) ->
                TextureDecoder.clear()
                val newTextures = current.textures.map { t ->
                    if (t.index == texIdx) {
                        t.copy(
                            imageBytes = pngBytes,
                            width = w,
                            height = h,
                            format = "PNG"
                        )
                    } else t
                }
                _uiState.update { st ->
                    st.copy(
                        data = current.copy(
                            textures = newTextures,
                            replacedTextureIndices = current.replacedTextureIndices + texIdx,
                            hasUnsavedChanges = true
                        ),
                        pendingReplaceTextureIndex = null,
                        statusBanner = "Текстура #$texIdx заменена (${w}x${h} PNG)",
                        consoleLogs = st.consoleLogs + "[${timestamp()}] Заменена текстура TXTR[$texIdx] (${w}x${h}, ${formatByteSize(pngBytes.size.toLong())})"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        pendingReplaceTextureIndex = null,
                        errorMessage = "Ошибка замены текстуры: ${err.message}"
                    )
                }
            }
        }
    }

    fun stagePngExport(suggestedName: String, pngBytes: ByteArray) {
        _uiState.update { it.copy(pendingPngExport = suggestedName to pngBytes) }
    }

    fun completePngExport(context: Context, uri: Uri) {
        val payload = _uiState.value.pendingPngExport ?: return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(payload.second) }
                        ?: error("Не удалось записать PNG")
                }
            }
            _uiState.update { st ->
                if (res.isSuccess) {
                    st.copy(
                        pendingPngExport = null,
                        statusBanner = "PNG экспортирован: ${payload.first}"
                    )
                } else {
                    st.copy(
                        pendingPngExport = null,
                        errorMessage = "Ошибка экспорта PNG: ${res.exceptionOrNull()?.message}"
                    )
                }
            }
        }
    }

    fun stageAudioExport(suggestedName: String, audioBytes: ByteArray) {
        _uiState.update { it.copy(pendingAudioExport = suggestedName to audioBytes) }
    }

    fun completeAudioExport(context: Context, uri: Uri) {
        val payload = _uiState.value.pendingAudioExport ?: return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(payload.second) }
                        ?: error("Не удалось записать аудио")
                }
            }
            _uiState.update { st ->
                if (res.isSuccess) {
                    st.copy(
                        pendingAudioExport = null,
                        statusBanner = "Аудио экспортировано: ${payload.first}"
                    )
                } else {
                    st.copy(
                        pendingAudioExport = null,
                        errorMessage = "Ошибка экспорта аудио: ${res.exceptionOrNull()?.message}"
                    )
                }
            }
        }
    }

    fun runBuiltinScript(
        scriptId: BuiltinScriptId,
        findQuery: String = "",
        replaceText: String = "",
        targetFps: Int = 60
    ) {
        val current = _uiState.value.data ?: return
        val res = ModScriptRunner.run(scriptId, current, findQuery, replaceText, targetFps)
        val ts = timestamp()
        _uiState.update { st ->
            st.copy(
                data = res.updatedData,
                consoleLogs = st.consoleLogs + "[$ts] > ${scriptId.title}" + res.logLines,
                statusBanner = if (res.modified) "Скрипт применил изменения" else "Скрипт завершён"
            )
        }
    }

    fun clearConsole() {
        _uiState.update { it.copy(consoleLogs = emptyList()) }
    }

    fun toggleAudioPlayback(context: Context, audioId: Int) {
        val blob = _uiState.value.data?.audioBlobs?.getOrNull(audioId) ?: return
        val res = audioPlayer.togglePlay(context, audioId, blob.audioBytes, blob.formatLabel)
        if (res.isFailure) {
            _uiState.update {
                it.copy(errorMessage = "Не удалось воспроизвести аудио (${blob.formatLabel})")
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        audioPlayer.stop()
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        } catch (_: Exception) {
            uri.lastPathSegment
        }
    }
}
