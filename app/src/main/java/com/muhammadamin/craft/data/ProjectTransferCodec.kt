package com.muhammadamin.craft.data

import com.muhammadamin.craft.model.CraftProject
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Portable JSON format for exporting one project or backing up all projects.
 * Import always assigns fresh project/department IDs so restoring a file can
 * never silently overwrite an existing project.
 */
object ProjectTransferCodec {
    private const val FORMAT = "craft-project-transfer"
    private const val VERSION = 1

    fun exportProject(project: CraftProject): String = JSONObject().apply {
        put("format", FORMAT)
        put("version", VERSION)
        put("kind", "project")
        put("exportedAt", System.currentTimeMillis())
        put("projects", JSONArray().put(projectToJson(project)))
    }.toString(2)

    fun exportBackup(projects: List<CraftProject>): String = JSONObject().apply {
        put("format", FORMAT)
        put("version", VERSION)
        put("kind", "backup")
        put("exportedAt", System.currentTimeMillis())
        put("projects", JSONArray().apply { projects.forEach { put(projectToJson(it)) } })
    }.toString(2)

    fun importProjects(rawJson: String): List<CraftProject> {
        val root = runCatching { JSONObject(rawJson) }
            .getOrElse { throw IllegalArgumentException("File bukan JSON CRAFT yang valid.") }
        require(root.optString("format") == FORMAT) { "Format file tidak dikenali sebagai ekspor CRAFT." }
        require(root.optInt("version", -1) in 1..VERSION) { "Versi file ekspor belum didukung." }
        val array = root.optJSONArray("projects")
            ?: throw IllegalArgumentException("File tidak berisi daftar proyek.")
        require(array.length() in 1..500) { "Jumlah proyek dalam file tidak wajar." }
        return (0 until array.length()).map { index ->
            val item = array.optJSONObject(index)
                ?: throw IllegalArgumentException("Data proyek ke-${index + 1} rusak.")
            projectFromJson(item)
        }
    }

    private fun projectToJson(project: CraftProject): JSONObject = JSONObject().apply {
        put("name", project.name)
        put("description", project.description)
        put("rows", project.rows)
        put("cols", project.cols)
        put("cellWidth", project.cellWidth)
        put("cellHeight", project.cellHeight)
        put("maxIterations", project.maxIterations)
        put("distanceUnit", project.distanceUnit)
        put("costUnit", project.costUnit)
        put("payload", JSONObject(ProjectPayloadCodec.serialize(project)))
    }

    private fun projectFromJson(item: JSONObject): CraftProject {
        val rows = item.optInt("rows", 0)
        val cols = item.optInt("cols", 0)
        val cellWidth = item.optDouble("cellWidth", Double.NaN)
        val cellHeight = item.optDouble("cellHeight", Double.NaN)
        val maxIterations = item.optInt("maxIterations", 100)
        require(rows in 1..30 && cols in 1..30) { "Ukuran grid proyek impor harus 1–30." }
        require(cellWidth.isFinite() && cellWidth > 0.0) { "Lebar sel proyek impor tidak valid." }
        require(cellHeight.isFinite() && cellHeight > 0.0) { "Tinggi sel proyek impor tidak valid." }
        require(maxIterations in 1..10_000) { "Maksimum iterasi proyek impor tidak valid." }
        val payload = item.optJSONObject("payload")
            ?: throw IllegalArgumentException("Payload proyek impor tidak ditemukan.")
        val now = System.currentTimeMillis()
        val project = ProjectPayloadCodec.deserialize(
            id = UUID.randomUUID().toString(),
            name = item.optString("name", "Proyek Impor").ifBlank { "Proyek Impor" },
            description = item.optString("description", ""),
            rows = rows,
            cols = cols,
            cellWidth = cellWidth,
            cellHeight = cellHeight,
            maxIterations = maxIterations,
            distanceUnit = item.optString("distanceUnit", "m").ifBlank { "m" },
            costUnit = item.optString("costUnit", "Rp/(perjalanan·m)"),
            payloadJson = payload.toString(),
            createdAt = now,
            updatedAt = now
        ).let { parsed ->
            val idMap = parsed.departments.associate { it.id to UUID.randomUUID().toString() }
            parsed.copy(
                departments = parsed.departments.map { it.copy(id = idMap.getValue(it.id)) },
                fixedPoints = parsed.fixedPoints.map { it.copy(id = UUID.randomUUID().toString()) },
                optimizationSettings = parsed.optimizationSettings.copy(
                    sequenceDepartmentIds = parsed.optimizationSettings.sequenceDepartmentIds
                        .mapNotNull { idMap[it] }
                )
            )
        }
        validateStructure(project)
        return project
    }

    private fun validateStructure(project: CraftProject) {
        val n = project.departments.size
        require(n in 2..15) { "Proyek impor harus mempunyai 2–15 departemen." }
        require(project.departments.all { it.code.isNotBlank() && it.areaCells > 0 }) {
            "Kode dan luas departemen proyek impor harus valid."
        }
        require(project.departments.map { it.code.uppercase() }.distinct().size == n) {
            "Kode departemen proyek impor harus unik."
        }
        require(project.flowMatrix.size == n && project.flowMatrix.all { it.size == n }) {
            "Ukuran matriks flow proyek impor tidak sesuai."
        }
        require(project.costMatrix.size == n && project.costMatrix.all { it.size == n }) {
            "Ukuran matriks cost proyek impor tidak sesuai."
        }
        require((project.flowMatrix.flatten() + project.costMatrix.flatten())
            .all { it.isFinite() && it >= 0.0 }) {
            "Nilai matriks proyek impor harus nol atau positif."
        }
        require(project.initialGrid.size == project.rows &&
            project.initialGrid.all { it.size == project.cols }) {
            "Ukuran grid proyek impor tidak sesuai."
        }
        require(project.initialGrid.flatten().all { it in -1..n }) {
            "Grid proyek impor berisi nilai departemen yang tidak dikenal."
        }
        val settings = project.optimizationSettings
        require(settings.startCount in 1..50) { "Jumlah start proyek impor harus 1–50." }
        require(settings.bandWidthCells in 1..project.rows) {
            "Lebar band sequential proyek impor tidak valid."
        }
        require(settings.sequenceDepartmentIds.all { id ->
            project.departments.any { it.id == id }
        }) { "Urutan sequential proyek impor berisi departemen tidak dikenal." }
        require(project.fixedPoints.size <= 20) { "Titik tetap proyek impor terlalu banyak." }
        project.fixedPoints.forEach { point ->
            require(point.name.isNotBlank()) { "Nama titik tetap proyek impor tidak boleh kosong." }
            require(point.x.isFinite() && point.y.isFinite()) {
                "Koordinat titik tetap proyek impor harus valid."
            }
            val arrays = listOf(
                point.flowToDepartments,
                point.costToDepartments,
                point.flowFromDepartments,
                point.costFromDepartments
            )
            require(arrays.all { it.size == n }) {
                "Data flow/cost titik tetap harus sesuai jumlah departemen."
            }
            require(arrays.flatten().all { it.isFinite() && it >= 0.0 }) {
                "Flow/cost titik tetap harus nol atau positif."
            }
        }
    }
}
