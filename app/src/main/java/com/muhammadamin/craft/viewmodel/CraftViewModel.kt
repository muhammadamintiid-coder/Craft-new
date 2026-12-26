package com.muhammadamin.craft.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.print.PrintManager
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.muhammadamin.craft.data.CraftDatabaseHelper
import com.muhammadamin.craft.data.ExampleCalculation
import com.muhammadamin.craft.data.ProjectTransferCodec
import com.muhammadamin.craft.engine.CraftEngine
import com.muhammadamin.craft.model.CraftProject
import com.muhammadamin.craft.model.Department
import com.muhammadamin.craft.model.FixedPoint
import com.muhammadamin.craft.model.LayoutAlternative
import com.muhammadamin.craft.model.NewProjectFactory
import com.muhammadamin.craft.model.OptimizationSettings
import com.muhammadamin.craft.model.IterationSnapshot
import com.muhammadamin.craft.model.ReportType
import com.muhammadamin.craft.model.SavedReport
import com.muhammadamin.craft.model.ShapePolicy
import com.muhammadamin.craft.model.SimulationResult
import com.muhammadamin.craft.model.UserProfile
import com.muhammadamin.craft.pdf.PdfPrintAdapter
import com.muhammadamin.craft.pdf.PdfReportGenerator
import com.muhammadamin.craft.ui.i18n.AppLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

enum class AppScreen {
    SPLASH,
    SETUP,
    DASHBOARD,
    PROJECT_MANAGER,
    NEW_PROJECT,
    DEPARTMENT_DATA,
    FLOW_MATRIX,
    COST_MATRIX,
    LAYOUT_DESIGNER,
    OPTIMIZATION_SETUP,
    SIMULATION_ENGINE,
    RESULTS_ANALYSIS,
    REPORT_CENTER,
    SETTINGS_PROFILE
}

enum class SimulationStatus {
    IDLE,
    RUNNING,
    PAUSED,
    CANCELLED,
    COMPLETED
}

data class UiPreferences(
    val defaultDistanceUnit: String = "m",
    val defaultFlowUnit: String = "perjalanan/hari",
    val defaultCostUnit: String = "Rp/(perjalanan·m)",
    val defaultMaxAspectRatio: Double? = 4.0,
    val showLayoutLabels: Boolean = true,
    val showCentroids: Boolean = false,
    val language: AppLanguage = AppLanguage.INDONESIA
)

data class CraftUiState(
    val currentScreen: AppScreen = AppScreen.SPLASH,
    val splashProgress: Float = 0f,
    val splashStatus: String = "Menginisialisasi database SQLite...",
    val userProfile: UserProfile? = null,
    val darkTheme: Boolean = false,
    val projects: List<CraftProject> = emptyList(),
    val activeProject: CraftProject? = null,
    val stats: CraftDatabaseHelper.SimulationStats = CraftDatabaseHelper.SimulationStats(0, "-", 0.0),
    val simulationStatus: SimulationStatus = SimulationStatus.IDLE,
    val isCancelRequested: Boolean = false,
    val liveSnapshots: List<IterationSnapshot> = emptyList(),
    val latestResult: SimulationResult? = null,
    val savedReports: List<SavedReport> = emptyList(),
    val isGeneratingPdf: Boolean = false,
    val preferences: UiPreferences = UiPreferences(),
    val toastMessage: String? = null
) {
    val isSimulating: Boolean
        get() = simulationStatus == SimulationStatus.RUNNING ||
            simulationStatus == SimulationStatus.PAUSED
    val isPaused: Boolean
        get() = simulationStatus == SimulationStatus.PAUSED
}

class CraftViewModel(application: Application) : AndroidViewModel(application) {
    private val db = CraftDatabaseHelper(application)
    private val preferenceStore = application.getSharedPreferences("craft_preferences", Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(CraftUiState())
    val uiState: StateFlow<CraftUiState> = _uiState.asStateFlow()

    private var simJob: Job? = null
    @Volatile private var cancelFlag = false
    @Volatile private var pauseFlag = false
    @Volatile private var simulationRunId = 0L
    private val simulationLock = Any()
    private var simulationFinishing = false

    init {
        _uiState.update { it.copy(preferences = loadPreferences()) }
        runSplashInitialization()
    }

    private fun loadPreferences(): UiPreferences = UiPreferences(
        defaultDistanceUnit = preferenceStore.getString("distance_unit", "m") ?: "m",
        defaultFlowUnit = preferenceStore.getString("flow_unit", "perjalanan/hari") ?: "perjalanan/hari",
        defaultCostUnit = preferenceStore.getString("cost_unit", "Rp/(perjalanan·m)") ?: "Rp/(perjalanan·m)",
        defaultMaxAspectRatio = if (preferenceStore.getBoolean("aspect_enabled", true)) {
            preferenceStore.getFloat("aspect_ratio", 4.0f).toDouble()
        } else null,
        showLayoutLabels = preferenceStore.getBoolean("show_labels", true),
        showCentroids = preferenceStore.getBoolean("show_centroids", false),
        language = AppLanguage.fromCode(preferenceStore.getString("app_language", "id"))
    )

    fun savePreferences(preferences: UiPreferences) {
        val clean = preferences.copy(
            defaultDistanceUnit = preferences.defaultDistanceUnit.trim().ifBlank { "m" },
            defaultFlowUnit = preferences.defaultFlowUnit.trim().ifBlank { "perjalanan/hari" },
            defaultCostUnit = preferences.defaultCostUnit.trim().ifBlank { "Rp/(perjalanan·m)" },
            defaultMaxAspectRatio = preferences.defaultMaxAspectRatio
                ?.takeIf { it.isFinite() && it >= 1.0 }
        )
        preferenceStore.edit()
            .putString("distance_unit", clean.defaultDistanceUnit)
            .putString("flow_unit", clean.defaultFlowUnit)
            .putString("cost_unit", clean.defaultCostUnit)
            .putBoolean("aspect_enabled", clean.defaultMaxAspectRatio != null)
            .putFloat("aspect_ratio", (clean.defaultMaxAspectRatio ?: 4.0).toFloat())
            .putBoolean("show_labels", clean.showLayoutLabels)
            .putBoolean("show_centroids", clean.showCentroids)
            .putString("app_language", clean.language.code)
            .apply()
        _uiState.update { it.copy(preferences = clean, toastMessage = "Preferensi tersimpan.") }
    }

    fun setLanguage(language: AppLanguage) {
        preferenceStore.edit().putString("app_language", language.code).apply()
        _uiState.update { it.copy(preferences = it.preferences.copy(language = language)) }
    }

    fun exportActiveProjectJson(): String? =
        _uiState.value.activeProject?.let { ProjectTransferCodec.exportProject(it) }

    fun exportBackupJson(): String = ProjectTransferCodec.exportBackup(_uiState.value.projects)

    fun importProjectsJson(rawJson: String) {
        if (_uiState.value.isSimulating) {
            showToast("Tunggu simulasi selesai atau batalkan dulu sebelum mengimpor proyek.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val imported = ProjectTransferCodec.importProjects(rawJson)
                imported.forEach { db.upsertProject(it) }
                imported to db.getAllProjects()
            }.onSuccess { (imported, all) ->
                withContext(Dispatchers.Main) {
                    _uiState.update {
                        it.copy(
                            projects = all,
                            activeProject = imported.firstOrNull() ?: it.activeProject,
                            latestResult = null,
                            liveSnapshots = emptyList(),
                            simulationStatus = SimulationStatus.IDLE,
                            currentScreen = AppScreen.DASHBOARD,
                            toastMessage = "${imported.size} proyek berhasil diimpor sebagai salinan baru."
                        )
                    }
                }
            }.onFailure { error ->
                withContext(Dispatchers.Main) {
                    showToast("Impor gagal: ${error.message ?: "file tidak valid"}")
                }
            }
        }
    }

    fun deleteAllProjectsAndReports() {
        if (_uiState.value.isSimulating) {
            showToast("Tunggu simulasi selesai atau batalkan dulu sebelum menghapus data.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            db.deleteAllProjectsAndReports()
            withContext(Dispatchers.Main) {
                _uiState.update {
                    it.copy(
                        projects = emptyList(),
                        activeProject = null,
                        savedReports = emptyList(),
                        latestResult = null,
                        liveSnapshots = emptyList(),
                        simulationStatus = SimulationStatus.IDLE,
                        currentScreen = AppScreen.DASHBOARD,
                        toastMessage = "Semua proyek dan arsip laporan dihapus. Profil tetap tersimpan."
                    )
                }
            }
        }
    }

    fun runSplashInitialization(replayOnly: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    currentScreen = AppScreen.SPLASH,
                    splashProgress = 0.15f,
                    splashStatus = "Memeriksa penyimpanan lokal SQLite..."
                )
            }
            delay(350)
            val profile = withContext(Dispatchers.IO) { db.getUserProfile() }
            _uiState.update {
                it.copy(
                    splashProgress = 0.55f,
                    splashStatus = "Memuat proyek Anda...",
                    userProfile = profile,
                    darkTheme = profile?.darkTheme ?: false
                )
            }
            delay(350)
            val projects = withContext(Dispatchers.IO) { db.getAllProjects() }
            val reports = withContext(Dispatchers.IO) { db.getAllReports() }
            val stats = withContext(Dispatchers.IO) { db.getSimulationStats() }
            _uiState.update {
                it.copy(
                    splashProgress = 1f,
                    splashStatus = "Siap digunakan.",
                    projects = projects,
                    activeProject = it.activeProject ?: projects.firstOrNull(),
                    savedReports = reports,
                    stats = stats
                )
            }
            delay(350)
            val nextScreen = when {
                replayOnly -> AppScreen.SETTINGS_PROFILE
                profile == null -> AppScreen.SETUP
                else -> AppScreen.DASHBOARD
            }
            _uiState.update { it.copy(currentScreen = nextScreen) }
        }
    }

    fun navigate(screen: AppScreen) {
        _uiState.update { it.copy(currentScreen = screen) }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun showToast(msg: String) {
        _uiState.update { it.copy(toastMessage = msg) }
    }

    fun saveProfile(fullName: String, institution: String, nim: String, isInitialSetup: Boolean) {
        val currentTheme = _uiState.value.darkTheme
        val profile = UserProfile(
            fullName = fullName.trim(),
            institution = institution.trim(),
            nim = nim.trim(),
            darkTheme = currentTheme
        )
        viewModelScope.launch(Dispatchers.IO) {
            db.saveUserProfile(profile)
            withContext(Dispatchers.Main) {
                _uiState.update {
                    it.copy(
                        userProfile = profile,
                        currentScreen = if (isInitialSetup) AppScreen.DASHBOARD else it.currentScreen,
                        toastMessage = if (isInitialSetup) "Identitas tersimpan!" else "Profil diperbarui (berlaku untuk laporan baru)."
                    )
                }
            }
        }
    }

    fun toggleDarkTheme(enabled: Boolean) {
        val existing = _uiState.value.userProfile
        _uiState.update { it.copy(darkTheme = enabled, userProfile = existing?.copy(darkTheme = enabled)) }
        if (existing != null) {
            viewModelScope.launch(Dispatchers.IO) {
                db.saveUserProfile(existing.copy(darkTheme = enabled))
            }
        }
    }

    fun selectProject(project: CraftProject) {
        if (_uiState.value.isSimulating) {
            showToast("Tunggu simulasi selesai atau batalkan dulu sebelum mengganti proyek.")
            return
        }
        _uiState.update {
            it.copy(
                activeProject = project,
                latestResult = null,
                liveSnapshots = emptyList(),
                simulationStatus = SimulationStatus.IDLE,
                isCancelRequested = false,
                toastMessage = "Proyek aktif: ${project.name}"
            )
        }
    }

    fun createNewProject(
        name: String,
        description: String,
        rows: Int,
        cols: Int,
        cellWidth: Double,
        cellHeight: Double
    ) {
        if (_uiState.value.isSimulating) {
            showToast("Tunggu simulasi selesai atau batalkan dulu sebelum membuat proyek baru.")
            return
        }
        val form = NewProjectFactory.parseForm(
            name = name,
            description = description,
            rowsText = rows.toString(),
            colsText = cols.toString(),
            cellWidthText = cellWidth.toString(),
            cellHeightText = cellHeight.toString()
        )
        if (!form.errors.isValid) {
            showToast("Periksa kembali nama proyek, ukuran grid, dan ukuran sel.")
            return
        }
        val preferences = _uiState.value.preferences
        val newProj = NewProjectFactory.create(
            form = form,
            distanceUnit = preferences.defaultDistanceUnit,
            flowUnit = preferences.defaultFlowUnit,
            costUnit = preferences.defaultCostUnit,
            maxBoundingAspectRatio = preferences.defaultMaxAspectRatio
        )
        insertCreatedProject(
            project = newProj,
            destination = AppScreen.DEPARTMENT_DATA,
            toast = "Proyek '${newProj.name}' dibuat. Tambahkan departemen untuk memulai."
        )
    }

    /**
     * Loads the optional example calculation from the dashboard action.
     * This is intentionally separate from manual project creation.
     */
    fun createExampleCalculationProject() {
        if (_uiState.value.isSimulating) {
            showToast("Tunggu simulasi selesai atau batalkan dulu sebelum memuat contoh perhitungan.")
            return
        }
        val example = ExampleCalculation.createProject().copy(
            id = UUID.randomUUID().toString(),
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        insertCreatedProject(
            project = example,
            destination = AppScreen.DASHBOARD,
            toast = "Contoh perhitungan dimuat dan siap dioptimasi."
        )
    }

    private fun insertCreatedProject(
        project: CraftProject,
        destination: AppScreen,
        toast: String
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            db.upsertProject(project)
            val all = db.getAllProjects()
            withContext(Dispatchers.Main) {
                _uiState.update {
                    it.copy(
                        projects = all,
                        activeProject = project,
                        latestResult = null,
                        liveSnapshots = emptyList(),
                        simulationStatus = SimulationStatus.IDLE,
                        isCancelRequested = false,
                        currentScreen = destination,
                        toastMessage = toast
                    )
                }
            }
        }
    }

    fun duplicateProject(project: CraftProject) {
        if (_uiState.value.isSimulating) {
            showToast("Tunggu simulasi selesai atau batalkan dulu sebelum menggandakan proyek.")
            return
        }
        val copy = project.copy(
            id = UUID.randomUUID().toString(),
            name = "${project.name} (Salinan)",
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        viewModelScope.launch(Dispatchers.IO) {
            db.upsertProject(copy)
            val all = db.getAllProjects()
            withContext(Dispatchers.Main) {
                _uiState.update {
                    it.copy(
                        projects = all,
                        activeProject = copy,
                        latestResult = null,
                        liveSnapshots = emptyList(),
                        simulationStatus = SimulationStatus.IDLE,
                        isCancelRequested = false,
                        toastMessage = "Proyek digandakan."
                    )
                }
            }
        }
    }

    fun renameProject(project: CraftProject, newName: String) {
        if (newName.trim().isEmpty()) return
        val updated = project.copy(name = newName.trim())
        updateActiveProject(updated, "Nama proyek diperbarui.")
    }

    fun deleteProject(projectId: String) {
        if (_uiState.value.isSimulating) {
            showToast("Tunggu simulasi selesai atau batalkan dulu sebelum menghapus proyek.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            db.deleteProject(projectId)
            val all = db.getAllProjects()
            withContext(Dispatchers.Main) {
                _uiState.update {
                    val nextActive = if (it.activeProject?.id == projectId) all.firstOrNull() else it.activeProject
                    it.copy(
                        projects = all,
                        activeProject = nextActive,
                        latestResult = if (it.activeProject?.id == projectId) null else it.latestResult,
                        liveSnapshots = if (it.activeProject?.id == projectId) emptyList() else it.liveSnapshots,
                        simulationStatus = if (it.activeProject?.id == projectId) {
                            SimulationStatus.IDLE
                        } else {
                            it.simulationStatus
                        },
                        isCancelRequested = if (it.activeProject?.id == projectId) false else it.isCancelRequested,
                        toastMessage = "Proyek dihapus."
                    )
                }
            }
        }
    }

    fun updateActiveProject(updated: CraftProject, toast: String? = null) {
        if (_uiState.value.isSimulating) {
            showToast("Tunggu simulasi selesai atau batalkan dulu sebelum mengubah proyek.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            db.upsertProject(updated)
            val all = db.getAllProjects()
            withContext(Dispatchers.Main) {
                _uiState.update {
                    it.copy(
                        projects = all,
                        activeProject = updated,
                        toastMessage = toast ?: it.toastMessage
                    )
                }
            }
        }
    }

    private fun resizeValues(values: List<Double>, size: Int): List<Double> =
        List(size) { index -> values.getOrNull(index) ?: 0.0 }

    fun addDepartment(code: String, name: String, areaCells: Int, isFixed: Boolean) {
        val proj = _uiState.value.activeProject ?: return
        if (proj.departments.size >= CraftEngine.MAXD) {
            showToast("Maksimum ${CraftEngine.MAXD} departemen didukung.")
            return
        }
        val cleanCode = code.trim().uppercase()
        if (cleanCode.isEmpty() || proj.departments.any { it.code.equals(cleanCode, ignoreCase = true) }) {
            showToast("Kode departemen harus unik dan tidak boleh kosong.")
            return
        }
        val newDept = Department(
            code = cleanCode,
            name = name.trim().ifEmpty { "Departemen $cleanCode" },
            areaCells = areaCells.coerceAtLeast(1),
            isFixed = isFixed,
            colorIndex = proj.departments.size
        )
        val newDepts = proj.departments + newDept
        val newFlow = expandMatrix(proj.flowMatrix, newDepts.size, 0.0)
        val newCost = expandMatrix(proj.costMatrix, newDepts.size, 0.0)
        val sequenceIds = CraftEngine.normalizedSequence(proj)
            .map { proj.departments[it - 1].id } + newDept.id
        updateActiveProject(
            proj.copy(
                departments = newDepts,
                flowMatrix = newFlow,
                costMatrix = newCost,
                fixedPoints = proj.fixedPoints.map { point ->
                    point.copy(
                        flowToDepartments = resizeValues(point.flowToDepartments, newDepts.size),
                        costToDepartments = resizeValues(point.costToDepartments, newDepts.size),
                        flowFromDepartments = resizeValues(point.flowFromDepartments, newDepts.size),
                        costFromDepartments = resizeValues(point.costFromDepartments, newDepts.size)
                    )
                },
                optimizationSettings = proj.optimizationSettings.copy(
                    sequenceDepartmentIds = sequenceIds
                )
            ),
            "Departemen $cleanCode ditambahkan."
        )
    }

    fun updateDepartmentIdentity(index: Int, code: String, name: String) {
        val dept = _uiState.value.activeProject?.departments?.getOrNull(index) ?: return
        updateDepartment(index, code, name, dept.areaCells, dept.isFixed)
    }

    fun updateDepartment(index: Int, code: String, name: String, areaCells: Int, isFixed: Boolean) {
        val proj = _uiState.value.activeProject ?: return
        val cleanCode = code.trim().uppercase()
        if (index !in proj.departments.indices || cleanCode.isBlank() ||
            proj.departments.withIndex().any { it.index != index && it.value.code.equals(cleanCode, ignoreCase = true) }) {
            showToast("Kode departemen harus unik dan tidak boleh kosong.")
            return
        }
        if (areaCells !in 1..(proj.rows * proj.cols)) {
            showToast("Luas departemen harus antara 1 dan ${proj.rows * proj.cols} sel.")
            return
        }
        val previous = proj.departments[index]
        val updatedDepts = proj.departments.mapIndexed { i, dept ->
            if (i == index) dept.copy(
                code = cleanCode,
                name = name.trim().ifBlank { "Departemen $cleanCode" },
                areaCells = areaCells,
                isFixed = isFixed
            ) else dept
        }
        // The grid is intentionally not rewritten here: changing a target area
        // must be reconciled explicitly in the layout designer, never silently.
        val message = if (previous.areaCells != areaCells) {
            "Departemen diperbarui. Sesuaikan jumlah selnya di Layout agar sesuai target baru."
        } else {
            "Departemen diperbarui."
        }
        updateActiveProject(proj.copy(departments = updatedDepts), message)
    }

    fun removeDepartment(index: Int) {
        val proj = _uiState.value.activeProject ?: return
        if (index !in proj.departments.indices) return
        val removedOneBased = index + 1
        val newDepts = proj.departments.filterIndexed { i, _ -> i != index }
        val newFlow = shrinkMatrix(proj.flowMatrix, index)
        val newCost = shrinkMatrix(proj.costMatrix, index)
        val newGrid = proj.initialGrid.map { row ->
            row.map { cell ->
                when {
                    cell == removedOneBased -> 0
                    cell > removedOneBased -> cell - 1
                    else -> cell
                }
            }
        }
        fun removeValue(values: List<Double>): List<Double> =
            resizeValues(values, proj.departments.size)
                .filterIndexed { i, _ -> i != index }
        updateActiveProject(
            proj.copy(
                departments = newDepts,
                flowMatrix = newFlow,
                costMatrix = newCost,
                initialGrid = newGrid,
                fixedPoints = proj.fixedPoints.map { point ->
                    point.copy(
                        flowToDepartments = removeValue(point.flowToDepartments),
                        costToDepartments = removeValue(point.costToDepartments),
                        flowFromDepartments = removeValue(point.flowFromDepartments),
                        costFromDepartments = removeValue(point.costFromDepartments)
                    )
                },
                optimizationSettings = proj.optimizationSettings.copy(
                    sequenceDepartmentIds = proj.optimizationSettings.sequenceDepartmentIds
                        .filter { it != proj.departments[index].id }
                )
            ),
            "Departemen dihapus."
        )
    }

    fun toggleDepartmentFixed(index: Int) {
        val proj = _uiState.value.activeProject ?: return
        val newDepts = proj.departments.mapIndexed { idx, d ->
            if (idx == index) d.copy(isFixed = !d.isFixed) else d
        }
        updateActiveProject(proj.copy(departments = newDepts))
    }

    fun updateProjectSettings(
        distanceUnit: String,
        flowUnit: String,
        costUnit: String,
        maxIterations: Int,
        maxBoundingAspectRatio: Double?,
        optimizationSettings: OptimizationSettings? = null
    ) {
        val proj = _uiState.value.activeProject ?: return
        updateActiveProject(
            proj.copy(
                distanceUnit = distanceUnit.trim().ifBlank { "m" },
                flowUnit = flowUnit.trim().ifBlank { "perjalanan/hari" },
                costUnit = costUnit.trim().ifBlank { "Rp/(perjalanan·m)" },
                maxIterations = maxIterations.coerceIn(1, 10_000),
                shapePolicy = ShapePolicy(
                    requireContiguousDepartments = true,
                    maxBoundingAspectRatio = maxBoundingAspectRatio
                ),
                optimizationSettings = optimizationSettings ?: proj.optimizationSettings
            ),
            "Pengaturan optimasi diperbarui."
        )
    }

    fun saveFixedPoint(point: FixedPoint) {
        val proj = _uiState.value.activeProject ?: return
        val n = proj.departments.size
        val normalized = point.copy(
            name = point.name.trim(),
            flowToDepartments = resizeValues(point.flowToDepartments, n),
            costToDepartments = resizeValues(point.costToDepartments, n),
            flowFromDepartments = resizeValues(point.flowFromDepartments, n),
            costFromDepartments = resizeValues(point.costFromDepartments, n)
        )
        val arrays = listOf(
            normalized.flowToDepartments,
            normalized.costToDepartments,
            normalized.flowFromDepartments,
            normalized.costFromDepartments
        )
        if (normalized.name.isBlank() || !normalized.x.isFinite() ||
            !normalized.y.isFinite() ||
            arrays.flatten().any { !it.isFinite() || it < 0.0 }
        ) {
            showToast("Periksa nama, koordinat, serta flow/cost titik tetap.")
            return
        }
        if (proj.fixedPoints.any {
                it.id != normalized.id &&
                    it.name.equals(normalized.name, ignoreCase = true)
            }
        ) {
            showToast("Nama titik tetap harus unik.")
            return
        }
        val exists = proj.fixedPoints.any { it.id == normalized.id }
        if (!exists && proj.fixedPoints.size >= 20) {
            showToast("Maksimum 20 titik tetap didukung.")
            return
        }
        val updated = if (exists) {
            proj.fixedPoints.map { if (it.id == normalized.id) normalized else it }
        } else {
            proj.fixedPoints + normalized
        }
        updateActiveProject(
            proj.copy(fixedPoints = updated),
            if (exists) "Titik tetap diperbarui." else "Titik tetap ditambahkan."
        )
    }

    fun deleteFixedPoint(pointId: String) {
        val proj = _uiState.value.activeProject ?: return
        updateActiveProject(
            proj.copy(fixedPoints = proj.fixedPoints.filter { it.id != pointId }),
            "Titik tetap dihapus."
        )
    }

    /**
     * Explicitly applies a result alternative as the project layout. Running
     * an optimization never calls this automatically.
     */
    fun applyLayoutAlternative(alternative: LayoutAlternative) {
        val proj = _uiState.value.activeProject ?: return
        val result = _uiState.value.latestResult
        if (result == null || result.projectId != proj.id) {
            showToast("Alternatif ini bukan berasal dari proyek aktif.")
            return
        }
        if (alternative.grid.size != proj.rows ||
            alternative.grid.any { it.size != proj.cols } ||
            alternative.grid.flatten().any { it !in CraftEngine.BLOCKED..proj.departments.size }
        ) {
            showToast("Grid alternatif tidak sesuai proyek aktif.")
            return
        }
        updateActiveProject(
            proj.copy(initialGrid = alternative.grid),
            "Alternatif peringkat ${alternative.rank} diterapkan sebagai layout proyek."
        )
    }


    fun updateMatrixCell(isFlow: Boolean, r: Int, c: Int, value: Double) {
        val proj = _uiState.value.activeProject ?: return
        if (r == c) return
        val target = if (isFlow) proj.flowMatrix else proj.costMatrix
        val updated = target.mapIndexed { ri, row ->
            row.mapIndexed { ci, oldVal ->
                if (ri == r && ci == c && value.isFinite()) value.coerceAtLeast(0.0) else oldVal
            }
        }
        updateActiveProject(
            if (isFlow) proj.copy(flowMatrix = updated) else proj.copy(costMatrix = updated)
        )
    }

    fun pasteMatrixFromText(isFlow: Boolean, rawText: String) {
        val proj = _uiState.value.activeProject ?: return
        val n = proj.departments.size
        val lines = rawText.trim().lines().filter { it.isNotBlank() }
        if (lines.size < n) {
            showToast("Data tempel kurang dari $n baris.")
            return
        }
        val current = (if (isFlow) proj.flowMatrix else proj.costMatrix).map { it.toMutableList() }.toMutableList()
        for (i in 0 until n) {
            val tokens = lines[i].trim().split(Regex("[\\t,;\\s]+"))
            for (j in 0 until minOf(n, tokens.size)) {
                if (i != j) {
                    val parsed = tokens[j].replace(",", ".").toDoubleOrNull()
                    if (parsed != null && parsed.isFinite() && parsed >= 0.0) {
                        current[i][j] = parsed
                    }
                }
            }
        }
        updateActiveProject(
            if (isFlow) proj.copy(flowMatrix = current) else proj.copy(costMatrix = current),
            "Data matriks berhasil ditempel!"
        )
    }

    fun applyMatrix(isFlow: Boolean, matrix: List<List<Double>>) {
        val proj = _uiState.value.activeProject ?: return
        val n = proj.departments.size
        if (matrix.size != n || matrix.any { it.size != n }) {
            showToast("Ukuran matriks harus ${n}×${n}.")
            return
        }
        if (matrix.flatten().any { !it.isFinite() || it < 0.0 }) {
            showToast("Nilai matriks harus berupa angka nol atau positif.")
            return
        }
        val normalized = matrix.mapIndexed { r, row ->
            row.mapIndexed { c, value -> if (r == c) 0.0 else value }
        }
        updateActiveProject(
            if (isFlow) proj.copy(flowMatrix = normalized) else proj.copy(costMatrix = normalized),
            if (isFlow) "Matriks flow diterapkan." else "Matriks cost diterapkan."
        )
    }

    fun replaceGrid(grid: List<List<Int>>, toast: String? = null) {
        val proj = _uiState.value.activeProject ?: return
        if (grid.size != proj.rows || grid.any { it.size != proj.cols }) return
        if (grid.flatten().any { it !in CraftEngine.BLOCKED..proj.departments.size }) return
        updateActiveProject(proj.copy(initialGrid = grid), toast)
    }

    fun updateGridCell(r: Int, c: Int, deptOneBased: Int) {
        val proj = _uiState.value.activeProject ?: return
        if (deptOneBased !in CraftEngine.BLOCKED..proj.departments.size) return
        val newGrid = proj.initialGrid.mapIndexed { ri, row ->
            row.mapIndexed { ci, v -> if (ri == r && ci == c) deptOneBased else v }
        }
        updateActiveProject(proj.copy(initialGrid = newGrid))
    }

    fun clearGrid() {
        val proj = _uiState.value.activeProject ?: return
        // Clearing turns departments into dummy space but preserves blocked cells.
        val cleared = proj.initialGrid.map { row ->
            row.map { value -> if (value == CraftEngine.BLOCKED) CraftEngine.BLOCKED else CraftEngine.DUMMY }
        }
        updateActiveProject(
            proj.copy(initialGrid = cleared),
            "Departemen dikosongkan menjadi dummy; sel terblokir dipertahankan."
        )
    }

    fun startSimulation() {
        val currentState = _uiState.value
        if (currentState.isSimulating || simJob?.isActive == true) {
            showToast("Simulasi masih berjalan.")
            return
        }
        val proj = currentState.activeProject ?: return
        val validation = CraftEngine.validateOptimizationProject(proj)
        if (!validation.isValid) {
            showToast(validation.errors.first())
            return
        }

        val runId = synchronized(simulationLock) {
            cancelFlag = false
            pauseFlag = false
            simulationFinishing = false
            simulationRunId += 1
            simulationRunId
        }
        _uiState.update {
            it.copy(
                currentScreen = AppScreen.SIMULATION_ENGINE,
                simulationStatus = SimulationStatus.RUNNING,
                isCancelRequested = false,
                liveSnapshots = emptyList(),
                latestResult = null
            )
        }

        simJob = viewModelScope.launch(Dispatchers.Default) {
            val engineResult = CraftEngine.runOptimization(
                project = proj,
                isPaused = { pauseFlag },
                isCancelled = { cancelFlag },
                onProgress = { snap ->
                    if (runId == simulationRunId) {
                        _uiState.update { state ->
                            if (runId == simulationRunId) {
                                state.copy(liveSnapshots = state.liveSnapshots + snap)
                            } else {
                                state
                            }
                        }
                    }
                }
            )

            // Close the cancel race before recording statistics: if cancel was
            // requested before this finishing gate, the result is partial even
            // when the engine had just produced its final iteration. If the
            // gate is taken first, a later cancel is too late and is ignored.
            val cancelBeforeFinish = synchronized(simulationLock) {
                simulationFinishing = true
                cancelFlag
            }
            val result = if (cancelBeforeFinish && !engineResult.isCancelled) {
                engineResult.copy(
                    isCancelled = true,
                    stopReason = "Simulasi dibatalkan pengguna; hasil sementara bukan optimum lokal."
                )
            } else {
                engineResult
            }
            val updatedStats = if (result.isCancelled) {
                db.getSimulationStats()
            } else {
                db.recordSimulationRun(proj.name, result.percentageSavings)
                db.getSimulationStats()
            }
            withContext(Dispatchers.Main) {
                if (runId == simulationRunId) {
                    _uiState.update {
                        it.copy(
                            simulationStatus = if (result.isCancelled) {
                                SimulationStatus.CANCELLED
                            } else {
                                SimulationStatus.COMPLETED
                            },
                            isCancelRequested = false,
                            latestResult = result,
                            stats = updatedStats,
                            toastMessage = if (result.isCancelled) {
                                "Simulasi dibatalkan; hasil sementara ditampilkan."
                            } else {
                                "Optimasi selesai (optimum lokal/terbaik yang ditemukan)."
                            }
                        )
                    }
                }
            }
        }
    }

    fun togglePauseSimulation() {
        val status = _uiState.value.simulationStatus
        if (status != SimulationStatus.RUNNING && status != SimulationStatus.PAUSED) return
        if (cancelFlag) return
        pauseFlag = status == SimulationStatus.RUNNING
        _uiState.update {
            it.copy(
                simulationStatus = if (pauseFlag) {
                    SimulationStatus.PAUSED
                } else {
                    SimulationStatus.RUNNING
                }
            )
        }
    }

    fun cancelSimulation() {
        val accepted = synchronized(simulationLock) {
            val status = _uiState.value.simulationStatus
            if ((status == SimulationStatus.RUNNING || status == SimulationStatus.PAUSED) &&
                !simulationFinishing && !cancelFlag
            ) {
                // Do not cancel the coroutine job: the engine checks this flag
                // and returns a flagged partial result.
                cancelFlag = true
                pauseFlag = false
                true
            } else {
                false
            }
        }
        if (!accepted) return
        _uiState.update {
            it.copy(
                simulationStatus = SimulationStatus.RUNNING,
                isCancelRequested = true,
                toastMessage = "Membatalkan simulasi..."
            )
        }
    }

    fun exportResultsCsv(context: Context) {
        val project = _uiState.value.activeProject ?: return
        val result = _uiState.value.latestResult ?: run {
            showToast("Jalankan optimasi terlebih dahulu.")
            return
        }
        try {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, "CRAFT_Hasil_${project.name.replace(Regex("[^A-Za-z0-9_-]"), "_")}.csv")
            fun csv(value: String): String = "\"" + value.replace("\"", "\"\"") + "\""
            val lines = mutableListOf<String>()
            val dummyCells = result.finalGrid.sumOf { row -> row.count { it == CraftEngine.DUMMY } }
            val blockedCells = result.finalGrid.sumOf { row -> row.count { it == CraftEngine.BLOCKED } }
            val objectiveUnit = "${project.costUnit} × ${project.flowUnit} × ${project.distanceUnit}"
            lines += "LAPORAN HASIL OPTIMASI TATA LETAK (OPTIMUM LOKAL)"
            lines += "Metode,${csv(result.method.displayName)}"
            lines += "Mode pertukaran,${csv(result.exchangeMode.displayName)}"
            lines += "Seed,${result.seed}"
            lines += "Start diminta,${result.startsRequested}"
            lines += "Start selesai,${result.startsCompleted}"
            lines += "Start terbaik,${result.bestStartNumber}"
            if (result.finalSequence.isNotEmpty()) {
                lines += "Urutan akhir,${csv(result.finalSequence.joinToString(" -> "))}"
            }
            lines += "Proyek,${csv(project.name)}"
            lines += "Status,${csv(if (result.isCancelled) "Hasil sementara - simulasi dibatalkan" else "Selesai - optimum lokal/terbaik yang ditemukan")}"
            lines += "Alasan berhenti,${csv(result.stopReason ?: "-")}"
            lines += "Satuan jarak,${csv(project.distanceUnit)}"
            lines += "Satuan flow,${csv(project.flowUnit)}"
            lines += "Satuan cost (per satuan flow per satuan jarak),${csv(project.costUnit)}"
            lines += "Satuan objective,${csv(objectiveUnit)}"
            lines += "Kebijakan bentuk,${csv("Departemen kontinu; batas aspek rasio " + (project.shapePolicy.maxBoundingAspectRatio?.toString() ?: "nonaktif"))}"
            lines += "Sel dummy akhir,$dummyCells"
            lines += "Sel terblokir akhir,$blockedCells"
            lines += "Jumlah iterasi,${result.iterationCount}"
            lines += "Biaya antar-departemen awal,${result.initialDepartmentCost}"
            lines += "Biaya titik tetap awal,${result.initialFixedPointCost}"
            lines += "Biaya awal,${result.initialCost}"
            lines += "Biaya antar-departemen akhir,${result.finalDepartmentCost}"
            lines += "Biaya titik tetap akhir,${result.finalFixedPointCost}"
            lines += "Biaya akhir,${result.finalCost}"
            lines += "Penghematan,${result.absoluteSavings}"
            lines += "Penghematan persen,${result.percentageSavings}"
            result.warnings.forEach { warning -> lines += "Peringatan,${csv(warning)}" }
            lines += ""
            lines += "Riwayat Iterasi"
            lines += "Iterasi,Deskripsi Pertukaran,Biaya,Alasan berhenti"
            result.snapshots.forEach { snap ->
                lines += "${snap.iterationNumber},${csv(snap.swapDescription)},${snap.totalCost},${csv(snap.stopReason ?: "")}"
            }
            if (result.alternatives.isNotEmpty()) {
                lines += ""
                lines += "Alternatif Terbaik Unik"
                lines += "Peringkat,Start,Total Biaya,Biaya Antar-Departemen,Biaya Titik Tetap,Urutan,Iterasi,Status"
                result.alternatives.forEach { alternative ->
                    lines += listOf(
                        alternative.rank.toString(),
                        alternative.startNumber.toString(),
                        alternative.totalCost.toString(),
                        alternative.departmentCost.toString(),
                        alternative.fixedPointCost.toString(),
                        csv(alternative.sequence.joinToString(" -> ")),
                        alternative.iterationCount.toString(),
                        csv(if (alternative.isCancelled) "Sementara/dibatalkan" else alternative.stopReason ?: "Selesai")
                    ).joinToString(",")
                }
            }
            if (result.fixedPoints.isNotEmpty()) {
                lines += ""
                lines += "Titik Tetap Eksternal"
                lines += "Nama,X,Y"
                result.fixedPoints.forEach { point ->
                    lines += "${csv(point.name)},${point.x},${point.y}"
                }
            }
            lines += ""
            lines += "Tata Letak Akhir"
            lines += "Legenda,${csv(">0 = departemen; 0 = dummy; -1 = terblokir")}"
            result.finalGrid.forEach { row -> lines += row.joinToString(",") }
            file.writeText("\uFEFF" + lines.joinToString("\r\n"), Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Hasil CRAFT - ${project.name}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Ekspor hasil CRAFT ke Excel"))
        } catch (e: Exception) {
            showToast("Ekspor gagal: ${e.message ?: "kesalahan tidak diketahui"}")
        }
    }

    fun generatePdfReport(reportType: ReportType) {
        val proj = _uiState.value.activeProject ?: return
        val result = _uiState.value.latestResult ?: run {
            showToast("Jalankan optimasi CRAFT terlebih dahulu.")
            return
        }
        val profile = _uiState.value.userProfile ?: UserProfile("Mahasiswa", "Universitas", "-")

        _uiState.update { it.copy(isGeneratingPdf = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val saved = PdfReportGenerator.generateReport(
                context = getApplication(),
                project = proj,
                result = result,
                profile = profile,
                reportType = reportType
            )
            db.insertReport(saved)
            val allReports = db.getAllReports()
            withContext(Dispatchers.Main) {
                _uiState.update {
                    it.copy(
                        isGeneratingPdf = false,
                        savedReports = allReports,
                        currentScreen = AppScreen.REPORT_CENTER,
                        toastMessage = "${reportType.displayName} berhasil dibuat!"
                    )
                }
            }
        }
    }

    fun shareReportPdf(context: Context, report: SavedReport) {
        val file = File(report.filePath)
        if (!file.exists()) {
            showToast("File PDF tidak ditemukan.")
            return
        }
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Laporan CRAFT - ${report.projectName}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Bagikan Laporan PDF"))
    }

    fun openReportPdfExternal(context: Context, report: SavedReport) {
        val file = File(report.filePath)
        if (!file.exists()) {
            showToast("File PDF tidak ditemukan.")
            return
        }
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(viewIntent)
        } catch (e: Exception) {
            shareReportPdf(context, report)
        }
    }

    fun printReportPdf(context: Context, report: SavedReport) {
        val file = File(report.filePath)
        if (!file.exists()) {
            showToast("File PDF tidak ditemukan.")
            return
        }
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        printManager.print(
            report.reportCode,
            PdfPrintAdapter(file, report.reportCode),
            null
        )
    }

    fun deleteSavedReport(report: SavedReport) {
        viewModelScope.launch(Dispatchers.IO) {
            File(report.filePath).delete()
            db.deleteReport(report.id)
            val updated = db.getAllReports()
            withContext(Dispatchers.Main) {
                _uiState.update {
                    it.copy(savedReports = updated, toastMessage = "Arsip laporan dihapus.")
                }
            }
        }
    }

    fun launchBugReportEmail(context: Context) {
        val profile = _uiState.value.userProfile
        val subject = Uri.encode("[CRAFT Android Bug Report] v1.0.0")
        val bodyText = buildString {
            appendLine("Halo Muhammad Amin,")
            appendLine()
            appendLine("Saya ingin melaporkan kendala / masukan pada aplikasi CRAFT v1.0.0:")
            appendLine()
            appendLine("Deskripsi Kendala:")
            appendLine("(Tuliskan detail kendala di sini)")
            appendLine()
            appendLine("--- Info Pengguna ---")
            appendLine("Nama: ${profile?.fullName ?: "-"}")
            appendLine("Institusi: ${profile?.institution ?: "-"}")
            appendLine("NIM: ${profile?.nim ?: "-"}")
        }
        val body = Uri.encode(bodyText)
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:muhammadamin.ti.id@gmail.com?subject=$subject&body=$body")
        }
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            showToast("Tidak ditemukan aplikasi email di perangkat.")
        }
    }

    private fun expandMatrix(old: List<List<Double>>, newSize: Int, defaultOffDiag: Double): List<List<Double>> {
        return List(newSize) { r ->
            List(newSize) { c ->
                when {
                    r == c -> 0.0
                    r < old.size && c < old[r].size -> old[r][c]
                    else -> defaultOffDiag
                }
            }
        }
    }

    private fun shrinkMatrix(old: List<List<Double>>, removedIdx: Int): List<List<Double>> {
        return old.filterIndexed { r, _ -> r != removedIdx }
            .map { row -> row.filterIndexed { c, _ -> c != removedIdx } }
    }
}
