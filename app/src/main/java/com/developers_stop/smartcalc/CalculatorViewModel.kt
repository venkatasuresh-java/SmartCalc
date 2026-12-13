package com.developers_stop.smartcalc

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.developers_stop.smartcalc.data.HistoryStore
import com.developers_stop.smartcalc.engine.CalcState
import com.developers_stop.smartcalc.engine.CalculatorCore
import com.developers_stop.smartcalc.engine.HistoryItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class CalculatorViewModel(app: Application) : AndroidViewModel(app) {
    private val store = HistoryStore(app)

    private val _state = MutableStateFlow(CalcState())
    val state: StateFlow<CalcState> = _state.asStateFlow()

    private val _history = MutableStateFlow(store.load())
    val history: StateFlow<List<HistoryItem>> = _history.asStateFlow()

    private val _scientific = MutableStateFlow(false)
    val scientific: StateFlow<Boolean> = _scientific.asStateFlow()

    fun onKey(key: String) {
        val result = CalculatorCore.press(_state.value, key)
        _state.value = result.state
        result.history?.let { item ->
            val updated = (listOf(item) + _history.value).take(MAX_HISTORY)
            _history.value = updated
            store.save(updated)
        }
    }

    fun toggleScientific() { _scientific.value = !_scientific.value }

    fun toggleAngleUnit() {
        _state.value = CalculatorCore.withDegrees(_state.value, !_state.value.degrees)
    }

    fun loadExpression(expression: String) {
        _state.value = CalculatorCore.fromExpression(_state.value, expression)
    }

    /** Reuses a history expression in the angle mode it was originally calculated in. */
    fun loadHistoryItem(item: HistoryItem) {
        // A trig expression needs the DEG/RAD toggle visible, so open Scientific mode for it.
        if (item.usesAngles) _scientific.value = true
        _state.value = CalculatorCore.fromExpression(_state.value, item.expression, item.degrees)
    }

    fun clearHistory() {
        _history.value = emptyList()
        store.save(emptyList())
    }

    private companion object {
        const val MAX_HISTORY = 100
    }
}
