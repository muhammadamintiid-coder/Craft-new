package com.muhammadamin.craft.engine

import com.muhammadamin.craft.model.CentroidInfo
import com.muhammadamin.craft.model.CostBreakdown
import com.muhammadamin.craft.model.CraftProject
import com.muhammadamin.craft.model.EntityGeometry
import com.muhammadamin.craft.model.ExchangeMode
import com.muhammadamin.craft.model.IterationSnapshot
import com.muhammadamin.craft.model.LayoutAlternative
import com.muhammadamin.craft.model.OptimizationMethod
import com.muhammadamin.craft.model.PairEvaluation
import com.muhammadamin.craft.model.SimulationResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlin.math.abs
import kotlin.math.max
import kotlin.random.Random

/**
 * Facility-layout heuristics used by this app.
 *
 * Traditional CRAFT uses 2-way pairwise exchange by default, with optional
 * bounded 3-way candidates. Sequential layout builds a serpentine aisle
 * layout from a department sequence and improves that sequence with
 * 2-change and optional 3-change moves. Both use steepest descent and exact
 * objective evaluation of each feasible candidate grid. Optional seeded
 * multi-start keeps several unique local optima.
 *
 * Grid values: > 0 department index, 0 dummy department, -1 blocked cell.
 * Results are local optima / best found, not guaranteed global optima.
 */
object CraftEngine {
    const val MAXD = 15
    const val MAXG = 30
    const val DUMMY = 0
    const val BLOCKED = -1

    const val MULTI_START_ENABLED = true
    const val MAX_STARTS = 50
    const val MAX_THREE_WAY_CANDIDATES_PER_ITERATION = 240
    const val MAX_RANDOM_START_ATTEMPTS = 100

    val PASTEL_PALETTE_HEX = listOf(
        0xFFFFC7CE,
        0xFFC6E0B4,
        0xFFBDD7EE,
        0xFFFFE699,
        0xFFD9B2FF,
        0xFFB4E6E6,
        0xFFF8CBAD,
        0xFFC8C8C8,
        0xFFFFFF99,
        0xFFA9D08E,
        0xFF9BC2E6,
        0xFFF4B084,
        0xFFCCC0DA,
        0xFF92D0C8,
        0xFFFFD966
    )

    data class ValidationReport(
        val isValid: Boolean,
        val errors: List<String>,
        val warnings: List<String>
    )

    data class SwapCandidate(
        val grid: List<List<Int>>,
        val variant: String
    )

    private data class EvaluatedCandidate(
        val entities: List<Int>,
        val label: String,
        val codeI: String,
        val codeJ: String,
        val grid: List<List<Int>>,
        val variant: String?,
        val totalCost: Double,
        val baseStatus: String,
        val sequence: List<Int>? = null
    )

    data class SequentialConstruction(
        val grid: List<List<Int>>?,
        val sequence: List<Int>,
        val error: String? = null
    ) {
        val isFeasible: Boolean get() = grid != null && error == null
    }

    fun validateProject(project: CraftProject): ValidationReport {
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        val n = project.departments.size

        if (project.rows !in 1..MAXG || project.cols !in 1..MAXG) {
            errors.add(
                "Ukuran grid harus antara 1x1 hingga ${MAXG}x${MAXG} " +
                    "(saat ini ${project.rows}x${project.cols})."
            )
        }
        if (n !in 2..MAXD) {
            errors.add("Jumlah departemen harus antara 2 hingga $MAXD (saat ini $n).")
        }
        if (project.maxIterations !in 1..10_000) {
            errors.add("Maksimum iterasi harus berada pada rentang 1 sampai 10.000.")
        }
        if (!project.cellWidth.isFinite() || !project.cellHeight.isFinite() ||
            project.cellWidth <= 0.0 || project.cellHeight <= 0.0
        ) {
            errors.add("Dimensi sel harus berupa angka valid dan lebih besar dari 0.")
        }
        val maxAspect = project.shapePolicy.maxBoundingAspectRatio
        if (maxAspect != null && (!maxAspect.isFinite() || maxAspect < 1.0)) {
            errors.add("Batas aspek rasio harus kosong (nonaktif) atau angka valid minimal 1,0.")
        }
        if (!project.shapePolicy.requireContiguousDepartments) {
            errors.add("Kebijakan kontinuitas departemen wajib aktif pada CRAFT P1.")
        }
        if (project.distanceUnit.isBlank() || project.flowUnit.isBlank() ||
            project.costUnit.isBlank()
        ) {
            errors.add("Satuan jarak, flow, dan cost tidak boleh kosong.")
        }

        val gridShapeValid = project.initialGrid.size == project.rows &&
            project.initialGrid.all { it.size == project.cols }
        if (!gridShapeValid) {
            errors.add("Dimensi grid aktual tidak sesuai parameter baris dan kolom.")
        }
        project.initialGrid.forEachIndexed { r, row ->
            row.forEachIndexed { c, value ->
                if (value !in BLOCKED..n) {
                    errors.add(
                        "Grid memiliki kode tidak dikenal pada baris ${r + 1}, kolom ${c + 1}: $value. " +
                            "Gunakan -1 (terblokir), 0 (dummy), atau indeks departemen."
                    )
                }
            }
        }

        val codes = mutableSetOf<String>()
        project.departments.forEachIndexed { idx, dept ->
            val cleanCode = dept.code.trim().uppercase()
            if (cleanCode.isEmpty()) {
                errors.add("Departemen ke-${idx + 1} belum memiliki kode.")
            } else if (!codes.add(cleanCode)) {
                errors.add("Kode departemen ganda terdeteksi: '$cleanCode'.")
            }
            if (dept.areaCells <= 0) {
                errors.add("Luas sel departemen ${dept.code} harus positif.")
            }
            val actualCells = countOf(project.initialGrid, idx + 1)
            if (actualCells == 0) {
                errors.add("Departemen ${dept.code} belum ditempatkan pada grid.")
            } else if (actualCells != dept.areaCells) {
                errors.add(
                    "Luas grid departemen ${dept.code} ($actualCells sel) tidak sama " +
                        "dengan target luas (${dept.areaCells} sel)."
                )
            }
            if (actualCells > 0 && project.shapePolicy.requireContiguousDepartments &&
                !isContiguous(project.initialGrid, idx + 1)
            ) {
                errors.add(
                    "Departemen ${dept.code} terfragmentasi pada layout awal; " +
                        "jadikan satu blok kontinu sebelum simulasi."
                )
            }
            if (actualCells > 0 && maxAspect != null) {
                val ratio = entityGeometry(
                    project.initialGrid, idx + 1, project.cellWidth, project.cellHeight
                )?.boundingAspectRatio
                if (ratio != null && ratio > maxAspect + 1e-9) {
                    warnings.add(
                        "Aspek rasio bounding box awal departemen ${dept.code} " +
                            "${formatRatio(ratio)}:1 melebihi batas ${formatRatio(maxAspect)}:1; " +
                            "kandidat yang melibatkan departemen ini harus memperbaikinya."
                    )
                } else if (ratio != null && ratio >= maxAspect * 0.9) {
                    warnings.add(
                        "Aspek rasio bounding box awal departemen ${dept.code} " +
                            "${formatRatio(ratio)}:1 mendekati batas ${formatRatio(maxAspect)}:1."
                    )
                }
            }
        }

        validateSettingsAndFixedPoints(project, errors, warnings)

        val dummyCells = countOf(project.initialGrid, DUMMY)
        val movableEntities = project.departments.count { !it.isFixed } +
            if (dummyCells > 0) 1 else 0
        if (movableEntities < 2) {
            errors.add(
                "Minimal dua entitas movable diperlukan untuk pertukaran; " +
                    "dummy dihitung sebagai satu entitas bila sel dummy ada."
            )
        }
        if (dummyCells == 0) {
            warnings.add("Tidak ada sel dummy; ruang gerak pertukaran lebih terbatas.")
        }

        val matrixShapeValid = project.flowMatrix.size == n && project.costMatrix.size == n &&
            project.flowMatrix.all { it.size == n } && project.costMatrix.all { it.size == n }
        if (!matrixShapeValid) {
            errors.add("Ukuran Matriks Flow dan Cost harus ${n}x${n} sesuai jumlah departemen.")
        } else {
            project.flowMatrix.forEachIndexed { i, row ->
                row.forEachIndexed { j, value ->
                    if (!value.isFinite() || value < 0.0) {
                        errors.add("Nilai Flow ${codeOf(project, i + 1)} ke ${codeOf(project, j + 1)} harus valid dan tidak negatif.")
                    }
                }
            }
            project.costMatrix.forEachIndexed { i, row ->
                row.forEachIndexed { j, value ->
                    if (!value.isFinite() || value < 0.0) {
                        errors.add("Nilai Cost ${codeOf(project, i + 1)} ke ${codeOf(project, j + 1)} harus valid dan tidak negatif.")
                    }
                }
            }
            if ((0 until n).any { project.flowMatrix[it][it] != 0.0 || project.costMatrix[it][it] != 0.0 }) {
                warnings.add("Nilai diagonal Flow/Cost diabaikan karena perpindahan ke departemen sendiri tidak dihitung.")
            }
            val offDiagonalFlow = project.flowMatrix.indices.sumOf { i ->
                project.flowMatrix[i].indices.filter { it != i }.sumOf { j -> project.flowMatrix[i][j] }
            }
            val offDiagonalCost = project.costMatrix.indices.sumOf { i ->
                project.costMatrix[i].indices.filter { it != i }.sumOf { j -> project.costMatrix[i][j] }
            }
            if (offDiagonalFlow == 0.0 || offDiagonalCost == 0.0) {
                warnings.add("Seluruh Flow atau Cost di luar diagonal bernilai nol; objective tidak dapat membedakan layout.")
            }
        }

        if (errors.isEmpty() && eligiblePairs(project.initialGrid, project).isEmpty()) {
            warnings.add("Tidak ada pasangan movable yang luasnya sama atau berbatasan sisi pada layout awal.")
        }

        return ValidationReport(errors.isEmpty(), errors, warnings)
    }

    private fun validateSettingsAndFixedPoints(
        project: CraftProject,
        errors: MutableList<String>,
        warnings: MutableList<String>
    ) {
        val settings = project.optimizationSettings
        if (settings.startCount !in 1..MAX_STARTS) {
            errors.add("Jumlah start harus antara 1 dan $MAX_STARTS.")
        }
        if (settings.method == OptimizationMethod.SEQUENTIAL &&
            settings.bandWidthCells !in 1..project.rows.coerceAtLeast(1)
        ) {
            errors.add(
                "Lebar band sequential harus antara 1 dan ${project.rows} sel " +
                    "(setinggi grid)."
            )
        } else if (settings.bandWidthCells < 1) {
            errors.add("Lebar band sequential harus positif.")
        }
        val knownIds = project.departments.map { it.id }.toSet()
        if (settings.sequenceDepartmentIds.size !=
            settings.sequenceDepartmentIds.distinct().size
        ) {
            errors.add("Urutan sequential mengandung departemen ganda.")
        }
        if (settings.sequenceDepartmentIds.any { it !in knownIds }) {
            errors.add("Urutan sequential mengandung departemen yang tidak dikenal.")
        }
        if (settings.method == OptimizationMethod.SEQUENTIAL &&
            settings.sequenceDepartmentIds.isNotEmpty() &&
            settings.sequenceDepartmentIds.size < project.departments.size
        ) {
            warnings.add(
                "Urutan sequential belum memuat semua departemen; departemen yang " +
                    "belum ada ditambahkan mengikuti urutan data."
            )
        }
        if (settings.exchangeMode == ExchangeMode.TWO_AND_THREE_WAY &&
            project.departments.size > 8
        ) {
            warnings.add(
                "Mode 3-way/3-change dengan ${project.departments.size} departemen " +
                    "dapat lambat; kandidat 3-way dibatasi " +
                    "$MAX_THREE_WAY_CANDIDATES_PER_ITERATION per iterasi."
            )
        }
        if (project.fixedPoints.size > 20) {
            errors.add("Maksimum 20 titik tetap eksternal didukung.")
        }
        val fixedNames = mutableSetOf<String>()
        project.fixedPoints.forEachIndexed { index, point ->
            val label = point.name.ifBlank { "ke-${index + 1}" }
            if (point.name.isBlank()) {
                errors.add("Nama titik tetap ke-${index + 1} tidak boleh kosong.")
            } else if (!fixedNames.add(point.name.trim().lowercase())) {
                errors.add("Nama titik tetap ganda: '${point.name}'.")
            }
            if (!point.x.isFinite() || !point.y.isFinite()) {
                errors.add("Koordinat titik tetap $label harus berupa angka valid.")
            }
            val arrays = listOf(
                "flow titik ke departemen" to point.flowToDepartments,
                "cost titik ke departemen" to point.costToDepartments,
                "flow departemen ke titik" to point.flowFromDepartments,
                "cost departemen ke titik" to point.costFromDepartments
            )
            arrays.forEach { (arrayName, values) ->
                if (values.size != project.departments.size) {
                    errors.add(
                        "Data $arrayName pada titik tetap $label harus berisi " +
                            "${project.departments.size} nilai sesuai departemen."
                    )
                } else if (values.any { !it.isFinite() || it < 0.0 }) {
                    errors.add(
                        "Nilai $arrayName pada titik tetap $label harus valid dan tidak negatif."
                    )
                }
            }
        }
    }

    /**
     * Method-aware validation. Traditional CRAFT requires the user's grid.
     * Sequential layout is constructed from the sequence, so movable
     * departments do not need to be pre-drawn; blocked cells and departments
     * marked fixed-location must already be drawn exactly and are preserved.
     */
    fun validateOptimizationProject(project: CraftProject): ValidationReport {
        if (project.optimizationSettings.method == OptimizationMethod.TRADITIONAL) {
            return validateProject(project)
        }
        val base = validateProject(project)
        val movableCodes = project.departments.filter { !it.isFixed }.map { it.code }.toSet()
        val errors = base.errors.filterNot { error ->
            movableCodes.any { code ->
                error.startsWith("Departemen $code belum ditempatkan") ||
                    error.startsWith("Luas grid departemen $code") ||
                    error.startsWith("Departemen $code terfragmentasi")
            } || error.startsWith("Minimal dua entitas movable")
        }.toMutableList()
        val warnings = base.warnings.filterNot { warning ->
            movableCodes.any { code ->
                warning.startsWith("Aspek rasio bounding box awal departemen $code")
            }
        }.toMutableList()

        val movableDepartments = project.departments.count { !it.isFixed }
        if (movableDepartments < 2) {
            errors.add(
                "Sequential memerlukan minimal dua departemen yang urutannya dapat diubah; " +
                    "departemen tetap mempertahankan indeks urutan dan lokasinya."
            )
        }
        if (errors.isEmpty()) {
            val construction = buildSequentialLayout(
                project,
                normalizedSequence(project),
                project.optimizationSettings.bandWidthCells
            )
            if (!construction.isFeasible) {
                errors.add(
                    construction.error
                        ?: "Layout sequential awal tidak layak dibangun."
                )
            }
        }
        return ValidationReport(errors.isEmpty(), errors, warnings)
    }

    /** Department indexes (1-based) in sequential order, completed if needed. */
    fun normalizedSequence(project: CraftProject): List<Int> {
        val byId = project.departments.withIndex().associate { it.value.id to it.index + 1 }
        val sequence = project.optimizationSettings.sequenceDepartmentIds
            .mapNotNull { byId[it] }
            .distinct()
            .toMutableList()
        project.departments.indices.forEach { index ->
            val entity = index + 1
            if (entity !in sequence) sequence.add(entity)
        }
        return sequence
    }

    fun sequenceCodes(project: CraftProject, sequence: List<Int>): List<String> =
        sequence.map { codeOf(project, it) }

    /**
     * Builds a serpentine aisle layout.
     *
     * Bands are horizontal strips [bandWidthCells] rows high. Inside a band
     * the serpentine path snakes column by column; the next band is traversed
     * from the opposite side. Movable departments receive contiguous
     * segments of that path in sequence order; leftover path cells become
     * dummy space.
     *
     * Adaptation to this app's grid constraints: blocked cells are never
     * used and a department marked fixed keeps both its sequence index and
     * its drawn location. If those preserved cells split a constructed
     * department or violate the aspect policy, construction is reported
     * infeasible instead of silently returning an invalid layout.
     */
    fun buildSequentialLayout(
        project: CraftProject,
        sequence: List<Int> = normalizedSequence(project),
        bandWidthCells: Int = project.optimizationSettings.bandWidthCells
    ): SequentialConstruction {
        val n = project.departments.size
        if (sequence.size != n || sequence.toSet() != (1..n).toSet()) {
            return SequentialConstruction(
                null, sequence,
                "Urutan sequential harus memuat setiap departemen tepat satu kali."
            )
        }
        if (bandWidthCells !in 1..project.rows.coerceAtLeast(1)) {
            return SequentialConstruction(
                null, sequence,
                "Lebar band sequential harus antara 1 dan ${project.rows} sel."
            )
        }
        if (project.initialGrid.size != project.rows ||
            project.initialGrid.any { it.size != project.cols }
        ) {
            return SequentialConstruction(
                null, sequence,
                "Dimensi grid aktual tidak sesuai parameter baris dan kolom."
            )
        }

        val grid = MutableList(project.rows) { r ->
            MutableList(project.cols) { c ->
                val value = project.initialGrid[r][c]
                when {
                    value == BLOCKED -> BLOCKED
                    value in 1..n && project.departments[value - 1].isFixed -> value
                    else -> DUMMY
                }
            }
        }
        // Fixed-location departments must already be exact; sequential
        // construction never invents a new location for them.
        project.departments.forEachIndexed { index, department ->
            if (department.isFixed) {
                val actual = countOf(project.initialGrid, index + 1)
                if (actual != department.areaCells) {
                    return SequentialConstruction(
                        null, sequence,
                        "Departemen tetap ${department.code} harus sudah tergambar " +
                            "${department.areaCells} sel sebelum Sequential dijalankan " +
                            "(saat ini $actual sel)."
                    )
                }
                if (!isContiguous(project.initialGrid, index + 1)) {
                    return SequentialConstruction(
                        null, sequence,
                        "Departemen tetap ${department.code} terfragmentasi pada grid; " +
                            "perbaiki lokasinya sebelum Sequential dijalankan."
                    )
                }
            }
        }

        val path = mutableListOf<Pair<Int, Int>>()
        var bandStart = 0
        var bandIndex = 0
        while (bandStart < project.rows) {
            val bandEnd = minOf(project.rows, bandStart + bandWidthCells)
            val columns = if (bandIndex % 2 == 0) {
                (0 until project.cols).toList()
            } else {
                (project.cols - 1 downTo 0).toList()
            }
            columns.forEachIndexed { columnPosition, c ->
                val rows = if (columnPosition % 2 == 0) {
                    (bandStart until bandEnd).toList()
                } else {
                    (bandEnd - 1 downTo bandStart).toList()
                }
                for (r in rows) {
                    if (grid[r][c] == DUMMY) path.add(r to c)
                }
            }
            bandStart = bandEnd
            bandIndex++
        }

        val movableArea = sequence
            .filter { !project.departments[it - 1].isFixed }
            .sumOf { project.departments[it - 1].areaCells }
        if (movableArea > path.size) {
            return SequentialConstruction(
                null, sequence,
                "Total luas departemen movable ($movableArea sel) melebihi sel yang " +
                    "tersedia di luar sel terblokir/departemen tetap (${path.size} sel)."
            )
        }

        var cursor = 0
        for (entity in sequence) {
            val department = project.departments[entity - 1]
            if (department.isFixed) continue
            repeat(department.areaCells) {
                val (r, c) = path[cursor++]
                grid[r][c] = entity
            }
        }
        val resultGrid = grid.map { it.toList() }
        for (entity in sequence) {
            val department = project.departments[entity - 1]
            if (!isContiguous(resultGrid, entity)) {
                return SequentialConstruction(
                    null, sequence,
                    "Konstruksi sequential membuat departemen ${department.code} " +
                        "terfragmentasi, kemungkinan karena sel terblokir/departemen " +
                        "tetap memotong jalur band. Ubah lebar band, urutan, atau " +
                        "posisi sel terblokir/tetap."
                )
            }
            val maxAspect = project.shapePolicy.maxBoundingAspectRatio
            if (maxAspect != null) {
                val ratio = entityGeometry(
                    resultGrid, entity, project.cellWidth, project.cellHeight
                )?.boundingAspectRatio
                if (ratio != null && ratio > maxAspect + 1e-9) {
                    return SequentialConstruction(
                        null, sequence,
                        "Konstruksi sequential membuat aspek rasio departemen " +
                            "${department.code} ${formatRatio(ratio)}:1, melebihi batas " +
                            "${formatRatio(maxAspect)}:1. Ubah lebar band/urutan atau " +
                            "kebijakan bentuk."
                    )
                }
            }
        }
        return SequentialConstruction(resultGrid, sequence)
    }


    fun countOf(grid: List<List<Int>>, entityValue: Int): Int =
        grid.sumOf { row -> row.count { it == entityValue } }

    fun cellsOf(grid: List<List<Int>>, entityValue: Int): List<Pair<Int, Int>> {
        val cells = mutableListOf<Pair<Int, Int>>()
        grid.forEachIndexed { r, row ->
            row.forEachIndexed { c, value -> if (value == entityValue) cells.add(r to c) }
        }
        return cells
    }

    fun isContiguous(grid: List<List<Int>>, entityValue: Int): Boolean {
        val cells = cellsOf(grid, entityValue).toSet()
        if (cells.isEmpty()) return false
        val visited = mutableSetOf(cells.first())
        val queue = ArrayDeque<Pair<Int, Int>>()
        queue.add(cells.first())
        while (queue.isNotEmpty()) {
            val (r, c) = queue.removeFirst()
            listOf(r - 1 to c, r + 1 to c, r to c - 1, r to c + 1).forEach { next ->
                if (next in cells && visited.add(next)) queue.add(next)
            }
        }
        return visited.size == cells.size
    }

    /** Backward-compatible name used by older UI code. */
    fun isDepartmentContiguous(grid: List<List<Int>>, deptId: Int): Boolean =
        isContiguous(grid, deptId)

    fun entityGeometry(
        grid: List<List<Int>>,
        entityValue: Int,
        cellWidth: Double,
        cellHeight: Double
    ): EntityGeometry? {
        val cells = cellsOf(grid, entityValue)
        if (cells.isEmpty()) return null
        val minRow = cells.minOf { it.first }
        val maxRow = cells.maxOf { it.first }
        val minCol = cells.minOf { it.second }
        val maxCol = cells.maxOf { it.second }
        val width = (maxCol - minCol + 1) * cellWidth
        val height = (maxRow - minRow + 1) * cellHeight
        val shorter = minOf(width, height)
        return EntityGeometry(
            entityValue = entityValue,
            cellCount = cells.size,
            physicalArea = cells.size * cellWidth * cellHeight,
            boundingWidth = width,
            boundingHeight = height,
            boundingAspectRatio = if (shorter > 0.0) max(width, height) / shorter else Double.POSITIVE_INFINITY,
            minRow = minRow,
            maxRow = maxRow,
            minCol = minCol,
            maxCol = maxCol
        )
    }

    fun computeCentroids(grid: List<List<Int>>, project: CraftProject): List<CentroidInfo> {
        val n = project.departments.size
        val rowCount = grid.size
        val sx = DoubleArray(n + 1)
        val sy = DoubleArray(n + 1)
        val counts = IntArray(n + 1)
        grid.forEachIndexed { r, row ->
            row.forEachIndexed { c, value ->
                if (value in 1..n) {
                    sx[value] += (c + 0.5) * project.cellWidth
                    sy[value] += (rowCount - r - 0.5) * project.cellHeight
                    counts[value]++
                }
            }
        }
        return (1..n).map { i ->
            val dept = project.departments[i - 1]
            CentroidInfo(
                deptIndex = i,
                deptCode = dept.code,
                deptName = dept.name,
                x = if (counts[i] > 0) sx[i] / counts[i] else 0.0,
                y = if (counts[i] > 0) sy[i] / counts[i] else 0.0,
                cellCount = counts[i]
            )
        }
    }

    fun rectilinearDistance(a: CentroidInfo, b: CentroidInfo): Double =
        abs(a.x - b.x) + abs(a.y - b.y)

    fun computeMatrices(
        centroids: List<CentroidInfo>,
        flowMatrix: List<List<Double>>,
        costMatrix: List<List<Double>>
    ): Pair<List<List<Double>>, List<List<Double>>> {
        val n = centroids.size
        val distances = MutableList(n) { MutableList(n) { 0.0 } }
        val costs = MutableList(n) { MutableList(n) { 0.0 } }
        for (i in 0 until n) {
            for (j in 0 until n) {
                if (i != j && centroids[i].cellCount > 0 && centroids[j].cellCount > 0) {
                    val distance = rectilinearDistance(centroids[i], centroids[j])
                    distances[i][j] = distance
                    val flow = flowMatrix.getOrNull(i)?.getOrNull(j) ?: 0.0
                    val unitCost = costMatrix.getOrNull(i)?.getOrNull(j) ?: 0.0
                    costs[i][j] = flow * unitCost * distance
                }
            }
        }
        return distances to costs
    }

    fun costBreakdown(grid: List<List<Int>>, project: CraftProject): CostBreakdown {
        val centroids = computeCentroids(grid, project)
        val (_, costMatrix) = computeMatrices(
            centroids, project.flowMatrix, project.costMatrix
        )
        val departmentCost = costMatrix.sumOf { row -> row.sum() }
        var fixedPointCost = 0.0
        project.fixedPoints.forEach { point ->
            centroids.forEachIndexed { index, centroid ->
                if (centroid.cellCount == 0) return@forEachIndexed
                val distance = abs(centroid.x - point.x) + abs(centroid.y - point.y)
                val flowTo = point.flowToDepartments.getOrNull(index) ?: 0.0
                val costTo = point.costToDepartments.getOrNull(index) ?: 0.0
                val flowFrom = point.flowFromDepartments.getOrNull(index) ?: 0.0
                val costFrom = point.costFromDepartments.getOrNull(index) ?: 0.0
                fixedPointCost += (flowTo * costTo + flowFrom * costFrom) * distance
            }
        }
        return CostBreakdown(departmentCost, fixedPointCost)
    }

    fun totalCost(grid: List<List<Int>>, project: CraftProject): Double =
        costBreakdown(grid, project).totalCost

    fun isAdjacent(grid: List<List<Int>>, i: Int, j: Int): Boolean {
        grid.forEachIndexed { r, row ->
            row.forEachIndexed { c, value ->
                if (value == i) {
                    val neighbours = listOf(r - 1 to c, r + 1 to c, r to c - 1, r to c + 1)
                    if (neighbours.any { (nr, nc) -> grid.getOrNull(nr)?.getOrNull(nc) == j }) {
                        return true
                    }
                }
            }
        }
        return false
    }

    /** Compatibility overload; row/column counts are derived from the grid. */
    fun isAdjacent(grid: List<List<Int>>, i: Int, j: Int, nR: Int, nC: Int): Boolean =
        isAdjacent(grid, i, j)

    /**
     * Generates the distinct candidate grids for exchanging two entities.
     * Equal-area entities swap shapes exactly. For unequal areas the first
     * candidate is the deterministic primary cut (major axis of the larger
     * territory, remainder retained toward the smaller entity), which keeps
     * the textbook regression sequence stable. The remaining axis/side
     * combinations are feasibility fallbacks used only when the primary cut
     * is rejected, for example because it fragments a department.
     */
    fun generateSwapCandidates(
        grid: List<List<Int>>,
        entityI: Int,
        entityJ: Int,
        cellWidth: Double = 1.0,
        cellHeight: Double = 1.0
    ): List<SwapCandidate> {
        val countI = countOf(grid, entityI)
        val countJ = countOf(grid, entityJ)
        if (entityI == entityJ || countI == 0 || countJ == 0) return emptyList()

        if (countI == countJ) {
            val swapped = grid.map { row ->
                row.map { value ->
                    when (value) {
                        entityI -> entityJ
                        entityJ -> entityI
                        else -> value
                    }
                }
            }
            return listOf(SwapCandidate(swapped, "tukar bentuk persis"))
        }

        val large = if (countI > countJ) entityI else entityJ
        val small = if (countI > countJ) entityJ else entityI
        val largeCount = max(countI, countJ)
        val smallCount = minOf(countI, countJ)
        val remainder = largeCount - smallCount
        val largeCells = cellsOf(grid, large)

        val smallCells = cellsOf(grid, small)
        val largeMinRow = largeCells.minOf { it.first }
        val largeMaxRow = largeCells.maxOf { it.first }
        val largeMinCol = largeCells.minOf { it.second }
        val largeMaxCol = largeCells.maxOf { it.second }
        val primaryVertical = (largeMaxCol - largeMinCol + 1) * cellWidth >=
            (largeMaxRow - largeMinRow + 1) * cellHeight
        val primaryRetainFirst = if (primaryVertical) {
            smallCells.map { it.second }.average() <= largeCells.map { it.second }.average()
        } else {
            smallCells.map { it.first }.average() <= largeCells.map { it.first }.average()
        }
        val combinations = listOf(
            primaryVertical to primaryRetainFirst,
            true to true,
            true to false,
            false to true,
            false to false
        ).distinct()

        val variants = linkedMapOf<List<List<Int>>, String>()
        for ((vertical, retainFirst) in combinations) {
            val axisName = if (vertical) "potong vertikal" else "potong horizontal"
            val orderedCells = if (vertical) {
                largeCells.sortedWith(compareBy({ it.second }, { it.first }))
            } else {
                largeCells.sortedWith(compareBy({ it.first }, { it.second }))
            }
            run {
                val retained = if (retainFirst) {
                    orderedCells.take(remainder).toSet()
                } else {
                    orderedCells.takeLast(remainder).toSet()
                }
                val candidate = grid.mapIndexed { r, row ->
                    row.mapIndexed { c, value ->
                        when {
                            value == small -> large
                            value == large -> if ((r to c) in retained) large else small
                            else -> value
                        }
                    }
                }
                val sideName = if (retainFirst) "sisi awal dipertahankan" else "sisi akhir dipertahankan"
                val primaryLabel = if (variants.isEmpty()) "utama: " else "cadangan: "
                variants.putIfAbsent(candidate, primaryLabel + "$axisName, $sideName")
            }
        }
        return variants.map { (candidate, variant) -> SwapCandidate(candidate, variant) }
    }

    /**
     * Generates deterministic 3-way candidates.
     *
     * Equal-area entities rotate their exact cell sets in both directions.
     * Unequal entities repartitions their union: union cells are ordered by
     * row/column serpentines (and reverses), then split into contiguous
     * segments with the original areas for every assignment order. This is
     * intentionally bounded; if none of those repartitions is feasible the
     * optimizer records that the candidate could not be built feasibly.
     */
    fun generateThreeWayCandidates(
        grid: List<List<Int>>,
        entities: List<Int>
    ): List<SwapCandidate> {
        if (entities.size != 3 || entities.distinct().size != 3) return emptyList()
        val counts = entities.map { countOf(grid, it) }
        if (counts.any { it == 0 }) return emptyList()

        if (counts.distinct().size == 1) {
            val rotations = listOf(
                listOf(entities[1], entities[2], entities[0]),
                listOf(entities[2], entities[0], entities[1])
            )
            return rotations.mapIndexed { index, assigned ->
                val mapping = entities.zip(assigned).toMap()
                SwapCandidate(
                    grid = grid.map { row -> row.map { mapping[it] ?: it } },
                    variant = "rotasi 3-way ${index + 1} bentuk persis"
                )
            }.distinctBy { it.grid }
        }

        val union = entities.flatMap { cellsOf(grid, it) }.distinct()
        val rows = grid.size
        val cols = grid.firstOrNull()?.size ?: 0
        val rowSerpentine = union.sortedWith(
            compareBy<Pair<Int, Int>> { it.first }
                .thenBy { if (it.first % 2 == 0) it.second else cols - 1 - it.second }
        )
        val columnSerpentine = union.sortedWith(
            compareBy<Pair<Int, Int>> { it.second }
                .thenBy { if (it.second % 2 == 0) it.first else rows - 1 - it.first }
        )
        val orderings = listOf(
            "serpentine baris" to rowSerpentine,
            "serpentine baris terbalik" to rowSerpentine.reversed(),
            "serpentine kolom" to columnSerpentine,
            "serpentine kolom terbalik" to columnSerpentine.reversed()
        ).distinctBy { it.second }
        val permutations = listOf(
            listOf(0, 1, 2), listOf(0, 2, 1), listOf(1, 0, 2),
            listOf(1, 2, 0), listOf(2, 0, 1), listOf(2, 1, 0)
        )
        val variants = linkedMapOf<List<List<Int>>, String>()
        for ((orderingName, orderedCells) in orderings) {
            for (permutation in permutations) {
                val assignment = mutableMapOf<Pair<Int, Int>, Int>()
                var cursor = 0
                for (entityIndex in permutation) {
                    repeat(counts[entityIndex]) {
                        assignment[orderedCells[cursor++]] = entities[entityIndex]
                    }
                }
                val candidate = grid.mapIndexed { r, row ->
                    row.mapIndexed { c, value -> assignment[r to c] ?: value }
                }
                if (candidate != grid) {
                    variants.putIfAbsent(
                        candidate,
                        "repartisi union $orderingName, urutan segmen " +
                            permutation.joinToString("-") { entities[it].toString() }
                    )
                }
            }
        }
        return variants.map { (candidate, variant) -> SwapCandidate(candidate, variant) }
    }


    /**
     * One deterministic legacy swap. The optimizer itself evaluates every
     * generated variant and applies the feasibility policy.
     */
    fun swapDept(
        grid: List<List<Int>>,
        i: Int,
        j: Int,
        nR: Int,
        nC: Int,
        cw: Double,
        ch: Double
    ): List<List<Int>> = generateSwapCandidates(grid, i, j, cw, ch).firstOrNull()?.grid
        ?: grid.map { it.toList() }

    /**
     * Returns null when [candidate] is feasible, otherwise the rejection reason.
     * Only departments affected by the exchange are shape-checked, so a
     * pre-existing aspect-ratio warning elsewhere does not block all progress.
     */
    fun candidateRejectionReason(
        current: List<List<Int>>,
        candidate: List<List<Int>>,
        project: CraftProject,
        entityI: Int,
        entityJ: Int
    ): String? = candidateRejectionReason(
        current, candidate, project, listOf(entityI, entityJ)
    )

    fun candidateRejectionReason(
        current: List<List<Int>>,
        candidate: List<List<Int>>,
        project: CraftProject,
        entities: List<Int>
    ): String? {
        if (candidate.size != current.size ||
            candidate.indices.any { candidate[it].size != current[it].size }
        ) {
            return "Ditolak (dimensi grid berubah)"
        }
        for (entity in entities.distinct()) {
            if (countOf(candidate, entity) != countOf(current, entity)) {
                return "Ditolak (luas ${codeOf(project, entity)} berubah)"
            }
        }
        current.forEachIndexed { r, row ->
            row.forEachIndexed { c, value ->
                val fixedDepartment = value > 0 &&
                    project.departments.getOrNull(value - 1)?.isFixed == true
                if ((value == BLOCKED || fixedDepartment) && candidate[r][c] != value) {
                    return if (value == BLOCKED) {
                        "Ditolak (sel terblokir berubah)"
                    } else {
                        "Ditolak (departemen fixed ${codeOf(project, value)} berubah)"
                    }
                }
            }
        }
        for (entity in entities.distinct()) {
            if (entity <= 0) continue // Dummy may be fragmented.
            if (!isContiguous(candidate, entity)) {
                return "Ditolak (departemen ${codeOf(project, entity)} terfragmentasi)"
            }
            val maxAspect = project.shapePolicy.maxBoundingAspectRatio
            if (maxAspect != null) {
                val ratio = entityGeometry(
                    candidate, entity, project.cellWidth, project.cellHeight
                )?.boundingAspectRatio
                if (ratio != null && ratio > maxAspect + 1e-9) {
                    return "Ditolak (aspek rasio ${codeOf(project, entity)} " +
                        "${formatRatio(ratio)}:1 melebihi batas ${formatRatio(maxAspect)}:1)"
                }
            }
        }
        return null
    }

    fun runCraftSync(
        project: CraftProject,
        isCancelled: () -> Boolean = { false },
        onProgress: (IterationSnapshot) -> Unit = {}
    ): SimulationResult {
        val traditional = project.copy(
            optimizationSettings = project.optimizationSettings.copy(
                method = OptimizationMethod.TRADITIONAL,
                startCount = 1
            )
        )
        return runBlocking {
            runOptimizationInternal(traditional, isCancelled, onProgress) {}
        }
    }

    fun runOptimizationSync(
        project: CraftProject,
        isCancelled: () -> Boolean = { false },
        onProgress: (IterationSnapshot) -> Unit = {}
    ): SimulationResult = runBlocking {
        runOptimizationInternal(project, isCancelled, onProgress) {}
    }

    suspend fun runCraft(
        project: CraftProject,
        isPaused: () -> Boolean,
        isCancelled: () -> Boolean,
        onProgress: (IterationSnapshot) -> Unit
    ): SimulationResult {
        val traditional = project.copy(
            optimizationSettings = project.optimizationSettings.copy(
                method = OptimizationMethod.TRADITIONAL,
                startCount = 1
            )
        )
        return runOptimizationInternal(traditional, isCancelled, onProgress) {
            while (isPaused() && !isCancelled()) delay(120)
            delay(180)
        }
    }

    suspend fun runOptimization(
        project: CraftProject,
        isPaused: () -> Boolean,
        isCancelled: () -> Boolean,
        onProgress: (IterationSnapshot) -> Unit
    ): SimulationResult = runOptimizationInternal(project, isCancelled, onProgress) {
        while (isPaused() && !isCancelled()) delay(120)
        delay(120)
    }

    /** Backward-compatible multi-start entry point. */
    suspend fun runMultiStart(
        project: CraftProject,
        starts: Int = 5,
        isPaused: () -> Boolean,
        isCancelled: () -> Boolean,
        onProgress: (IterationSnapshot) -> Unit
    ): SimulationResult {
        val configured = project.copy(
            optimizationSettings = project.optimizationSettings.copy(
                method = OptimizationMethod.TRADITIONAL,
                startCount = starts.coerceIn(1, MAX_STARTS)
            )
        )
        return runOptimization(configured, isPaused, isCancelled, onProgress)
    }

    private suspend fun runOptimizationInternal(
        project: CraftProject,
        isCancelled: () -> Boolean,
        onProgress: (IterationSnapshot) -> Unit,
        beforeStep: suspend () -> Unit
    ): SimulationResult {
        val validation = validateOptimizationProject(project)
        require(validation.isValid) {
            "Proyek tidak valid: ${validation.errors.joinToString(" ")}"
        }
        val settings = project.optimizationSettings
        val startsRequested = settings.startCount.coerceIn(1, MAX_STARTS)
        val userSequence = normalizedSequence(project)
        val referenceGrid = when (settings.method) {
            OptimizationMethod.TRADITIONAL -> project.initialGrid
            OptimizationMethod.SEQUENTIAL -> buildSequentialLayout(
                project, userSequence, settings.bandWidthCells
            ).grid ?: error("Layout sequential awal tidak layak dibangun.")
        }
        val referenceBreakdown = costBreakdown(referenceGrid, project)
        val referenceSnapshot = makeSnapshot(
            project = project,
            grid = referenceGrid,
            breakdown = referenceBreakdown,
            iterationNumber = 0,
            title = if (settings.method == OptimizationMethod.SEQUENTIAL) {
                "LAYOUT SEQUENTIAL AWAL"
            } else {
                "LAYOUT REFERENSI AWAL"
            },
            description = if (settings.method == OptimizationMethod.SEQUENTIAL) {
                "Urutan awal: ${sequenceCodes(project, userSequence).joinToString(" → ")}"
            } else {
                "Layout manual pengguna sebelum optimasi"
            },
            evaluations = emptyList(),
            stopReason = null,
            startNumber = 1,
            sequence = if (settings.method == OptimizationMethod.SEQUENTIAL) {
                sequenceCodes(project, userSequence)
            } else {
                emptyList()
            }
        )

        val completedResults = mutableListOf<Pair<Int, SimulationResult>>()
        val orchestratorWarnings = mutableListOf<String>()
        var cancelledDuringRun = false

        for (startNumber in 1..startsRequested) {
            if (isCancelled()) {
                cancelledDuringRun = true
                if (completedResults.isNotEmpty()) break
                // Fall through once so the caller receives an explicit
                // cancelled partial result instead of an exception.
            }

            val optimizer: OptimizationRun = when (settings.method) {
                OptimizationMethod.TRADITIONAL -> {
                    val startGrid = if (startNumber == 1) {
                        project.initialGrid
                    } else {
                        randomTraditionalStart(project, startNumber)
                    }
                    TraditionalOptimizer(project, startGrid, startNumber)
                }
                OptimizationMethod.SEQUENTIAL -> {
                    val sequence = if (startNumber == 1) {
                        userSequence
                    } else {
                        randomSequentialSequence(project, userSequence, startNumber)
                    }
                    if (sequence == null) {
                        orchestratorWarnings.add(
                            "Start $startNumber dilewati: tidak ditemukan urutan acak " +
                                "yang layak dibangun dalam $MAX_RANDOM_START_ATTEMPTS percobaan."
                        )
                        continue
                    }
                    SequentialOptimizer(project, sequence, startNumber)
                }
            }

            fun prefixed(snapshot: IterationSnapshot): IterationSnapshot =
                if (startsRequested == 1) {
                    snapshot
                } else {
                    snapshot.copy(
                        title = "START $startNumber/$startsRequested • ${snapshot.title}",
                        swapDescription = "Start $startNumber: ${snapshot.swapDescription}"
                    )
                }

            onProgress(prefixed(optimizer.initialSnapshot))
            while (true) {
                beforeStep()
                val snapshot = optimizer.step(isCancelled()) ?: break
                onProgress(prefixed(snapshot))
                if (optimizer.isFinished) break
            }
            val result = optimizer.result()
            completedResults.add(startNumber to result)
            if (result.isCancelled || isCancelled()) {
                cancelledDuringRun = result.isCancelled || startNumber < startsRequested
                if (result.isCancelled) break
                if (startNumber < startsRequested) break
            }
        }

        require(completedResults.isNotEmpty()) {
            "Tidak ada start optimasi yang dapat dijalankan."
        }
        val (bestStart, best) = completedResults.minWith(
            compareBy<Pair<Int, SimulationResult>> { it.second.finalCost }
                .thenBy { it.first }
        )
        val startsCompleted = completedResults.count { !it.second.isCancelled }
        val alternatives = completedResults
            .groupBy { (_, result) -> result.finalGrid }
            .values
            .map { group -> group.minWith(compareBy({ it.second.finalCost }, { it.first })) }
            .sortedWith(compareBy({ it.second.finalCost }, { it.first }))
            .mapIndexed { index, (startNumber, result) ->
                LayoutAlternative(
                    rank = index + 1,
                    startNumber = startNumber,
                    grid = result.finalGrid,
                    totalCost = result.finalCost,
                    departmentCost = result.finalDepartmentCost,
                    fixedPointCost = result.finalFixedPointCost,
                    sequence = result.finalSequence,
                    iterationCount = result.iterationCount,
                    stopReason = result.stopReason,
                    isCancelled = result.isCancelled
                )
            }
        val isCancelledResult = best.isCancelled || cancelledDuringRun
        val savings = referenceBreakdown.totalCost - best.finalCost
        val snapshots = if (bestStart == 1) {
            best.snapshots
        } else {
            listOf(referenceSnapshot) + best.snapshots
        }
        return best.copy(
            initialCost = referenceBreakdown.totalCost,
            absoluteSavings = savings,
            percentageSavings = if (referenceBreakdown.totalCost > 0.0) {
                savings / referenceBreakdown.totalCost * 100.0
            } else {
                0.0
            },
            initialGrid = referenceGrid,
            snapshots = snapshots,
            multiStartCount = startsRequested,
            bestStartNumber = bestStart,
            singleStartFinalCost = completedResults.first().second.finalCost,
            stopReason = if (isCancelledResult) {
                "Simulasi dibatalkan pengguna; hasil sementara bukan optimum lokal."
            } else {
                best.stopReason
            },
            isCancelled = isCancelledResult,
            warnings = (orchestratorWarnings + best.warnings).distinct(),
            method = settings.method,
            exchangeMode = settings.exchangeMode,
            seed = settings.seed,
            startsRequested = startsRequested,
            startsCompleted = startsCompleted,
            alternatives = alternatives,
            initialDepartmentCost = referenceBreakdown.departmentCost,
            initialFixedPointCost = referenceBreakdown.fixedPointCost,
            fixedPoints = project.fixedPoints,
            bandWidthCells = if (settings.method == OptimizationMethod.SEQUENTIAL) {
                settings.bandWidthCells
            } else {
                null
            }
        )
    }

    private fun randomTraditionalStart(project: CraftProject, startNumber: Int): List<List<Int>> {
        val random = Random(
            project.optimizationSettings.seed + startNumber * 1_000_003L +
                project.departments.size * 104_729L
        )
        val userSequence = normalizedSequence(project)
        repeat(MAX_RANDOM_START_ATTEMPTS) {
            val sequence = shuffledMovableSequence(project, userSequence, random)
            val construction = buildSequentialLayout(
                project, sequence, project.optimizationSettings.bandWidthCells
            )
            val grid = construction.grid
            if (grid != null && grid != project.initialGrid) return grid
        }
        return createRandomStart(project, startNumber)
    }

    private fun randomSequentialSequence(
        project: CraftProject,
        userSequence: List<Int>,
        startNumber: Int
    ): List<Int>? {
        val random = Random(
            project.optimizationSettings.seed + startNumber * 999_983L +
                project.departments.size * 65_537L
        )
        repeat(MAX_RANDOM_START_ATTEMPTS) {
            val sequence = shuffledMovableSequence(project, userSequence, random)
            if (sequence != userSequence && buildSequentialLayout(
                    project, sequence, project.optimizationSettings.bandWidthCells
                ).isFeasible
            ) {
                return sequence
            }
        }
        return null
    }

    private fun shuffledMovableSequence(
        project: CraftProject,
        sequence: List<Int>,
        random: Random
    ): List<Int> {
        val movablePositions = sequence.indices.filter { position ->
            !project.departments[sequence[position] - 1].isFixed
        }
        val shuffledValues = movablePositions.map { sequence[it] }.shuffled(random)
        val result = sequence.toMutableList()
        movablePositions.forEachIndexed { index, position ->
            result[position] = shuffledValues[index]
        }
        return result
    }

    internal fun createRandomStart(project: CraftProject, startNo: Int): List<List<Int>> {
        var grid = project.initialGrid.map { it.toList() }
        val random = Random(
            project.optimizationSettings.seed + startNo * 7919L +
                project.departments.size * 104_729L
        )
        repeat((2 + startNo % 5).coerceAtMost(6)) {
            val feasible = mutableListOf<List<List<Int>>>()
            for ((i, j) in eligiblePairs(grid, project)) {
                generateSwapCandidates(grid, i, j, project.cellWidth, project.cellHeight)
                    .filter { candidateRejectionReason(grid, it.grid, project, i, j) == null }
                    .forEach { feasible.add(it.grid) }
            }
            if (feasible.isEmpty()) return grid
            grid = feasible[random.nextInt(feasible.size)]
        }
        return grid
    }

    private fun movableEntities(grid: List<List<Int>>, project: CraftProject): List<Int> {
        val entities = mutableListOf<Int>()
        if (countOf(grid, DUMMY) > 0) entities.add(DUMMY)
        project.departments.forEachIndexed { index, department ->
            if (!department.isFixed) entities.add(index + 1)
        }
        return entities
    }

    private fun eligiblePairs(grid: List<List<Int>>, project: CraftProject): List<Pair<Int, Int>> {
        val entities = movableEntities(grid, project)
        val pairs = mutableListOf<Pair<Int, Int>>()
        for (a in entities.indices) {
            for (b in a + 1 until entities.size) {
                val i = entities[a]
                val j = entities[b]
                if (countOf(grid, i) == countOf(grid, j) || isAdjacent(grid, i, j)) {
                    pairs.add(i to j)
                }
            }
        }
        return pairs
    }

    private fun allEntityPairs(grid: List<List<Int>>, project: CraftProject): List<Pair<Int, Int>> {
        val entities = mutableListOf<Int>()
        if (countOf(grid, DUMMY) > 0) entities.add(DUMMY)
        entities.addAll(1..project.departments.size)
        val pairs = mutableListOf<Pair<Int, Int>>()
        for (a in entities.indices) {
            for (b in a + 1 until entities.size) pairs.add(entities[a] to entities[b])
        }
        return pairs
    }

    private fun codeOf(project: CraftProject, entity: Int): String = when {
        entity == DUMMY -> "Dummy"
        entity == BLOCKED -> "Terblokir"
        else -> project.departments.getOrNull(entity - 1)?.code ?: entity.toString()
    }

    private fun formatRatio(value: Double): String =
        String.format(java.util.Locale.US, "%.2f", value)

    private fun makeSnapshot(
        project: CraftProject,
        grid: List<List<Int>>,
        breakdown: CostBreakdown,
        iterationNumber: Int,
        title: String,
        description: String,
        evaluations: List<PairEvaluation>,
        stopReason: String?,
        startNumber: Int,
        sequence: List<String> = emptyList()
    ): IterationSnapshot {
        val centroids = computeCentroids(grid, project)
        val (distances, costs) = computeMatrices(
            centroids, project.flowMatrix, project.costMatrix
        )
        return IterationSnapshot(
            iterationNumber = iterationNumber,
            title = title,
            swapDescription = description,
            totalCost = breakdown.totalCost,
            grid = grid,
            centroids = centroids,
            distanceMatrix = distances,
            totalCostMatrix = costs,
            evaluations = evaluations,
            stopReason = stopReason,
            startNumber = startNumber,
            sequence = sequence,
            departmentCost = breakdown.departmentCost,
            fixedPointCost = breakdown.fixedPointCost
        )
    }

    private interface OptimizationRun {
        val initialSnapshot: IterationSnapshot
        val isFinished: Boolean
        fun step(cancelRequested: Boolean): IterationSnapshot?
        fun result(): SimulationResult
    }

    private abstract class BaseOptimizer(
        protected val project: CraftProject,
        initialGrid: List<List<Int>>,
        protected val startNumber: Int
    ) : OptimizationRun {
        protected var grid: List<List<Int>> = initialGrid.map { it.toList() }
        protected var breakdown: CostBreakdown = costBreakdown(grid, project)
        protected val initialBreakdown: CostBreakdown = breakdown
        protected var iteration = 0
        protected val snapshots = mutableListOf<IterationSnapshot>()
        protected var stopReason: String? = null
        protected var cancelled = false
        override var isFinished: Boolean = false
            protected set

        protected fun addSnapshot(
            iterationNumber: Int,
            title: String,
            description: String,
            evaluations: List<PairEvaluation>,
            stopReason: String?,
            sequence: List<String> = emptyList()
        ): IterationSnapshot {
            val created = makeSnapshot(
                project, grid, breakdown, iterationNumber, title, description,
                evaluations, stopReason, startNumber, sequence
            )
            snapshots.add(created)
            return created
        }

        protected fun cancelledSnapshot(sequence: List<String> = emptyList()): IterationSnapshot {
            cancelled = true
            stopReason = "Simulasi dibatalkan pengguna; hasil sementara bukan optimum lokal."
            isFinished = true
            return addSnapshot(
                iteration, "SIMULASI DIBATALKAN",
                "Dibatalkan sebelum iterasi berikutnya", emptyList(), stopReason, sequence
            )
        }

        protected fun maxIterationSnapshot(sequence: List<String> = emptyList()): IterationSnapshot {
            stopReason = "Maksimum iterasi (${project.maxIterations}) tercapai."
            isFinished = true
            return addSnapshot(
                iteration, "MAKSIMUM ITERASI TERCAPAI", stopReason!!,
                emptyList(), stopReason, sequence
            )
        }

        protected fun baseResult(
            method: OptimizationMethod,
            finalSequence: List<String>,
            extraWarnings: List<String> = emptyList()
        ): SimulationResult {
            val savings = initialBreakdown.totalCost - breakdown.totalCost
            val warnings = extraWarnings.toMutableList()
            val maxAspect = project.shapePolicy.maxBoundingAspectRatio
            if (maxAspect != null) {
                project.departments.forEachIndexed { index, department ->
                    val ratio = entityGeometry(
                        grid, index + 1, project.cellWidth, project.cellHeight
                    )?.boundingAspectRatio
                    if (ratio != null && ratio > maxAspect + 1e-9) {
                        warnings.add(
                            "Aspek rasio akhir departemen ${department.code} " +
                                "${formatRatio(ratio)}:1 masih melebihi batas " +
                                "${formatRatio(maxAspect)}:1."
                        )
                    }
                }
            }
            return SimulationResult(
                projectId = project.id,
                projectName = project.name,
                initialCost = initialBreakdown.totalCost,
                finalCost = breakdown.totalCost,
                absoluteSavings = savings,
                percentageSavings = if (initialBreakdown.totalCost > 0.0) {
                    savings / initialBreakdown.totalCost * 100.0
                } else {
                    0.0
                },
                iterationCount = iteration,
                initialGrid = snapshots.first().grid,
                finalGrid = grid,
                departments = project.departments,
                flowMatrix = project.flowMatrix,
                unitCostMatrix = project.costMatrix,
                snapshots = snapshots.toList(),
                multiStartCount = 1,
                bestStartNumber = startNumber,
                singleStartFinalCost = breakdown.totalCost,
                stopReason = stopReason,
                isCancelled = cancelled,
                warnings = warnings.distinct(),
                method = method,
                exchangeMode = project.optimizationSettings.exchangeMode,
                seed = project.optimizationSettings.seed,
                startsRequested = 1,
                startsCompleted = if (cancelled) 0 else 1,
                finalSequence = finalSequence,
                initialDepartmentCost = initialBreakdown.departmentCost,
                initialFixedPointCost = initialBreakdown.fixedPointCost,
                finalDepartmentCost = breakdown.departmentCost,
                finalFixedPointCost = breakdown.fixedPointCost,
                fixedPoints = project.fixedPoints,
                bandWidthCells = if (method == OptimizationMethod.SEQUENTIAL) {
                    project.optimizationSettings.bandWidthCells
                } else {
                    null
                }
            )
        }
    }

    private class TraditionalOptimizer(
        project: CraftProject,
        initialGrid: List<List<Int>>,
        startNumber: Int
    ) : BaseOptimizer(project, initialGrid, startNumber) {
        override val initialSnapshot: IterationSnapshot
        private val runWarnings = mutableListOf<String>()

        init {
            val validation = validateProject(project.copy(initialGrid = grid))
            require(validation.isValid) {
                "Layout awal start $startNumber tidak valid: " +
                    validation.errors.joinToString(" ")
            }
            initialSnapshot = addSnapshot(
                0, "TATA LETAK AWAL", "Tata letak awal start $startNumber",
                emptyList(), null
            )
        }

        override fun step(cancelRequested: Boolean): IterationSnapshot? {
            if (isFinished) return null
            if (cancelRequested) return cancelledSnapshot()
            if (iteration >= project.maxIterations) return maxIterationSnapshot()

            val evaluations = mutableListOf<PairEvaluation>()
            val feasibleCandidates = mutableListOf<EvaluatedCandidate>()

            for ((i, j) in allEntityPairs(grid, project)) {
                val codeI = codeOf(project, i)
                val codeJ = codeOf(project, j)
                val label = "$codeI - $codeJ"
                val fixedI = i > 0 && project.departments[i - 1].isFixed
                val fixedJ = j > 0 && project.departments[j - 1].isFixed
                if (fixedI || fixedJ) {
                    evaluations.add(
                        PairEvaluation(
                            codeI, codeJ, "Tetap (departemen fixed, dilewati)", null,
                            candidateLabel = label
                        )
                    )
                    continue
                }

                val equalArea = countOf(grid, i) == countOf(grid, j)
                val adjacent = isAdjacent(grid, i, j)
                if (!equalArea && !adjacent) {
                    evaluations.add(
                        PairEvaluation(
                            codeI, codeJ,
                            "Tidak boleh (luas beda & tidak berdekatan)", null,
                            candidateLabel = label
                        )
                    )
                    continue
                }

                val eligibility = when {
                    i == DUMMY || j == DUMMY ->
                        if (equalArea) "Dummy, luas sama" else "Dummy, berdekatan"
                    equalArea -> "Luas sama"
                    else -> "Berdekatan"
                }
                val generated = generateSwapCandidates(
                    grid, i, j, project.cellWidth, project.cellHeight
                )
                val feasible = mutableListOf<EvaluatedCandidate>()
                var primaryFeasible: EvaluatedCandidate? = null
                val rejectionReasons = mutableListOf<String>()
                generated.forEachIndexed { candidateIndex, candidate ->
                    val rejection = candidateRejectionReason(grid, candidate.grid, project, i, j)
                    if (rejection == null) {
                        val evaluated = EvaluatedCandidate(
                            entities = listOf(i, j),
                            label = label,
                            codeI = codeI,
                            codeJ = codeJ,
                            grid = candidate.grid,
                            variant = candidate.variant,
                            totalCost = totalCost(candidate.grid, project),
                            baseStatus = eligibility
                        )
                        feasible.add(evaluated)
                        if (candidateIndex == 0) primaryFeasible = evaluated
                    } else {
                        rejectionReasons.add("${candidate.variant}: $rejection")
                    }
                }

                if (feasible.isEmpty()) {
                    evaluations.add(
                        PairEvaluation(
                            codeI, codeJ,
                            rejectionReasons.distinct().joinToString("; ")
                                .ifEmpty { "Ditolak (tidak ada varian layak)" },
                            null,
                            variant = generated.joinToString("; ") { it.variant },
                            candidateLabel = label
                        )
                    )
                } else {
                    // Preserve the classic primary cut when it is feasible;
                    // only use the cheapest fallback when it is rejected.
                    val bestForPair = primaryFeasible ?: feasible.minWith(
                        compareBy<EvaluatedCandidate> { it.totalCost }
                            .thenBy { it.variant.orEmpty() }
                    )
                    feasibleCandidates.add(bestForPair)
                    evaluations.add(
                        PairEvaluation(
                            codeI, codeJ, eligibility, bestForPair.totalCost,
                            variant = bestForPair.variant,
                            candidateLabel = label
                        )
                    )
                }
            }

            if (project.optimizationSettings.exchangeMode ==
                ExchangeMode.TWO_AND_THREE_WAY
            ) {
                evaluateThreeWayCandidates(evaluations, feasibleCandidates)
            }

            val currentCost = breakdown.totalCost
            val tolerance = 1e-9 * max(1.0, abs(currentCost))
            val selected = feasibleCandidates
                .filter { it.totalCost < currentCost - tolerance }
                .minWithOrNull(
                    compareBy<EvaluatedCandidate> { it.totalCost }
                        .thenBy { it.entities.size }
                        .thenBy { it.label }
                        .thenBy { it.variant.orEmpty() }
                )

            if (selected == null) {
                stopReason = "Tidak ada pertukaran layak yang menurunkan biaya; " +
                    "layout saat ini adalah optimum lokal untuk start ini."
                isFinished = true
                val finalEvaluations = evaluations.map { evaluation ->
                    if (evaluation.totalCost == null) {
                        evaluation
                    } else {
                        evaluation.copy(
                            status = evaluation.status +
                                "; tidak dipilih (biaya tidak turun)"
                        )
                    }
                }
                return addSnapshot(
                    iteration + 1,
                    "ITERASI ${iteration + 1} (BERHENTI)",
                    "Tidak ada pertukaran layak yang menurunkan biaya",
                    finalEvaluations,
                    stopReason
                )
            }

            val finalEvaluations = evaluations.map { evaluation ->
                val isSelected = evaluation.candidateLabel == selected.label &&
                    evaluation.totalCost == selected.totalCost
                when {
                    isSelected -> evaluation.copy(
                        status = evaluation.status +
                            "; dipilih (penurunan biaya terbesar)",
                        isSelected = true
                    )
                    evaluation.totalCost == null -> evaluation
                    evaluation.totalCost >= currentCost - tolerance -> evaluation.copy(
                        status = evaluation.status +
                            "; tidak dipilih (biaya tidak turun)"
                    )
                    else -> evaluation.copy(
                        status = evaluation.status +
                            "; tidak dipilih (bukan penurunan biaya terbesar)"
                    )
                }
            }

            grid = selected.grid
            breakdown = costBreakdown(grid, project)
            iteration++

            if (iteration >= project.maxIterations) {
                stopReason = "Maksimum iterasi (${project.maxIterations}) tercapai."
                isFinished = true
            }
            return addSnapshot(
                iteration,
                "ITERASI $iteration",
                "Pertukaran ${selected.label}" +
                    (selected.variant?.let { " ($it)" } ?: ""),
                finalEvaluations,
                stopReason
            )
        }

        private fun evaluateThreeWayCandidates(
            evaluations: MutableList<PairEvaluation>,
            feasibleCandidates: MutableList<EvaluatedCandidate>
        ) {
            val entities = movableEntities(grid, project)
            val triples = mutableListOf<List<Int>>()
            for (a in entities.indices) {
                for (b in a + 1 until entities.size) {
                    for (c in b + 1 until entities.size) {
                        triples.add(listOf(entities[a], entities[b], entities[c]))
                    }
                }
            }
            fun interactionScore(triple: List<Int>): Double {
                var score = 0.0
                for (i in triple) {
                    for (j in triple) {
                        if (i > 0 && j > 0 && i != j) {
                            score += project.flowMatrix[i - 1][j - 1] *
                                project.costMatrix[i - 1][j - 1]
                        }
                    }
                }
                return score
            }
            fun eligible(triple: List<Int>): Boolean {
                if (triple.map { countOf(grid, it) }.distinct().size == 1) return true
                val adjacencyEdges = listOf(
                    triple[0] to triple[1],
                    triple[0] to triple[2],
                    triple[1] to triple[2]
                ).count { (i, j) -> isAdjacent(grid, i, j) }
                return adjacencyEdges >= 2
            }

            val eligibleTriples = triples.filter(::eligible)
                .sortedWith(
                    compareByDescending<List<Int>> { interactionScore(it) }
                        .thenBy { triple ->
                            triple.joinToString("-") { codeOf(project, it) }
                        }
                )
            val evaluatedTriples = eligibleTriples
                .take(MAX_THREE_WAY_CANDIDATES_PER_ITERATION)
            val skipped = triples.size - evaluatedTriples.size
            if (skipped > 0) {
                val message =
                    "$skipped kandidat 3-way dilewati pada iterasi ini karena tidak " +
                        "memenuhi aturan luas sama/graf ketetanggaan terhubung atau " +
                        "melebihi batas $MAX_THREE_WAY_CANDIDATES_PER_ITERATION kandidat " +
                        "berprioritas interaksi flow×cost."
                runWarnings.add(message)
                evaluations.add(
                    PairEvaluation(
                        "3-way", "-", message, null,
                        candidateLabel = "Ringkasan kandidat 3-way"
                    )
                )
            }

            for (triple in evaluatedTriples) {
                val codes = triple.map { codeOf(project, it) }
                val label = codes.joinToString(" - ")
                val generated = generateThreeWayCandidates(grid, triple)
                val feasible = mutableListOf<EvaluatedCandidate>()
                val rejectionReasons = mutableListOf<String>()
                for (candidate in generated) {
                    val rejection = candidateRejectionReason(
                        grid, candidate.grid, project, triple
                    )
                    if (rejection == null) {
                        feasible.add(
                            EvaluatedCandidate(
                                entities = triple,
                                label = label,
                                codeI = codes.first(),
                                codeJ = codes.drop(1).joinToString(" - "),
                                grid = candidate.grid,
                                variant = candidate.variant,
                                totalCost = totalCost(candidate.grid, project),
                                baseStatus = "3-way layak"
                            )
                        )
                    } else {
                        rejectionReasons.add("${candidate.variant}: $rejection")
                    }
                }
                if (feasible.isEmpty()) {
                    val reason = if (generated.isEmpty()) {
                        "Tidak dapat dibangun (tidak ada repartisi union deterministik)"
                    } else {
                        rejectionReasons.distinct().take(3).joinToString("; ") +
                            if (rejectionReasons.distinct().size > 3) {
                                "; dan ${rejectionReasons.distinct().size - 3} alasan lain"
                            } else {
                                ""
                            }
                    }
                    evaluations.add(
                        PairEvaluation(
                            codes.first(), codes.drop(1).joinToString(" - "),
                            reason, null,
                            variant = generated.joinToString("; ") { it.variant },
                            candidateLabel = label
                        )
                    )
                } else {
                    val best = feasible.minWith(
                        compareBy<EvaluatedCandidate> { it.totalCost }
                            .thenBy { it.variant.orEmpty() }
                    )
                    feasibleCandidates.add(best)
                    evaluations.add(
                        PairEvaluation(
                            codes.first(), codes.drop(1).joinToString(" - "),
                            "3-way layak", best.totalCost,
                            variant = best.variant,
                            candidateLabel = label
                        )
                    )
                }
            }
        }

        override fun result(): SimulationResult =
            baseResult(OptimizationMethod.TRADITIONAL, emptyList(), runWarnings)
    }

    private class SequentialOptimizer(
        project: CraftProject,
        initialSequence: List<Int>,
        startNumber: Int
    ) : BaseOptimizer(
        project,
        buildSequentialLayout(
            project, initialSequence, project.optimizationSettings.bandWidthCells
        ).grid ?: throw IllegalArgumentException(
            buildSequentialLayout(
                project, initialSequence, project.optimizationSettings.bandWidthCells
            ).error ?: "Layout sequential awal tidak layak dibangun."
        ),
        startNumber
    ) {
        private var sequence: List<Int> = initialSequence
        override val initialSnapshot: IterationSnapshot
        private val runWarnings = mutableListOf<String>()

        init {
            initialSnapshot = addSnapshot(
                0,
                "LAYOUT SEQUENTIAL AWAL",
                "Urutan awal: ${sequenceCodes(project, sequence).joinToString(" → ")}",
                emptyList(),
                null,
                sequenceCodes(project, sequence)
            )
        }

        override fun step(cancelRequested: Boolean): IterationSnapshot? {
            if (isFinished) return null
            val currentCodes = sequenceCodes(project, sequence)
            if (cancelRequested) return cancelledSnapshot(currentCodes)
            if (iteration >= project.maxIterations) {
                return maxIterationSnapshot(currentCodes)
            }

            val evaluations = mutableListOf<PairEvaluation>()
            val feasibleCandidates = mutableListOf<EvaluatedCandidate>()
            val movablePositions = sequence.indices.filter { position ->
                !project.departments[sequence[position] - 1].isFixed
            }

            // 2-change: every pair of movable sequence positions.
            for (a in sequence.indices) {
                for (b in a + 1 until sequence.size) {
                    val codeA = codeOf(project, sequence[a])
                    val codeB = codeOf(project, sequence[b])
                    val label = "$codeA ↔ $codeB"
                    if (a !in movablePositions || b !in movablePositions) {
                        evaluations.add(
                            PairEvaluation(
                                codeA, codeB,
                                "Tetap (indeks urutan departemen fixed, dilewati)",
                                null,
                                candidateLabel = label
                            )
                        )
                        continue
                    }
                    val candidateSequence = sequence.toMutableList().apply {
                        val temp = this[a]
                        this[a] = this[b]
                        this[b] = temp
                    }
                    evaluateSequenceCandidate(
                        candidateSequence,
                        label,
                        "2-change",
                        evaluations,
                        feasibleCandidates
                    )
                }
            }

            if (project.optimizationSettings.exchangeMode ==
                ExchangeMode.TWO_AND_THREE_WAY
            ) {
                evaluateThreeChangeCandidates(
                    movablePositions, evaluations, feasibleCandidates
                )
            }

            val currentCost = breakdown.totalCost
            val tolerance = 1e-9 * max(1.0, abs(currentCost))
            val selected = feasibleCandidates
                .filter { it.totalCost < currentCost - tolerance }
                .minWithOrNull(
                    compareBy<EvaluatedCandidate> { it.totalCost }
                        .thenBy { it.entities.size }
                        .thenBy { it.label }
                )

            if (selected == null) {
                stopReason = "Tidak ada perubahan urutan layak yang menurunkan biaya; " +
                    "urutan saat ini adalah optimum lokal untuk start ini."
                isFinished = true
                val finalEvaluations = evaluations.map { evaluation ->
                    if (evaluation.totalCost == null) {
                        evaluation
                    } else {
                        evaluation.copy(
                            status = evaluation.status +
                                "; tidak dipilih (biaya tidak turun)"
                        )
                    }
                }
                return addSnapshot(
                    iteration + 1,
                    "ITERASI ${iteration + 1} (BERHENTI)",
                    "Tidak ada perubahan urutan layak yang menurunkan biaya. " +
                        "Urutan akhir: ${currentCodes.joinToString(" → ")}",
                    finalEvaluations,
                    stopReason,
                    currentCodes
                )
            }

            val finalEvaluations = evaluations.map { evaluation ->
                val isSelected = evaluation.candidateLabel == selected.label &&
                    evaluation.totalCost == selected.totalCost
                when {
                    isSelected -> evaluation.copy(
                        status = evaluation.status +
                            "; dipilih (penurunan biaya terbesar)",
                        isSelected = true
                    )
                    evaluation.totalCost == null -> evaluation
                    evaluation.totalCost >= currentCost - tolerance -> evaluation.copy(
                        status = evaluation.status +
                            "; tidak dipilih (biaya tidak turun)"
                    )
                    else -> evaluation.copy(
                        status = evaluation.status +
                            "; tidak dipilih (bukan penurunan biaya terbesar)"
                    )
                }
            }

            sequence = selected.sequence ?: sequence
            grid = selected.grid
            breakdown = costBreakdown(grid, project)
            iteration++
            if (iteration >= project.maxIterations) {
                stopReason = "Maksimum iterasi (${project.maxIterations}) tercapai."
                isFinished = true
            }
            val newCodes = sequenceCodes(project, sequence)
            return addSnapshot(
                iteration,
                "ITERASI $iteration",
                "${selected.baseStatus} ${selected.label}. " +
                    "Urutan: ${newCodes.joinToString(" → ")}",
                finalEvaluations,
                stopReason,
                newCodes
            )
        }

        private fun evaluateSequenceCandidate(
            candidateSequence: List<Int>,
            label: String,
            baseStatus: String,
            evaluations: MutableList<PairEvaluation>,
            feasibleCandidates: MutableList<EvaluatedCandidate>
        ) {
            val codes = label.split(" ↔ ", " → ").filter { it.isNotBlank() }
            val construction = buildSequentialLayout(
                project, candidateSequence, project.optimizationSettings.bandWidthCells
            )
            val candidateGrid = construction.grid
            if (candidateGrid == null) {
                evaluations.add(
                    PairEvaluation(
                        codes.firstOrNull() ?: "-",
                        codes.drop(1).joinToString(" - ").ifBlank { "-" },
                        construction.error ?: "Konstruksi sequential tidak layak",
                        null,
                        candidateLabel = label
                    )
                )
                return
            }
            val candidateCost = totalCost(candidateGrid, project)
            feasibleCandidates.add(
                EvaluatedCandidate(
                    entities = candidateSequence,
                    label = label,
                    codeI = codes.firstOrNull() ?: "-",
                    codeJ = codes.drop(1).joinToString(" - ").ifBlank { "-" },
                    grid = candidateGrid,
                    variant = "urutan ${sequenceCodes(project, candidateSequence)
                        .joinToString(" → ")}",
                    totalCost = candidateCost,
                    baseStatus = baseStatus,
                    sequence = candidateSequence
                )
            )
            evaluations.add(
                PairEvaluation(
                    codes.firstOrNull() ?: "-",
                    codes.drop(1).joinToString(" - ").ifBlank { "-" },
                    "$baseStatus layak",
                    candidateCost,
                    variant = "urutan ${sequenceCodes(project, candidateSequence)
                        .joinToString(" → ")}",
                    candidateLabel = label
                )
            )
        }

        private fun evaluateThreeChangeCandidates(
            movablePositions: List<Int>,
            evaluations: MutableList<PairEvaluation>,
            feasibleCandidates: MutableList<EvaluatedCandidate>
        ) {
            data class PermutationCandidate(
                val positions: List<Int>,
                val candidateSequence: List<Int>,
                val label: String,
                val score: Double
            )

            val permutations = listOf(
                listOf(0, 2, 1), listOf(1, 0, 2), listOf(1, 2, 0),
                listOf(2, 0, 1), listOf(2, 1, 0)
            )
            val candidates = mutableListOf<PermutationCandidate>()
            for (a in movablePositions.indices) {
                for (b in a + 1 until movablePositions.size) {
                    for (c in b + 1 until movablePositions.size) {
                        val positions = listOf(
                            movablePositions[a], movablePositions[b], movablePositions[c]
                        )
                        val values = positions.map { sequence[it] }
                        var score = 0.0
                        for (i in values) {
                            for (j in values) {
                                if (i != j) {
                                    score += project.flowMatrix[i - 1][j - 1] *
                                        project.costMatrix[i - 1][j - 1]
                                }
                            }
                        }
                        for (permutation in permutations) {
                            val candidateSequence = sequence.toMutableList()
                            positions.forEachIndexed { index, position ->
                                candidateSequence[position] = values[permutation[index]]
                            }
                            val before = values.map { codeOf(project, it) }
                            val after = positions.map {
                                codeOf(project, candidateSequence[it])
                            }
                            candidates.add(
                                PermutationCandidate(
                                    positions,
                                    candidateSequence,
                                    "${before.joinToString("-")} → " +
                                        after.joinToString("-"),
                                    score
                                )
                            )
                        }
                    }
                }
            }
            val cap = MAX_THREE_WAY_CANDIDATES_PER_ITERATION * 3
            val evaluated = candidates.sortedWith(
                compareByDescending<PermutationCandidate> { it.score }
                    .thenBy { it.label }
            ).take(cap)
            if (candidates.size > evaluated.size) {
                val message =
                    "${candidates.size - evaluated.size} permutasi 3-change dilewati " +
                        "pada iterasi ini karena batas $cap kandidat berprioritas " +
                        "interaksi flow×cost."
                runWarnings.add(message)
                evaluations.add(
                    PairEvaluation(
                        "3-change", "-", message, null,
                        candidateLabel = "Ringkasan kandidat 3-change"
                    )
                )
            }
            evaluated.forEach { candidate ->
                evaluateSequenceCandidate(
                    candidate.candidateSequence,
                    candidate.label,
                    "3-change",
                    evaluations,
                    feasibleCandidates
                )
            }
        }

        override fun result(): SimulationResult = baseResult(
            OptimizationMethod.SEQUENTIAL,
            sequenceCodes(project, sequence),
            runWarnings
        )
    }
}
