package com.safestitch.navigator

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class FloorPlanTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun place(id: Int, x: Double, y: Double, kind: PlaceKind = PlaceKind.Landmark) =
        Place(id, "P$id", PlanPoint(x, y), kind)

    @Test fun publishedFloorFromTheServiceDecodesWithMarkersAndEquipment() {
        // The shape of GET /api/floors/<id>; corridors and any other fields the app does not use are ignored.
        val body = """{"width":1600,"height":933,"corridors":[],"places":[
            {"id":1,"name":"West fire exit","kind":"FireExit","point":{"x":64.0,"y":466.6}},
            {"id":3,"name":"Main corridor","kind":"Landmark","point":{"x":800.0,"y":466.6}},
            {"id":-1,"kind":"Equipment","name":"Fire extinguisher","assetId":"${"a".repeat(32)}","point":{"x":626.7,"y":440.0}}],
            "id":"${"b".repeat(32)}","name":"Demo University · Main Building · Ground floor",
            "building":"Demo University · Main Building","level":"Ground floor",
            "publicationKey":"key","revisionId":"${"b".repeat(32)}","futureField":true}"""
        val floor = json.decodeFromString<FloorPlan>(body)
        assertTrue(floor.official)
        assertEquals("Demo University · Main Building", floor.buildingLabel)
        assertEquals("Ground floor", floor.floorLabel)
        assertEquals(listOf(PlaceKind.FireExit, PlaceKind.Equipment), floor.safetyMarkers.map { it.kind })
        assertEquals("a".repeat(32), floor.safetyMarkers.last().assetId)
    }

    @Test fun oldPublishedFloorNamesSplitIntoBuildingAndFloor() {
        val floor = FloorPlan("f", "North Campus · Library · Level 2", 10, 10, publicationKey = "k")
        assertEquals("North Campus · Library", floor.buildingLabel)
        assertEquals("Level 2", floor.floorLabel)
        val local = FloorPlan("s", "Ground floor", 10, 10)
        assertFalse(local.official)
        assertEquals(FloorPlan.LOCAL_BUILDING, local.buildingLabel)
        assertEquals("Ground floor", local.floorLabel)
    }

    @Test fun tapsSelectTheNearestMarkerWithinReachAndStayInsideTheDrawing() {
        val floor = FloorPlan("f", "F", 100, 80, listOf(place(1, 10.0, 10.0), place(2, 30.0, 10.0, PlaceKind.FireExit)))
        assertEquals(1, floor.markerAt(PlanPoint(14.0, 10.0), 8.0)?.id)
        assertEquals(2, floor.markerAt(PlanPoint(25.0, 10.0), 8.0)?.id)
        assertNull(floor.markerAt(PlanPoint(60.0, 60.0), 8.0))
        assertTrue(floor.contains(PlanPoint(0.0, 80.0)))
        assertFalse(floor.contains(PlanPoint(100.1, 10.0)))
        assertFalse(floor.contains(PlanPoint(-1.0, 10.0)))
    }

    @Test fun atlasGroupsFloorsByBuilding() {
        val a = FloorPlan("1", "Ground", 10, 10, building = "Library", level = "Ground", publicationKey = "x")
        val b = FloorPlan("2", "First", 10, 10, building = "Library", level = "First", publicationKey = "y")
        val c = FloorPlan("3", "Ground", 10, 10, building = "Annex", level = "Ground", publicationKey = "z")
        val atlas = Atlas("2", listOf(a, b, c))
        assertEquals(listOf("Annex", "Library"), atlas.buildings)
        assertEquals(listOf("1", "2"), atlas.floorsIn("Library").map { it.id })
        assertEquals("First", atlas.active.floorLabel)
    }
}
