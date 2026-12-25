package com.muhammadamin.craft.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.muhammadamin.craft.model.CraftProject
import com.muhammadamin.craft.model.ReportType
import com.muhammadamin.craft.model.SavedReport
import com.muhammadamin.craft.model.UserProfile

class CraftDatabaseHelper(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    companion object {
        private const val DB_NAME = "craft_facility_layout.db"
        private const val DB_VERSION = 1

        private const val TABLE_PROFILE = "user_profile"
        private const val TABLE_PROJECTS = "projects"
        private const val TABLE_REPORTS = "reports"
        private const val TABLE_STATS = "simulation_stats"
    }

    override fun onCreate(db: SQLiteDatabase) {
        // Fresh installs start empty. Existing user projects are never
        // seeded, replaced, or removed by database creation/upgrade.
        ensureTables(db)
        val statsCv = ContentValues().apply {
            put("id", 1)
            put("total_craft_runs", 0)
            put("last_project_name", "-")
            put("last_savings_pct", 0.0)
        }
        db.insertWithOnConflict(TABLE_STATS, null, statsCv, SQLiteDatabase.CONFLICT_IGNORE)
    }

    /**
     * Upgrades are additive only. User projects, reports, and profile data are
     * never dropped; new project fields live in the JSON payload and are read
     * with defaults by [ProjectPayloadCodec].
     */
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        ensureTables(db)
    }

    private fun ensureTables(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS $TABLE_PROFILE (" +
                "id INTEGER PRIMARY KEY CHECK (id = 1), " +
                "full_name TEXT NOT NULL, " +
                "institution TEXT NOT NULL, " +
                "nim TEXT NOT NULL, " +
                "dark_theme INTEGER NOT NULL DEFAULT 0)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS $TABLE_PROJECTS (" +
                "id TEXT PRIMARY KEY, " +
                "name TEXT NOT NULL, " +
                "description TEXT NOT NULL, " +
                "rows INTEGER NOT NULL, " +
                "cols INTEGER NOT NULL, " +
                "cell_width REAL NOT NULL, " +
                "cell_height REAL NOT NULL, " +
                "max_iterations INTEGER NOT NULL, " +
                "distance_unit TEXT NOT NULL, " +
                "cost_unit TEXT NOT NULL, " +
                "payload_json TEXT NOT NULL, " +
                "created_at INTEGER NOT NULL, " +
                "updated_at INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS $TABLE_REPORTS (" +
                "id TEXT PRIMARY KEY, " +
                "report_code TEXT NOT NULL, " +
                "simulation_id TEXT NOT NULL, " +
                "project_id TEXT NOT NULL, " +
                "project_name TEXT NOT NULL, " +
                "report_type TEXT NOT NULL, " +
                "file_path TEXT NOT NULL, " +
                "author_name TEXT NOT NULL, " +
                "author_institution TEXT NOT NULL, " +
                "author_nim TEXT NOT NULL, " +
                "initial_cost REAL NOT NULL, " +
                "final_cost REAL NOT NULL, " +
                "percentage_savings REAL NOT NULL, " +
                "created_at INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS $TABLE_STATS (" +
                "id INTEGER PRIMARY KEY CHECK (id = 1), " +
                "total_craft_runs INTEGER NOT NULL DEFAULT 0, " +
                "last_project_name TEXT NOT NULL DEFAULT '-', " +
                "last_savings_pct REAL NOT NULL DEFAULT 0.0)"
        )
    }

    fun getUserProfile(): UserProfile? {
        val db = readableDatabase
        val cursor = db.query(TABLE_PROFILE, null, "id = 1", null, null, null, null)
        return cursor.use {
            if (it.moveToFirst()) {
                UserProfile(
                    fullName = it.getString(it.getColumnIndexOrThrow("full_name")),
                    institution = it.getString(it.getColumnIndexOrThrow("institution")),
                    nim = it.getString(it.getColumnIndexOrThrow("nim")),
                    darkTheme = it.getInt(it.getColumnIndexOrThrow("dark_theme")) == 1
                )
            } else null
        }
    }

    fun saveUserProfile(profile: UserProfile) {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put("id", 1)
            put("full_name", profile.fullName.trim())
            put("institution", profile.institution.trim())
            put("nim", profile.nim.trim())
            put("dark_theme", if (profile.darkTheme) 1 else 0)
        }
        db.insertWithOnConflict(TABLE_PROFILE, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun serializePayload(project: CraftProject): String =
        ProjectPayloadCodec.serialize(project)

    private fun deserializeProject(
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
    ): CraftProject = ProjectPayloadCodec.deserialize(
        id, name, description, rows, cols, cellWidth, cellHeight,
        maxIterations, distanceUnit, costUnit, payloadJson, createdAt, updatedAt
    )

    private fun insertProjectInternal(db: SQLiteDatabase, project: CraftProject) {
        val cv = ContentValues().apply {
            put("id", project.id)
            put("name", project.name)
            put("description", project.description)
            put("rows", project.rows)
            put("cols", project.cols)
            put("cell_width", project.cellWidth)
            put("cell_height", project.cellHeight)
            put("max_iterations", project.maxIterations)
            put("distance_unit", project.distanceUnit)
            put("cost_unit", project.costUnit)
            put("payload_json", serializePayload(project))
            put("created_at", project.createdAt)
            put("updated_at", project.updatedAt)
        }
        db.insertWithOnConflict(TABLE_PROJECTS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun upsertProject(project: CraftProject) {
        val updated = project.copy(updatedAt = System.currentTimeMillis())
        insertProjectInternal(writableDatabase, updated)
    }

    fun getAllProjects(): List<CraftProject> {
        val list = mutableListOf<CraftProject>()
        val cursor = readableDatabase.query(TABLE_PROJECTS, null, null, null, null, null, "updated_at DESC")
        cursor.use {
            while (it.moveToNext()) {
                // One corrupt/legacy row must not brick the whole project list.
                runCatching {
                    deserializeProject(
                        id = it.getString(it.getColumnIndexOrThrow("id")),
                        name = it.getString(it.getColumnIndexOrThrow("name")),
                        description = it.getString(it.getColumnIndexOrThrow("description")),
                        rows = it.getInt(it.getColumnIndexOrThrow("rows")),
                        cols = it.getInt(it.getColumnIndexOrThrow("cols")),
                        cellWidth = it.getDouble(it.getColumnIndexOrThrow("cell_width")),
                        cellHeight = it.getDouble(it.getColumnIndexOrThrow("cell_height")),
                        maxIterations = it.getInt(it.getColumnIndexOrThrow("max_iterations")),
                        distanceUnit = it.getString(it.getColumnIndexOrThrow("distance_unit")),
                        costUnit = it.getString(it.getColumnIndexOrThrow("cost_unit")),
                        payloadJson = it.getString(it.getColumnIndexOrThrow("payload_json")),
                        createdAt = it.getLong(it.getColumnIndexOrThrow("created_at")),
                        updatedAt = it.getLong(it.getColumnIndexOrThrow("updated_at"))
                    )
                }.onSuccess { project -> list.add(project) }
            }
        }
        return list
    }

    fun deleteProject(projectId: String) {
        writableDatabase.delete(TABLE_PROJECTS, "id = ?", arrayOf(projectId))
    }

    data class SimulationStats(
        val totalRuns: Int,
        val lastProjectName: String,
        val lastSavingsPct: Double
    )

    fun getSimulationStats(): SimulationStats {
        val cursor = readableDatabase.query(TABLE_STATS, null, "id = 1", null, null, null, null)
        return cursor.use {
            if (it.moveToFirst()) {
                SimulationStats(
                    totalRuns = it.getInt(it.getColumnIndexOrThrow("total_craft_runs")),
                    lastProjectName = it.getString(it.getColumnIndexOrThrow("last_project_name")),
                    lastSavingsPct = it.getDouble(it.getColumnIndexOrThrow("last_savings_pct"))
                )
            } else SimulationStats(0, "-", 0.0)
        }
    }

    fun recordSimulationRun(projectName: String, savingsPct: Double) {
        val current = getSimulationStats()
        val cv = ContentValues().apply {
            put("id", 1)
            put("total_craft_runs", current.totalRuns + 1)
            put("last_project_name", projectName)
            put("last_savings_pct", savingsPct)
        }
        writableDatabase.insertWithOnConflict(TABLE_STATS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun insertReport(report: SavedReport) {
        val cv = ContentValues().apply {
            put("id", report.id)
            put("report_code", report.reportCode)
            put("simulation_id", report.simulationId)
            put("project_id", report.projectId)
            put("project_name", report.projectName)
            put("report_type", report.reportType.code)
            put("file_path", report.filePath)
            put("author_name", report.authorName)
            put("author_institution", report.authorInstitution)
            put("author_nim", report.authorNim)
            put("initial_cost", report.initialCost)
            put("final_cost", report.finalCost)
            put("percentage_savings", report.percentageSavings)
            put("created_at", report.createdAt)
        }
        writableDatabase.insertWithOnConflict(TABLE_REPORTS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getAllReports(): List<SavedReport> {
        val list = mutableListOf<SavedReport>()
        val cursor = readableDatabase.query(TABLE_REPORTS, null, null, null, null, null, "created_at DESC")
        cursor.use {
            while (it.moveToNext()) {
                val typeCode = it.getString(it.getColumnIndexOrThrow("report_type"))
                val rType = if (typeCode == ReportType.QUICK.code) ReportType.QUICK else ReportType.FULL
                list.add(
                    SavedReport(
                        id = it.getString(it.getColumnIndexOrThrow("id")),
                        reportCode = it.getString(it.getColumnIndexOrThrow("report_code")),
                        simulationId = it.getString(it.getColumnIndexOrThrow("simulation_id")),
                        projectId = it.getString(it.getColumnIndexOrThrow("project_id")),
                        projectName = it.getString(it.getColumnIndexOrThrow("project_name")),
                        reportType = rType,
                        filePath = it.getString(it.getColumnIndexOrThrow("file_path")),
                        authorName = it.getString(it.getColumnIndexOrThrow("author_name")),
                        authorInstitution = it.getString(it.getColumnIndexOrThrow("author_institution")),
                        authorNim = it.getString(it.getColumnIndexOrThrow("author_nim")),
                        initialCost = it.getDouble(it.getColumnIndexOrThrow("initial_cost")),
                        finalCost = it.getDouble(it.getColumnIndexOrThrow("final_cost")),
                        percentageSavings = it.getDouble(it.getColumnIndexOrThrow("percentage_savings")),
                        createdAt = it.getLong(it.getColumnIndexOrThrow("created_at"))
                    )
                )
            }
        }
        return list
    }

    fun deleteAllProjectsAndReports() {
        val db = writableDatabase
        db.delete(TABLE_PROJECTS, null, null)
        db.delete(TABLE_REPORTS, null, null)
    }

    fun deleteReport(reportId: String) {
        writableDatabase.delete(TABLE_REPORTS, "id = ?", arrayOf(reportId))
    }
}
