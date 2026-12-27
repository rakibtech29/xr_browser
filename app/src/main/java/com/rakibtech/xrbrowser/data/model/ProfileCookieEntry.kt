package com.rakibtech.xrbrowser.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "profile_cookies",
    foreignKeys = [
        ForeignKey(
            entity = BrowserProfile::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["profileId", "originUrl"], unique = true)],
)
data class ProfileCookieEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val profileId: Long,
    val originUrl: String,
    val cookieHeader: String,
    val updatedAt: Long = System.currentTimeMillis(),
)
