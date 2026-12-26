package com.muhammadamin.craft.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.muhammadamin.craft.BuildConfig
import com.muhammadamin.craft.engine.CraftEngine
import com.muhammadamin.craft.model.CraftProject
import com.muhammadamin.craft.model.ExchangeMode
import com.muhammadamin.craft.model.FixedPoint
import com.muhammadamin.craft.model.LayoutAlternative
import com.muhammadamin.craft.model.OptimizationMethod
import com.muhammadamin.craft.model.OptimizationSettings
import com.muhammadamin.craft.model.ReportType
import com.muhammadamin.craft.model.SavedReport
import com.muhammadamin.craft.ui.components.TactileButton
import com.muhammadamin.craft.ui.i18n.AppLanguage
import com.muhammadamin.craft.ui.i18n.tr
import com.muhammadamin.craft.viewmodel.AppScreen
import com.muhammadamin.craft.viewmodel.CraftViewModel
import com.muhammadamin.craft.viewmodel.SimulationStatus
import com.muhammadamin.craft.viewmodel.UiPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val idFmt = DecimalFormat("#,##0.00", DecimalFormatSymbols(Locale("id", "ID")))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoActiveProjectScreen(vm: CraftViewModel, title: String) {
    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(title = { Text(title, fontWeight = FontWeight.Bold) })
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Belum ada proyek aktif", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Buat proyek kosong, muat contoh perhitungan, atau impor proyek dari Beranda.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    TactileButton(
                        text = "Ke Beranda",
                        onClick = { vm.navigate(AppScreen.DASHBOARD) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OptimizationSetupScreen(vm: CraftViewModel) {
    val state by vm.uiState.collectAsState()
    val proj = state.activeProject ?: run {
        NoActiveProjectScreen(vm, "Pengaturan Optimasi")
        return
    }
    // Settings are local text until explicitly saved. Keying only by project
    // id prevents an async project refresh from resetting text being typed.
    var maxIterText by remember(proj.id) { mutableStateOf(proj.maxIterations.toString()) }
    var distanceUnitText by remember(proj.id) { mutableStateOf(proj.distanceUnit) }
    var flowUnitText by remember(proj.id) { mutableStateOf(proj.flowUnit) }
    var costUnitText by remember(proj.id) { mutableStateOf(proj.costUnit) }
    var aspectLimitEnabled by remember(proj.id) {
        mutableStateOf(proj.shapePolicy.maxBoundingAspectRatio != null)
    }
    var aspectLimitText by remember(proj.id) {
        mutableStateOf((proj.shapePolicy.maxBoundingAspectRatio ?: 4.0).toString())
    }
    var method by remember(proj.id) { mutableStateOf(proj.optimizationSettings.method) }
    var exchangeMode by remember(proj.id) {
        mutableStateOf(proj.optimizationSettings.exchangeMode)
    }
    var startCountText by remember(proj.id) {
        mutableStateOf(proj.optimizationSettings.startCount.toString())
    }
    var seedText by remember(proj.id) {
        mutableStateOf(proj.optimizationSettings.seed.toString())
    }
    var bandWidthText by remember(proj.id) {
        mutableStateOf(proj.optimizationSettings.bandWidthCells.toString())
    }
    var sequenceIds by remember(proj.id) {
        mutableStateOf(
            CraftEngine.normalizedSequence(proj).map { proj.departments[it - 1].id }
        )
    }
    var editingFixedPoint by remember(proj.id) { mutableStateOf<FixedPoint?>(null) }
    var showFixedPointDialog by remember(proj.id) { mutableStateOf(false) }
    var fixedPointToDelete by remember(proj.id) { mutableStateOf<FixedPoint?>(null) }
    var showAdvanced by remember(proj.id) { mutableStateOf(false) }
    val parsedMaxIterations = maxIterText.toIntOrNull()
    val parsedAspectLimit = aspectLimitText.replace(",", ".").toDoubleOrNull()
    val parsedStartCount = startCountText.toIntOrNull()
    val parsedSeed = seedText.toLongOrNull()
    val parsedBandWidth = bandWidthText.toIntOrNull()
    val draftOptimizationSettings = OptimizationSettings(
        method = method,
        exchangeMode = exchangeMode,
        startCount = parsedStartCount ?: proj.optimizationSettings.startCount,
        seed = parsedSeed ?: proj.optimizationSettings.seed,
        bandWidthCells = parsedBandWidth ?: proj.optimizationSettings.bandWidthCells,
        sequenceDepartmentIds = sequenceIds
    )
    val draftProject = remember(
        proj, method, exchangeMode, parsedStartCount, parsedSeed,
        parsedBandWidth, sequenceIds
    ) {
        proj.copy(optimizationSettings = draftOptimizationSettings)
    }
    val validation = remember(draftProject) {
        CraftEngine.validateOptimizationProject(draftProject)
    }
    val settingsValid = parsedMaxIterations != null && parsedMaxIterations in 1..10_000 &&
        distanceUnitText.isNotBlank() && flowUnitText.isNotBlank() && costUnitText.isNotBlank() &&
        parsedStartCount != null && parsedStartCount in 1..CraftEngine.MAX_STARTS &&
        parsedSeed != null &&
        parsedBandWidth != null && parsedBandWidth >= 1 &&
        (method != OptimizationMethod.SEQUENTIAL ||
            parsedBandWidth <= proj.rows.coerceAtLeast(1)) &&
        (!aspectLimitEnabled ||
            (parsedAspectLimit != null && parsedAspectLimit.isFinite() && parsedAspectLimit >= 1.0))
    val savedSequenceIds = CraftEngine.normalizedSequence(proj)
        .map { proj.departments[it - 1].id }
    val settingsDirty = parsedMaxIterations != proj.maxIterations ||
        distanceUnitText.trim() != proj.distanceUnit ||
        flowUnitText.trim() != proj.flowUnit ||
        costUnitText.trim() != proj.costUnit ||
        aspectLimitEnabled != (proj.shapePolicy.maxBoundingAspectRatio != null) ||
        (aspectLimitEnabled && parsedAspectLimit != proj.shapePolicy.maxBoundingAspectRatio) ||
        method != proj.optimizationSettings.method ||
        exchangeMode != proj.optimizationSettings.exchangeMode ||
        parsedStartCount != proj.optimizationSettings.startCount ||
        parsedSeed != proj.optimizationSettings.seed ||
        parsedBandWidth != proj.optimizationSettings.bandWidthCells ||
        sequenceIds != savedSequenceIds

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Column {
                    Text(tr(state.preferences.language, "Pengaturan Optimasi", "Optimisation Settings", "Tetapan Pengoptimuman"), fontWeight = FontWeight.Bold)
                    Text("Algoritma CRAFT • ${proj.name}", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Ringkasan Kesiapan", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text("Metode Optimasi", fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    OptimizationMethod.entries.forEach { option ->
                        OutlinedButton(
                            onClick = { method = option },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = (if (method == option) "● " else "○ ") +
                                    option.displayName,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    Text(
                        text = if (method == OptimizationMethod.TRADITIONAL) {
                            "CRAFT Tradisional memperbaiki layout manual dengan pertukaran " +
                                "departemen dan steepest descent."
                        } else {
                            "Sequential membangun layout serpentine dari urutan departemen, " +
                                "lalu memperbaiki urutan tersebut."
                        } + " Jarak rectilinear antar-centroid/titik tetap. " +
                            "Hasilnya optimum lokal/terbaik yang ditemukan, bukan optimum global.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Satuan: jarak ${proj.distanceUnit} • flow ${proj.flowUnit} • cost ${proj.costUnit}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "Batas aspek rasio: " + (proj.shapePolicy.maxBoundingAspectRatio?.let { "$it:1" } ?: "nonaktif") +
                            " • dummy ${CraftEngine.countOf(proj.initialGrid, CraftEngine.DUMMY)} sel" +
                            " • terblokir ${CraftEngine.countOf(proj.initialGrid, CraftEngine.BLOCKED)} sel",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { showAdvanced = !showAdvanced },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (showAdvanced) "Sembunyikan Parameter Lanjutan" else "Parameter Lanjutan")
                    }
                    if (settingsDirty && !showAdvanced) {
                        Spacer(Modifier.height(6.dp))
                        Text("Ada perubahan parameter lanjutan yang belum disimpan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary)
                    }
                    if (showAdvanced) {
                    Spacer(Modifier.height(12.dp))
                    Text("Mode Pertukaran", fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    ExchangeMode.entries.forEach { option ->
                        OutlinedButton(
                            onClick = { exchangeMode = option },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = (if (exchangeMode == option) "● " else "○ ") +
                                    option.displayName,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    if (exchangeMode == ExchangeMode.TWO_AND_THREE_WAY &&
                        proj.departments.size > 8
                    ) {
                        Text(
                            "Peringatan: 3-way/3-change dengan ${proj.departments.size} " +
                                "departemen dapat lambat; kandidat dibatasi secara deterministik.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = startCountText,
                            onValueChange = { startCountText = it },
                            label = { Text("Jumlah start") },
                            supportingText = { Text("1–${CraftEngine.MAX_STARTS}") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = seedText,
                            onValueChange = { seedText = it },
                            label = { Text("Seed acak") },
                            supportingText = { Text("Seed sama = hasil sama") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    if (method == OptimizationMethod.SEQUENTIAL) {
                        OutlinedTextField(
                            value = bandWidthText,
                            onValueChange = { bandWidthText = it },
                            label = { Text("Lebar band/aisle (sel)") },
                            supportingText = {
                                Text("Tinggi strip horizontal, 1–${proj.rows} sel.")
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        Text("Urutan Awal Departemen", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Departemen tetap mempertahankan indeks urutan dan lokasi tergambarnya. " +
                                "Sel terblokir tidak dipakai; konstruksi yang terfragmentasi akan ditolak dengan alasan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        sequenceIds.forEachIndexed { position, departmentId ->
                            val department = proj.departments.firstOrNull { it.id == departmentId }
                            if (department != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "${position + 1}. ${department.code} — ${department.name}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (department.isFixed) {
                                            Text(
                                                "Tetap: indeks dan lokasi tidak berubah",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.tertiary
                                            )
                                        }
                                    }
                                    IconButton(
                                        enabled = position > 0 && !department.isFixed &&
                                            proj.departments.firstOrNull {
                                                it.id == sequenceIds[position - 1]
                                            }?.isFixed != true,
                                        onClick = {
                                            sequenceIds = sequenceIds.toMutableList().apply {
                                                val temp = this[position - 1]
                                                this[position - 1] = this[position]
                                                this[position] = temp
                                            }
                                        }
                                    ) {
                                        Icon(
                                            Icons.Outlined.KeyboardArrowUp,
                                            contentDescription = "Naikkan ${department.code}"
                                        )
                                    }
                                    IconButton(
                                        enabled = position < sequenceIds.lastIndex &&
                                            !department.isFixed &&
                                            proj.departments.firstOrNull {
                                                it.id == sequenceIds[position + 1]
                                            }?.isFixed != true,
                                        onClick = {
                                            sequenceIds = sequenceIds.toMutableList().apply {
                                                val temp = this[position + 1]
                                                this[position + 1] = this[position]
                                                this[position] = temp
                                            }
                                        }
                                    ) {
                                        Icon(
                                            Icons.Outlined.KeyboardArrowDown,
                                            contentDescription = "Turunkan ${department.code}"
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    OutlinedTextField(
                        value = maxIterText,
                        onValueChange = { maxIterText = it },
                        label = { Text("Maksimum Iterasi") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = distanceUnitText,
                            onValueChange = { distanceUnitText = it },
                            label = { Text("Satuan jarak") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = flowUnitText,
                            onValueChange = { flowUnitText = it },
                            label = { Text("Satuan flow") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = costUnitText,
                        onValueChange = { costUnitText = it },
                        label = { Text("Satuan cost per flow per jarak") },
                        supportingText = {
                            Text("Format: Rp/(perjalanan·m); bukan OMH total per perjalanan.")
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Batas aspek rasio bounding box", fontWeight = FontWeight.SemiBold)
                            Text(
                                "Departemen nyata wajib kontinu. Dummy boleh terfragmentasi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = aspectLimitEnabled,
                            onCheckedChange = { aspectLimitEnabled = it }
                        )
                    }
                    if (aspectLimitEnabled) {
                        OutlinedTextField(
                            value = aspectLimitText,
                            onValueChange = { aspectLimitText = it },
                            label = { Text("Maksimum aspek rasio (mis. 4,0)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Dummy: ${CraftEngine.countOf(proj.initialGrid, CraftEngine.DUMMY)} sel • " +
                            "Terblokir: ${CraftEngine.countOf(proj.initialGrid, CraftEngine.BLOCKED)} sel",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(10.dp))
                    if (!settingsValid) {
                        Text(
                            text = "Periksa pengaturan: maksimum iterasi 1–10.000, jumlah start " +
                                "1–${CraftEngine.MAX_STARTS}, seed berupa bilangan bulat, lebar band " +
                                "1–${proj.rows}, satuan tidak boleh kosong, dan aspek rasio minimal 1,0.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(Modifier.height(8.dp))
                    } else if (settingsDirty) {
                        Text(
                            text = "Ada perubahan pengaturan yang belum disimpan. Simpan dulu sebelum menjalankan simulasi.",
                            color = MaterialTheme.colorScheme.tertiary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    TactileButton(
                        text = "Simpan Pengaturan Optimasi",
                        enabled = settingsValid,
                        onClick = {
                            vm.updateProjectSettings(
                                distanceUnit = distanceUnitText,
                                flowUnit = flowUnitText,
                                costUnit = costUnitText,
                                maxIterations = parsedMaxIterations ?: proj.maxIterations,
                                maxBoundingAspectRatio = if (aspectLimitEnabled) {
                                    parsedAspectLimit
                                } else {
                                    null
                                },
                                optimizationSettings = draftOptimizationSettings
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    }
                }
            }


            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Titik Tetap Eksternal", fontWeight = FontWeight.Bold)
                    Text(
                        "Pintu, dermaga, lift, atau utilitas tetap. Koordinat memakai asal " +
                            "kiri bawah grid: X ke kanan, Y ke atas (${proj.distanceUnit}). " +
                            "Objective memasukkan flow/cost titik ↔ departemen dua arah.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    if (proj.fixedPoints.isEmpty()) {
                        Text(
                            "Belum ada titik tetap. Objective hanya biaya antar-departemen.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(Modifier.height(8.dp))
                    } else {
                        proj.fixedPoints.forEach { point ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(point.name, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "X ${idFmt.format(point.x)} • Y ${idFmt.format(point.y)} " +
                                            proj.distanceUnit,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = {
                                    editingFixedPoint = point
                                    showFixedPointDialog = true
                                }) {
                                    Icon(
                                        Icons.Outlined.Edit,
                                        contentDescription = "Ubah ${point.name}"
                                    )
                                }
                                IconButton(onClick = { fixedPointToDelete = point }) {
                                    Icon(
                                        Icons.Outlined.Delete,
                                        contentDescription = "Hapus ${point.name}",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    OutlinedButton(
                        enabled = proj.departments.isNotEmpty() && proj.fixedPoints.size < 20,
                        onClick = {
                            editingFixedPoint = FixedPoint(
                                name = "",
                                x = 0.0,
                                y = 0.0,
                                flowToDepartments = List(proj.departments.size) { 0.0 },
                                costToDepartments = List(proj.departments.size) { 0.0 },
                                flowFromDepartments = List(proj.departments.size) { 0.0 },
                                costFromDepartments = List(proj.departments.size) { 0.0 }
                            )
                            showFixedPointDialog = true
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Tambah Titik Tetap")
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (validation.isValid) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = if (validation.isValid) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (validation.isValid) "Data Valid & Siap Disimulasikan" else "Perlu Perbaikan Data",
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (validation.errors.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        validation.errors.forEach { err ->
                            Text("• $err", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (validation.warnings.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        validation.warnings.forEach { warn ->
                            Text("• $warn", color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            if (proj.departments.size < 2) {
                OutlinedButton(
                    onClick = { vm.navigate(AppScreen.DEPARTMENT_DATA) },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Tambah Departemen Dulu") }
            }

            TactileButton(
                text = "Jalankan Optimasi CRAFT",
                enabled = validation.isValid && settingsValid && !settingsDirty &&
                    !state.isSimulating,
                onClick = { vm.startSimulation() },
                containerColor = MaterialTheme.colorScheme.tertiary,
                icon = { Icon(Icons.Outlined.PlayArrow, contentDescription = null) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showFixedPointDialog && editingFixedPoint != null) {
        FixedPointEditorDialog(
            project = proj,
            initial = editingFixedPoint!!,
            onDismiss = {
                showFixedPointDialog = false
                editingFixedPoint = null
            },
            onSave = { point ->
                vm.saveFixedPoint(point)
                showFixedPointDialog = false
                editingFixedPoint = null
            }
        )
    }
    fixedPointToDelete?.let { point ->
        AlertDialog(
            onDismissRequest = { fixedPointToDelete = null },
            title = { Text("Hapus Titik Tetap?") },
            text = { Text("Titik tetap '${point.name}' akan dihapus dari proyek.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteFixedPoint(point.id)
                    fixedPointToDelete = null
                }) { Text("Hapus", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { fixedPointToDelete = null }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun FixedPointEditorDialog(
    project: CraftProject,
    initial: FixedPoint,
    onDismiss: () -> Unit,
    onSave: (FixedPoint) -> Unit
) {
    var name by remember(initial.id) { mutableStateOf(initial.name) }
    var xText by remember(initial.id) { mutableStateOf(initial.x.toString()) }
    var yText by remember(initial.id) { mutableStateOf(initial.y.toString()) }
    fun initialTexts(values: List<Double>): List<String> =
        List(project.departments.size) { index ->
            (values.getOrNull(index) ?: 0.0).toString()
        }
    var flowToTexts by remember(initial.id, project.departments.map { it.id }) {
        mutableStateOf(initialTexts(initial.flowToDepartments))
    }
    var costToTexts by remember(initial.id, project.departments.map { it.id }) {
        mutableStateOf(initialTexts(initial.costToDepartments))
    }
    var flowFromTexts by remember(initial.id, project.departments.map { it.id }) {
        mutableStateOf(initialTexts(initial.flowFromDepartments))
    }
    var costFromTexts by remember(initial.id, project.departments.map { it.id }) {
        mutableStateOf(initialTexts(initial.costFromDepartments))
    }
    fun parseValues(texts: List<String>): List<Double>? {
        val parsed = texts.map { it.replace(",", ".").toDoubleOrNull() }
        return if (parsed.all { it != null && it.isFinite() && it >= 0.0 }) {
            parsed.filterNotNull()
        } else {
            null
        }
    }
    val parsedX = xText.replace(",", ".").toDoubleOrNull()
    val parsedY = yText.replace(",", ".").toDoubleOrNull()
    val parsedFlowTo = parseValues(flowToTexts)
    val parsedCostTo = parseValues(costToTexts)
    val parsedFlowFrom = parseValues(flowFromTexts)
    val parsedCostFrom = parseValues(costFromTexts)
    val valid = name.isNotBlank() &&
        parsedX != null && parsedX.isFinite() &&
        parsedY != null && parsedY.isFinite() &&
        parsedFlowTo != null && parsedCostTo != null &&
        parsedFlowFrom != null && parsedCostFrom != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (initial.name.isBlank()) "Tambah Titik Tetap" else "Ubah Titik Tetap")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Koordinat dari sudut kiri bawah grid. Flow memakai ${project.flowUnit}; " +
                        "cost memakai ${project.costUnit}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama titik tetap") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = xText,
                        onValueChange = { xText = it },
                        label = { Text("X (${project.distanceUnit})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = yText,
                        onValueChange = { yText = it },
                        label = { Text("Y (${project.distanceUnit})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                project.departments.forEachIndexed { index, department ->
                    Text(
                        "${department.code} — ${department.name}",
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = flowToTexts[index],
                            onValueChange = { value ->
                                flowToTexts = flowToTexts.toMutableList().apply {
                                    this[index] = value
                                }
                            },
                            label = { Text("Flow titik → dept") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = costToTexts[index],
                            onValueChange = { value ->
                                costToTexts = costToTexts.toMutableList().apply {
                                    this[index] = value
                                }
                            },
                            label = { Text("Cost titik → dept") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = flowFromTexts[index],
                            onValueChange = { value ->
                                flowFromTexts = flowFromTexts.toMutableList().apply {
                                    this[index] = value
                                }
                            },
                            label = { Text("Flow dept → titik") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = costFromTexts[index],
                            onValueChange = { value ->
                                costFromTexts = costFromTexts.toMutableList().apply {
                                    this[index] = value
                                }
                            },
                            label = { Text("Cost dept → titik") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (!valid) {
                    Text(
                        "Nama wajib diisi; koordinat harus angka valid; flow/cost harus nol atau positif.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    onSave(
                        initial.copy(
                            name = name.trim(),
                            x = parsedX ?: 0.0,
                            y = parsedY ?: 0.0,
                            flowToDepartments = parsedFlowTo.orEmpty(),
                            costToDepartments = parsedCostTo.orEmpty(),
                            flowFromDepartments = parsedFlowFrom.orEmpty(),
                            costFromDepartments = parsedCostFrom.orEmpty()
                        )
                    )
                }
            ) { Text("Simpan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimulationEngineScreen(vm: CraftViewModel) {
    val state by vm.uiState.collectAsState()
    val proj = state.activeProject ?: run {
        NoActiveProjectScreen(vm, "Optimasi CRAFT")
        return
    }
    val latestSnap = state.liveSnapshots.lastOrNull()
    var showCancelConfirm by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Column {
                    Text(tr(state.preferences.language, "Optimasi CRAFT", "CRAFT Optimisation", "Pengoptimuman CRAFT"), fontWeight = FontWeight.Bold)
                    Text(
                        text = when {
                            state.isCancelRequested -> "Status: Membatalkan..."
                            state.simulationStatus == SimulationStatus.PAUSED -> "Status: Dijeda"
                            state.simulationStatus == SimulationStatus.RUNNING -> "Status: Menghitung Iterasi..."
                            state.simulationStatus == SimulationStatus.CANCELLED ->
                                "Status: Dibatalkan (hasil sementara)"
                            state.simulationStatus == SimulationStatus.COMPLETED ->
                                "Status: Selesai (optimum lokal)"
                            else -> "Status: Belum dijalankan"
                        },
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Iterasi", style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = "${latestSnap?.iterationNumber ?: 0}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Total Biaya Saat Ini", style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = idFmt.format(latestSnap?.totalCost ?: 0.0),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    if (latestSnap != null) {
                        StaticLayoutGrid(project = proj, grid = latestSnap.grid, cellSizeDp = 28)
                    }

                    Spacer(Modifier.height(12.dp))
                    if (state.isSimulating) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TactileButton(
                                text = if (state.isPaused) "Lanjutkan" else "Jeda",
                                onClick = { vm.togglePauseSimulation() },
                                icon = {
                                    Icon(
                                        if (state.isPaused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                                        contentDescription = null
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = { showCancelConfirm = true },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.Cancel, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Batalkan")
                            }
                        }
                    } else if (state.latestResult != null) {
                        TactileButton(
                            text = "Lihat Hasil & Analisis Lengkap",
                            onClick = { vm.navigate(AppScreen.RESULTS_ANALYSIS) },
                            containerColor = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Riwayat Iterasi", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    state.liveSnapshots.forEach { snap ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                                .border(0.6.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                                .padding(10.dp)
                        ) {
                            Text(
                                text = "${snap.title} — Biaya: ${idFmt.format(snap.totalCost)}",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = snap.stopReason ?: snap.swapDescription,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (snap.sequence.isNotEmpty()) {
                                Text(
                                    text = "Urutan: ${snap.sequence.joinToString(" → ")}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Text(
                                text = "Antar-departemen ${idFmt.format(snap.departmentCost)} • " +
                                    "titik tetap ${idFmt.format(snap.fixedPointCost)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            snap.evaluations.forEach { evaluation ->
                                Text(
                                    text = "• ${evaluation.deptICode}-${evaluation.deptJCode}: " +
                                        "${evaluation.status}" +
                                        (evaluation.variant?.let { " [$it]" } ?: "") +
                                        (evaluation.totalCost?.let { " — ${idFmt.format(it)}" } ?: ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (evaluation.isSelected) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCancelConfirm) {
        AlertDialog(
            onDismissRequest = { showCancelConfirm = false },
            title = { Text("Batalkan Simulasi?") },
            text = { Text("Proses akan dihentikan dan hasil sementara ditampilkan tanpa label optimum lokal.") },
            confirmButton = {
                TextButton(onClick = {
                    showCancelConfirm = false
                    vm.cancelSimulation()
                }) { Text("Ya, Batalkan", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showCancelConfirm = false }) { Text("Lanjutkan") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultsAnalysisScreen(vm: CraftViewModel) {
    val state by vm.uiState.collectAsState()
    val proj = state.activeProject ?: run {
        NoActiveProjectScreen(vm, "Hasil & Analisis")
        return
    }
    val result = state.latestResult
    var layoutView by remember(state.activeProject?.id) { mutableStateOf("both") }
    var selectedAlternativeRank by remember(state.activeProject?.id, result?.id) {
        mutableStateOf(1)
    }
    var alternativeToApply by remember(state.activeProject?.id, result?.id) {
        mutableStateOf<LayoutAlternative?>(null)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(tr(state.preferences.language, "Hasil & Analisis", "Results & Analysis", "Keputusan & Analisis"), fontWeight = FontWeight.Bold) }
        )

        if (result == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Belum ada hasil simulasi untuk proyek ini.")
                    Spacer(Modifier.height(10.dp))
                    TactileButton(
                        text = "Ke Pengaturan Optimasi",
                        onClick = { vm.navigate(AppScreen.OPTIMIZATION_SETUP) }
                    )
                }
            }
            return
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Perbandingan Biaya Material Handling", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Biaya Awal", style = MaterialTheme.typography.labelSmall)
                            Text(idFmt.format(result.initialCost), fontWeight = FontWeight.Bold)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Penghematan", style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = "${idFmt.format(result.absoluteSavings)} (${idFmt.format(result.percentageSavings)}%)",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Biaya Akhir", style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = idFmt.format(result.finalCost),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    val validPoints = result.snapshots.filter { it.stopReason == null }.map { it.totalCost }
                    if (validPoints.size >= 2) {
                        Text("Grafik Perkembangan Biaya per Iterasi", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.height(6.dp))
                        CostProgressionChart(points = validPoints)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (result.isCancelled) {
                            "Status: hasil sementara — simulasi dibatalkan"
                        } else {
                            "Status: selesai — optimum lokal/terbaik yang ditemukan"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Jumlah iterasi pertukaran: ${result.iterationCount}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "Metode: ${result.method.displayName} • ${result.exchangeMode.displayName}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "Seed ${result.seed} • start selesai ${result.startsCompleted}" +
                            "/${result.startsRequested} • start terbaik ${result.bestStartNumber}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (result.finalSequence.isNotEmpty()) {
                        Text(
                            text = "Urutan akhir: ${result.finalSequence.joinToString(" → ")}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Text(
                        text = "Biaya awal: antar-departemen " +
                            "${idFmt.format(result.initialDepartmentCost)} + titik tetap " +
                            "${idFmt.format(result.initialFixedPointCost)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "Biaya akhir: antar-departemen " +
                            "${idFmt.format(result.finalDepartmentCost)} + titik tetap " +
                            "${idFmt.format(result.finalFixedPointCost)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "Alasan berhenti: ${result.stopReason ?: "-"}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "Satuan: jarak ${proj.distanceUnit}; flow ${proj.flowUnit}; " +
                            "cost ${proj.costUnit} (per satuan flow per satuan jarak).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    result.warnings.forEach { warning ->
                        Text(
                            text = "Peringatan: $warning",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Keterbatasan: hasil CRAFT ini hanya meminimalkan biaya material handling " +
                            "berbasis centroid. Hasilnya bukan pengganti evaluasi ARC, keselamatan, " +
                            "sanitasi, jalur aisle, dan kelayakan operasional.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }


            if (result.alternatives.isNotEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Alternatif Terbaik Unik", fontWeight = FontWeight.Bold)
                        Text(
                            "Pilih alternatif untuk dilihat. Layout proyek tidak berubah " +
                                "sampai Anda menekan Terapkan dan mengonfirmasi.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        result.alternatives.forEach { alternative ->
                            val selected = selectedAlternativeRank == alternative.rank
                            OutlinedButton(
                                onClick = { selectedAlternativeRank = alternative.rank },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = (if (selected) "● " else "○ ") +
                                            "Peringkat ${alternative.rank} • Start " +
                                            "${alternative.startNumber} • " +
                                            idFmt.format(alternative.totalCost),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Antar-departemen " +
                                            "${idFmt.format(alternative.departmentCost)} • " +
                                            "titik tetap ${idFmt.format(alternative.fixedPointCost)}" +
                                            if (alternative.sequence.isNotEmpty()) {
                                                " • ${alternative.sequence.joinToString(" → ")}"
                                            } else {
                                                ""
                                            } +
                                            if (alternative.isCancelled) {
                                                " • sementara/dibatalkan"
                                            } else {
                                                ""
                                            },
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                        }
                        val selectedAlternative = result.alternatives
                            .firstOrNull { it.rank == selectedAlternativeRank }
                            ?: result.alternatives.first()
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Pratinjau Alternatif Peringkat ${selectedAlternative.rank}",
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        StaticLayoutGrid(
                            project = proj,
                            grid = selectedAlternative.grid,
                            cellSizeDp = 28
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { alternativeToApply = selectedAlternative },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Terapkan sebagai Layout Proyek")
                        }
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Geometri Departemen Awal → Akhir", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    result.departments.forEachIndexed { index, department ->
                        val entity = index + 1
                        val initialGeometry = CraftEngine.entityGeometry(
                            result.initialGrid, entity, proj.cellWidth, proj.cellHeight
                        )
                        val finalGeometry = CraftEngine.entityGeometry(
                            result.finalGrid, entity, proj.cellWidth, proj.cellHeight
                        )
                        val initialCentroid = result.snapshots.firstOrNull()
                            ?.centroids?.getOrNull(index)
                        val finalCentroid = result.snapshots.lastOrNull()
                            ?.centroids?.getOrNull(index)
                        fun geometryText(geometry: com.muhammadamin.craft.model.EntityGeometry?): String =
                            if (geometry == null) {
                                "-"
                            } else {
                                "${idFmt.format(geometry.boundingWidth)}×" +
                                    "${idFmt.format(geometry.boundingHeight)} ${proj.distanceUnit}"
                            }
                        fun centroidText(centroid: com.muhammadamin.craft.model.CentroidInfo?): String =
                            if (centroid == null) {
                                "-"
                            } else {
                                "(${idFmt.format(centroid.x)}, ${idFmt.format(centroid.y)})"
                            }
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Text(
                                text = "${department.code} — ${department.name}",
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = "Luas ${department.areaCells} sel " +
                                    "(${idFmt.format((finalGeometry?.physicalArea ?: 0.0))} ${proj.distanceUnit}²) • " +
                                    "bounding box ${geometryText(initialGeometry)} → ${geometryText(finalGeometry)} • " +
                                    "centroid ${centroidText(initialCentroid)} → ${centroidText(finalCentroid)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Riwayat Pertukaran Departemen", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    result.snapshots.filter { it.iterationNumber > 0 }.forEach { snap ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(snap.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                                Text(snap.swapDescription, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                idFmt.format(snap.totalCost),
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Perbandingan Tata Letak", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("initial" to "Awal", "final" to "Akhir", "both" to "Awal → Akhir")
                            .forEach { (value, label) ->
                                androidx.compose.material3.FilterChip(
                                    selected = layoutView == value,
                                    onClick = { layoutView = value },
                                    label = { Text(label, maxLines = 1, softWrap = false) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                    }
                    if (layoutView == "initial" || layoutView == "both") {
                        Spacer(Modifier.height(12.dp))
                        Text("Tata Letak Awal (${idFmt.format(result.initialCost)})", fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        StaticLayoutGrid(project = proj, grid = result.initialGrid, cellSizeDp = 28)
                    }
                    if (layoutView == "final" || layoutView == "both") {
                        Spacer(Modifier.height(14.dp))
                        Text(if (result.isCancelled) "Tata Letak Sementara (${idFmt.format(result.finalCost)})" else "Tata Letak Akhir (Optimum Lokal) (${idFmt.format(result.finalCost)})", fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        StaticLayoutGrid(project = proj, grid = result.finalGrid, cellSizeDp = 28)
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Cetak PDF Hasil Optimasi (A4)", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    val context = LocalContext.current
                    TactileButton(
                        text = "Ekspor Data ke Excel (CSV)",
                        onClick = { vm.exportResultsCsv(context) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    TactileButton(
                        text = "Buat Laporan Ringkas (PDF)",
                        isLoading = state.isGeneratingPdf,
                        onClick = { vm.generatePdfReport(ReportType.QUICK) },
                        icon = { Icon(Icons.Outlined.PictureAsPdf, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    TactileButton(
                        text = "Buat Laporan Teknis Lengkap (PDF)",
                        isLoading = state.isGeneratingPdf,
                        onClick = { vm.generatePdfReport(ReportType.FULL) },
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        icon = { Icon(Icons.Outlined.PictureAsPdf, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    alternativeToApply?.let { alternative ->
        AlertDialog(
            onDismissRequest = { alternativeToApply = null },
            title = { Text("Terapkan Alternatif?") },
            text = {
                Text(
                    "Layout proyek saat ini akan diganti dengan alternatif peringkat " +
                        "${alternative.rank} (biaya ${idFmt.format(alternative.totalCost)}). " +
                        "Data departemen, matriks, dan titik tetap tidak berubah."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.applyLayoutAlternative(alternative)
                    alternativeToApply = null
                }) { Text("Terapkan") }
            },
            dismissButton = {
                TextButton(onClick = { alternativeToApply = null }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun CostProgressionChart(points: List<Double>) {
    val lineColor = MaterialTheme.colorScheme.primary
    val minV = points.minOrNull() ?: 0.0
    val maxV = points.maxOrNull() ?: 1.0
    val span = (maxV - minV).takeIf { it > 0.0 } ?: 1.0

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(110.dp)
            .padding(vertical = 6.dp)
    ) {
        val pad = 12.dp.toPx()
        val w = size.width - pad * 2
        val h = size.height - pad * 2
        val path = Path()

        points.forEachIndexed { idx, v ->
            val x = pad + (idx.toFloat() / (points.size - 1)) * w
            val normY = ((v - minV) / span).toFloat()
            val y = pad + (1f - normY) * h
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            drawCircle(color = lineColor, radius = 4.dp.toPx(), center = Offset(x, y))
        }
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
fun StaticLayoutGrid(project: CraftProject, grid: List<List<Int>>, cellSizeDp: Int) {
    val gridWidth = (project.cols * cellSizeDp).dp
    val gridHeight = (project.rows * cellSizeDp).dp
    Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
        Box(modifier = Modifier.size(gridWidth, gridHeight)) {
            Column {
                for (r in 0 until project.rows) {
                    Row {
                        for (c in 0 until project.cols) {
                            val k = grid.getOrNull(r)?.getOrNull(c) ?: Int.MIN_VALUE
                            val bg = when {
                                k in 1..project.departments.size ->
                                    Color(CraftEngine.PASTEL_PALETTE_HEX[(k - 1) % CraftEngine.PASTEL_PALETTE_HEX.size])
                                k == CraftEngine.BLOCKED -> Color(0xFF475569)
                                k == CraftEngine.DUMMY ->
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                else -> MaterialTheme.colorScheme.error
                            }
                            val label = when {
                                k in 1..project.departments.size -> project.departments[k - 1].code
                                k == CraftEngine.BLOCKED -> "×"
                                k == CraftEngine.DUMMY -> "·"
                                else -> "!"
                            }
                            Box(
                                modifier = Modifier
                                    .size(cellSizeDp.dp)
                                    .border(0.6.dp, MaterialTheme.colorScheme.outline)
                                    .background(bg),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (k == CraftEngine.BLOCKED || k !in -1..project.departments.size) {
                                        Color.White
                                    } else {
                                        Color(0xFF0F172A)
                                    }
                                )
                            }
                        }
                    }
                }
            }
            // Fixed-point markers. Coordinates use bottom-left origin; a
            // point within one cell of the grid is clamped to the edge so it
            // remains visible, while farther points are listed below.
            project.fixedPoints.forEach { point ->
                val colPosition = if (project.cellWidth > 0.0) {
                    point.x / project.cellWidth
                } else {
                    -99.0
                }
                val rowFromBottom = if (project.cellHeight > 0.0) {
                    point.y / project.cellHeight
                } else {
                    -99.0
                }
                val nearGrid = colPosition in -1.0..(project.cols + 1.0) &&
                    rowFromBottom in -1.0..(project.rows + 1.0)
                if (nearGrid) {
                    val xDp = (colPosition.coerceIn(0.0, project.cols.toDouble()) *
                        cellSizeDp).dp
                    val yDp = ((project.rows -
                        rowFromBottom.coerceIn(0.0, project.rows.toDouble())) *
                        cellSizeDp).dp
                    Box(
                        modifier = Modifier
                            .padding(start = xDp, top = yDp)
                            .size(14.dp)
                            .background(
                                MaterialTheme.colorScheme.error,
                                RoundedCornerShape(7.dp)
                            )
                            .border(1.dp, Color.White, RoundedCornerShape(7.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "◆",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
    Text(
        text = "Legenda: kode = departemen, · = dummy (0), × = terblokir (-1), " +
            "◆ = titik tetap, ! = nilai grid tidak dikenal.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    project.fixedPoints.forEach { point ->
        val inside = point.x in 0.0..(project.cols * project.cellWidth) &&
            point.y in 0.0..(project.rows * project.cellHeight)
        Text(
            text = "◆ ${point.name}: X ${idFmt.format(point.x)}, " +
                "Y ${idFmt.format(point.y)} ${project.distanceUnit}" +
                if (inside) "" else " (di luar grid)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportCenterScreen(vm: CraftViewModel) {
    val state by vm.uiState.collectAsState()
    val context = LocalContext.current
    var reportToDelete by remember { mutableStateOf<SavedReport?>(null) }
    var archiveQuery by remember { mutableStateOf("") }
    val fmt = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")) }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Laporan", fontWeight = FontWeight.Bold) }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val activeProject = state.activeProject
            val activeResult = state.latestResult?.takeIf { it.projectId == activeProject?.id }
            val profile = state.userProfile
            val identityReady = !profile?.fullName.isNullOrBlank() &&
                !profile?.institution.isNullOrBlank() && !profile?.nim.isNullOrBlank()
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Buat Laporan", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (activeProject == null) "Belum ada proyek aktif."
                        else "Proyek aktif: ${activeProject.name}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(if (identityReady) "✓ Identitas laporan lengkap" else "• Identitas laporan belum lengkap",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (identityReady) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error)
                    Text(if (activeResult != null) "✓ Hasil optimasi tersedia" else "• Hasil optimasi belum tersedia",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (activeResult != null) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error)
                    Text("✓ Metode dan keterbatasan optimum lokal dicantumkan dalam PDF",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.height(10.dp))
                    if (activeResult != null && identityReady) {
                        TactileButton(
                            text = "Buat Laporan Ringkas (PDF)",
                            isLoading = state.isGeneratingPdf,
                            onClick = { vm.generatePdfReport(ReportType.QUICK) },
                            icon = { Icon(Icons.Outlined.PictureAsPdf, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        TactileButton(
                            text = "Buat Laporan Teknis Lengkap (PDF)",
                            isLoading = state.isGeneratingPdf,
                            onClick = { vm.generatePdfReport(ReportType.FULL) },
                            containerColor = MaterialTheme.colorScheme.tertiary,
                            icon = { Icon(Icons.Outlined.PictureAsPdf, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        OutlinedButton(
                            onClick = {
                                vm.navigate(
                                    when {
                                        activeProject == null -> AppScreen.DASHBOARD
                                        identityReady -> AppScreen.OPTIMIZATION_SETUP
                                        else -> AppScreen.SETTINGS_PROFILE
                                    }
                                )
                            },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(when { activeProject == null -> "Pilih atau Buat Proyek"; identityReady -> "Jalankan Optimasi Dulu"; else -> "Lengkapi Profil Laporan" })
                        }
                    }
                }
            }

            Text("Arsip Laporan", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = archiveQuery,
                onValueChange = { archiveQuery = it },
                label = { Text("Cari proyek, kode, atau jenis laporan") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            val filteredReports = state.savedReports.filter { report ->
                archiveQuery.isBlank() ||
                    report.projectName.contains(archiveQuery, ignoreCase = true) ||
                    report.reportCode.contains(archiveQuery, ignoreCase = true) ||
                    report.reportType.displayName.contains(archiveQuery, ignoreCase = true)
            }
            if (filteredReports.isEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(if (state.savedReports.isEmpty()) "Belum ada arsip laporan PDF." else "Tidak ada arsip yang cocok.", fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Jalankan simulasi CRAFT lalu buat laporan dari hasil optimasi.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            filteredReports.forEach { report ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(report.reportType.displayName, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text(report.projectName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "ID: ${report.reportCode} • ${fmt.format(Date(report.createdAt))}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Biaya ${idFmt.format(report.initialCost)} → ${idFmt.format(report.finalCost)} " +
                                "(turun ${idFmt.format(report.percentageSavings)}%)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Identitas Tercatat: ${report.authorName} (${report.authorNim}) — ${report.authorInstitution}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { vm.openReportPdfExternal(context, report) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Pratinjau")
                            }
                            IconButton(onClick = { vm.shareReportPdf(context, report) }) {
                                Icon(Icons.Outlined.Share, contentDescription = "Bagikan PDF")
                            }
                            IconButton(onClick = { vm.printReportPdf(context, report) }) {
                                Icon(Icons.Outlined.Print, contentDescription = "Cetak PDF")
                            }
                            IconButton(onClick = { reportToDelete = report }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Hapus")
                            }
                        }
                    }
                }
            }
        }
    }

    reportToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { reportToDelete = null },
            title = { Text("Hapus Arsip PDF?") },
            text = { Text("Dokumen ${target.reportCode} akan dihapus dari perangkat.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteSavedReport(target)
                    reportToDelete = null
                }) { Text("Hapus", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { reportToDelete = null }) { Text("Batal") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsProfileScreen(vm: CraftViewModel) {
    val state by vm.uiState.collectAsState()
    val context = LocalContext.current
    val profile = state.userProfile

    var fullName by remember(profile) { mutableStateOf(profile?.fullName ?: "") }
    var institution by remember(profile) { mutableStateOf(profile?.institution ?: "") }
    var nim by remember(profile) { mutableStateOf(profile?.nim ?: "") }
    var savedConfirmation by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var pendingExport by remember { mutableStateOf<String?>(null) }
    var showDeleteAllConfirm by remember { mutableStateOf(false) }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        val content = pendingExport
        pendingExport = null
        if (uri != null && content != null) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(content) }
                        ?: error("File tujuan tidak dapat dibuka")
                }.onSuccess {
                    withContext(Dispatchers.Main) { vm.showToast("File ekspor tersimpan.") }
                }.onFailure { error ->
                    withContext(Dispatchers.Main) { vm.showToast("Ekspor gagal: ${error.message}") }
                }
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("File impor tidak dapat dibuka")
                }.onSuccess { text ->
                    withContext(Dispatchers.Main) { vm.importProjectsJson(text) }
                }.onFailure { error ->
                    withContext(Dispatchers.Main) { vm.showToast("Impor gagal: ${error.message}") }
                }
            }
        }
    }
    var prefDistance by remember(state.preferences) { mutableStateOf(state.preferences.defaultDistanceUnit) }
    var prefFlow by remember(state.preferences) { mutableStateOf(state.preferences.defaultFlowUnit) }
    var prefCost by remember(state.preferences) { mutableStateOf(state.preferences.defaultCostUnit) }
    var prefAspectEnabled by remember(state.preferences) {
        mutableStateOf(state.preferences.defaultMaxAspectRatio != null)
    }
    var prefAspect by remember(state.preferences) {
        mutableStateOf((state.preferences.defaultMaxAspectRatio ?: 4.0).toString())
    }
    var prefLabels by remember(state.preferences) { mutableStateOf(state.preferences.showLayoutLabels) }
    var prefCentroids by remember(state.preferences) { mutableStateOf(state.preferences.showCentroids) }

    val nimValid = nim.trim().matches(Regex("^[A-Za-z0-9][A-Za-z0-9._/-]{2,29}$"))
    val isValid = fullName.trim().isNotEmpty() && institution.trim().isNotEmpty() && nimValid
    val isDirty = fullName.trim() != (profile?.fullName ?: "") ||
        institution.trim() != (profile?.institution ?: "") ||
        nim.trim() != (profile?.nim ?: "")

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(tr(state.preferences.language, "Pengaturan & Profil", "Settings & Profile", "Tetapan & Profil"), fontWeight = FontWeight.Bold) }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(tr(state.preferences.language, "Profil Laporan", "Report Profile", "Profil Laporan"), fontWeight = FontWeight.Bold)
                    Text(
                        text = "Perubahan hanya berlaku untuk laporan baru; laporan terdahulu tetap menyimpan identitas saat dibuat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it; savedConfirmation = false },
                        label = { Text("Nama Lengkap") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = institution,
                        onValueChange = { institution = it; savedConfirmation = false },
                        label = { Text("Institusi / Universitas") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = nim,
                        onValueChange = { nim = it; savedConfirmation = false },
                        label = { Text("NIM") },
                        isError = nim.isNotBlank() && !nimValid,
                        supportingText = {
                            if (nim.isNotBlank() && !nimValid) {
                                Text("Gunakan 3–30 karakter huruf/angka; titik, garis bawah, garis miring, atau tanda hubung diperbolehkan.")
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    TactileButton(
                        text = "Simpan Perubahan Identitas",
                        enabled = isValid && isDirty,
                        onClick = {
                            vm.saveProfile(fullName, institution, nim, isInitialSetup = false)
                            savedConfirmation = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (savedConfirmation && !isDirty) {
                        Spacer(Modifier.height(8.dp))
                        Text("✓ Profil tersimpan untuk laporan baru.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(tr(state.preferences.language, "Tampilan", "Appearance", "Paparan"), fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Mode Gelap")
                        Switch(checked = state.darkTheme, onCheckedChange = { vm.toggleDarkTheme(it) })
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        tr(state.preferences.language, "Bahasa / Language", "Language", "Bahasa"),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        tr(
                            state.preferences.language,
                            "Bahasa aplikasi langsung berlaku pada menu dan layar utama.",
                            "The app language applies immediately to the menus and main screens.",
                            "Bahasa aplikasi terus berkuat kuasa pada menu dan skrin utama."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    AppLanguage.entries.forEach { option ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = state.preferences.language == option,
                                onClick = { vm.setLanguage(option) }
                            )
                            Column {
                                Text(option.displayName, fontWeight = FontWeight.SemiBold)
                                Text(
                                    option.nativeName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(tr(state.preferences.language, "Preferensi Perhitungan & Tampilan", "Calculation & Display Preferences", "Keutamaan Pengiraan & Paparan"), fontWeight = FontWeight.Bold)
                    Text(
                        "Satuan dan aspek rasio menjadi nilai awal untuk proyek kosong baru.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = prefDistance, onValueChange = { prefDistance = it },
                            label = { Text("Satuan jarak") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = prefFlow, onValueChange = { prefFlow = it },
                            label = { Text("Satuan flow") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = prefCost, onValueChange = { prefCost = it },
                        label = { Text("Satuan cost per flow per jarak") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Batas aspek rasio default", modifier = Modifier.weight(1f))
                        Switch(checked = prefAspectEnabled, onCheckedChange = { prefAspectEnabled = it })
                    }
                    if (prefAspectEnabled) {
                        OutlinedTextField(value = prefAspect, onValueChange = { prefAspect = it },
                            label = { Text("Maksimum aspek rasio") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Tampilkan label departemen di Layout", modifier = Modifier.weight(1f))
                        Switch(checked = prefLabels, onCheckedChange = { prefLabels = it })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Tampilkan penanda centroid di Layout", modifier = Modifier.weight(1f))
                        Switch(checked = prefCentroids, onCheckedChange = { prefCentroids = it })
                    }
                    val parsedPrefAspect = prefAspect.replace(",", ".").toDoubleOrNull()
                    val prefValid = prefDistance.isNotBlank() && prefFlow.isNotBlank() && prefCost.isNotBlank() &&
                        (!prefAspectEnabled || (parsedPrefAspect != null && parsedPrefAspect.isFinite() &&
                            parsedPrefAspect >= 1.0))
                    if (!prefValid) {
                        Text("Periksa satuan dan aspek rasio (minimal 1,0).",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(6.dp))
                    }
                    TactileButton(
                        text = "Simpan Preferensi",
                        enabled = prefValid,
                        onClick = {
                            vm.savePreferences(UiPreferences(
                                defaultDistanceUnit = prefDistance,
                                defaultFlowUnit = prefFlow,
                                defaultCostUnit = prefCost,
                                defaultMaxAspectRatio = if (prefAspectEnabled) parsedPrefAspect else null,
                                showLayoutLabels = prefLabels,
                                showCentroids = prefCentroids,
                                language = state.preferences.language
                            ))
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Data", fontWeight = FontWeight.Bold)
                    Text(
                        "Ekspor/impor memakai file JSON CRAFT. Impor selalu membuat salinan baru dan tidak menimpa proyek lama. " +
                            "Backup berisi semua proyek, tanpa profil/NIM.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        enabled = state.activeProject != null,
                        onClick = {
                            pendingExport = vm.exportActiveProjectJson()
                            exportLauncher.launch("CRAFT_Proyek.json")
                        },
                        shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()
                    ) { Text("Ekspor Proyek Aktif") }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        enabled = state.projects.isNotEmpty(),
                        onClick = {
                            pendingExport = vm.exportBackupJson()
                            exportLauncher.launch("CRAFT_Backup_Semua_Proyek.json")
                        },
                        shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()
                    ) { Text("Backup Semua Proyek") }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                        shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()
                    ) { Text("Impor Proyek / Backup") }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        enabled = state.projects.isNotEmpty() || state.savedReports.isNotEmpty(),
                        onClick = { showDeleteAllConfirm = true },
                        shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()
                    ) { Text("Hapus Semua Proyek & Arsip", color = MaterialTheme.colorScheme.error) }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(tr(state.preferences.language, "Bantuan & Metode", "Help & Method", "Bantuan & Kaedah"), fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Biaya total = biaya antar-departemen + biaya titik tetap eksternal. " +
                            "Keduanya memakai flow × cost × jarak rectilinear; cost harus " +
                            "per satuan flow per satuan jarak.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Metode yang tersedia: CRAFT Tradisional 2-way/3-way dan Sequential " +
                            "aisle layout 2-change/3-change, keduanya steepest descent dan " +
                            "dapat dijalankan multi-start acak terseed. Hasilnya optimum " +
                            "lokal/terbaik yang ditemukan, bukan jaminan optimum global.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Dummy (0) adalah ruang kosong yang boleh dipertukarkan dan boleh terpisah. " +
                            "Sel terblokir (-1) tidak pernah dipakai. Departemen tetap tidak berpindah; " +
                            "pada Sequential indeks urutannya juga tetap. Departemen nyata wajib " +
                            "kontinu dan dibatasi aspek rasio bila kebijakan aktif. Kandidat " +
                            "3-way/3-change dibatasi deterministik agar komputasi terkendali.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Keterbatasan: ARC, keselamatan, sanitasi, jalur aisle, titik ambil-letak, dan " +
                            "kelayakan operasional tetap harus dievaluasi terpisah. Rujukan metode: " +
                            "Buffa, Armour & Vollmann (1964); Tompkins dkk.; Jensen, Operations Research Models and Methods.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(tr(state.preferences.language, "Laporkan Bug & Masukan", "Report a Bug & Feedback", "Laporkan Pepijat & Maklum Balas"), fontWeight = FontWeight.Bold)
                    Text(
                        text = "Mengalami kendala? atau punya masukan? segera lapor ke kami untuk perbaikan aplikasi yang lebih baik! ",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { vm.launchBugReportEmail(context) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.BugReport, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Laporkan Bug via Email")
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("CRAFT", fontWeight = FontWeight.ExtraBold)
                        Text("v${BuildConfig.VERSION_NAME}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Perancangan tata letak fasilitas dengan CRAFT Tradisional, Sequential aisle layout, multi-start terseed, dan titik tetap eksternal; hasil berupa optimum lokal/terbaik yang ditemukan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Developed by Muhammad Amin",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }

    if (showDeleteAllConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteAllConfirm = false },
            title = { Text("Hapus Semua Proyek & Arsip?") },
            text = {
                Text("Semua proyek dan arsip laporan PDF di aplikasi akan dihapus permanen. " +
                    "Profil laporan tetap tersimpan. Buat backup dulu bila masih diperlukan.")
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteAllConfirm = false
                    vm.deleteAllProjectsAndReports()
                }) { Text("Hapus Semua", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllConfirm = false }) { Text("Batal") }
            }
        )
    }
}
