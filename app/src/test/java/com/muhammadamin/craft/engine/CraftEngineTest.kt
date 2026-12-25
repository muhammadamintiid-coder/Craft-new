package com.muhammadamin.craft.engine

import com.muhammadamin.craft.data.ExampleCalculation
import com.muhammadamin.craft.model.CraftProject
import com.muhammadamin.craft.model.Department
import com.muhammadamin.craft.model.ShapePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class CraftEngineTest {

    private fun department(
        code: String,
        areaCells: Int,
        fixed: Boolean = false
    ): Department = Department(
        code = code,
        name = "Departemen $code",
        areaCells = areaCells,
        isFixed = fixed
    )

    private fun project(
        departments: List<Department>,
        grid: List<List<Int>>,
        flow: List<List<Double>> = List(departments.size) { List(departments.size) { 0.0 } },
        cost: List<List<Double>> = List(departments.size) { row ->
            List(departments.size) { col -> if (row == col) 0.0 else 1.0 }
        },
        cellWidth: Double = 1.0,
        cellHeight: Double = 1.0,
        maxIterations: Int = 100,
        shapePolicy: ShapePolicy = ShapePolicy()
    ): CraftProject = CraftProject(
        name = "Test",
        rows = grid.size,
        cols = grid.firstOrNull()?.size ?: 0,
        cellWidth = cellWidth,
        cellHeight = cellHeight,
        maxIterations = maxIterations,
        shapePolicy = shapePolicy,
        departments = departments,
        flowMatrix = flow,
        costMatrix = cost,
        initialGrid = grid
    )

    private fun assertClose(expected: Double, actual: Double, tolerance: Double = 1e-9) {
        assertTrue("expected $expected but was $actual", abs(expected - actual) <= tolerance)
    }

    @Test
    fun centroidRectilinearDistanceAndDirectedObjective() {
        val project = project(
            departments = listOf(department("A", 2), department("B", 2)),
            grid = listOf(listOf(1, 1, 2, 2)),
            flow = listOf(listOf(0.0, 2.0), listOf(3.0, 0.0)),
            cost = listOf(listOf(0.0, 0.5), listOf(2.0, 0.0)),
            cellWidth = 10.0,
            cellHeight = 5.0
        )

        val centroids = CraftEngine.computeCentroids(project.initialGrid, project)
        assertClose(10.0, centroids[0].x)
        assertClose(2.5, centroids[0].y)
        assertClose(30.0, centroids[1].x)
        assertClose(20.0, CraftEngine.rectilinearDistance(centroids[0], centroids[1]))
        // A->B: 2 * 0.5 * 20 = 20; B->A: 3 * 2 * 20 = 120.
        assertClose(140.0, CraftEngine.totalCost(project.initialGrid, project))
    }

    @Test
    fun exampleCalculationFollowsSequenceAndStopsAtLocalOptimum() {
        val result = CraftEngine.runCraftSync(ExampleCalculation.createProject())

        assertClose(1020.0, result.initialCost)
        assertEquals(
            listOf(1020.0, 985.0, 955.0, 927.0, 927.0),
            result.snapshots.map { it.totalCost }
        )
        assertTrue(result.snapshots[1].swapDescription.contains("B - D"))
        assertTrue(result.snapshots[2].swapDescription.contains("C - D"))
        assertTrue(result.snapshots[3].swapDescription.contains("A - B"))
        assertEquals(3, result.iterationCount)
        assertClose(927.0, result.finalCost)
        assertFalse(result.isCancelled)
        assertTrue(result.stopReason.orEmpty().contains("optimum lokal"))
        assertTrue(
            result.snapshots.drop(1).take(3).all { snapshot ->
                snapshot.evaluations.count { it.isSelected } == 1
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
    fun fixedAndBlockedCellsNeverMove() {
        val project = project(
            departments = listOf(
                department("A", 2, fixed = true),
                department("B", 2),
                department("C", 2)
            ),
            grid = listOf(
                listOf(1, 2, 0, -1, 3),
                listOf(1, 2, 0, -1, 3)
            ),
            flow = listOf(
                listOf(0.0, 0.0, 20.0),
                listOf(0.0, 0.0, 0.0),
                listOf(20.0, 0.0, 0.0)
            )
        )

        val result = CraftEngine.runCraftSync(project)
        assertEquals(CraftEngine.cellsOf(project.initialGrid, 1), CraftEngine.cellsOf(result.finalGrid, 1))
        assertEquals(
            CraftEngine.cellsOf(project.initialGrid, CraftEngine.BLOCKED),
            CraftEngine.cellsOf(result.finalGrid, CraftEngine.BLOCKED)
        )
    }

    @Test
    fun generatedCandidatesPreserveAreaForEqualAndUnequalSwaps() {
        val dataset = ExampleCalculation.createProject()
        for (i in 1..4) {
            for (j in i + 1..4) {
                CraftEngine.generateSwapCandidates(
                    dataset.initialGrid, i, j, dataset.cellWidth, dataset.cellHeight
                ).forEach { candidate ->
                    assertEquals(
                        CraftEngine.countOf(dataset.initialGrid, i),
                        CraftEngine.countOf(candidate.grid, i)
                    )
                    assertEquals(
                        CraftEngine.countOf(dataset.initialGrid, j),
                        CraftEngine.countOf(candidate.grid, j)
                    )
                }
            }
        }

        val unequal = listOf(
            listOf(1, 1, 1, 2),
            listOf(1, 1, 2, 2)
        )
        CraftEngine.generateSwapCandidates(unequal, 1, 2).forEach { candidate ->
            assertEquals(5, CraftEngine.countOf(candidate.grid, 1))
            assertEquals(3, CraftEngine.countOf(candidate.grid, 2))
        }
    }

    @Test
    fun fragmentedPrimaryCutIsRejectedAndFallbackCanBeFeasible() {
        val grid = listOf(
            listOf(1, 1, 1, 1, 1, 3),
            listOf(2, 1, 1, 1, 3, 3),
            listOf(2, 2, 2, 3, 3, 3),
            listOf(2, 2, 2, 3, 3, 3)
        )
        val project = project(
            departments = listOf(department("A", 8), department("B", 7), department("C", 9)),
            grid = grid
        )
        val candidates = CraftEngine.generateSwapCandidates(grid, 2, 3)

        assertTrue(candidates.size > 1)
        assertTrue(candidates.first().variant.startsWith("utama:"))
        assertTrue(
            CraftEngine.candidateRejectionReason(grid, candidates.first().grid, project, 2, 3)
                .orEmpty().contains("terfragmentasi")
        )
        assertTrue(
            candidates.drop(1).any { candidate ->
                CraftEngine.candidateRejectionReason(grid, candidate.grid, project, 2, 3) == null
            }
        )
    }

    @Test
    fun dummyCanSwapAndMayRemainFragmented() {
        val swapProject = project(
            departments = listOf(department("A", 4), department("B", 2)),
            grid = listOf(
                listOf(1, 1, 0, 2),
                listOf(1, 1, 0, 2)
            ),
            flow = listOf(listOf(0.0, 10.0), listOf(10.0, 0.0))
        )
        val result = CraftEngine.runCraftSync(swapProject)
        // The cheapest first step exchanges A with the dummy (tied with
        // B-dummy on cost, A wins the deterministic code tie-break), moving
        // the empty space to the left edge and reducing the A-B distance.
        assertEquals(
            listOf(listOf(0, 1, 1, 2), listOf(0, 1, 1, 2)),
            result.finalGrid
        )
        assertClose(30.0, result.finalCost)

        val current = listOf(
            listOf(1, 0, -1, 2),
            listOf(1, 0, 0, 2),
            listOf(0, -1, 2, 2)
        )
        val candidate = listOf(
            listOf(0, 1, -1, 2),
            listOf(0, 1, 0, 2),
            listOf(0, -1, 2, 2)
        )
        val fragmentedDummyProject = project(
            departments = listOf(department("A", 2), department("B", 4)),
            grid = current
        )
        assertFalse(CraftEngine.isContiguous(candidate, CraftEngine.DUMMY))
        assertNull(
            CraftEngine.candidateRejectionReason(
                current, candidate, fragmentedDummyProject, 1, CraftEngine.DUMMY
            )
        )
    }

    @Test
    fun validationBlocksInvalidGridMatricesValuesUnitsAndShapePolicy() {
        val valid = ExampleCalculation.createProject()
        assertTrue(CraftEngine.validateProject(valid).isValid)

        val unknownGrid = valid.copy(
            initialGrid = valid.initialGrid.mapIndexed { r, row ->
                row.mapIndexed { c, value -> if (r == 0 && c == 0) 99 else value }
            }
        )
        assertFalse(CraftEngine.validateProject(unknownGrid).isValid)

        val fragmented = project(
            departments = listOf(department("A", 2), department("B", 2)),
            grid = listOf(listOf(1, 2, 1, 2))
        )
        assertTrue(
            CraftEngine.validateProject(fragmented).errors.any { it.contains("terfragmentasi") }
        )

        assertFalse(
            CraftEngine.validateProject(valid.copy(flowMatrix = listOf(listOf(0.0)))).isValid
        )
        assertFalse(
            CraftEngine.validateProject(
                valid.copy(
                    flowMatrix = valid.flowMatrix.mapIndexed { r, row ->
                        row.mapIndexed { c, value -> if (r == 0 && c == 1) -1.0 else value }
                    }
                )
            ).isValid
        )
        assertFalse(
            CraftEngine.validateProject(
                valid.copy(
                    costMatrix = valid.costMatrix.mapIndexed { r, row ->
                        row.mapIndexed { c, value -> if (r == 0 && c == 1) Double.NaN else value }
                    }
                )
            ).isValid
        )
        assertFalse(CraftEngine.validateProject(valid.copy(cellWidth = 0.0)).isValid)
        assertFalse(CraftEngine.validateProject(valid.copy(maxIterations = 0)).isValid)
        assertFalse(CraftEngine.validateProject(valid.copy(flowUnit = " ")).isValid)
        assertFalse(CraftEngine.validateProject(valid.copy(costUnit = "")).isValid)
        assertFalse(
            CraftEngine.validateProject(
                valid.copy(shapePolicy = ShapePolicy(maxBoundingAspectRatio = 0.5))
            ).isValid
        )
        assertFalse(
            CraftEngine.validateProject(
                valid.copy(
                    shapePolicy = ShapePolicy(requireContiguousDepartments = false)
                )
            ).isValid
        )

        val onlyOneMovable = project(
            departments = listOf(
                department("A", 1, fixed = true),
                department("B", 1)
            ),
            grid = listOf(listOf(1, 2))
        )
        assertFalse(CraftEngine.validateProject(onlyOneMovable).isValid)
    }

    @Test
    fun aspectRatioCandidateIsRejected() {
        val current = listOf(
            listOf(1, 1, 2, 2),
            listOf(1, 1, 2, 2)
        )
        val candidate = listOf(
            listOf(1, 1, 1, 1),
            listOf(2, 2, 2, 2)
        )
        val project = project(
            departments = listOf(department("A", 4), department("B", 4)),
            grid = current,
            shapePolicy = ShapePolicy(maxBoundingAspectRatio = 1.5)
        )
        val reason = CraftEngine.candidateRejectionReason(current, candidate, project, 1, 2)
        assertNotNull(reason)
        assertTrue(reason.orEmpty().contains("aspek rasio"))
    }

    @Test
    fun tieBreakingIsDeterministicAndTinyImprovementIsIgnored() {
        val tieProject = project(
            departments = listOf(department("A", 1), department("B", 1), department("C", 1)),
            grid = listOf(listOf(1, 2, 3)),
            flow = listOf(
                listOf(0.0, 0.0, 10.0),
                listOf(0.0, 0.0, 0.0),
                listOf(0.0, 0.0, 0.0)
            )
        )
        val tieResult = CraftEngine.runCraftSync(tieProject)
        assertEquals(listOf(listOf(2, 1, 3)), tieResult.snapshots[1].grid)
        assertTrue(
            tieResult.snapshots[1].evaluations.single { it.isSelected }.let {
                it.deptICode == "A" && it.deptJCode == "B"
            }
        )

        val tinyProject = tieProject.copy(
            flowMatrix = listOf(
                listOf(0.0, 0.0, 1e-12),
                listOf(0.0, 0.0, 0.0),
                listOf(0.0, 0.0, 0.0)
            )
        )
        val tinyResult = CraftEngine.runCraftSync(tinyProject)
        assertEquals(0, tinyResult.iterationCount)
        assertEquals(tinyProject.initialGrid, tinyResult.finalGrid)
    }

    @Test
    fun cancelAndMaximumIterationStopReasonsAreExplicit() {
        val cancelledImmediately = CraftEngine.runCraftSync(
            ExampleCalculation.createProject(),
            isCancelled = { true }
        )
        assertTrue(cancelledImmediately.isCancelled)
        assertEquals(0, cancelledImmediately.iterationCount)
        assertTrue(cancelledImmediately.stopReason.orEmpty().contains("dibatalkan"))

        var cancelAfterFirst = false
        val cancelledAfterFirst = CraftEngine.runCraftSync(
            ExampleCalculation.createProject(),
            isCancelled = { cancelAfterFirst },
            onProgress = { snapshot ->
                if (snapshot.iterationNumber == 1 && snapshot.stopReason == null) {
                    cancelAfterFirst = true
                }
            }
        )
        assertTrue(cancelledAfterFirst.isCancelled)
        assertEquals(1, cancelledAfterFirst.iterationCount)
        assertClose(985.0, cancelledAfterFirst.finalCost)

        val limited = CraftEngine.runCraftSync(
            ExampleCalculation.createProject().copy(maxIterations = 1)
        )
        assertFalse(limited.isCancelled)
        assertEquals(1, limited.iterationCount)
        assertClose(985.0, limited.finalCost)
        assertTrue(limited.stopReason.orEmpty().contains("Maksimum iterasi"))
    }

    @Test
    fun acceptedCandidatesAndOptimizerPreserveInvariants() {
        val random = Random(20261222)
        repeat(12) { seedIndex ->
            val grid = listOf(
                listOf(1, 1, 2, 2, 0, -1),
                listOf(1, 1, 2, 2, 0, -1),
                listOf(3, 3, 3, 4, 4, 0),
                listOf(3, 3, 3, 4, 4, 0)
            )
            val departments = listOf(
                department("A", 4),
                department("B", 4),
                department("C", 6),
                department("D", 4, fixed = seedIndex % 3 == 0)
            )
            val flow = List(4) { row ->
                List(4) { col -> if (row == col) 0.0 else random.nextDouble(0.0, 10.0) }
            }
            val cost = List(4) { row ->
                List(4) { col -> if (row == col) 0.0 else random.nextDouble(0.5, 2.0) }
            }
            val project = project(departments, grid, flow, cost)

            for (i in 0..4) {
                for (j in i + 1..4) {
                    CraftEngine.generateSwapCandidates(grid, i, j).forEach { candidate ->
                        if (CraftEngine.candidateRejectionReason(
                                grid, candidate.grid, project, i, j
                            ) == null
                        ) {
                            assertEquals(
                                CraftEngine.countOf(grid, i),
                                CraftEngine.countOf(candidate.grid, i)
                            )
                            assertEquals(
                                CraftEngine.countOf(grid, j),
                                CraftEngine.countOf(candidate.grid, j)
                            )
                            assertEquals(
                                CraftEngine.cellsOf(grid, CraftEngine.BLOCKED),
                                CraftEngine.cellsOf(candidate.grid, CraftEngine.BLOCKED)
                            )
                            departments.forEachIndexed { index, dept ->
                                assertTrue(CraftEngine.isContiguous(candidate.grid, index + 1))
                                if (dept.isFixed) {
                                    assertEquals(
                                        CraftEngine.cellsOf(grid, index + 1),
                                        CraftEngine.cellsOf(candidate.grid, index + 1)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val result = CraftEngine.runCraftSync(project)
            departments.forEachIndexed { index, dept ->
                assertEquals(dept.areaCells, CraftEngine.countOf(result.finalGrid, index + 1))
                assertTrue(CraftEngine.isContiguous(result.finalGrid, index + 1))
                val ratio = CraftEngine.entityGeometry(
                    result.finalGrid, index + 1, project.cellWidth, project.cellHeight
                )!!.boundingAspectRatio
                assertTrue(ratio <= 4.0 + 1e-9)
            }
            assertEquals(
                CraftEngine.cellsOf(grid, CraftEngine.BLOCKED),
                CraftEngine.cellsOf(result.finalGrid, CraftEngine.BLOCKED)
            )
            assertTrue(result.finalCost <= result.initialCost + 1e-9)
        }
    }
}
