/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.panels.ui.compose.zeroone

import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.systemui.common.ui.compose.Icon as SysUiComposeIcon
import com.android.systemui.qs.panels.ui.viewmodel.EditModeViewModel
import com.android.systemui.qs.panels.ui.viewmodel.EditTileViewModel
import com.android.systemui.qs.pipeline.domain.interactor.CurrentTilesInteractor.Companion.POSITION_AT_END
import com.android.systemui.res.R

/**
 * Modular Control Center Editor (OxygenOS 16 / HyperOS style).
 *
 * Allows users to:
 * 1. Add / remove modular Bento cards (Media player, Brightness & Volume sliders, 3-way Ringer
 *    mode pill, 2-wide quick tile row, and Smart Hub strip) with live `(-)` badges and dashed `[+]`
 *    placeholder slots.
 * 2. Remove active tiles via top-left `(-)` badges, tap an active tile to swap/reorder positions,
 *    and add available tiles from the bottom `"Tap a tile to add."` sheet.
 */
@Composable
fun ZeroOneModularEditMode(
    preset: ZeroOneQsPreset,
    viewModel: EditModeViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val cr = context.contentResolver
    val view = LocalView.current
    val spec = rememberZeroOneCcStyleSpec(preset)
    val allTiles by viewModel.tiles.collectAsStateWithLifecycle(emptyList())
    val currentTiles = remember(allTiles) { allTiles.filter { it.isCurrent } }
    val availableTiles = remember(allTiles) { allTiles.filter { !it.isCurrent } }

    var showAddTray by remember { mutableStateOf(true) }
    var selectedSpecForSwap by remember { mutableStateOf<EditTileViewModel?>(null) }

    val showMedia = rememberZeroOneCcModuleEnabled(ZEROONE_QS_CC_SHOW_MEDIA_KEY, true)
    val showSliders = rememberZeroOneCcModuleEnabled(ZEROONE_QS_CC_SHOW_SLIDERS_KEY, true)
    val showRinger =
        rememberZeroOneCcModuleEnabled(ZEROONE_QS_CC_SHOW_RINGER_KEY, spec.defaultRingerModule)
    val showWideRow =
        rememberZeroOneCcModuleEnabled(ZEROONE_QS_CC_SHOW_WIDE_ROW_KEY, spec.defaultSecondaryWideRow)
    val showSmartHub =
        rememberZeroOneCcModuleEnabled(ZEROONE_QS_CC_SHOW_SMARTHUB_KEY, spec.showHyperOsSmartHub)

    fun setModule(key: String, enabled: Boolean) {
        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
        Settings.Secure.putInt(cr, key, if (enabled) 1 else 0)
    }

    fun onTileTappedForReorder(tile: EditTileViewModel) {
        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
        val first = selectedSpecForSwap
        if (first == null) {
            selectedSpecForSwap = tile
            return
        }
        if (first.tileSpec == tile.tileSpec) {
            selectedSpecForSwap = null
            return
        }
        val specs = currentTiles.map { it.tileSpec }.toMutableList()
        val idxA = specs.indexOf(first.tileSpec)
        val idxB = specs.indexOf(tile.tileSpec)
        if (idxA >= 0 && idxB >= 0) {
            specs[idxA] = tile.tileSpec
            specs[idxB] = first.tileSpec
            viewModel.setTiles(specs)
        }
        selectedSpecForSwap = null
    }

    PredictiveBackHandler { progress ->
        progress.collect {}
        viewModel.stopEditing()
    }
    DisposableEffect(Unit) { onDispose { viewModel.stopEditing() } }

    val cardBg = Color(0x661C1F26)
    val pillBg = Color(0x78252932)

    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Top Bar: [+] drawer toggle on left, [Done] pill on right (OxygenOS 16 style)
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier.size(width = 48.dp, height = 36.dp)
                        .clip(CircleShape)
                        .background(if (showAddTray) Color.White.copy(alpha = 0.28f) else pillBg)
                        .clickable {
                            view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                            showAddTray = !showAddTray
                        }
                        .semantics {
                            contentDescription = "Add modules or tiles"
                            role = Role.Button
                        },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }

            if (selectedSpecForSwap != null) {
                BasicText(
                    text = "Tap another tile to swap",
                    style =
                        TextStyle(
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                )
            }

            Box(
                modifier =
                    Modifier.height(36.dp)
                        .clip(CircleShape)
                        .background(pillBg)
                        .clickable {
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            viewModel.stopEditing()
                        }
                        .padding(horizontal = 18.dp)
                        .semantics { role = Role.Button },
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = "Done",
                    style =
                        TextStyle(
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                )
            }
        }

        // 2. Modular Bento Editor Container (dashed rounded frame)
        val heroTiles = currentTiles.take(2)
        val wideRowTiles = if (showWideRow) currentTiles.drop(2).take(2) else emptyList()
        val gridTiles =
            currentTiles.drop(2 + if (showWideRow) wideRowTiles.size else 0)

        Column(
            modifier =
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color.White.copy(alpha = 0.06f))
                    .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(28.dp))
                    .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Top 2 Hero Pills
            if (heroTiles.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    heroTiles.forEach { tile ->
                        val isSelected = selectedSpecForSwap?.tileSpec == tile.tileSpec
                        ModularRemovableFrame(
                            canRemove = tile.isRemovable,
                            onRemove = {
                                view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                                viewModel.removeTile(tile.tileSpec)
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Row(
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .height(58.dp)
                                        .clip(RoundedCornerShape(29.dp))
                                        .background(cardBg)
                                        .border(
                                            width = if (isSelected) 2.dp else 0.75.dp,
                                            color =
                                                if (isSelected) Color.White
                                                else Color.White.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(29.dp),
                                        )
                                        .clickable { onTileTappedForReorder(tile) }
                                        .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier =
                                        Modifier.size(36.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    SysUiComposeIcon(
                                        icon = tile.icon,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                BasicText(
                                    text = tile.label.text,
                                    style =
                                        TextStyle(
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                    if (heroTiles.size == 1) Spacer(Modifier.weight(1f))
                }
            }

            // Bento Row: Media Card (left) + Brightness & Volume Sliders (right)
            Row(
                modifier = Modifier.fillMaxWidth().height(126.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (showMedia) {
                    ModularRemovableFrame(
                        canRemove = true,
                        onRemove = { setModule(ZEROONE_QS_CC_SHOW_MEDIA_KEY, false) },
                        modifier = Modifier.weight(1f).fillMaxSize(),
                    ) {
                        Column(
                            modifier =
                                Modifier.fillMaxSize()
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(cardBg)
                                    .padding(12.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier =
                                        Modifier.size(30.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color.White.copy(alpha = 0.12f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_volume_media),
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.75f),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Icon(
                                    painter = painterResource(R.drawable.ic_media_home_devices),
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.65f),
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            BasicText(
                                text = "Media player",
                                style =
                                    TextStyle(
                                        color = Color.White.copy(alpha = 0.80f),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                    ),
                            )
                        }
                    }
                } else {
                    ModularDashedAddSlot(
                        label = "Media",
                        onClick = { setModule(ZEROONE_QS_CC_SHOW_MEDIA_KEY, true) },
                        modifier = Modifier.weight(1f).fillMaxSize(),
                    )
                }

                if (showSliders) {
                    ModularRemovableFrame(
                        canRemove = true,
                        onRemove = { setModule(ZEROONE_QS_CC_SHOW_SLIDERS_KEY, false) },
                        modifier = Modifier.weight(1f).fillMaxSize(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            MiniPreviewVerticalSlider(
                                fillFraction = 0.48f,
                                iconRes = R.drawable.ic_brightness_full,
                                iconTint = Color(0xFFF5A623),
                                modifier = Modifier.weight(1f).fillMaxSize(),
                            )
                            MiniPreviewVerticalSlider(
                                fillFraction = 0.36f,
                                iconRes = R.drawable.ic_volume_media,
                                iconTint = Color(0xFF2979FF),
                                modifier = Modifier.weight(1f).fillMaxSize(),
                            )
                        }
                    }
                } else {
                    ModularDashedAddSlot(
                        label = "Sliders",
                        onClick = { setModule(ZEROONE_QS_CC_SHOW_SLIDERS_KEY, true) },
                        modifier = Modifier.weight(1f).fillMaxSize(),
                    )
                }
            }

            // Optional Row 3 Modular Slots: 3-Way Ringer Pill / 2-Wide Quick Pills / Smart Hub
            Row(
                modifier = Modifier.fillMaxWidth().height(54.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (showRinger) {
                    ModularRemovableFrame(
                        canRemove = true,
                        onRemove = { setModule(ZEROONE_QS_CC_SHOW_RINGER_KEY, false) },
                        modifier = Modifier.weight(1f).fillMaxSize(),
                    ) {
                        Row(
                            modifier =
                                Modifier.fillMaxSize()
                                    .clip(RoundedCornerShape(27.dp))
                                    .background(cardBg)
                                    .padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_volume_ringer),
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.size(16.dp),
                            )
                            Box(
                                modifier =
                                    Modifier.size(34.dp).clip(CircleShape).background(Color.White),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_volume_ringer_vibrate),
                                    contentDescription = null,
                                    tint = Color(0xFFEF4444),
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Icon(
                                painter = painterResource(R.drawable.ic_volume_ringer_mute),
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                } else {
                    ModularDashedAddSlot(
                        label = "Ringer pill",
                        onClick = { setModule(ZEROONE_QS_CC_SHOW_RINGER_KEY, true) },
                        modifier = Modifier.weight(1f).fillMaxSize(),
                    )
                }

                if (showWideRow) {
                    ModularRemovableFrame(
                        canRemove = true,
                        onRemove = { setModule(ZEROONE_QS_CC_SHOW_WIDE_ROW_KEY, false) },
                        modifier = Modifier.weight(1f).fillMaxSize(),
                    ) {
                        Box(
                            modifier =
                                Modifier.fillMaxSize()
                                    .clip(RoundedCornerShape(27.dp))
                                    .background(cardBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            BasicText(
                                text = "2-Wide Pills",
                                style =
                                    TextStyle(
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                            )
                        }
                    }
                } else {
                    ModularDashedAddSlot(
                        label = "2-Wide row",
                        onClick = { setModule(ZEROONE_QS_CC_SHOW_WIDE_ROW_KEY, true) },
                        modifier = Modifier.weight(1f).fillMaxSize(),
                    )
                }
            }

            if (showSmartHub) {
                ModularRemovableFrame(
                    canRemove = true,
                    onRemove = { setModule(ZEROONE_QS_CC_SHOW_SMARTHUB_KEY, false) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier =
                            Modifier.fillMaxWidth()
                                .height(46.dp)
                                .clip(RoundedCornerShape(23.dp))
                                .background(cardBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        BasicText(
                            text = "Connected Devices • Smart Hub",
                            style =
                                TextStyle(
                                    color = Color.White.copy(alpha = 0.88f),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                        )
                    }
                }
            }
        }

        // 3. Active Tile Grid (4-column circular tiles with top-left `(-)` removal badge)
        val tileRows = remember(gridTiles) { gridTiles.chunked(4) }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            tileRows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    row.forEach { tile ->
                        val isSelected = selectedSpecForSwap?.tileSpec == tile.tileSpec
                        Column(
                            modifier = Modifier.width(68.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            ModularRemovableFrame(
                                canRemove = tile.isRemovable,
                                onRemove = {
                                    view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                                    viewModel.removeTile(tile.tileSpec)
                                },
                            ) {
                                Box(
                                    modifier =
                                        Modifier.size(56.dp)
                                            .clip(CircleShape)
                                            .background(cardBg)
                                            .border(
                                                width = if (isSelected) 2.dp else 0.75.dp,
                                                color =
                                                    if (isSelected) Color.White
                                                    else Color.White.copy(alpha = 0.14f),
                                                shape = CircleShape,
                                            )
                                            .clickable { onTileTappedForReorder(tile) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    SysUiComposeIcon(
                                        icon = tile.icon,
                                        tint = Color.White,
                                        modifier = Modifier.size(23.dp),
                                    )
                                }
                            }
                            BasicText(
                                text = tile.label.text,
                                style =
                                    TextStyle(
                                        color = Color.White.copy(alpha = 0.88f),
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        textAlign = TextAlign.Center,
                                        lineHeight = 12.5.sp,
                                    ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    repeat(4 - row.size) { Spacer(Modifier.width(68.dp)) }
                }
            }
        }

        // 4. Bottom "Tap a tile to add." Tray (OxygenOS 16 Image 4 style)
        if (showAddTray) {
            Column(
                modifier =
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(Color(0x9614161C))
                        .border(0.75.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(28.dp))
                        .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BasicText(
                    text = "Tap a tile or module to add",
                    style =
                        TextStyle(
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                        ),
                    modifier = Modifier.fillMaxWidth(),
                )

                // Quick module toggles strip
                val hiddenModules = buildList {
                    if (!showMedia) add(Triple("Media player", ZEROONE_QS_CC_SHOW_MEDIA_KEY, R.drawable.ic_volume_media))
                    if (!showSliders) add(Triple("Brightness & Vol", ZEROONE_QS_CC_SHOW_SLIDERS_KEY, R.drawable.ic_brightness_full))
                    if (!showRinger) add(Triple("3-Way Ringer", ZEROONE_QS_CC_SHOW_RINGER_KEY, R.drawable.ic_volume_ringer_vibrate))
                    if (!showWideRow) add(Triple("2-Wide Row", ZEROONE_QS_CC_SHOW_WIDE_ROW_KEY, R.drawable.ic_add))
                    if (!showSmartHub) add(Triple("Smart Hub", ZEROONE_QS_CC_SHOW_SMARTHUB_KEY, R.drawable.ic_media_home_devices))
                }
                if (hiddenModules.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        hiddenModules.forEach { (label, key, iconRes) ->
                            Row(
                                modifier =
                                    Modifier.height(38.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.14f))
                                        .clickable { setModule(key, true) }
                                        .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    painter = painterResource(iconRes),
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp),
                                )
                                BasicText(
                                    text = "+ $label",
                                    style =
                                        TextStyle(
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                        ),
                                )
                            }
                        }
                    }
                }

                // Available Tiles Grid (4 cols)
                if (availableTiles.isNotEmpty()) {
                    val availRows = remember(availableTiles) { availableTiles.chunked(4) }
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        availRows.forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                row.forEach { tile ->
                                    Column(
                                        modifier =
                                            Modifier.width(66.dp)
                                                .clickable {
                                                    view.performHapticFeedback(
                                                        HapticFeedbackConstants.CONTEXT_CLICK
                                                    )
                                                    viewModel.addTile(tile.tileSpec, POSITION_AT_END)
                                                },
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Box(
                                            modifier =
                                                Modifier.size(50.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.White.copy(alpha = 0.12f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            SysUiComposeIcon(
                                                icon = tile.icon,
                                                tint = Color.White.copy(alpha = 0.90f),
                                                modifier = Modifier.size(21.dp),
                                            )
                                        }
                                        BasicText(
                                            text = tile.label.text,
                                            style =
                                                TextStyle(
                                                    color = Color.White.copy(alpha = 0.78f),
                                                    fontSize = 10.sp,
                                                    textAlign = TextAlign.Center,
                                                    lineHeight = 12.sp,
                                                ),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                                repeat(4 - row.size) { Spacer(Modifier.width(66.dp)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModularRemovableFrame(
    canRemove: Boolean,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier) {
        content()
        if (canRemove) {
            Box(
                modifier =
                    Modifier.align(Alignment.TopStart)
                        .offset(x = (-3).dp, y = (-3).dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFF3F4F6))
                        .clickable(onClick = onRemove)
                        .semantics {
                            contentDescription = "Remove"
                            role = Role.Button
                        },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Remove,
                    contentDescription = null,
                    tint = Color(0xFF141517),
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}

@Composable
private fun ModularDashedAddSlot(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
) {
    Box(
        modifier =
            modifier
                .clip(RoundedCornerShape(cornerRadius))
                .background(Color.White.copy(alpha = 0.05f))
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = cornerRadius.toPx()
            drawRoundRect(
                color = Color.White.copy(alpha = 0.28f),
                cornerRadius = CornerRadius(r, r),
                style =
                    Stroke(
                        width = 1.25.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f),
                    ),
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.72f),
                modifier = Modifier.size(16.dp),
            )
            BasicText(
                text = label,
                style =
                    TextStyle(
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                    ),
            )
        }
    }
}

@Composable
private fun MiniPreviewVerticalSlider(
    fillFraction: Float,
    iconRes: Int,
    iconTint: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.clip(RoundedCornerShape(24.dp)).background(Color(0x661C1F26)),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier =
                Modifier.fillMaxWidth()
                    .fillMaxHeight(fillFraction)
                    .background(Color(0xEBFFFFFF))
        )
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.padding(bottom = 10.dp).size(18.dp),
        )
    }
}
