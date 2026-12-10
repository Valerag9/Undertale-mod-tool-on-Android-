package com.example.modlib

/**
 * Built-in safe modding scripts inspired by UndertaleModTool's Community/Builtin Scripts.
 * Pure Kotlin execution — zero dynamic code loading.
 */
enum class BuiltinScriptId(
    val title: String,
    val subtitle: String,
    val badge: String,
    val needsFindReplace: Boolean = false,
    val needsFpsParam: Boolean = false
) {
    ENABLE_DEBUG_MODE(
        title = "Включить Debug Mode (GEN8)",
        subtitle = "Снимает флаг блокировки отладчика в GEN8 (как EnableDebug.csx)",
        badge = "GEN8"
    ),
    PATCH_FPS(
        title = "Патч FPS игры и комнат",
        subtitle = "Изменяет частоту кадров в GEN8 и синхронизирует скорость всех комнат ROOM",
        badge = "GEN8/ROOM",
        needsFpsParam = true
    ),
    FIND_REPLACE_STRINGS(
        title = "Поиск и замена в строках (STRG)",
        subtitle = "Массовая замена текста и диалогов по всей таблице строк",
        badge = "STRG",
        needsFindReplace = true
    ),
    CHUNK_AUDIT(
        title = "Аудит чанков FORM / IFF",
        subtitle = "Подробный отчёт о размерах, смещениях и целостности всех чанков файла",
        badge = "FORM"
    ),
    BYTECODE_SUMMARY(
        title = "Анализ байт-кода и символов",
        subtitle = "Статистика по CODE, SCPT, VARI и самым частым вызовам FUNC",
        badge = "CODE"
    ),
    EXPORT_STRINGS_DUMP(
        title = "Дамп всех строк (STRG)",
        subtitle = "Выводит таблицу строк и диалогов в консоль для копирования и перевода",
        badge = "STRG"
    ),
    UNLOCK_VISIBLE_OBJECTS(
        title = "Сделать скрытые объекты видимыми",
        subtitle = "Включает флаг visible=true для всех объектов со спрайтом в OBJT",
        badge = "OBJT"
    )
}

data class ScriptExecutionResult(
    val updatedData: UndertaleData,
    val logLines: List<String>,
    val modified: Boolean
)

object ModScriptRunner {

    fun run(
        scriptId: BuiltinScriptId,
        data: UndertaleData,
        findQuery: String = "",
        replaceText: String = "",
        targetFps: Int = 60
    ): ScriptExecutionResult = when (scriptId) {
        BuiltinScriptId.ENABLE_DEBUG_MODE -> {
            val info = data.generalInfo
            if (info == null) {
                ScriptExecutionResult(data, listOf("[Ошибка] Чанк GEN8 не найден в файле."), false)
            } else {
                val updated = data.copy(
                    generalInfo = info.copy(isDebuggerDisabled = false),
                    hasUnsavedChanges = true
                )
                ScriptExecutionResult(
                    updatedData = updated,
                    logLines = listOf(
                        "[OK] EnableDebugMode выполнен.",
                        "GEN8.isDebuggerDisabled: ${info.isDebuggerDisabled} -> false",
                        "Сохраните data.win для применения патча."
                    ),
                    modified = true
                )
            }
        }

        BuiltinScriptId.PATCH_FPS -> {
            val clamped = targetFps.coerceIn(15, 240)
            val newGen8 = data.generalInfo?.copy(fps = clamped.toFloat())
            val newRooms = data.rooms.map { it.copy(speed = clamped) }
            val updated = data.copy(
                generalInfo = newGen8,
                rooms = newRooms,
                hasUnsavedChanges = true
            )
            ScriptExecutionResult(
                updatedData = updated,
                logLines = listOf(
                    "[OK] Частота кадров обновлена до $clamped FPS.",
                    "Обновлено комнат ROOM: ${newRooms.size}."
                ),
                modified = true
            )
        }

        BuiltinScriptId.FIND_REPLACE_STRINGS -> {
            if (findQuery.isEmpty()) {
                ScriptExecutionResult(data, listOf("[Внимание] Введите текст для поиска."), false)
            } else {
                var hits = 0
                val changedIndices = data.modifiedStringIndices.toMutableSet()
                val newStrings = data.strings.map { s ->
                    if (s.value.contains(findQuery, ignoreCase = false)) {
                        hits++
                        changedIndices.add(s.index)
                        s.copy(value = s.value.replace(findQuery, replaceText))
                    } else {
                        s
                    }
                }
                if (hits == 0) {
                    ScriptExecutionResult(data, listOf("[Инфо] Совпадений для \"$findQuery\" в STRG не найдено."), false)
                } else {
                    val updated = data.copy(
                        strings = newStrings,
                        modifiedStringIndices = changedIndices,
                        hasUnsavedChanges = true
                    )
                    ScriptExecutionResult(
                        updatedData = updated,
                        logLines = listOf(
                            "[OK] Заменено строк в STRG: $hits.",
                            "Шаблон: \"$findQuery\" -> \"$replaceText\""
                        ),
                        modified = true
                    )
                }
            }
        }

        BuiltinScriptId.CHUNK_AUDIT -> {
            val lines = mutableListOf(
                "=== Аудит FORM (${data.sourceFileName}, ${formatByteSize(data.totalFileSize.toLong())}) ===",
                "Всего чанков: ${data.chunks.size}"
            )
            val total = data.totalFileSize.coerceAtLeast(1).toDouble()
            for (c in data.chunks) {
                val pct = (c.size / total) * 100.0
                lines.add(
                    String.format(
                        "  %-4s @ 0x%08X | %9s (%5.1f%%)",
                        c.name, c.fileOffset, formatByteSize(c.size.toLong()), pct
                    )
                )
            }
            if (data.parseWarnings.isNotEmpty()) {
                lines.add("Предупреждения парсера: ${data.parseWarnings.size}")
                data.parseWarnings.forEach { lines.add("  ! $it") }
            } else {
                lines.add("Целостность структуры: OK (0 ошибок).")
            }
            ScriptExecutionResult(data, lines, false)
        }

        BuiltinScriptId.BYTECODE_SUMMARY -> {
            val totalBytes = data.codeEntries.sumOf { it.bytecode.size }
            val topFuncs = data.functions.sortedByDescending { it.occurrences }.take(6)
            val lines = mutableListOf(
                "=== Сводка байт-кода (VM v${data.generalInfo?.bytecodeVersion ?: "?"}) ===",
                "CODE блоков: ${data.codeEntries.size} (${formatByteSize(totalBytes.toLong())})",
                "SCPT скриптов: ${data.scripts.size}",
                "VARI переменных: ${data.variables.size}",
                "FUNC функций: ${data.functions.size}"
            )
            if (topFuncs.isNotEmpty()) {
                lines.add("Топ вызываемых функций:")
                topFuncs.forEach { lines.add("  • ${it.name} (${it.occurrences} вызовов)") }
            }
            ScriptExecutionResult(data, lines, false)
        }

        BuiltinScriptId.EXPORT_STRINGS_DUMP -> {
            val preview = data.strings.take(40)
            val lines = mutableListOf(
                "=== Дамп STRG (показано ${preview.size} из ${data.strings.size}) ==="
            )
            for (s in preview) {
                lines.add(String.format("[%04d] %s", s.index, s.value.replace("\n", "\\n")))
            }
            if (data.strings.size > preview.size) {
                lines.add("... (+${data.strings.size - preview.size} строк)")
            }
            ScriptExecutionResult(data, lines, false)
        }

        BuiltinScriptId.UNLOCK_VISIBLE_OBJECTS -> {
            var count = 0
            val newObjs = data.objects.map { obj ->
                if (!obj.visible && obj.spriteId >= 0) {
                    count++
                    obj.copy(visible = true)
                } else {
                    obj
                }
            }
            if (count == 0) {
                ScriptExecutionResult(
                    data,
                    listOf("[Инфо] Все объекты со спрайтами уже видимы (0 изменений)."),
                    false
                )
            } else {
                ScriptExecutionResult(
                    updatedData = data.copy(objects = newObjs, hasUnsavedChanges = true),
                    logLines = listOf("[OK] Включена видимость для $count объектов в OBJT."),
                    modified = true
                )
            }
        }
    }
}
