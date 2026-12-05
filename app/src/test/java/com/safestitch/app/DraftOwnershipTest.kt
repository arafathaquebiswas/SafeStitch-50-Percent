package com.safestitch.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.safestitch.app.data.InspectionRepository
import com.safestitch.app.data.PhotoStorage
import com.safestitch.app.data.db.InspectionEntity
import com.safestitch.app.data.db.SafeStitchDatabase
import com.safestitch.app.domain.CheckpointType
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Regression test for a bug: an unfinished inspection was resumed for whoever opened the same equipment next on
 * the same phone, so a second user continued the first user's draft and it stayed recorded under the first user.
 */
@RunWith(AndroidJUnit4::class)
class DraftOwnershipTest {
    private lateinit var database: SafeStitchDatabase
    private lateinit var repository: InspectionRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = SafeStitchDatabase.inMemory(context)
        repository = InspectionRepository(database, PhotoStorage(context))
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun anotherUserStartsTheirOwnInspectionInsteadOfContinuingADraft() = runBlocking {
        val equipment = repository.createCheckpoint("FE-0012", "Fire extinguisher", "", CheckpointType.FIRE_EXTINGUISHER)
        val inspectorDraft = repository.startOrResumeInspection(equipment, "Demo Inspector", 2)

        val adminInspection = repository.startOrResumeInspection(equipment, "Demo Admin", 1)

        assertNotEquals(inspectorDraft, adminInspection)
        val admin = repository.getInspection(adminInspection)!!.inspection
        assertEquals(1L, admin.inspectorUserId)
        assertEquals("Demo Admin", admin.inspectorName)
        val inspector = repository.getInspection(inspectorDraft)!!.inspection
        assertEquals(2L, inspector.inspectorUserId)
        assertEquals("Demo Inspector", inspector.inspectorName)
        // Each person still gets back their own unfinished inspection.
        assertEquals(inspectorDraft, repository.startOrResumeInspection(equipment, "Demo Inspector", 2))
        assertEquals(adminInspection, repository.startOrResumeInspection(equipment, "Demo Admin", 1))
    }

    @Test
    fun onlyThePersonWhoStartedADraftMayContinueIt() {
        val draft = InspectionEntity(checkpointId = 1, inspectorName = "Demo Inspector", siteName = "", startedAt = 1, inspectorUserId = 2)
        assertTrue(draft.mayBeContinuedBy(2))
        assertFalse(draft.mayBeContinuedBy(1))
        assertFalse(draft.copy(completedAt = 5).mayBeContinuedBy(2))
        assertTrue(draft.copy(inspectorUserId = null).mayBeContinuedBy(1))
    }
}
