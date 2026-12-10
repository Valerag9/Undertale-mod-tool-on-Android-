package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DataArray
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.modlib.UndertaleData
import com.example.ui.CodeSubTab
import com.example.ui.InspectorTarget
import com.example.ui.theme.BytecodeCyan
import com.example.ui.theme.ChunkViolet
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.SaveGold
import com.example.ui.theme.TerminalMint

@Composable
fun CodeExplorerScreen(
    data: UndertaleData,
    selectedSubTab: CodeSubTab,
    searchQuery: String,
    onSelectSubTab: (CodeSubTab) -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenCode: (Int) -> Unit
) {
    val q = searchQuery.trim().lowercase()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CodeSubTab.entries.forEach { tab ->
                val count = when (tab) {
                    CodeSubTab.CODE -> data.codeEntries.size
                    CodeSubTab.SCRIPTS -> data.scripts.size
                    CodeSubTab.VARIABLES -> data.variables.size
                    CodeSubTab.FUNCTIONS -> data.functions.size
                }
                val label = when (tab) {
                    CodeSubTab.CODE -> stringResource(R.string.tab_code_entries)
                    CodeSubTab.SCRIPTS -> stringResource(R.string.tab_scripts_scpt)
                    CodeSubTab.VARIABLES -> stringResource(R.string.tab_variables_vari)
                    CodeSubTab.FUNCTIONS -> stringResource(R.string.tab_functions_func)
                }
                FilterChip(
                    selected = tab == selectedSubTab,
                    onClick = { onSelectSubTab(tab) },
                    modifier = Modifier.testTag("code_subtab_${tab.name.lowercase()}"),
                    label = { Text("$label ($count)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = BytecodeCyan.copy(alpha = 0.2f),
                        selectedLabelColor = BytecodeCyan
                    )
                )
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Поиск кода, скриптов, переменных…") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Filled.Close, contentDescription = "Очистить")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("code_search_input")
        )

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (selectedSubTab) {
                CodeSubTab.CODE -> {
                    val list = data.codeEntries.filter { q.isEmpty() || it.name.lowercase().contains(q) }.take(400)
                    if (list.isEmpty()) {
                        item { EmptyCodeNotice("Блоки байт-кода CODE не найдены (возможно, игра скомпилирована в YYC).") }
                    }
                    items(list, key = { it.index }) { entry ->
                        SymbolCard(
                            tag = "code_card_${entry.index}",
                            title = entry.name,
                            subtitle = "${entry.length} байт • Locals: ${entry.localsCount} • Args: ${entry.argsCount}",
                            badge = "GML",
                            accent = BytecodeCyan,
                            icon = { Icon(Icons.Filled.Code, contentDescription = null, tint = BytecodeCyan) },
                            onClick = { onOpenCode(entry.index) }
                        )
                    }
                }

                CodeSubTab.SCRIPTS -> {
                    val list = data.scripts.filter { q.isEmpty() || it.name.lowercase().contains(q) }.take(400)
                    if (list.isEmpty()) {
                        item { EmptyCodeNotice("Скрипты SCPT не найдены.") }
                    }
                    items(list, key = { it.index }) { scpt ->
                        SymbolCard(
                            tag = "scpt_card_${scpt.index}",
                            title = scpt.name,
                            subtitle = "Связан с CODE #${scpt.codeId} (${data.codeName(scpt.codeId)})",
                            badge = "SCPT",
                            accent = ChunkViolet,
                            icon = { Icon(Icons.Filled.Description, contentDescription = null, tint = ChunkViolet) },
                            onClick = {
                                if (scpt.codeId in data.codeEntries.indices) {
                                    onOpenCode(scpt.codeId)
                                }
                            }
                        )
                    }
                }

                CodeSubTab.VARIABLES -> {
                    val list = data.variables.filter { q.isEmpty() || it.name.lowercase().contains(q) }.take(400)
                    if (list.isEmpty()) {
                        item { EmptyCodeNotice("Переменные VARI не найдены.") }
                    }
                    items(list, key = { it.index }) { v ->
                        val scope = when (v.instanceType) {
                            -5 -> "global"
                            -7 -> "local"
                            -6 -> "builtin"
                            -1 -> "self"
                            else -> "inst(${v.instanceType})"
                        }
                        SymbolCard(
                            tag = "vari_card_${v.index}",
                            title = v.name,
                            subtitle = "Область: $scope • VarID: ${v.varId} • Упоминаний: ${v.occurrences}",
                            badge = scope,
                            accent = SaveGold,
                            icon = { Icon(Icons.Filled.DataArray, contentDescription = null, tint = SaveGold) },
                            onClick = null
                        )
                    }
                }

                CodeSubTab.FUNCTIONS -> {
                    val list = data.functions.filter { q.isEmpty() || it.name.lowercase().contains(q) }.take(400)
                    if (list.isEmpty()) {
                        item { EmptyCodeNotice("Функции FUNC не найдены.") }
                    }
                    items(list, key = { it.index }) { fn ->
                        SymbolCard(
                            tag = "func_card_${fn.index}",
                            title = "${fn.name}()",
                            subtitle = "Индекс #${fn.index} • Вызовов в байт-коде: ${fn.occurrences}",
                            badge = "${fn.occurrences}×",
                            accent = TerminalMint,
                            icon = { Icon(Icons.Filled.Functions, contentDescription = null, tint = TerminalMint) },
                            onClick = null
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun SymbolCard(
    tag: String,
    title: String,
    subtitle: String,
    badge: String,
    accent: Color,
    icon: @Composable () -> Unit,
    onClick: (() -> Unit)?
) {
    val mod = if (onClick != null) {
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    } else {
        Modifier
            .fillMaxWidth()
            .testTag(tag)
    }
    Surface(
        modifier = mod,
        shape = RoundedCornerShape(14.dp),
        color = ObsidianSurfaceElevated,
        border = BorderStroke(1.dp, ObsidianOutline.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                icon()
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontFamily = MonoFontFamily,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                color = accent.copy(alpha = 0.16f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = MonoFontFamily,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyCodeNotice(message: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = ObsidianSurfaceElevated,
        border = BorderStroke(1.dp, ObsidianOutline.copy(alpha = 0.6f))
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(20.dp)
        )
    }
}
