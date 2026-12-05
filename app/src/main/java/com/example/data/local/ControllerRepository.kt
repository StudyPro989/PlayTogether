package com.example.data.local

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

    suspend fun restoreDefaultLayout(profile: ControllerProfileEntity) {
        val defaults = if (profile.layoutType == "COMPACT_DPAD") {
            DefaultProfilePresets.compactDpadElements(profile.id)
        } else {
            DefaultProfilePresets.dualStickConsoleElements(profile.id)
        }
        val resetProfile = if (profile.layoutType == "COMPACT_DPAD") {
            DefaultProfilePresets.defaultCompactProfile().copy(
                id = profile.id,
                name = profile.name,
                isDefault = profile.isDefault,
                isActive = profile.isActive,
                updatedAt = System.currentTimeMillis()
            )
        } else {
            DefaultProfilePresets.defaultDualStickProfile().copy(
                id = profile.id,
                name = profile.name,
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
