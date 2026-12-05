package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "controller_profiles")
data class ControllerProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val layoutType: String,
    val isDefault: Boolean = false,
    val isActive: Boolean = false,
    val buttonColorHex: Long = 0xFF2979FFL,
    val buttonOpacity: Float = 0.88f,
    val joystickSizeDp: Float = 148f,
    val joystickSensitivity: Float = 1.0f,
    val deadZonePercent: Int = 12,
    val showRightStick: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "control_elements",
    foreignKeys = [
        ForeignKey(
            entity = ControllerProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["profileId"])]
)
data class ControlElementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val controlType: String,
    val offsetXFraction: Float,
    val offsetYFraction: Float,
    val scale: Float = 1.0f,
    val visible: Boolean = true
)

data class ProfileWithElements(
    @Embedded val profile: ControllerProfileEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "profileId"
    )
    val elements: List<ControlElementEntity>
)
