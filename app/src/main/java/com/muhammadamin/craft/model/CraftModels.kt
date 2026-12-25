package com.muhammadamin.craft.model

import java.util.UUID

data class UserProfile(
    val fullName: String,
    val institution: String,
    val nim: String,
    val darkTheme: Boolean = false
)

data class Department(
    val id: String = UUID.randomUUID().toString(),
    val code: String,
    val name: String,
    val areaCells: Int,
    /**
     * Legacy fields kept only so projects saved by older versions remain readable.
     * They are not authoritative and are not used by the CRAFT engine; physical
     * area and bounding-box dimensions are derived from the grid instead.
     */
    val widthDim: Double = 0.0,
    val lengthDim: Double = 0.0,
    val isFixed: Boolean = false,
    val notes: String = "",
    val colorIndex: Int = 0
)

/**
 * Shape constraints applied to every candidate layout.
 *
 * Real departments must stay in one contiguous block. A null
 * [maxBoundingAspectRatio] disables the bounding-box aspect-ratio limit.
 */
data class ShapePolicy(
    val requireContiguousDepartments: Boolean = true,
    val maxBoundingAspectRatio: Double? = 4.0
)

enum class OptimizationMethod(val displayName: String) {
    TRADITIONAL("CRAFT Tradisional"),
    SEQUENTIAL("Sequential (Urutan Departemen)")
}

enum class ExchangeMode(val displayName: String) {
    TWO_WAY("2-way / 2-change"),
    TWO_AND_THREE_WAY("2-way + 3-way / 2-change + 3-change")
}

/**
 * Per-project optimization choices. Defaults deliberately preserve the
 * original behaviour: traditional CRAFT, one start from the user's layout,
 * and 2-way exchanges only.
 *
 * [sequenceDepartmentIds] is the sequential aisle order. Department IDs are
 * used instead of positions/codes so renaming a department does not lose the
 * order. Missing IDs are appended in department-data order by the engine.
 */
data class OptimizationSettings(
    val method: OptimizationMethod = OptimizationMethod.TRADITIONAL,
    val exchangeMode: ExchangeMode = ExchangeMode.TWO_WAY,
    val startCount: Int = 1,
    val seed: Long = 20261222L,
    val bandWidthCells: Int = 2,
    val sequenceDepartmentIds: List<String> = emptyList()
)

/**
 * An external fixed point, for example a dock, entrance, lift, or utility
 * connection. Coordinates use the same origin as department centroids:
 * x increases to the right and y increases upward from the bottom-left of
 * the grid, in the project's distance unit.
 *
 * Flow/cost arrays are aligned with [CraftProject.departments]. The "to"
 * arrays describe fixed point -> department movement and the "from" arrays
 * describe department -> fixed point movement. Cost remains cost per unit
 * flow per unit distance.
 */
data class FixedPoint(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val x: Double,
    val y: Double,
    val flowToDepartments: List<Double> = emptyList(),
    val costToDepartments: List<Double> = emptyList(),
    val flowFromDepartments: List<Double> = emptyList(),
    val costFromDepartments: List<Double> = emptyList()
)

data class CostBreakdown(
    val departmentCost: Double,
    val fixedPointCost: Double
) {
    val totalCost: Double get() = departmentCost + fixedPointCost
}

data class CraftProject(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val description: String = "",
    val rows: Int = 4,
    val cols: Int = 8,
    val cellWidth: Double = 10.0,
    val cellHeight: Double = 10.0,
    val maxIterations: Int = 100,
    val distanceUnit: String = "m",
    /** Unit of every flow-matrix entry, for example trips/day. */
    val flowUnit: String = "perjalanan/hari",
    /**
     * Unit of every cost-matrix entry. This must be a cost per unit of flow
     * per unit of distance, not a total handling cost per trip.
     */
    val costUnit: String = "Rp/(perjalanan·m)",
    val shapePolicy: ShapePolicy = ShapePolicy(),
    val departments: List<Department>,
    val flowMatrix: List<List<Double>>,
    val costMatrix: List<List<Double>>,
    /**
     * Grid encoding: values > 0 are 1-based department indexes, 0 is the
     * movable dummy department (empty space), and -1 is a blocked/fixed cell.
     */
    val initialGrid: List<List<Int>>,
    val fixedPoints: List<FixedPoint> = emptyList(),
    val optimizationSettings: OptimizationSettings = OptimizationSettings(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class CentroidInfo(
    val deptIndex: Int,
    val deptCode: String,
    val deptName: String,
    val x: Double,
    val y: Double,
    val cellCount: Int
)

/** Geometry derived from the cells an entity occupies in a grid. */
data class EntityGeometry(
    val entityValue: Int,
    val cellCount: Int,
    val physicalArea: Double,
    val boundingWidth: Double,
    val boundingHeight: Double,
    val boundingAspectRatio: Double,
    val minRow: Int,
    val maxRow: Int,
    val minCol: Int,
    val maxCol: Int
)

data class PairEvaluation(
    val deptICode: String,
    val deptJCode: String,
    val status: String,
    val totalCost: Double?,
    val isSelected: Boolean = false,
    /** Description of the unequal-area cut variant, when applicable. */
    val variant: String? = null,
    /** Full candidate label for 3-way/sequential candidates. */
    val candidateLabel: String? = null
)

data class IterationSnapshot(
    val iterationNumber: Int,
    val title: String,
    val swapDescription: String,
    val totalCost: Double,
    val grid: List<List<Int>>,
    val centroids: List<CentroidInfo>,
    val distanceMatrix: List<List<Double>>,
    val totalCostMatrix: List<List<Double>>,
    val evaluations: List<PairEvaluation> = emptyList(),
    val stopReason: String? = null,
    val startNumber: Int = 1,
    /** Department codes in sequential order; empty for traditional CRAFT. */
    val sequence: List<String> = emptyList(),
    val departmentCost: Double = totalCost,
    val fixedPointCost: Double = 0.0
)

data class LayoutAlternative(
    val rank: Int,
    val startNumber: Int,
    val grid: List<List<Int>>,
    val totalCost: Double,
    val departmentCost: Double,
    val fixedPointCost: Double,
    val sequence: List<String> = emptyList(),
    val iterationCount: Int = 0,
    val stopReason: String? = null,
    val isCancelled: Boolean = false
)

data class SimulationResult(
    val id: String = UUID.randomUUID().toString(),
    val projectId: String,
    val projectName: String,
    val initialCost: Double,
    val finalCost: Double,
    val absoluteSavings: Double,
    val percentageSavings: Double,
    val iterationCount: Int,
    val initialGrid: List<List<Int>>,
    val finalGrid: List<List<Int>>,
    val departments: List<Department>,
    val flowMatrix: List<List<Double>>,
    val unitCostMatrix: List<List<Double>>,
    val snapshots: List<IterationSnapshot>,
    val multiStartCount: Int = 1,
    val bestStartNumber: Int = 1,
    val singleStartFinalCost: Double = 0.0,
    /** Why the search stopped; null only for results created by older code. */
    val stopReason: String? = null,
    val isCancelled: Boolean = false,
    val warnings: List<String> = emptyList(),
    val method: OptimizationMethod = OptimizationMethod.TRADITIONAL,
    val exchangeMode: ExchangeMode = ExchangeMode.TWO_WAY,
    val seed: Long = OptimizationSettings().seed,
    val startsRequested: Int = multiStartCount,
    val startsCompleted: Int = multiStartCount,
    val alternatives: List<LayoutAlternative> = emptyList(),
    val finalSequence: List<String> = emptyList(),
    val initialDepartmentCost: Double = initialCost,
    val initialFixedPointCost: Double = 0.0,
    val finalDepartmentCost: Double = finalCost,
    val finalFixedPointCost: Double = 0.0,
    val fixedPoints: List<FixedPoint> = emptyList(),
    val bandWidthCells: Int? = null,
    val createdAt: Long = System.currentTimeMillis()
)

enum class ReportType(val displayName: String, val code: String) {
    QUICK("Laporan Ringkas", "QUICK"),
    FULL("Laporan Teknis Lengkap (A4)", "FULL")
}

data class SavedReport(
    val id: String = UUID.randomUUID().toString(),
    val reportCode: String,
    val simulationId: String,
    val projectId: String,
    val projectName: String,
    val reportType: ReportType,
    val filePath: String,
    val authorName: String,
    val authorInstitution: String,
    val authorNim: String,
    val initialCost: Double,
    val finalCost: Double,
    val percentageSavings: Double,
    val createdAt: Long = System.currentTimeMillis()
)
