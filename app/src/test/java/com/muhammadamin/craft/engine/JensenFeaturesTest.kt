package com.muhammadamin.craft.engine

import com.muhammadamin.craft.data.ExampleCalculation
import com.muhammadamin.craft.data.ProjectPayloadCodec
import com.muhammadamin.craft.data.ProjectTransferCodec
import com.muhammadamin.craft.model.CraftProject
import com.muhammadamin.craft.model.Department
import com.muhammadamin.craft.model.ExchangeMode
import com.muhammadamin.craft.model.FixedPoint
import com.muhammadamin.craft.model.OptimizationMethod
import com.muhammadamin.craft.model.OptimizationSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class JensenFeaturesTest {

    private fun department(code: String, areaCells: Int, fixed: Boolean = false) =
        Department(
            id = "dept-$code",
            code = code,
            name = "Departemen $code",
            areaCells = areaCells,
            isFixed = fixed
        )

    private fun project(
        departments: List<Department>,
        grid: List<List<Int>>,
        flow: List<List<Double>> = List(departments.size) {
            List(departments.size) { 0.0 }
        },
        settings: OptimizationSettings = OptimizationSettings()
    ): CraftProject = CraftProject(
        name = "Test Jensen",
        rows = grid.size,
        cols = grid.firstOrNull()?.size ?: 0,
        cellWidth = 1.0,
        cellHeight = 1.0,
        departments = departments,
        flowMatrix = flow,
        costMatrix = List(departments.size) { row ->
            List(departments.size) { col -> if (row == col) 0.0 else 1.0 }
        },
        initialGrid = grid,
        optimizationSettings = settings
    )

    private fun assertClose(expected: Double, actual: Double) {
        assertTrue("expected $expected but was $actual", abs(expected - actual) <= 1e-9)
    }

    @Test
    fun serpentineConstructionUsesBandWidthAndSequence() {
        val example = ExampleCalculation.createProject()
        val construction = CraftEngine.buildSequentialLayout(
            example,
            sequence = listOf(1, 2, 3, 4),
            bandWidthCells = 2
        )

        assertTrue(construction.isFeasible)
        assertEquals(
            listOf(
                listOf(1, 1, 1, 1, 1, 2, 2, 2),
                listOf(1, 1, 1, 1, 1, 2, 2, 2),
                listOf(4, 4, 4, 4, 3, 3, 3, 3),
                listOf(4, 4, 4, 4, 3, 3, 3, 3)
            ),
            construction.grid
        )
    }

    @Test
    fun sequentialFixedDepartmentKeepsSequenceIndexAndLocation() {
        val departments = listOf(
            department("A", 2, fixed = true),
            department("B", 2),
            department("C", 2)
        )
        val settings = OptimizationSettings(
            method = OptimizationMethod.SEQUENTIAL,
            bandWidthCells = 2,
            sequenceDepartmentIds = listOf("dept-B", "dept-A", "dept-C")
        )
        val project = project(
            departments = departments,
            grid = listOf(
                listOf(0, 1, 0, 0),
                listOf(0, 1, 0, 0)
            ),
            flow = listOf(
                listOf(0.0, 0.0, 10.0),
                listOf(0.0, 0.0, 0.0),
                listOf(10.0, 0.0, 0.0)
            ),
            settings = settings
        )

        assertTrue(CraftEngine.validateOptimizationProject(project).isValid)
        val result = CraftEngine.runOptimizationSync(project)
        assertEquals("A", result.finalSequence[1])
        assertEquals(
            CraftEngine.cellsOf(project.initialGrid, 1),
            CraftEngine.cellsOf(result.finalGrid, 1)
        )
        assertTrue(result.snapshots.all { it.sequence[1] == "A" })
    }

    @Test
    fun sequentialConstructionReportsBlockedFixedLocationInfeasibility() {
        val departments = listOf(
            department("A", 4),
            department("X", 2, fixed = true),
            department("B", 2)
        )
        val project = project(
            departments = departments,
            grid = listOf(
                listOf(0, 2, 0, 0),
                listOf(0, 2, 0, 0)
            ),
            settings = OptimizationSettings(
                method = OptimizationMethod.SEQUENTIAL,
                bandWidthCells = 2,
                sequenceDepartmentIds = listOf("dept-A", "dept-X", "dept-B")
            )
        )

        val construction = CraftEngine.buildSequentialLayout(project)
        assertFalse(construction.isFeasible)
        assertNull(construction.grid)
        assertTrue(construction.error.orEmpty().contains("terfragmentasi"))
        assertFalse(CraftEngine.validateOptimizationProject(project).isValid)
    }

    @Test
    fun sequentialTwoChangeImprovesSequenceAndRecordsHistory() {
        val example = ExampleCalculation.createProject()
        val sequenceIds = listOf("D", "C", "B", "A").map { code ->
            example.departments.first { it.code == code }.id
        }
        val project = example.copy(
            optimizationSettings = OptimizationSettings(
                method = OptimizationMethod.SEQUENTIAL,
                bandWidthCells = 2,
                sequenceDepartmentIds = sequenceIds
            )
        )

        val result = CraftEngine.runOptimizationSync(project)
        assertEquals(OptimizationMethod.SEQUENTIAL, result.method)
        assertTrue(result.finalCost <= result.initialCost)
        assertEquals(setOf("A", "B", "C", "D"), result.finalSequence.toSet())
        assertTrue(result.snapshots.all { it.sequence.size == 4 })
        assertTrue(
            result.snapshots.drop(1).all { snapshot ->
                snapshot.evaluations.any { it.candidateLabel?.contains("↔") == true }
            }
        )
        result.departments.indices.forEach { index ->
            assertTrue(CraftEngine.isContiguous(result.finalGrid, index + 1))
            assertEquals(
                result.departments[index].areaCells,
                CraftEngine.countOf(result.finalGrid, index + 1)
            )
        }
    }

    @Test
    fun sequentialThreeChangeCandidatesAreEvaluated() {
        val departments = listOf(
            department("A", 2),
            department("B", 2),
            department("C", 2)
        )
        val project = project(
            departments = departments,
            grid = listOf(
                listOf(1, 2, 3),
                listOf(1, 2, 3)
            ),
            flow = listOf(
                listOf(0.0, 0.0, 10.0),
                listOf(0.0, 0.0, 0.0),
                listOf(10.0, 0.0, 0.0)
            ),
            settings = OptimizationSettings(
                method = OptimizationMethod.SEQUENTIAL,
                exchangeMode = ExchangeMode.TWO_AND_THREE_WAY,
                bandWidthCells = 2,
                sequenceDepartmentIds = departments.map { it.id }
            )
        )

        val result = CraftEngine.runOptimizationSync(project)
        assertTrue(
            result.snapshots.drop(1).any { snapshot ->
                snapshot.evaluations.any {
                    it.candidateLabel?.contains("→") == true &&
                        it.status.contains("3-change")
                }
            }
        )
        assertTrue(result.finalCost < result.initialCost)
    }

    @Test
    fun traditionalMultiStartIsSeedDeterministicAndKeepsUniqueAlternatives() {
        val project = ExampleCalculation.createProject().copy(
            optimizationSettings = OptimizationSettings(
                method = OptimizationMethod.TRADITIONAL,
                startCount = 5,
                seed = 42L,
                bandWidthCells = 2
            )
        )

        val first = CraftEngine.runOptimizationSync(project)
        val second = CraftEngine.runOptimizationSync(project)

        assertEquals(first.finalGrid, second.finalGrid)
        assertClose(first.finalCost, second.finalCost)
        assertEquals(
            first.alternatives.map { it.grid to it.totalCost },
            second.alternatives.map { it.grid to it.totalCost }
        )
        assertEquals(5, first.startsRequested)
        assertEquals(5, first.startsCompleted)
        assertEquals(42L, first.seed)
        assertTrue(first.alternatives.isNotEmpty())
        assertEquals(
            first.alternatives.size,
            first.alternatives.map { it.grid }.distinct().size
        )
        assertEquals(
            first.alternatives.map { it.totalCost }.sorted(),
            first.alternatives.map { it.totalCost }
        )
        assertTrue(first.finalCost <= first.singleStartFinalCost + 1e-9)
        assertClose(1020.0, first.initialCost)
    }

    @Test
    fun sequentialMultiStartIsSeedDeterministic() {
        val example = ExampleCalculation.createProject()
        val project = example.copy(
            optimizationSettings = OptimizationSettings(
                method = OptimizationMethod.SEQUENTIAL,
                startCount = 5,
                seed = 99L,
                bandWidthCells = 2,
                sequenceDepartmentIds = example.departments.map { it.id }
            )
        )

        val first = CraftEngine.runOptimizationSync(project)
        val second = CraftEngine.runOptimizationSync(project)
        assertEquals(first.finalGrid, second.finalGrid)
        assertEquals(first.finalSequence, second.finalSequence)
        assertEquals(
            first.alternatives.map { it.sequence to it.totalCost },
            second.alternatives.map { it.sequence to it.totalCost }
        )
        assertEquals(5, first.startsCompleted)
        assertTrue(first.alternatives.all { it.sequence.size == 4 })
    }

    @Test
    fun cancelledMultiStartIsNotLabelledComplete() {
        val project = ExampleCalculation.createProject().copy(
            optimizationSettings = OptimizationSettings(startCount = 5, seed = 7L)
        )
        val result = CraftEngine.runOptimizationSync(project, isCancelled = { true })

        assertTrue(result.isCancelled)
        assertEquals(0, result.startsCompleted)
        assertTrue(result.stopReason.orEmpty().contains("dibatalkan"))
        assertTrue(result.alternatives.all { it.isCancelled })
    }

    @Test
    fun threeWayCandidatesPreserveAreaAndContiguity() {
        val departments = listOf(
            department("A", 3),
            department("B", 2),
            department("C", 4)
        )
        val grid = listOf(
            listOf(1, 1, 1),
            listOf(2, 2, 3),
            listOf(3, 3, 3)
        )
        val project = project(
            departments = departments,
            grid = grid,
            flow = listOf(
                listOf(0.0, 1.0, 10.0),
                listOf(1.0, 0.0, 1.0),
                listOf(10.0, 1.0, 0.0)
            ),
            settings = OptimizationSettings(
                exchangeMode = ExchangeMode.TWO_AND_THREE_WAY
            )
        )

        val generated = CraftEngine.generateThreeWayCandidates(grid, listOf(1, 2, 3))
        assertTrue(generated.isNotEmpty())
        generated.forEach { candidate ->
            departments.forEachIndexed { index, department ->
                assertEquals(
                    department.areaCells,
                    CraftEngine.countOf(candidate.grid, index + 1)
                )
            }
        }
        assertTrue(
            generated.any { candidate ->
                CraftEngine.candidateRejectionReason(
                    grid, candidate.grid, project, listOf(1, 2, 3)
                ) == null
            }
        )

        val result = CraftEngine.runOptimizationSync(project)
        assertTrue(
            result.snapshots.drop(1).any { snapshot ->
                snapshot.evaluations.any { it.candidateLabel == "A - B - C" }
            }
        )
        departments.forEachIndexed { index, department ->
            assertEquals(
                department.areaCells,
                CraftEngine.countOf(result.finalGrid, index + 1)
            )
            assertTrue(CraftEngine.isContiguous(result.finalGrid, index + 1))
        }
    }

    @Test
    fun fixedPointObjectiveCountsBothDirections() {
        val departments = listOf(department("A", 1), department("B", 1))
        val base = project(
            departments = departments,
            grid = listOf(listOf(1, 2)),
            flow = listOf(listOf(0.0, 1.0), listOf(0.0, 0.0))
        )
        // Centroids: A (0.5, 0.5), B (1.5, 0.5). Point (0.5, 2.5):
        // distance to A = 2, to B = 3.
        // To departments: A 2*3*2=12, B 1*2*3=6.
        // From departments: A 4*0.5*2=4, B 0.
        val withPoint = base.copy(
            fixedPoints = listOf(
                FixedPoint(
                    name = "Pintu",
                    x = 0.5,
                    y = 2.5,
                    flowToDepartments = listOf(2.0, 1.0),
                    costToDepartments = listOf(3.0, 2.0),
                    flowFromDepartments = listOf(4.0, 0.0),
                    costFromDepartments = listOf(0.5, 9.0)
                )
            )
        )

        val breakdown = CraftEngine.costBreakdown(withPoint.initialGrid, withPoint)
        assertClose(1.0, breakdown.departmentCost)
        assertClose(22.0, breakdown.fixedPointCost)
        assertClose(23.0, breakdown.totalCost)
        assertTrue(CraftEngine.validateProject(withPoint).isValid)

        val result = CraftEngine.runOptimizationSync(withPoint)
        assertClose(
            result.finalCost,
            result.finalDepartmentCost + result.finalFixedPointCost
        )
        assertEquals(1, result.fixedPoints.size)
    }

    @Test
    fun legacyPayloadDefaultsToTraditionalSingleStartWithoutFixedPoints() {
        val legacyPayload = """
            {
              "departments": [
                {"id":"a","code":"A","name":"A","areaCells":1},
                {"id":"b","code":"B","name":"B","areaCells":1}
              ],
              "flowMatrix": [[0,1],[1,0]],
              "costMatrix": [[0,1],[1,0]],
              "initialGrid": [[1,2]]
            }
        """.trimIndent()
        val restored = ProjectPayloadCodec.deserialize(
            id = "legacy",
            name = "Legacy",
            description = "",
            rows = 1,
            cols = 2,
            cellWidth = 1.0,
            cellHeight = 1.0,
            maxIterations = 100,
            distanceUnit = "m",
            costUnit = "Rp/(perjalanan·m)",
            payloadJson = legacyPayload,
            createdAt = 1L,
            updatedAt = 2L
        )

        assertEquals(OptimizationSettings(), restored.optimizationSettings)
        assertTrue(restored.fixedPoints.isEmpty())
        assertTrue(CraftEngine.validateProject(restored).isValid)
    }

    @Test
    fun payloadAndTransferRoundTripSettingsFixedPointsAndSequence() {
        val example = ExampleCalculation.createProject()
        val sequenceIds = listOf("D", "B", "A", "C").map { code ->
            example.departments.first { it.code == code }.id
        }
        val original = example.copy(
            fixedPoints = listOf(
                FixedPoint(
                    name = "Dermaga",
                    x = -5.0,
                    y = 20.0,
                    flowToDepartments = listOf(1.0, 2.0, 3.0, 4.0),
                    costToDepartments = listOf(0.1, 0.2, 0.3, 0.4),
                    flowFromDepartments = listOf(4.0, 3.0, 2.0, 1.0),
                    costFromDepartments = listOf(0.4, 0.3, 0.2, 0.1)
                )
            ),
            optimizationSettings = OptimizationSettings(
                method = OptimizationMethod.SEQUENTIAL,
                exchangeMode = ExchangeMode.TWO_AND_THREE_WAY,
                startCount = 7,
                seed = 123456L,
                bandWidthCells = 2,
                sequenceDepartmentIds = sequenceIds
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
        assertEquals(original.optimizationSettings, restored.optimizationSettings)
        assertEquals(original.fixedPoints, restored.fixedPoints)

        val imported = ProjectTransferCodec.importProjects(
            ProjectTransferCodec.exportProject(original)
        ).single()
        assertEquals(
            listOf("D", "B", "A", "C"),
            CraftEngine.normalizedSequence(imported).map {
                imported.departments[it - 1].code
            }
        )
        assertEquals(1, imported.fixedPoints.size)
        assertEquals("Dermaga", imported.fixedPoints.single().name)
        assertEquals(
            original.fixedPoints.single().flowToDepartments,
            imported.fixedPoints.single().flowToDepartments
        )
        assertNotNull(imported.optimizationSettings.seed)
    }

    @Test
    fun exampleWithoutFixedPointsStillRegresses1020To927() {
        val result = CraftEngine.runOptimizationSync(ExampleCalculation.createProject())
        assertClose(1020.0, result.initialCost)
        assertClose(927.0, result.finalCost)
        assertClose(0.0, result.initialFixedPointCost)
        assertClose(0.0, result.finalFixedPointCost)
        assertEquals(1, result.startsCompleted)
        assertEquals(1, result.alternatives.size)
    }
}
