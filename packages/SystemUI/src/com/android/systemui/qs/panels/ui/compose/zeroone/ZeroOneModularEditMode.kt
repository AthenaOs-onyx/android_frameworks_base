/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.systemui.qs.panels.ui.compose.zeroone

import android.provider.Settings
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.android.systemui.qs.panels.ui.compose.EditMode
import com.android.systemui.qs.panels.ui.viewmodel.EditModeViewModel
import com.android.systemui.res.R

@Composable
fun ZeroOneModularEditMode(
    preset: ZeroOneQsPreset,
    viewModel: EditModeViewModel,
    modifier: Modifier = Modifier,
) {
    val spec = rememberZeroOneCcStyleSpec(preset)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ModuleChip(R.string.zeroone_qs_module_media, ZEROONE_QS_CC_SHOW_MEDIA_KEY, true)
            ModuleChip(R.string.zeroone_qs_module_sliders, ZEROONE_QS_CC_SHOW_SLIDERS_KEY, true)
            ModuleChip(
                R.string.zeroone_qs_module_ringer, ZEROONE_QS_CC_SHOW_RINGER_KEY,
                spec.defaultRingerModule,
            )
            if (!spec.isNothingLayout) {
                ModuleChip(
                    R.string.zeroone_qs_module_wide_tiles, ZEROONE_QS_CC_SHOW_WIDE_ROW_KEY,
                    spec.defaultSecondaryWideRow,
                )
                ModuleChip(
                    R.string.zeroone_qs_module_connected_devices, ZEROONE_QS_CC_SHOW_SMARTHUB_KEY,
                    spec.showHyperOsSmartHub,
                )
            }
        }
        EditMode(viewModel)
    }
}

@Composable
private fun ModuleChip(label: Int, key: String, defaultEnabled: Boolean) {
    val resolver = LocalContext.current.contentResolver
    val enabled = rememberZeroOneCcModuleEnabled(key, defaultEnabled)
    FilterChip(
        selected = enabled,
        onClick = { Settings.Secure.putInt(resolver, key, if (enabled) 0 else 1) },
        label = { Text(stringResource(label)) },
    )
}
