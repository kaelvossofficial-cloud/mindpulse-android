package com.mindpulse.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.mindpulse.app.domain.model.DetoxWindow

@Entity(tableName = "detox_windows")
data class DetoxWindowEntity(
    @PrimaryKey val id: String,
    val title: String,
    val startMinutes: Int,
    val endMinutes: Int,
    val enabled: Boolean
) {
    fun toDomain(): DetoxWindow = DetoxWindow(
        id = id,
        title = title,
        startMinutes = startMinutes,
        endMinutes = endMinutes,
        enabled = enabled
    )
}
