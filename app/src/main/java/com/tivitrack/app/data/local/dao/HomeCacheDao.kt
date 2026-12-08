package com.tivitrack.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.tivitrack.app.data.local.entity.HomeCacheEntity

@Dao
interface HomeCacheDao {
    @Query("SELECT * FROM home_cache WHERE id = 1 LIMIT 1")
    suspend fun getCacheOnce(): HomeCacheEntity?

    @Upsert
    suspend fun upsertCache(cache: HomeCacheEntity)
}
