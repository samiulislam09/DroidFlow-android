package org.droidflow.feature.connection

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import org.droidflow.core.platform.ConnectionManager
import org.droidflow.core.platform.DeviceInfoRepository

@HiltViewModel
class DeviceViewModel @Inject constructor(repository: DeviceInfoRepository, val connections: ConnectionManager) : ViewModel() {
    val device = repository.observe().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        null,
    )
}
