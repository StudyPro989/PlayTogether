package com.example.data.local

import com.example.data.model.ControllerModel
import com.example.data.model.ProfileLayoutType
import com.example.data.model.StickTopology
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class ControllerRepository(private val dao: ControllerProfileDao) {

    private val seedMutex = Mutex()

    val allProfiles: Flow<List<ProfileWithElements>> = dao.observeAllProfiles()
    val activeProfile: Flow<ProfileWithElements?> = dao.observeActiveProfile()

    suspend fun ensureSeeded() {
        seedMutex.withLock {
            if (dao.getProfileCount() == 0) {
                val dualId = dao.insertProfile(DefaultProfilePresets.defaultDualStickProfile())
                dao.insertElements(DefaultProfilePresets.dualStickConsoleElements(dualId))

                val compactId = dao.insertProfile(DefaultProfilePresets.defaultCompactProfile())
                dao.insertElements(DefaultProfilePresets.compactDpadElements(compactId))
            }
        }
    }

    suspend fun setActiveProfile(profileId: Long) {
        dao.setActiveProfile(profileId)
    }

    suspend fun applyControllerModelPreset(
        model: ControllerModel,
        profiles: List<ProfileWithElements>
    ) {
        val active = profiles.firstOrNull { it.profile.isActive }
        if (active != null && active.profile.layoutType == ProfileLayoutType.CUSTOM.name) {
            // Preserve user's custom dragged positions when switching console model skins
            return
        }

        val targetLayout = if (model.topology == StickTopology.CLASSIC_DPAD) {
            ProfileLayoutType.COMPACT_DPAD.name
        } else {
            ProfileLayoutType.DUAL_STICK_CONSOLE.name
        }
        val target = profiles.firstOrNull { it.profile.layoutType == targetLayout }
            ?: profiles.firstOrNull()
            ?: return

        val updatedProfile = target.profile.copy(
            buttonColorHex = model.accentHex,
            showRightStick = model.topology != StickTopology.CLASSIC_DPAD,
            updatedAt = System.currentTimeMillis()
        )
        val newElements = DefaultProfilePresets.elementsForModel(model, target.profile.id)
        dao.saveProfileWithElements(updatedProfile, newElements)
        dao.setActiveProfile(target.profile.id)
    }

    suspend fun saveProfile(
        profile: ControllerProfileEntity,
        elements: List<ControlElementEntity>
    ): Long {
        return dao.saveProfileWithElements(
            profile.copy(updatedAt = System.currentTimeMillis()),
            elements
        )
    }

    suspend fun createCustomProfileFrom(
        name: String,
        source: ProfileWithElements
    ): Long {
        val newProfile = source.profile.copy(
            id = 0,
            name = name.trim().ifBlank { "Custom Profile" },
            layoutType = "CUSTOM",
            isDefault = false,
            isActive = true,
            updatedAt = System.currentTimeMillis()
        )
        dao.clearAllActiveFlags()
        return dao.saveProfileWithElements(newProfile, source.elements)
    }

    suspend fun restoreDefaultLayout(
        profile: ControllerProfileEntity,
        model: ControllerModel = ControllerModel.PLAYTOGETHER_NEON
    ) {
        val defaults = if (profile.layoutType == ProfileLayoutType.COMPACT_DPAD.name) {
            DefaultProfilePresets.compactDpadElements(profile.id)
        } else {
            DefaultProfilePresets.elementsForModel(model, profile.id)
        }
        val resetProfile = if (profile.layoutType == ProfileLayoutType.COMPACT_DPAD.name) {
            DefaultProfilePresets.defaultCompactProfile().copy(
                id = profile.id,
                name = profile.name,
                buttonColorHex = if (model.topology == StickTopology.CLASSIC_DPAD) model.accentHex else DefaultProfilePresets.defaultCompactProfile().buttonColorHex,
                isDefault = profile.isDefault,
                isActive = profile.isActive,
                updatedAt = System.currentTimeMillis()
            )
        } else {
            DefaultProfilePresets.defaultDualStickProfile().copy(
                id = profile.id,
                name = profile.name,
                buttonColorHex = model.accentHex,
                isDefault = profile.isDefault,
                isActive = profile.isActive,
                updatedAt = System.currentTimeMillis()
            )
        }
        dao.saveProfileWithElements(resetProfile, defaults)
    }

    suspend fun deleteCustomProfile(profileId: Long) {
        dao.deleteCustomProfile(profileId)
    }
}
