package com.android.systemui.axdynamicbar.ui

import com.android.systemui.CoreStartable
import com.android.systemui.dagger.SysUISingleton
import javax.inject.Inject

@SysUISingleton
class ZeroDynamicBarManager
@Inject
constructor(
    private val viewModel: ZeroDynamicBarChipViewModel,
    private val expandedPanel: ZeroDynamicBarExpandedPanel,
) : CoreStartable {

    override fun start() {
        viewModel.interactor.init()
        expandedPanel.init()
    }
}

