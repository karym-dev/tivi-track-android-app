package com.tivitrack.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey
    val id: Int = SINGLETON_ID,
    val name: String,
    val onboardingCompleted: Boolean
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}
