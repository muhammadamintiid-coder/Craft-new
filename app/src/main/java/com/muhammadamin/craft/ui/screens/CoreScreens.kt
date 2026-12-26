package com.muhammadamin.craft.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.muhammadamin.craft.engine.CraftEngine
import com.muhammadamin.craft.model.CraftProject
import com.muhammadamin.craft.model.NewProjectFactory
import com.muhammadamin.craft.ui.components.AnimatedCraftLogo
import com.muhammadamin.craft.ui.components.TactileButton
import com.muhammadamin.craft.ui.i18n.AppLanguage
import com.muhammadamin.craft.ui.i18n.splashStatusText
import com.muhammadamin.craft.ui.i18n.t
import com.muhammadamin.craft.ui.i18n.tr
import com.muhammadamin.craft.viewmodel.AppScreen
import com.muhammadamin.craft.viewmodel.CraftViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SplashScreen(progress: Float, status: String, language: AppLanguage = AppLanguage.INDONESIA) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(Modifier.height(24.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AnimatedCraftLogo()
                Spacer(Modifier.height(20.dp))
                Text(
                    text = "CRAFT",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Computerized Relative Allocation of Facilities Technique",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(28.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = splashStatusText(language, status),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = "Licensed by Muhammad Amin",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
fun SetupScreen(onSave: (String, String, String) -> Unit) {
    var fullName by remember { mutableStateOf("") }
    var institution by remember { mutableStateOf("") }
    var nim by remember { mutableStateOf("") }

    val isValid = fullName.trim().isNotEmpty() &&
        institution.trim().isNotEmpty() &&
        nim.trim().isNotEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = t("IDENTITAS AWAL"),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = t("Identitas Pengguna"),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = t("Lengkapi nama, institusi, dan NIM satu kali. Data ini tersimpan lokal dan dicetak pada sampul laporan PDF Anda."),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(20.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(8.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text(t("Nama Lengkap *")) },
                    placeholder = { Text(t("Contoh: Muhammad Amin")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = institution,
                    onValueChange = { institution = it },
                    label = { Text(t("Institusi / Universitas *")) },
                    placeholder = { Text(t("Contoh: Institut Teknologi dan Bisnis Riau Pesisir")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = nim,
                    onValueChange = { nim = it },
                    label = { Text(t("NIM / Nomor Induk *")) },
                    placeholder = { Text(t("Masukkan NIM Anda")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(18.dp))
                TactileButton(
                    text = t("Simpan & Masuk Beranda"),
                    enabled = isValid,
                    onClick = { onSave(fullName, institution, nim) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(vm: CraftViewModel) {
    val state by vm.uiState.collectAsState()
    val language = state.preferences.language
    val active = state.activeProject
    val fmt = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")) }
    val moneyFmt = remember { java.text.DecimalFormat("#,##0.00", java.text.DecimalFormatSymbols(Locale("id", "ID"))) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error(t("File impor tidak dapat dibuka"))
                }.onSuccess { text -> withContext(Dispatchers.Main) { vm.importProjectsJson(text) } }
                    .onFailure { error ->
                        withContext(Dispatchers.Main) { vm.showToast("Impor gagal: ${error.message}") }
                    }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        TopAppBar(
            title = {
                Column {
                    Text("CRAFT", fontWeight = FontWeight.Bold)
                    Text("Computerized Relative Allocation of Facilities Technique", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                }
            },
            actions = {
                IconButton(onClick = { vm.navigate(AppScreen.SETTINGS_PROFILE) }) {
                    Icon(Icons.Outlined.Person, contentDescription = tr(language, "Pengaturan dan profil", "Settings and profile", "Tetapan dan profil"))
                }
            }
        )

        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (active == null) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(tr(language, "Belum ada proyek", "No projects yet", "Belum ada projek"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(t("Mulai dengan proyek kosong dan isi data Anda sendiri, muat contoh perhitungan, atau impor proyek yang sudah pernah diekspor."),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(12.dp))
                        TactileButton(text = tr(language, "Buat Proyek Baru", "Create New Project", "Cipta Projek Baharu"), onClick = { vm.navigate(AppScreen.NEW_PROJECT) },
                            modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { vm.createExampleCalculationProject() },
                            shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Text(tr(language, "Muat Contoh Perhitungan", "Load Example Calculation", "Muatkan Contoh Pengiraan"))
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                            shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()
                        ) { Text(tr(language, "Impor Proyek / Backup", "Import Project / Backup", "Import Projek / Sandaran")) }
                    }
                }
            } else {
                val validation = remember(active) { CraftEngine.validateOptimizationProject(active) }
                val result = state.latestResult?.takeIf { it.projectId == active.id }
                val lastReport = state.savedReports.filter { it.projectId == active.id }
                    .maxByOrNull { it.createdAt }
                val initialCost = if (validation.isValid) CraftEngine.totalCost(active.initialGrid, active) else null
                val finalCost = result?.finalCost ?: lastReport?.finalCost
                val dataReady = active.departments.size >= 2 &&
                    active.flowMatrix.size == active.departments.size &&
                    active.costMatrix.size == active.departments.size &&
                    active.departments.sumOf { it.areaCells } <= active.rows * active.cols
                val steps = listOf(
                    tr(language, "Data", "Data", "Data") to dataReady,
                    tr(language, "Layout", "Layout", "Susun Atur") to validation.isValid,
                    tr(language, "Optimasi", "Optimise", "Pengoptimuman") to (result != null),
                    tr(language, "Laporan", "Report", "Laporan") to (lastReport != null)
                )

                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(tr(language, "LANJUTKAN PROYEK", "CONTINUE PROJECT", "TERUSKAN PROJEK"), style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(active.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (active.description.isNotBlank()) {
                            Text(active.description, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("Grid ${active.rows}×${active.cols} • ${active.departments.size} departemen • " +
                            "diubah ${fmt.format(Date(active.updatedAt))}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(12.dp))
                        StaticLayoutGrid(project = active, grid = active.initialGrid, cellSizeDp = 24)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = if (validation.isValid) {
                                t("✓ Siap dioptimasi") + if (validation.warnings.isEmpty()) "" else
                                    " dengan ${validation.warnings.size} peringatan"
                            } else {
                                "Perlu diperbaiki: ${validation.errors.size} masalah validasi"
                            },
                            fontWeight = FontWeight.SemiBold,
                            color = if (validation.isValid) MaterialTheme.colorScheme.secondary
                            else MaterialTheme.colorScheme.error
                        )
                        validation.errors.take(2).forEach { error ->
                            Text("• $error", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error)
                        }
                        if (initialCost != null || finalCost != null) {
                            Spacer(Modifier.height(8.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text(tr(language, "Biaya awal", "Initial cost", "Kos awal"), style = MaterialTheme.typography.labelSmall)
                                    Text(initialCost?.let { moneyFmt.format(it) } ?: "-",
                                        fontWeight = FontWeight.Bold)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(if (result?.isCancelled == true) t("Hasil sementara") else t("Hasil terakhir"),
                                        style = MaterialTheme.typography.labelSmall)
                                    Text(finalCost?.let { moneyFmt.format(it) } ?: t("Belum ada"),
                                        fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        TactileButton(
                            text = when {
                                !dataReady -> t("Lengkapi Data")
                                !validation.isValid -> t("Perbaiki Layout")
                                result != null -> t("Lihat Hasil Optimasi")
                                else -> t("Siapkan Optimasi CRAFT")
                            },
                            onClick = {
                                vm.navigate(when {
                                    !dataReady -> AppScreen.DEPARTMENT_DATA
                                    !validation.isValid -> AppScreen.LAYOUT_DESIGNER
                                    result != null -> AppScreen.RESULTS_ANALYSIS
                                    else -> AppScreen.OPTIMIZATION_SETUP
                                })
                            },
                            icon = { Icon(Icons.Outlined.PlayArrow, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(tr(language, "Langkah Kerja", "Workflow", "Aliran Kerja"), fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            steps.forEachIndexed { index, (label, done) ->
                                val isCurrent = !done && steps.take(index).all { it.second }
                                Column(
                                    modifier = Modifier.weight(1f)
                                        .border(1.dp,
                                            if (isCurrent) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outline,
                                            RoundedCornerShape(8.dp))
                                        .padding(vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(if (done) "✓" else "${index + 1}", fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary)
                                    Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal)
                                }
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { vm.navigate(AppScreen.NEW_PROJECT) },
                    shape = RoundedCornerShape(8.dp), modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp)); Text(tr(language, "Proyek Baru", "New Project", "Projek Baharu"))
                }
                OutlinedButton(onClick = { vm.createExampleCalculationProject() },
                    shape = RoundedCornerShape(8.dp), modifier = Modifier.weight(1f)) {
                    Text(tr(language, "Contoh Perhitungan", "Example Calculation", "Contoh Pengiraan"))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { vm.navigate(AppScreen.PROJECT_MANAGER) },
                    shape = RoundedCornerShape(8.dp), modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp)); Text(tr(language, "Semua Proyek", "All Projects", "Semua Projek"))
                }
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                    shape = RoundedCornerShape(8.dp), modifier = Modifier.weight(1f)
                ) { Text(tr(language, "Impor Proyek", "Import Project", "Import Projek")) }
            }

            val recent = state.projects.sortedByDescending { it.updatedAt }.take(3)
            if (recent.isNotEmpty()) {
                Text(tr(language, "Proyek Terakhir", "Recent Projects", "Projek Terkini"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                recent.forEach { proj ->
                    val projValidation = CraftEngine.validateOptimizationProject(proj)
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()
                            .clickable {
                                if (proj.id != active?.id) vm.selectProject(proj)
                                vm.navigate(AppScreen.DASHBOARD)
                            }) {
                        Row(modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(proj.name, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Text("${proj.departments.size} departemen • grid ${proj.rows}×${proj.cols} • " +
                                    fmt.format(Date(proj.updatedAt)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(if (projValidation.isValid) t("✓ Siap dioptimasi") else t("Perlu diperbaiki"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (projValidation.isValid) MaterialTheme.colorScheme.secondary
                                    else MaterialTheme.colorScheme.error)
                                Text(
                                    if (proj.id == active?.id) t("Aktif") else t("Ketuk untuk membuka"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectManagerScreen(vm: CraftViewModel) {
    val state by vm.uiState.collectAsState()
    var projectToDelete by remember { mutableStateOf<CraftProject?>(null) }
    var projectToRename by remember { mutableStateOf<CraftProject?>(null) }
    var renameInput by remember { mutableStateOf("") }
    val fmt = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")) }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(tr(state.preferences.language, "Semua Proyek", "All Projects", "Semua Projek"), fontWeight = FontWeight.Bold) },
            navigationIcon = {
                IconButton(onClick = { vm.navigate(AppScreen.DASHBOARD) }) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = t("Kembali"))
                }
            },
            actions = {
                IconButton(onClick = { vm.navigate(AppScreen.NEW_PROJECT) }) {
                    Icon(Icons.Outlined.Add, contentDescription = t("Proyek Baru"))
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            state.projects.forEach { proj ->
                val isSelected = proj.id == state.activeProject?.id
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (isSelected) Modifier.border(
                                1.5.dp,
                                MaterialTheme.colorScheme.primary,
                                RoundedCornerShape(8.dp)
                            ) else Modifier
                        )
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = proj.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            if (isSelected) {
                                Text(
                                    text = t("AKTIF"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${proj.departments.size} Dept • Grid ${proj.rows}×${proj.cols} • Diubah: ${fmt.format(Date(proj.updatedAt))}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TactileButton(
                                text = t("Buka"),
                                onClick = {
                                    vm.selectProject(proj)
                                    vm.navigate(AppScreen.DASHBOARD)
                                },
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { vm.duplicateProject(proj) }) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = t("Gandakan"))
                            }
                            IconButton(onClick = {
                                projectToRename = proj
                                renameInput = proj.name
                            }) {
                                Icon(Icons.Outlined.Edit, contentDescription = t("Ubah Nama"))
                            }
                            IconButton(onClick = { projectToDelete = proj }) {
                                Icon(Icons.Outlined.Delete, contentDescription = t("Hapus"))
                            }
                        }
                    }
                }
            }
        }
    }

    projectToRename?.let { target ->
        AlertDialog(
            onDismissRequest = { projectToRename = null },
            title = { Text(t("Ubah Nama Proyek")) },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.renameProject(target, renameInput)
                    projectToRename = null
                }) { Text(t("Simpan")) }
            },
            dismissButton = {
                TextButton(onClick = { projectToRename = null }) { Text(t("Batal")) }
            }
        )
    }

    projectToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { projectToDelete = null },
            title = { Text(t("Hapus Proyek?")) },
            text = { Text("Proyek '${target.name}' akan dihapus permanen dari penyimpanan lokal.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteProject(target.id)
                    projectToDelete = null
                }) { Text(t("Hapus"), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { projectToDelete = null }) { Text(t("Batal")) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewProjectScreen(vm: CraftViewModel) {
    val state by vm.uiState.collectAsState()
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var rowsText by remember { mutableStateOf("") }
    var colsText by remember { mutableStateOf("") }
    var cwText by remember { mutableStateOf("") }
    var chText by remember { mutableStateOf("") }
    var attemptedSubmit by remember { mutableStateOf(false) }
    val form = remember(name, desc, rowsText, colsText, cwText, chText) {
        NewProjectFactory.parseForm(name, desc, rowsText, colsText, cwText, chText)
    }
    fun visibleError(value: String, error: String?): String? =
        error?.takeIf { attemptedSubmit || value.isNotBlank() }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(tr(state.preferences.language, "Proyek Baru", "New Project", "Projek Baharu"), fontWeight = FontWeight.Bold) },
            navigationIcon = {
                IconButton(onClick = { vm.navigate(AppScreen.DASHBOARD) }) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = t("Kembali"))
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        t("Isi parameter proyek secara manual. Departemen, matriks, ") +
                            t("dan layout akan Anda masukkan sendiri pada langkah berikutnya."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(t("Nama Proyek *")) },
                        placeholder = { Text(t("Nama proyek Anda")) },
                        isError = visibleError(name, form.errors.name) != null,
                        supportingText = visibleError(name, form.errors.name)?.let { error ->
                            { Text(error) }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text(t("Deskripsi (opsional)")) },
                        placeholder = { Text(t("Keterangan singkat proyek")) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(t("Ukuran Grid"), fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = rowsText,
                            onValueChange = { rowsText = it },
                            label = { Text(t("Baris *")) },
                            placeholder = { Text(t("Jumlah baris")) },
                            isError = visibleError(rowsText, form.errors.rows) != null,
                            supportingText = visibleError(rowsText, form.errors.rows)?.let { error ->
                                { Text(error) }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = colsText,
                            onValueChange = { colsText = it },
                            label = { Text(t("Kolom *")) },
                            placeholder = { Text(t("Jumlah kolom")) },
                            isError = visibleError(colsText, form.errors.cols) != null,
                            supportingText = visibleError(colsText, form.errors.cols)?.let { error ->
                                { Text(error) }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        t("Baris dan kolom masing-masing 1–30."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(t("Ukuran Sel"), fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = cwText,
                            onValueChange = { cwText = it },
                            label = { Text(t("Lebar Sel (cw) *")) },
                            placeholder = { Text(t("Lebar satu sel")) },
                            isError = visibleError(cwText, form.errors.cellWidth) != null,
                            supportingText = visibleError(cwText, form.errors.cellWidth)?.let { error ->
                                { Text(error) }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = chText,
                            onValueChange = { chText = it },
                            label = { Text(t("Tinggi Sel (ch) *")) },
                            placeholder = { Text(t("Tinggi satu sel")) },
                            isError = visibleError(chText, form.errors.cellHeight) != null,
                            supportingText = visibleError(chText, form.errors.cellHeight)?.let { error ->
                                { Text(error) }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        t("Satuan ukuran sel mengikuti preferensi jarak: ") +
                            "${state.preferences.defaultDistanceUnit}. Gunakan angka lebih besar dari nol.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(18.dp))
                    TactileButton(
                        text = t("Buat Proyek"),
                        onClick = {
                            attemptedSubmit = true
                            if (form.errors.isValid) {
                                vm.createNewProject(
                                    name = form.name,
                                    description = form.description,
                                    rows = requireNotNull(form.rows),
                                    cols = requireNotNull(form.cols),
                                    cellWidth = requireNotNull(form.cellWidth),
                                    cellHeight = requireNotNull(form.cellHeight)
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
