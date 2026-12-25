package com.muhammadamin.craft.data

import com.muhammadamin.craft.model.CraftProject
import com.muhammadamin.craft.model.Department
import com.muhammadamin.craft.model.ExchangeMode
import com.muhammadamin.craft.model.FixedPoint
import com.muhammadamin.craft.model.OptimizationMethod
import com.muhammadamin.craft.model.OptimizationSettings
import com.muhammadamin.craft.model.ShapePolicy
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * JSON payload codec kept separate from SQLite so legacy-project migration can
 * be unit-tested on the JVM. New fields are read with safe defaults; unknown
 * fields from newer versions are ignored.
 */
object ProjectPayloadCodec {

    fun serialize(project: CraftProject): String {
        val root = JSONObject()
        val departments = JSONArray()
        project.departments.forEach { department ->
            departments.put(JSONObject().apply {
                put("id", department.id)
                put("code", department.code)
                put("name", department.name)
                put("areaCells", department.areaCells)
                // Legacy fields are still written for downgrade compatibility,
                // but the engine derives dimensions from the grid.
                put("widthDim", department.widthDim)
                put("lengthDim", department.lengthDim)
                put("isFixed", department.isFixed)
                put("notes", department.notes)
                put("colorIndex", department.colorIndex)
            })
        }
        root.put("departments", departments)
        root.put("flowMatrix", matrixToJson(project.flowMatrix))
        root.put("costMatrix", matrixToJson(project.costMatrix))
        root.put("initialGrid", gridToJson(project.initialGrid))
        root.put("flowUnit", project.flowUnit)
        root.put("shapePolicy", JSONObject().apply {
            put("requireContiguousDepartments", project.shapePolicy.requireContiguousDepartments)
            val maxAspect = project.shapePolicy.maxBoundingAspectRatio
            if (maxAspect == null) {
                put("maxBoundingAspectRatio", JSONObject.NULL)
            } else {
                put("maxBoundingAspectRatio", maxAspect)
            }
        })
        root.put("fixedPoints", JSONArray().apply {
            project.fixedPoints.forEach { point ->
                put(JSONObject().apply {
                    put("id", point.id)
                    put("name", point.name)
                    put("x", point.x)
                    put("y", point.y)
                    put("flowToDepartments", doubleArrayToJson(point.flowToDepartments))
                    put("costToDepartments", doubleArrayToJson(point.costToDepartments))
                    put("flowFromDepartments", doubleArrayToJson(point.flowFromDepartments))
                    put("costFromDepartments", doubleArrayToJson(point.costFromDepartments))
                })
            }
        })
        root.put("optimizationSettings", JSONObject().apply {
            val settings = project.optimizationSettings
            put("method", settings.method.name)
            put("exchangeMode", settings.exchangeMode.name)
            put("startCount", settings.startCount)
            put("seed", settings.seed)
            put("bandWidthCells", settings.bandWidthCells)
            put("sequenceDepartmentIds", JSONArray().apply {
                settings.sequenceDepartmentIds.forEach { put(it) }
            })
        })
        return root.toString()
    }

    fun deserialize(
        id: String,
        name: String,
        description: String,
        rows: Int,
        cols: Int,
        cellWidth: Double,
        cellHeight: Double,
        maxIterations: Int,
        distanceUnit: String,
        costUnit: String,
        payloadJson: String,
        createdAt: Long,
        updatedAt: Long
    ): CraftProject {
        val root = JSONObject(payloadJson)
        val departmentArray = root.optJSONArray("departments") ?: JSONArray()
        val departments = (0 until departmentArray.length()).map { index ->
            val item = departmentArray.optJSONObject(index) ?: JSONObject()
            Department(
                id = item.optString("id", UUID.randomUUID().toString()),
                code = item.optString("code", ""),
                name = item.optString("name", ""),
                areaCells = item.optInt("areaCells", 0),
                widthDim = item.optDouble("widthDim", 0.0),
                lengthDim = item.optDouble("lengthDim", 0.0),
                isFixed = item.optBoolean("isFixed", false),
                notes = item.optString("notes", ""),
                colorIndex = item.optInt("colorIndex", index)
            )
        }

        val shapePolicy = root.optJSONObject("shapePolicy")?.let { policy ->
            val maxAspect = when {
                !policy.has("maxBoundingAspectRatio") -> ShapePolicy().maxBoundingAspectRatio
                policy.isNull("maxBoundingAspectRatio") -> null
                else -> policy.optDouble("maxBoundingAspectRatio", 4.0)
            }
            ShapePolicy(
                requireContiguousDepartments = policy.optBoolean(
                    "requireContiguousDepartments", true
                ),
                maxBoundingAspectRatio = maxAspect
            )
        } ?: ShapePolicy()

        return CraftProject(
            id = id,
            name = name,
            description = description,
            rows = rows,
            cols = cols,
            cellWidth = cellWidth,
            cellHeight = cellHeight,
            maxIterations = maxIterations,
            distanceUnit = distanceUnit,
            flowUnit = root.optString("flowUnit", "perjalanan/hari")
                .ifBlank { "perjalanan/hari" },
            costUnit = migrateCostUnit(costUnit),
            shapePolicy = shapePolicy,
            departments = departments,
            flowMatrix = matrixFromJson(root.optJSONArray("flowMatrix")),
            costMatrix = matrixFromJson(root.optJSONArray("costMatrix")),
            initialGrid = gridFromJson(root.optJSONArray("initialGrid")),
            fixedPoints = fixedPointsFromJson(root.optJSONArray("fixedPoints")),
            optimizationSettings = optimizationSettingsFromJson(
                root.optJSONObject("optimizationSettings")
            ),
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }

    /** Gives legacy ambiguous cost-unit labels their per-flow-per-distance meaning. */
    fun migrateCostUnit(costUnit: String): String = when (costUnit.trim()) {
        "", "satuan biaya" -> "satuan biaya/(perjalanan·m)"
        "Rp/unit-jarak" -> "Rp/(perjalanan·m)"
        else -> costUnit
    }

    private fun doubleArrayToJson(values: List<Double>): JSONArray =
        JSONArray().apply { values.forEach { put(it) } }

    private fun doubleArrayFromJson(array: JSONArray?): List<Double> {
        if (array == null) return emptyList()
        return (0 until array.length()).map { array.optDouble(it, 0.0) }
    }

    private fun fixedPointsFromJson(array: JSONArray?): List<FixedPoint> {
        if (array == null) return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            FixedPoint(
                id = item.optString("id", UUID.randomUUID().toString())
                    .ifBlank { UUID.randomUUID().toString() },
                name = item.optString("name", ""),
                x = item.optDouble("x", 0.0),
                y = item.optDouble("y", 0.0),
                flowToDepartments = doubleArrayFromJson(item.optJSONArray("flowToDepartments")),
                costToDepartments = doubleArrayFromJson(item.optJSONArray("costToDepartments")),
                flowFromDepartments = doubleArrayFromJson(item.optJSONArray("flowFromDepartments")),
                costFromDepartments = doubleArrayFromJson(item.optJSONArray("costFromDepartments"))
            )
        }
    }

    private fun optimizationSettingsFromJson(item: JSONObject?): OptimizationSettings {
        if (item == null) return OptimizationSettings()
        val defaults = OptimizationSettings()
        val sequenceArray = item.optJSONArray("sequenceDepartmentIds")
        return OptimizationSettings(
            method = runCatching {
                OptimizationMethod.valueOf(item.optString("method", defaults.method.name))
            }.getOrDefault(defaults.method),
            exchangeMode = runCatching {
                ExchangeMode.valueOf(item.optString("exchangeMode", defaults.exchangeMode.name))
            }.getOrDefault(defaults.exchangeMode),
            startCount = item.optInt("startCount", defaults.startCount),
            seed = item.optLong("seed", defaults.seed),
            bandWidthCells = item.optInt("bandWidthCells", defaults.bandWidthCells),
            sequenceDepartmentIds = if (sequenceArray == null) {
                emptyList()
            } else {
                (0 until sequenceArray.length()).map { sequenceArray.optString(it, "") }
                    .filter { it.isNotBlank() }
            }
        )
    }

    private fun matrixToJson(matrix: List<List<Double>>): JSONArray =
        JSONArray().apply {
            matrix.forEach { row -> put(JSONArray().apply { row.forEach { put(it) } }) }
        }

    private fun gridToJson(grid: List<List<Int>>): JSONArray =
        JSONArray().apply {
            grid.forEach { row -> put(JSONArray().apply { row.forEach { put(it) } }) }
        }

    private fun matrixFromJson(array: JSONArray?): List<List<Double>> {
        if (array == null) return emptyList()
        return (0 until array.length()).map { r ->
            val row = array.optJSONArray(r) ?: JSONArray()
            (0 until row.length()).map { c -> row.optDouble(c, 0.0) }
        }
    }

    private fun gridFromJson(array: JSONArray?): List<List<Int>> {
        if (array == null) return emptyList()
        return (0 until array.length()).map { r ->
            val row = array.optJSONArray(r) ?: JSONArray()
            (0 until row.length()).map { c -> row.optInt(c, 0) }
        }
    }
}
