package com.safestitch.app.data

import androidx.room.withTransaction
import com.safestitch.app.data.db.AreaPath
import com.safestitch.app.data.db.CheckpointEntity
import com.safestitch.app.data.db.ChecklistItemEntity
import com.safestitch.app.data.db.InspectionEntity
import com.safestitch.app.data.db.InspectionWithDetails
import com.safestitch.app.data.db.PhotoEntity
import com.safestitch.app.data.db.SafeStitchDatabase
import com.safestitch.app.data.db.UserEntity
import com.safestitch.app.domain.CheckpointType
import com.safestitch.app.domain.ItemResult
import com.safestitch.app.domain.QrPayload
import com.safestitch.app.domain.UserRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.Locale

class DuplicateCheckpointCodeException(code: String) :
    Exception("Equipment with code $code already exists.")

/** The signed-in person's role does not allow this; [message] says why, in words for the screen. */
class NotAllowedException(message: String) : Exception(message)

/** Why [role] may not inspect equipment of [type] (shown to the person who tried). */
fun inspectRefusal(role: UserRole, type: CheckpointType): String = when (role) {
    UserRole.EMPLOYEE -> "Garment employees don't run inspections. Report a hazard with a photo from the Home screen instead."
    UserRole.SECURITY -> "Security officers inspect fire safety equipment only (fire extinguishers, alarms, exits, emergency lights, fire water). " +
        "${type.label} needs an inspector."
    else -> "Your account may not inspect ${type.label.lowercase(Locale.ROOT)}."
}

data class SubmitResult(val alreadySubmitted: Boolean)

/** Equipment, inspections and their photos. Everything is stored on the device. */
class InspectionRepository(
    private val database: SafeStitchDatabase,
    private val photoStorage: PhotoStorage,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val checkpoints = database.checkpointDao()
    private val inspections = database.inspectionDao()
    private val questions = database.templateQuestionDao()
    private val locations = database.locationDao()

    // --- inspections ------------------------------------------------------------------------------

    fun observeInspections(): Flow<List<InspectionWithDetails>> = inspections.observeAll()
    fun observeInspection(id: Long): Flow<InspectionWithDetails?> = inspections.observe(id)
    suspend fun getInspection(id: Long): InspectionWithDetails? = inspections.get(id)
    suspend fun countInspectionsFor(checkpointId: Long): Int = inspections.countForCheckpoint(checkpointId)

    // --- equipment --------------------------------------------------------------------------------

    fun observeCheckpoints(): Flow<List<CheckpointEntity>> = checkpoints.observeAll()
    suspend fun getCheckpoints(): List<CheckpointEntity> = checkpoints.getAll()
    suspend fun getCheckpoint(id: Long): CheckpointEntity? = checkpoints.getById(id)
    fun observeAreaPaths(): Flow<List<AreaPath>> = locations.observeAreaPaths()
    suspend fun getAreaPaths(): List<AreaPath> = locations.getAreaPaths()

    suspend fun findCheckpointByCode(code: String): CheckpointEntity? =
        QrPayload.parseCheckpointCode(code)?.let { checkpoints.findByCode(it) }

    suspend fun createCheckpoint(code: String, name: String, spot: String, type: CheckpointType, areaId: Long? = null): Long {
        val normalized = QrPayload.parseCheckpointCode(code)
            ?: throw IllegalArgumentException("Equipment code is empty or too long.")
        return database.withTransaction {
            if (checkpoints.findByCode(normalized) != null) throw DuplicateCheckpointCodeException(normalized)
            checkpoints.insert(
                CheckpointEntity(code = normalized, name = name.trim(), area = spot.trim(), type = type, createdAt = clock(), areaId = areaId),
            )
        }
    }

    suspend fun updateCheckpoint(id: Long, name: String, spot: String, type: CheckpointType, areaId: Long?) {
        val existing = checkpoints.getById(id) ?: return
        checkpoints.update(existing.copy(name = name.trim(), area = spot.trim(), type = type, areaId = areaId))
    }

    /**
     * [startOrResumeInspection] for a signed-in person, refused when their role may not inspect this equipment
     * (garment employees inspect nothing; security officers inspect fire-safety equipment only).
     */
    suspend fun startOrResumeInspectionAs(user: UserEntity, checkpointId: Long): Long {
        val checkpoint = checkpoints.getById(checkpointId) ?: throw IllegalArgumentException("Unknown equipment $checkpointId")
        if (!user.active || !user.role.canInspect(checkpoint.type)) throw NotAllowedException(inspectRefusal(user.role, checkpoint.type))
        return startOrResumeInspection(checkpointId, user.displayName, user.id)
    }

    /**
     * Re-opens this person's unfinished inspection of the equipment, or starts a new one. Another person's draft
     * is never resumed: they get their own inspection. The new inspection is a snapshot: the current questions,
     * the equipment's code/name/type and its location are copied into it.
     */
    suspend fun startOrResumeInspection(checkpointId: Long, inspectorName: String, inspectorUserId: Long?): Long =
        database.withTransaction {
            inspections.findOpenDraft(checkpointId, inspectorUserId)?.let { return@withTransaction it.id }
            val checkpoint = checkpoints.getById(checkpointId)
                ?: throw IllegalArgumentException("Unknown equipment $checkpointId")
            val template = questions.activeForType(checkpoint.type)
            check(template.isNotEmpty()) {
                "There are no active checklist questions for ${checkpoint.type.label}. Ask an admin to add some."
            }
            val now = clock()
            val inspectionId = inspections.insertInspection(
                InspectionEntity(
                    checkpointId = checkpointId,
                    inspectorName = inspectorName.trim(),
                    siteName = checkpoint.areaId?.let { locations.getAreaPath(it)?.label }.orEmpty(),
                    startedAt = now,
                    inspectorUserId = inspectorUserId,
                    equipmentCode = checkpoint.code,
                    equipmentName = checkpoint.name,
                    equipmentType = checkpoint.type,
                    updatedAt = now,
                ),
            )
            inspections.insertItems(
                template.mapIndexed { index, q ->
                    ChecklistItemEntity(
                        inspectionId = inspectionId,
                        position = index,
                        section = q.section,
                        question = q.question,
                        critical = q.critical,
                        photoRequired = q.photoRequired,
                    )
                },
            )
            inspectionId
        }

    /** Records a Pass, Fail or N/A answer for one checklist item. */
    suspend fun setItemResult(item: ChecklistItemEntity, result: ItemResult) = inspections.setItemResult(item.id, result)

    suspend fun setItemNote(itemId: Long, note: String) = inspections.setItemNote(itemId, note)
    suspend fun setGeneralNotes(inspectionId: Long, notes: String) = inspections.setGeneralNotes(inspectionId, notes)

    suspend fun addPhoto(inspectionId: Long, itemId: Long?, fileName: String): Long =
        inspections.insertPhoto(PhotoEntity(inspectionId = inspectionId, itemId = itemId, fileName = fileName, takenAt = clock()))

    fun observePhotosForItem(itemId: Long): Flow<List<PhotoEntity>> = inspections.observePhotosForItem(itemId)

    suspend fun deletePhoto(photoId: Long) {
        val photo = inspections.getPhoto(photoId) ?: return
        inspections.deletePhoto(photo)
        withContext(Dispatchers.IO) { photoStorage.delete(photo.fileName) }
    }

    /**
     * Marks the inspection as completed. Safe to retry: a second call for the same inspection changes nothing
     * and reports [SubmitResult.alreadySubmitted].
     */
    suspend fun submitInspection(inspectionId: Long, completedAt: Long): SubmitResult =
        database.withTransaction {
            val details = inspections.get(inspectionId) ?: throw IllegalStateException("Inspection $inspectionId no longer exists.")
            val alreadySubmitted = details.isCompleted || inspections.markCompleted(inspectionId, completedAt) == 0
            SubmitResult(alreadySubmitted = alreadySubmitted)
        }

    /** Deletes an unfinished or finished inspection and its photos. */
    suspend fun deleteInspection(inspectionId: Long) {
        val details = inspections.get(inspectionId) ?: return
        inspections.delete(inspectionId)
        withContext(Dispatchers.IO) { details.photos.forEach { photoStorage.delete(it.fileName) } }
    }
}
