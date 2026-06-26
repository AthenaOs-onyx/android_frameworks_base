/*
 * SPDX-FileCopyrightText: DerpFest AOSP
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.systemui.dagger

import com.axion.applocker.AxAppLockerHelper
import com.android.systemui.CoreStartable
import com.android.systemui.statusbar.policy.NetworkSpeedController
import dagger.Binds
import dagger.Module
import dagger.multibindings.ClassKey
import dagger.multibindings.IntoMap

/** DerpFest-specific [CoreStartable] bindings. */
@Module
abstract class ZeroStartableModule {
    @Binds
    @IntoMap
    @ClassKey(AxAppLockerHelper::class)
    abstract fun bindAxAppLockerHelper(impl: AxAppLockerHelper): CoreStartable

    @Binds
    @IntoMap
    @ClassKey(NetworkSpeedController::class)
    abstract fun bindNetworkSpeedController(impl: NetworkSpeedController): CoreStartable
}
