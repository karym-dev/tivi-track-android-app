package com.tivitrack.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "home_cache")
data class HomeCacheEntity(
    @PrimaryKey
    val id: Int = SINGLETON_ID,
    val payloadJson: String,
    val lastDailySyncMillis: Long,
    val lastWeeklySyncMillis: Long
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}
