package com.vkr.conferencing.business.statestore

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class CallStateStore {
    private val _state = MutableStateFlow<CallState>(CallState.Idle)
    val state: StateFlow<CallState> = _state

    fun transition(newState: CallState) {
        if (_state.value != newState) _state.value = newState
    }
}
