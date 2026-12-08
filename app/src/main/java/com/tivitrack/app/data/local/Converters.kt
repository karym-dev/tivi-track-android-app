package com.tivitrack.app.data.local

import androidx.room.TypeConverter
import com.tivitrack.app.domain.model.MediaType
import com.tivitrack.app.domain.model.WatchStatus

class Converters {
    @TypeConverter
    fun fromMediaType(value: MediaType): String = value.name

    @TypeConverter
    fun toMediaType(value: String): MediaType = MediaType.valueOf(value)

    @TypeConverter
    fun fromWatchStatus(value: WatchStatus): String = value.name

    @TypeConverter
    fun toWatchStatus(value: String): WatchStatus = WatchStatus.valueOf(value)
}
