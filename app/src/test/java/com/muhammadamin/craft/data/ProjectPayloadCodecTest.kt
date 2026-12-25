package com.muhammadamin.craft.data

import com.muhammadamin.craft.engine.CraftEngine
import com.muhammadamin.craft.model.ShapePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProjectPayloadCodecTest {

    @Test
    fun legacyPayloadMigratesWithSafeDefaultsAndDummyCells() {
        val legacyPayload = """
            {
              "departments": [
                {
                  "id": "a",
                  "code": "A",
                  "name": "Departemen A",
                  "areaCells": 2,
                  "widthDim": 20.0,
                  "lengthDim": 10.0,
                  "isFixed": false,
                  "notes": "",
                  "colorIndex": 0
                },
                {
                  "id": "b",
                  "code": "B",
                  "name": "Departemen B",
                  "areaCells": 2,
                  "widthDim": 20.0,
                  "lengthDim": 10.0,
                  "isFixed": true,
                  "notes": "",
                  "colorIndex": 1
                }
              ],
              "flowMatrix": [[0, 5], [2, 0]],
              "costMatrix": [[0, 1], [1, 0]],
              "initialGrid": [[1, 1, 0], [2, 2, 0]]
            }
        """.trimIndent()

        val project = ProjectPayloadCodec.deserialize(
            id = "legacy",
            name = "Legacy",
            description = "",
            rows = 2,
            cols = 3,
            cellWidth = 10.0,
            cellHeight = 10.0,
            maxIterations = 100,
            distanceUnit = "m",
            costUnit = "Rp/unit-jarak",
            payloadJson = legacyPayload,
            createdAt = 1L,
            updatedAt = 2L
        )

        assertEquals("perjalanan/hari", project.flowUnit)
        assertEquals("Rp/(perjalanan·m)", project.costUnit)
        assertEquals(ShapePolicy(), project.shapePolicy)
        assertEquals(2, CraftEngine.countOf(project.initialGrid, CraftEngine.DUMMY))
        assertEquals(20.0, project.departments[0].widthDim, 0.0)
        val geometry = CraftEngine.entityGeometry(
            project.initialGrid, 1, project.cellWidth, project.cellHeight
        )!!
        assertEquals(200.0, geometry.physicalArea, 0.0)
        assertEquals(20.0, geometry.boundingWidth, 0.0)
        assertEquals(10.0, geometry.boundingHeight, 0.0)
        assertTrue(CraftEngine.validateProject(project).isValid)
    }

    @Test
    fun roundTripPreservesUnitsBlockedCellsAndDisabledAspectLimit() {
        val original = ExampleCalculation.createProject().copy(
            flowUnit = "unit/hari",
            costUnit = "Rp/(unit·m)",
            shapePolicy = ShapePolicy(maxBoundingAspectRatio = null),
            initialGrid = listOf(
                listOf(1, 1, 1, 1, 1, 2, 2, 2),
                listOf(1, 1, 1, 1, 1, 2, 2, 2),
                listOf(3, 3, 3, 3, 4, 4, 4, -1),
                listOf(3, 3, 3, 3, 4, 4, 4, 0)
            )
        )

        val restored = ProjectPayloadCodec.deserialize(
            id = original.id,
            name = original.name,
            description = original.description,
            rows = original.rows,
            cols = original.cols,
            cellWidth = original.cellWidth,
            cellHeight = original.cellHeight,
            maxIterations = original.maxIterations,
            distanceUnit = original.distanceUnit,
            costUnit = original.costUnit,
            payloadJson = ProjectPayloadCodec.serialize(original),
            createdAt = original.createdAt,
            updatedAt = original.updatedAt
        )

        assertEquals(original.flowUnit, restored.flowUnit)
        assertEquals(original.costUnit, restored.costUnit)
        assertNull(restored.shapePolicy.maxBoundingAspectRatio)
        assertEquals(original.initialGrid, restored.initialGrid)
        assertEquals(original.departments.map { it.code }, restored.departments.map { it.code })
    }
}
