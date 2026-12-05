package com.safestitch.navigator

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.util.AtomicFile
import androidx.core.graphics.createBitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.util.UUID

@Serializable
data class Atlas(val selected: String, val floors: List<FloorPlan>) {
    val active: FloorPlan get() = floors.first { it.id == selected }
    val buildings: List<String> get() = floors.map { it.buildingLabel }.distinct().sortedBy { it.lowercase() }
    fun floorsIn(building: String): List<FloorPlan> = floors.filter { it.buildingLabel == building }
}

private val sample = FloorPlan(
    id = "sample",
    name = "Example campus · Ground floor",
    width = 1000, height = 640,
    places = listOf(
        Place(1, "Main corridor", PlanPoint(500.0, 316.0)),
        Place(2, "Design studio", PlanPoint(245.0, 171.0)),
        Place(3, "Library", PlanPoint(745.0, 171.0)),
        Place(4, "Seminar room", PlanPoint(745.0, 472.0)),
        Place(5, "East fire exit", PlanPoint(922.0, 316.0), PlaceKind.FireExit),
        Place(6, "West fire exit", PlanPoint(78.0, 316.0), PlaceKind.FireExit),
        Place(7, "Assembly point (car park)", PlanPoint(110.0, 600.0), PlaceKind.FireAssembly),
    ),
    building = "Example campus",
    level = "Ground floor",
)

private fun sampleImage(): Bitmap {
    val bitmap = createBitmap(sample.width, sample.height)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    canvas.drawColor(Color.rgb(235, 241, 233))
    paint.color = Color.WHITE
    canvas.drawRect(65f, 75f, 935f, 565f, paint)
    paint.color = Color.rgb(221, 234, 228)
    canvas.drawRect(65f, 75f, 935f, 270f, paint)
    paint.color = Color.rgb(232, 228, 213)
    canvas.drawRect(65f, 365f, 935f, 565f, paint)
    paint.color = Color.rgb(65, 85, 76)
    paint.strokeWidth = 6f
    fun wall(x: Int, y: Int, x2: Int, y2: Int) = canvas.drawLine(x.toFloat(), y.toFloat(), x2.toFloat(), y2.toFloat(), paint)
    wall(65, 75, 935, 75)
    wall(65, 565, 935, 565)
    for (x in listOf(65, 935)) {
        wall(x, 75, x, 292)
        wall(x, 341, x, 565)
    }
    for (y in listOf(270, 365)) {
        wall(65, y, 219, y)
        wall(272, y, 719, y)
        wall(771, y, 935, y)
    }
    wall(500, 75, 500, 270)
    wall(500, 365, 500, 565)
    paint.textSize = 23f
    paint.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    canvas.drawText("DESIGN STUDIO", 101f, 122f, paint)
    canvas.drawText("LIBRARY", 544f, 122f, paint)
    canvas.drawText("WORKSHOP", 101f, 528f, paint)
    canvas.drawText("SEMINAR ROOM", 544f, 528f, paint)
    return bitmap
}

class FloorStore(private val application: Application) {
    private val folder = File(application.noBackupFilesDir, "floor-plans").apply { mkdirs() }
    private val catalog = AtomicFile(File(folder, "floors.json"))
    private val json = Json { ignoreUnknownKeys = true }

    fun load(): Atlas {
        val bytes = try { catalog.readFully() } catch (_: java.io.FileNotFoundException) {
            return Atlas(sample.id, listOf(sample))
        }
        return json.decodeFromString<Atlas>(bytes.decodeToString())
    }

    fun save(atlas: Atlas) {
        val bytes = json.encodeToString(atlas).encodeToByteArray()
        val stream = catalog.startWrite()
        try {
            stream.write(bytes)
            catalog.finishWrite(stream)
        } catch (e: Exception) {
            catalog.failWrite(stream)
            throw e
        }
    }

    fun image(floor: FloorPlan): Bitmap {
        if (floor.id == sample.id) return sampleImage()
        return android.graphics.BitmapFactory.decodeFile(File(folder, floor.id + ".png").path)
            ?: throw IOException("The saved floor image could not be opened.")
    }

    fun published(atlas: Atlas, base: String, revision: String): Pair<Atlas, Bitmap> {
        val (remote, bitmap) = CampusConnection.published(base, revision)
        // Use a new local image until the catalog commit succeeds, including on repeated downloads.
        return storeImage(atlas, remote.copy(id = UUID.randomUUID().toString()), bitmap)
    }

    private fun storeImage(atlas: Atlas, floor: FloorPlan, bitmap: Bitmap): Pair<Atlas, Bitmap> {
        val previous = atlas.floors.filter { floor.publicationKey != null &&
            it.publicationKey == floor.publicationKey && it.serviceOrigin == floor.serviceOrigin }
        val updated = Atlas(floor.id, (atlas.floors - previous.toSet()) + floor)
        val file = File(folder, floor.id + ".png")
        try {
            file.outputStream().use {
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) throw IOException("Could not save the floor image.")
                it.fd.sync()
            }
            save(updated)
        } catch (e: Exception) {
            file.delete()
            throw e
        }
        previous.forEach { File(folder, it.id + ".png").delete() }
        return updated to bitmap
    }
}

class NavigatorModel(app: Application) : AndroidViewModel(app) {
    private val store = FloorStore(app)
    var atlas by mutableStateOf<Atlas?>(null)
        private set
    var bitmap by mutableStateOf<Bitmap?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)

    init { reload() }

    private fun runJob(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try { block() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { message = e.localizedMessage ?: "The drawing could not be opened or saved." }
            finally { busy = false }
        }
    }

    fun reload() = runJob {
        val (loaded, image) = withContext(Dispatchers.IO) { store.load().let { it to store.image(it.active) } }
        bitmap = image
        atlas = loaded
    }

    fun select(id: String) = runJob {
        val next = checkNotNull(atlas).copy(selected = id)
        val image = withContext(Dispatchers.IO) { store.image(next.active).also { store.save(next) } }
        bitmap = image
        atlas = next
    }

    fun download(base: String, revision: String) = runJob {
        val current = checkNotNull(atlas)
        val (next, image) = withContext(Dispatchers.IO) { store.published(current, base, revision) }
        bitmap = image
        atlas = next
    }
}
