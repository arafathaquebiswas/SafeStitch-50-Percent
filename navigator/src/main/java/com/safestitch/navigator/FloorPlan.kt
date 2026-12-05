package com.safestitch.navigator

import kotlinx.serialization.Serializable
import kotlin.math.hypot

/*
 * 50% milestone: a floor is a drawing with named markers (landmarks, fire exits, assembly points, shelters and
 * registered safety equipment). Walking routes, corridors, scale/north alignment and live location are outside
 * the milestone (see ROADMAP.md); the service sends no corridors and unknown JSON fields are ignored.
 */

@Serializable
data class PlanPoint(val x: Double, val y: Double) {
    fun distance(other: PlanPoint) = hypot(other.x - x, other.y - y)
}

@Serializable
enum class PlaceKind(val label: String, val symbol: String) {
    Landmark("Landmark", ""),
    FireExit("Fire exit", "E"),
    FireAssembly("Fire assembly point", "A"),
    EarthquakeAssembly("Earthquake assembly point", "A"),
    FloodShelter("Flood shelter", "S"),
    Equipment("Safety equipment", "Q")
}

@Serializable
data class Place(val id: Int, val name: String, val point: PlanPoint, val kind: PlaceKind = PlaceKind.Landmark,
                 val assetId: String? = null)

@Serializable
data class FloorPlan(
    val id: String,
    val name: String,
    val width: Int,
    val height: Int,
    val places: List<Place> = emptyList(),
    val publicationKey: String? = null,
    val revisionId: String? = null,
    val serviceOrigin: String? = null,
    val building: String? = null,
    val level: String? = null,
) {
    /** Everything except plain landmarks: exits, assembly points, shelters and equipment, in drawing order. */
    val safetyMarkers: List<Place> get() = places.filter { it.kind != PlaceKind.Landmark }

    /** A floor downloaded from the campus service (approved by a Platform Admin), not the built-in sample. */
    val official: Boolean get() = publicationKey != null

    // Floors named "Institution · Building · Floor" when the service did not send building and level.
    val buildingLabel: String get() = building?.takeIf { it.isNotBlank() }
        ?: if (official && " · " in name) name.substringBeforeLast(" · ") else LOCAL_BUILDING
    val floorLabel: String get() = level?.takeIf { it.isNotBlank() }
        ?: if (official && " · " in name) name.substringAfterLast(" · ") else name

    fun contains(p: PlanPoint) = p.x in 0.0..width.toDouble() && p.y in 0.0..height.toDouble()

    /** The marker nearest [point] within [radius] drawing pixels, or null. */
    fun markerAt(point: PlanPoint, radius: Double): Place? =
        places.minByOrNull { point.distance(it.point) }?.takeIf { point.distance(it.point) <= radius }

    companion object {
        const val LOCAL_BUILDING = "Sample floor"
    }
}
