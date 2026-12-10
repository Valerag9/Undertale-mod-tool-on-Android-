package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.modlib.TextureDecoder
import com.example.modlib.UndertaleData
import com.example.modlib.formatByteSize
import com.example.ui.AssetCategory
import com.example.ui.InspectorTarget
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
fun AssetsExplorerScreen(
    data: UndertaleData,
    selectedCategory: AssetCategory,
    searchQuery: String,
    onSelectCategory: (AssetCategory) -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenInspector: (InspectorTarget) -> Unit
) {
    val q = searchQuery.trim().lowercase()

    Column(modifier = Modifier.fillMaxSize()) {
        // Category Chips Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AssetCategory.entries.forEach { cat ->
                val count = categoryCount(data, cat)
                val selected = cat == selectedCategory
                FilterChip(
                    selected = selected,
                    onClick = { onSelectCategory(cat) },
                    modifier = Modifier.testTag("asset_cat_${cat.name.lowercase()}"),
                    label = {
                        Text("${categoryLabel(cat)} ($count)")
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SoulCrimson.copy(alpha = 0.22f),
                        selectedLabelColor = SoulCrimson
                    )
                )
            }
        }

        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text(stringResource(R.string.search_assets_placeholder)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Filled.Close, contentDescription = "Очистить поиск")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("asset_search_input")
        )

        Spacer(Modifier.height(10.dp))

        // Filtered Category List
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (selectedCategory) {
                AssetCategory.SPRITES -> {
                    val itemsList = data.sprites.filter { q.isEmpty() || it.name.lowercase().contains(q) }
                    if (itemsList.isEmpty()) item { EmptyCategoryCard() }
                    items(itemsList, key = { it.index }) { spr ->
                        val previewBmp = remember(spr.index, data.replacedTextureIndices) {
                            spr.textureItemIndices.firstOrNull()
                                ?.let { data.textureItems.getOrNull(it) }
                                ?.let { TextureDecoder.decodeTextureItem(it, data) }
                        }
                        AssetRowCard(
                            tag = "sprite_card_${spr.index}",
                            title = spr.name,
                            subtitle = "${spr.width}×${spr.height} • Кадров: ${spr.textureItemIndices.size} • Origin (${spr.originX}, ${spr.originY})",
                            badge = "#${spr.index}",
                            badgeColor = ChunkViolet,
                            leading = {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(ObsidianSurface),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (previewBmp != null) {
                                        Image(
                                            bitmap = previewBmp.asImageBitmap(),
                                            contentDescription = spr.name,
                                            filterQuality = FilterQuality.None,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(4.dp)
                                        )
                                    } else {
                                        Icon(Icons.Filled.GridView, contentDescription = null, tint = ChunkViolet)
                                    }
                                }
                            },
                            onClick = { onOpenInspector(InspectorTarget.Sprite(spr.index)) }
                        )
                    }
                }

                AssetCategory.TEXTURES -> {
                    val itemsList = data.textures.filter {
                        q.isEmpty() || "txtr_${it.index}".contains(q) || it.format.lowercase().contains(q)
                    }
                    if (itemsList.isEmpty()) item { EmptyCategoryCard() }
                    items(itemsList, key = { it.index }) { tex ->
                        val bmp = remember(tex.index, tex.imageBytes.size, data.replacedTextureIndices) {
                            TextureDecoder.decodeTexturePage(tex)
                        }
                        AssetRowCard(
                            tag = "texture_card_${tex.index}",
                            title = "Texture Page #${tex.index}",
                            subtitle = "${tex.width}×${tex.height} • ${tex.format} • ${formatByteSize(tex.blobSize.toLong())}",
                            badge = tex.format,
                            badgeColor = BytecodeCyan,
                            leading = {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(ObsidianSurface),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "TXTR ${tex.index}",
                                            filterQuality = FilterQuality.Low,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(Icons.Filled.Image, contentDescription = null, tint = BytecodeCyan)
                                    }
                                }
                            },
                            onClick = { onOpenInspector(InspectorTarget.Texture(tex.index)) }
                        )
                    }
                }

                AssetCategory.STRINGS -> {
                    val itemsList = data.strings.filter {
                        q.isEmpty() || it.value.lowercase().contains(q) || it.index.toString() == q
                    }.take(400)
                    if (itemsList.isEmpty()) item { EmptyCategoryCard() }
                    items(itemsList, key = { it.index }) { str ->
                        val edited = str.index in data.modifiedStringIndices
                        AssetRowCard(
                            tag = "string_card_${str.index}",
                            title = str.value.replace("\n", " ↵ ").ifEmpty { "<пустая строка>" },
                            subtitle = String.format("STRG[%d] @ 0x%06X • %d симв.", str.index, str.contentFileOffset, str.value.length),
                            badge = if (edited) "ИЗМ" else "#${str.index}",
                            badgeColor = if (edited) SoulCrimson else SaveGold,
                            leading = {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(SaveGold.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.TextFields, contentDescription = null, tint = SaveGold)
                                }
                            },
                            onClick = { onOpenInspector(InspectorTarget.StringItem(str.index)) }
                        )
                    }
                }

                AssetCategory.SOUNDS -> {
                    val itemsList = data.sounds.filter {
                        q.isEmpty() || it.name.lowercase().contains(q) || it.fileName.lowercase().contains(q)
                    }
                    if (itemsList.isEmpty()) item { EmptyCategoryCard() }
                    items(itemsList, key = { it.index }) { snd ->
                        val blob = data.audioBlobs.getOrNull(snd.audioId)
                        val fmt = blob?.formatLabel ?: snd.fileType.ifBlank { "EXT" }
                        AssetRowCard(
                            tag = "sound_card_${snd.index}",
                            title = snd.name,
                            subtitle = "Громк.: ${(snd.volume * 100).toInt()}% • Pitch: ${String.format("%.2f", snd.pitch)} • ${if (blob != null) formatByteSize(blob.audioBytes.size.toLong()) else "Внешний"}",
                            badge = fmt,
                            badgeColor = TerminalMint,
                            leading = {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(TerminalMint.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = TerminalMint)
                                }
                            },
                            onClick = { onOpenInspector(InspectorTarget.Sound(snd.index)) }
                        )
                    }
                }

                AssetCategory.OBJECTS -> {
                    val itemsList = data.objects.filter { q.isEmpty() || it.name.lowercase().contains(q) }
                    if (itemsList.isEmpty()) item { EmptyCategoryCard() }
                    items(itemsList, key = { it.index }) { obj ->
                        AssetRowCard(
                            tag = "object_card_${obj.index}",
                            title = obj.name,
                            subtitle = "Спрайт: ${data.spriteName(obj.spriteId)} • Depth: ${obj.depth} • ${if (obj.visible) "Видим" else "Скрыт"}",
                            badge = "#${obj.index}",
                            badgeColor = SoulCrimson,
                            leading = {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(SoulCrimson.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.SmartToy, contentDescription = null, tint = SoulCrimson)
                                }
                            },
                            onClick = { onOpenInspector(InspectorTarget.ObjectItem(obj.index)) }
                        )
                    }
                }

                AssetCategory.ROOMS -> {
                    val itemsList = data.rooms.filter {
                        q.isEmpty() || it.name.lowercase().contains(q) || it.caption.lowercase().contains(q)
                    }
                    if (itemsList.isEmpty()) item { EmptyCategoryCard() }
                    items(itemsList, key = { it.index }) { rm ->
                        AssetRowCard(
                            tag = "room_card_${rm.index}",
                            title = rm.name,
                            subtitle = "${rm.width}×${rm.height} • ${rm.speed} FPS • Объектов: ${rm.instances.size}",
                            badge = "#${rm.index}",
                            badgeColor = BytecodeCyan,
                            leading = {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(BytecodeCyan.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.Map, contentDescription = null, tint = BytecodeCyan)
                                }
                            },
                            onClick = { onOpenInspector(InspectorTarget.Room(rm.index)) }
                        )
                    }
                }

                AssetCategory.FONTS -> {
                    val itemsList = data.fonts.filter {
                        q.isEmpty() || it.name.lowercase().contains(q) || it.displayName.lowercase().contains(q)
                    }
                    if (itemsList.isEmpty()) item { EmptyCategoryCard() }
                    items(itemsList, key = { it.index }) { fnt ->
                        AssetRowCard(
                            tag = "font_card_${fnt.index}",
                            title = fnt.name,
                            subtitle = "${fnt.displayName} • ${fnt.emSize}px • Глифов: ${fnt.glyphCount}",
                            badge = "${fnt.emSize}pt",
                            badgeColor = SaveGold,
                            leading = {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(SaveGold.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.FontDownload, contentDescription = null, tint = SaveGold)
                                }
                            },
                            onClick = { onOpenInspector(InspectorTarget.Font(fnt.index)) }
                        )
                    }
                }

                AssetCategory.BACKGROUNDS -> {
                    val itemsList = data.backgrounds.filter { q.isEmpty() || it.name.lowercase().contains(q) }
                    if (itemsList.isEmpty()) item { EmptyCategoryCard() }
                    items(itemsList, key = { it.index }) { bg ->
                        AssetRowCard(
                            tag = "bg_card_${bg.index}",
                            title = bg.name,
                            subtitle = "TPAG #${bg.textureItemIndex} • Preload: ${if (bg.preload) "Да" else "Нет"}",
                            badge = "#${bg.index}",
                            badgeColor = ChunkViolet,
                            leading = {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(ChunkViolet.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.Landscape, contentDescription = null, tint = ChunkViolet)
                                }
                            },
                            onClick = { onOpenInspector(InspectorTarget.Background(bg.index)) }
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun AssetRowCard(
    tag: String,
    title: String,
    subtitle: String,
    badge: String,
    badgeColor: Color,
    leading: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(14.dp),
        color = ObsidianSurfaceElevated,
        border = BorderStroke(1.dp, ObsidianOutline.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            leading()
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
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
                color = badgeColor.copy(alpha = 0.16f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = MonoFontFamily,
                    color = badgeColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyCategoryCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = ObsidianSurfaceElevated,
        border = BorderStroke(1.dp, ObsidianOutline.copy(alpha = 0.6f))
    ) {
        Text(
            text = stringResource(R.string.empty_category),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(24.dp)
        )
    }
}

private fun categoryCount(data: UndertaleData, cat: AssetCategory): Int = when (cat) {
    AssetCategory.SPRITES -> data.sprites.size
    AssetCategory.TEXTURES -> data.textures.size
    AssetCategory.STRINGS -> data.strings.size
    AssetCategory.SOUNDS -> data.sounds.size
    AssetCategory.OBJECTS -> data.objects.size
    AssetCategory.ROOMS -> data.rooms.size
    AssetCategory.FONTS -> data.fonts.size
    AssetCategory.BACKGROUNDS -> data.backgrounds.size
}

@Composable
private fun categoryLabel(cat: AssetCategory): String = when (cat) {
    AssetCategory.SPRITES -> stringResource(R.string.cat_sprites)
    AssetCategory.TEXTURES -> stringResource(R.string.cat_textures)
    AssetCategory.STRINGS -> stringResource(R.string.cat_strings)
    AssetCategory.SOUNDS -> stringResource(R.string.cat_sounds)
    AssetCategory.OBJECTS -> stringResource(R.string.cat_objects)
    AssetCategory.ROOMS -> stringResource(R.string.cat_rooms)
    AssetCategory.FONTS -> stringResource(R.string.cat_fonts)
    AssetCategory.BACKGROUNDS -> stringResource(R.string.cat_backgrounds)
}
