package com.lector.epubcomics.core.reader.epub

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class VolumeKeyAction {
    NEXT_PAGE,
    PREVIOUS_PAGE
}

@Singleton
class VolumeKeyDispatcher @Inject constructor() {
    @Volatile
    var interceptVolumeKeys: Boolean = false

    private val _events = MutableSharedFlow<VolumeKeyAction>(extraBufferCapacity = 4)
    val events: SharedFlow<VolumeKeyAction> = _events.asSharedFlow()

    fun emit(action: VolumeKeyAction) {
        _events.tryEmit(action)
    }
}
