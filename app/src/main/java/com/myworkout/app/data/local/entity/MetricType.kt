package com.myworkout.app.data.local.entity

import kotlinx.serialization.Serializable

@Serializable
enum class MetricType(val labelIt: String, val shortLabelIt: String) {
    WEIGHT_REPS("Peso + Rip", "kg × rip"),
    BODYWEIGHT_REPS("Corpo libero + Rip", "CL × rip"),
    TIME_ISOMETRIC("Tempo / Isometria", "sec"),
    SINGLE_VARIABLE("Serie singola / Variabile", "var"),
}
