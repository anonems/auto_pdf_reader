package com.anonems.autopdfreader

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Canal d'événements léger permettant de transmettre les impulsions
 * de la molette du volant captées par MainActivity vers l'écran de lecture.
 */
object ScrollEventBus {
    private val _scrollEvents = MutableSharedFlow<Float>(extraBufferCapacity = 64)
    val scrollEvents = _scrollEvents.asSharedFlow()

    fun emitScroll(deltaPixels: Float) {
        _scrollEvents.tryEmit(deltaPixels)
    }
}
