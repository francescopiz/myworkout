package com.myworkout.app.data.local

import androidx.room.TypeConverter
import com.myworkout.app.data.local.entity.MetricType

class Converters {
    @TypeConverter
    fun fromMetricType(value: MetricType): String = value.name

    @TypeConverter
    fun toMetricType(value: String): MetricType =
        runCatching { MetricType.valueOf(value) }.getOrDefault(MetricType.WEIGHT_REPS)
}
