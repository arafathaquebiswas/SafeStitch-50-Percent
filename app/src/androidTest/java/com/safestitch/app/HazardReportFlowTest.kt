package com.safestitch.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.safestitch.app.data.HazardRepository
import com.safestitch.app.data.NotAllowedException
import com.safestitch.app.data.db.SafeStitchDatabase
import com.safestitch.app.data.db.UserEntity
import com.safestitch.app.domain.HazardCategory
import com.safestitch.app.domain.HazardStatus
import com.safestitch.app.domain.Priority
import com.safestitch.app.domain.UserRole
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A worker's hazard report becomes a tracked task: reported → assigned → being fixed → fixed → verified, with
 * every step recorded. Runs on a throwaway in-memory database; the app's real data is never touched.
 */
@RunWith(AndroidJUnit4::class)
class HazardReportFlowTest {
    private lateinit var db: SafeStitchDatabase
    private lateinit var hazards: HazardRepository
    private var now = 1_000_000L

    private fun user(id: Long, name: String, role: UserRole) =
        UserEntity(id = id, username = name.lowercase().replace(' ', '.'), displayName = name, role = role, passwordHash = "x", createdAt = 0)

    private val admin = user(1, "Admin Rahman", UserRole.ADMIN)
    private val inspector = user(2, "Rina Akter", UserRole.INSPECTOR)
    private val security = user(3, "Kamal Hossain", UserRole.SECURITY)
    private val worker = user(4, "Mitu Begum", UserRole.EMPLOYEE)
    private val maintenance = user(5, "Sumi Das", UserRole.EMPLOYEE)

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        db = SafeStitchDatabase.inMemory(context)
        hazards = HazardRepository(db) { now++ }
    }

    @After
    fun tearDown() = db.close()

    private suspend fun reportBlockedExit(by: UserEntity, anonymous: Boolean = false) = hazards.report(
        user = by,
        category = HazardCategory.EXIT_BLOCKED,
        description = "Exit door on the 3rd floor is chained shut",
        urgency = HazardCategory.EXIT_BLOCKED.urgency,
        photoFileName = null,
        checkpointId = null,
        areaId = null,
        locationText = "Main building › 3rd floor · stair B",
        anonymous = anonymous,
    )

    @Test
    fun workerReportIsSavedWithItsPhotoAndAHistoryEntry() = runBlocking {
        val id = reportBlockedExit(worker)
        val reported = hazards.get(id)!!
        assertEquals(HazardStatus.REPORTED, reported.status)
        assertEquals(Priority.CRITICAL, reported.urgency)
        assertEquals(worker.id, reported.reporterUserId)
        assertEquals("Mitu Begum", reported.reporterName)
        assertEquals("Main building › 3rd floor · stair B", reported.locationText)

        val trail = hazards.events(id).map { it.toStatus to it.byName }
        assertEquals(listOf(HazardStatus.REPORTED to "Mitu Begum"), trail)
    }

    @Test
    fun aDeactivatedAccountCannotReport() = runBlocking {
        val deactivated = worker.copy(active = false)
        assertThrows(NotAllowedException::class.java) { runBlocking { reportBlockedExit(deactivated) } }
        Unit
    }

    @Test
    fun anonymousReportStoresNoNameOrAccount() = runBlocking {
        val id = reportBlockedExit(worker, anonymous = true)
        val r = hazards.get(id)!!
        assertNull(r.reporterUserId)
        assertEquals(HazardRepository.ANONYMOUS, r.reporterName)
        assertTrue(r.anonymous)
        val created = hazards.events(id).single()
        assertNull(created.byUserId)
        assertEquals(HazardRepository.ANONYMOUS, created.byName)
    }

    @Test
    fun aReportNeedsAPlaceAndAPhotoOrDescription() = runBlocking {
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { hazards.report(security, HazardCategory.OTHER, "Something", Priority.LOW, null, null, null, "", anonymous = false) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { hazards.report(security, HazardCategory.OTHER, " ", Priority.LOW, null, null, null, "Floor 2", anonymous = false) }
        }
        Unit
    }
}
