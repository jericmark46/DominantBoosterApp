package com.gameboost.session

import com.gameboost.thermal.HeatReading
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Process-wide snapshot of the boost session, updated by [BoostService] and
 * observed by the UI. Persistent copy lives in [com.gameboost.data.Prefs].
 */
object SessionManager {

    data class State(
        val active: Boolean = false,
        val gamePackage: String? = null,
        val networkFocus: Boolean = false,
        val dndActive: Boolean = false,
        val vpnEstablished: Boolean = false,
        val startedAt: Long = 0L,
        val heat: HeatReading? = null,
        val notice: String? = null,
        val processLimitActive: Boolean = false,
        val processLimitLabel: String? = null,
        val developerOptionsSessionOn: Boolean = false,
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    fun update(transform: (State) -> State) {
        _state.update(transform)
    }

    fun reset() {
        _state.value = State()
    }
}
