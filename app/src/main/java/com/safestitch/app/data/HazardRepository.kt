package com.safestitch.app.data

import androidx.room.withTransaction
import com.safestitch.app.data.db.HazardEventEntity
import com.safestitch.app.data.db.HazardReportEntity
import com.safestitch.app.data.db.SafeStitchDatabase
import com.safestitch.app.data.db.UserEntity
import com.safestitch.app.domain.HazardCategory
import com.safestitch.app.domain.HazardStatus
import com.safestitch.app.domain.Priority
import kotlinx.coroutines.flow.Flow

/**
 * Hazard reports: anyone signed in reports a danger (photo, what, where, how urgent). Each report starts a history
 * in hazard_events (who, what, when). Admins and inspectors see every report; everyone else sees their own.
 */
class HazardRepository(
    private val database: SafeStitchDatabase,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val hazards = database.hazardDao()

    fun observeAll(): Flow<List<HazardReportEntity>> = hazards.observeAll()
    fun observe(id: Long): Flow<HazardReportEntity?> = hazards.observe(id)
    fun observeEvents(id: Long): Flow<List<HazardEventEntity>> = hazards.observeEvents(id)
    suspend fun get(id: Long): HazardReportEntity? = hazards.get(id)
    suspend fun events(id: Long): List<HazardEventEntity> = hazards.events(id)

    /**
     * Anyone signed in may report. With [anonymous] the report stores neither the name nor the account, so nobody
     * can see who sent it (and it does not appear in the reporter's "My reports").
     */
    suspend fun report(
        user: UserEntity,
        category: HazardCategory,
        description: String,
        urgency: Priority,
        photoFileName: String?,
        checkpointId: Long?,
        areaId: Long?,
        locationText: String,
        anonymous: Boolean,
    ): Long {
        if (!user.active) throw NotAllowedException("This account is deactivated.")
        require(checkpointId != null || areaId != null || locationText.isNotBlank()) {
            "Say where it is: choose the equipment or the floor and area, or describe the spot."
        }
        require(photoFileName != null || description.isNotBlank()) { "Add a photo or describe what you saw." }
        val now = clock()
        val name = if (anonymous) ANONYMOUS else user.displayName
        val reporterId = if (anonymous) null else user.id
        return database.withTransaction {
            val id = hazards.insert(
                HazardReportEntity(
                    category = category,
                    description = description.trim(),
                    urgency = urgency,
                    photoFileName = photoFileName,
                    checkpointId = checkpointId,
                    areaId = areaId,
                    locationText = locationText.trim(),
                    reporterUserId = reporterId,
                    reporterName = name,
                    reportedAt = now,
                    updatedAt = now,
                ),
            )
            hazards.insertEvent(HazardEventEntity(hazardId = id, fromStatus = null, toStatus = HazardStatus.REPORTED, byName = name, byUserId = reporterId, at = now, note = category.label))
            id
        }
    }

    companion object {
        const val ANONYMOUS = "Anonymous"
    }
}
