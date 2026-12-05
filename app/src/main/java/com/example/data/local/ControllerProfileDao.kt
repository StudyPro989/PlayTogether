package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ControllerProfileDao {

    @Transaction
    @Query("SELECT * FROM controller_profiles ORDER BY isDefault DESC, updatedAt DESC")
    fun observeAllProfiles(): Flow<List<ProfileWithElements>>

    @Transaction
    @Query("SELECT * FROM controller_profiles WHERE isActive = 1 LIMIT 1")
    fun observeActiveProfile(): Flow<ProfileWithElements?>

    @Query("SELECT COUNT(*) FROM controller_profiles")
    suspend fun getProfileCount(): Int

    @Transaction
    @Query("SELECT * FROM controller_profiles WHERE id = :profileId LIMIT 1")
    suspend fun getProfileById(profileId: Long): ProfileWithElements?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfile(profile: ControllerProfileEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertElements(elements: List<ControlElementEntity>)

    @Update
    suspend fun updateProfile(profile: ControllerProfileEntity)

    @Update
    suspend fun updateElement(element: ControlElementEntity)

    @Query("DELETE FROM control_elements WHERE profileId = :profileId")
    suspend fun deleteElementsForProfile(profileId: Long)

    @Query("DELETE FROM controller_profiles WHERE id = :profileId AND isDefault = 0")
    suspend fun deleteCustomProfile(profileId: Long)

    @Query("UPDATE controller_profiles SET isActive = 0")
    suspend fun clearAllActiveFlags()

    @Query("UPDATE controller_profiles SET isActive = 1 WHERE id = :profileId")
    suspend fun markProfileActive(profileId: Long)

    @Transaction
    suspend fun setActiveProfile(profileId: Long) {
        clearAllActiveFlags()
        markProfileActive(profileId)
    }

    @Transaction
    suspend fun saveProfileWithElements(
        profile: ControllerProfileEntity,
        elements: List<ControlElementEntity>
    ): Long {
        val id = if (profile.id == 0L) {
            insertProfile(profile)
        } else {
            updateProfile(profile)
            profile.id
        }
        deleteElementsForProfile(id)
        insertElements(elements.map { it.copy(id = 0, profileId = id) })
        return id
    }
}
