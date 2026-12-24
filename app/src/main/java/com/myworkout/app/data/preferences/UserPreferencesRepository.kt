package com.myworkout.app.data.preferences

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Zero-dependency SharedPreferences wrapper for the single app preference (weightStepKg).
 */
class UserPreferencesRepository(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _weightStepKg = MutableStateFlow(readWeightStep())
    val weightStepKg: StateFlow<Double> = _weightStepKg.asStateFlow()

    fun setWeightStepKg(step: Double) {
        val safe = step.coerceAtLeast(0.25)
        prefs.edit().putLong(KEY_WEIGHT_STEP_BITS, safe.toRawBits()).apply()
        _weightStepKg.value = safe
    }

    private fun readWeightStep(): Double {
        if (!prefs.contains(KEY_WEIGHT_STEP_BITS)) return DEFAULT_WEIGHT_STEP_KG
        return Double.fromBits(prefs.getLong(KEY_WEIGHT_STEP_BITS, DEFAULT_WEIGHT_STEP_KG.toRawBits()))
            .takeIf { it > 0.0 && it.isFinite() }
            ?: DEFAULT_WEIGHT_STEP_KG
    }

    companion object {
        private const val PREFS_NAME = "myworkout_prefs"
        private const val KEY_WEIGHT_STEP_BITS = "weight_step_kg_bits"
        const val DEFAULT_WEIGHT_STEP_KG = 2.5
    }
}
