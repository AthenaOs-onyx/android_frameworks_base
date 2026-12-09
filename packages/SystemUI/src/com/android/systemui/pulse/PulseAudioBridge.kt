/*
 * Copyright (C) 2026 Lunaris AOSP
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
package com.android.systemui.pulse

import android.content.Context
import com.android.systemui.dagger.SysUISingleton
import javax.inject.Inject

/**
 * Audio capture and renderer shared by every media player that shows Pulse behind its artwork
 * (Settings.Secure.PULSE_SHOW_ON_MEDIA_PLAYER). Capture runs while at least one player holds it
 * through [acquire]/[release].
 */
@SysUISingleton
class PulseAudioBridge @Inject constructor(
    private val context: Context,
    private val settingsRepository: PulseSettingsRepository,
) {
    var pulseEnabled: Boolean = isMediaPulseEnabled()
        private set

    private var activeClientCount = 0
    private val pulseEnabledListeners = mutableSetOf<Runnable>()

    val renderer: PulseRenderer by lazy { PulseRenderer(context, settingsRepository) }

    private val engine: PulseEngine by lazy {
        PulseEngine(context, settingsRepository) { heights ->
            renderer.updateHeights(heights)
        }
    }

    private val dataListener = object : PulseAudioDataProcessor.DataListener {
        override fun onDataUpdate(data: PulseData) {
            when (audioProcessor.captureMode) {
                PulseAudioDataProcessor.CaptureMode.FFT ->
                    data.fftBytes?.let { engine.processFFT(it) }
                PulseAudioDataProcessor.CaptureMode.WAVEFORM ->
                    data.waveformBytes?.let { engine.processWaveform(it) }
            }
        }
    }

    private val audioProcessor: PulseAudioDataProcessor by lazy {
        PulseAudioDataProcessor(context).apply {
            captureMode = settingsRepository.getCaptureMode()
            setDataListener(dataListener)
        }
    }

    private val settingsChangedListener: () -> Unit = {
        audioProcessor.captureMode = settingsRepository.getCaptureMode()
        val newEnabled = isMediaPulseEnabled()
        if (newEnabled != pulseEnabled) {
            pulseEnabled = newEnabled
            updateCaptureState()
            pulseEnabledListeners.toList().forEach { it.run() }
        }
    }

    init {
        settingsRepository.addOnSettingsChangedListener(settingsChangedListener)
    }

    private fun isMediaPulseEnabled(): Boolean =
        settingsRepository.isPulseEnabled() && settingsRepository.isPulseMediaEnabled()

    fun addOnPulseEnabledChangedListener(listener: Runnable) {
        pulseEnabledListeners.add(listener)
    }

    fun removeOnPulseEnabledChangedListener(listener: Runnable) {
        pulseEnabledListeners.remove(listener)
    }

    fun acquire() {
        activeClientCount++
        updateCaptureState()
    }

    fun release() {
        activeClientCount = (activeClientCount - 1).coerceAtLeast(0)
        updateCaptureState()
    }

    private fun updateCaptureState() {
        if (activeClientCount > 0 && pulseEnabled) {
            if (!audioProcessor.isCapturing()) audioProcessor.startCapture()
        } else if (audioProcessor.isCapturing()) {
            audioProcessor.stopCapture()
        }
    }

    fun onMediaColorsChanged(color: Int) {
        renderer.onMediaColorsChanged(color)
    }
}
