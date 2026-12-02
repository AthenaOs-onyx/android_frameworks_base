/*
 * Copyright (C) 2025 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.systemui.qs.composefragment.ui

import com.android.compose.animation.scene.TransitionBuilder
import com.android.systemui.qs.composefragment.SceneKeys

fun TransitionBuilder.toEditMode() {
    // Overlapping fluid cross-fade so Edit Mode enters smoothly without a blank 50% gap.
    fractionRange(start = 0.20f) { fade(SceneKeys.EditMode.rootElementKey) }
    fractionRange(end = 0.55f) {
        fade(SceneKeys.QuickQuickSettings.rootElementKey)
        fade(SceneKeys.QuickSettings.rootElementKey)
    }
}
