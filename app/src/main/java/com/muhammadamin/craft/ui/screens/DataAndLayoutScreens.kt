package com.muhammadamin.craft.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FitScreen
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import kotlin.math.hypot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.muhammadamin.craft.engine.CraftEngine
import com.muhammadamin.craft.ui.components.CraftHeader
import com.muhammadamin.craft.ui.components.SectionLabel
import com.muhammadamin.craft.ui.components.TactileButton
import com.muhammadamin.craft.ui.i18n.AppLanguage
import com.muhammadamin.craft.ui.i18n.t
import com.muhammadamin.craft.ui.i18n.tr
import com.muhammadamin.craft.viewmodel.AppScreen
import com.muhammadamin.craft.viewmodel.CraftViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
private fun DataSectionSwitcher(current: AppScreen, onSelect: (AppScreen) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = current == AppScreen.DEPARTMENT_DATA,
            onClick = { onSelect(AppScreen.DEPARTMENT_DATA) },
            label = { Text(t("Departemen"), maxLines = 1, softWrap = false) },
            modifier = Modifier.weight(1f)
        )
        FilterChip(
            selected = current == AppScreen.FLOW_MATRIX,
            onClick = { onSelect(AppScreen.FLOW_MATRIX) },
            label = { Text("Flow", maxLines = 1, softWrap = false) },
            modifier = Modifier.weight(1f)
        )
        FilterChip(
            selected = current == AppScreen.COST_MATRIX,
            onClick = { onSelect(AppScreen.COST_MATRIX) },
            label = { Text("Cost", maxLines = 1, softWrap = false) },
            modifier = Modifier.weight(1f)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoActiveProjectScreen(vm: CraftViewModel, title: String) {
    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(title = { Text(title, fontWeight = FontWeight.Bold) })
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(t("Belum ada proyek aktif"), fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        t("Buat proyek kosong, muat contoh perhitungan, atau impor proyek dari Beranda."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    TactileButton(
                        text = t("Ke Beranda"),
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
fun DepartmentDataScreen(vm: CraftViewModel) {
    val state by vm.uiState.collectAsState()
    val proj = state.activeProject ?: run {
        NoActiveProjectScreen(vm, t("Data Departemen"))
        return
    }

    var code by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var areaText by remember { mutableStateOf("") }
    var isFixed by remember { mutableStateOf(false) }
    var editingIndex by remember { mutableIntStateOf(-1) }
    var editingCode by remember { mutableStateOf("") }
    var editingName by remember { mutableStateOf("") }
    var editingAreaText by remember { mutableStateOf("") }
    var editingFixed by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Column {
                    Text(tr(state.preferences.language, "Data Departemen", "Department Data", "Data Jabatan"), fontWeight = FontWeight.Bold)
                    Text(proj.name, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
        )
        DataSectionSwitcher(current = AppScreen.DEPARTMENT_DATA, onSelect = { vm.navigate(it) })

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val totalTarget = proj.departments.sumOf { it.areaCells }
            val capacity = proj.rows * proj.cols
            val blockedCells = CraftEngine.countOf(proj.initialGrid, CraftEngine.BLOCKED)
            val usableCapacity = capacity - blockedCells
            if (proj.departments.isEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(t("Mulai dari departemen pertama"), fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            t("Proyek ini masih kosong. Tambahkan minimal dua departemen, ") +
                                t("lalu isi matriks flow/cost dan gambar layout awal."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(t("Ringkasan Luas"), fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Target departemen: $totalTarget sel • kapasitas grid: $capacity sel" +
                            if (blockedCells > 0) " • terblokir: $blockedCells sel • dapat dipakai: $usableCapacity sel" else "",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = when {
                            totalTarget == usableCapacity -> t("✓ Pas: seluruh ruang yang dapat dipakai teralokasi.")
                            totalTarget < usableCapacity ->
                                "Kurang ${usableCapacity - totalTarget} sel dari ruang yang dapat dipakai; sisanya dapat menjadi dummy."
                            else -> "Lebih ${totalTarget - usableCapacity} sel dari ruang yang dapat dipakai; kurangi target luas."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (totalTarget <= usableCapacity) MaterialTheme.colorScheme.secondary
                        else MaterialTheme.colorScheme.error
                    )
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(t("Tambah Departemen Baru (Maks. 15)"), fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = code,
                            onValueChange = { code = it.take(4) },
                            label = { Text(t("Kode *")) },
                            placeholder = { Text(t("Kode departemen")) },
                            singleLine = true,
                            modifier = Modifier.weight(0.35f)
                        )
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text(t("Nama Departemen *")) },
                            placeholder = { Text(t("Nama departemen")) },
                            singleLine = true,
                            modifier = Modifier.weight(0.65f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = areaText,
                            onValueChange = { areaText = it },
                            label = { Text(t("Luas (Jumlah Sel) *")) },
                            placeholder = { Text(t("Jumlah sel")) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(t("Tetap"), style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.width(6.dp))
                            Switch(checked = isFixed, onCheckedChange = { isFixed = it })
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    val addArea = areaText.toIntOrNull()
                    val addValid = code.isNotBlank() && name.isNotBlank() &&
                        proj.departments.none { it.code.equals(code.trim(), ignoreCase = true) } &&
                        addArea != null && addArea in 1..(proj.rows * proj.cols)
                    if ((code.isNotBlank() || name.isNotBlank() || areaText.isNotBlank()) && !addValid) {
                        Text("Isi kode unik, nama departemen, dan luas 1–${proj.rows * proj.cols} sel.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(6.dp))
                    }
                    TactileButton(
                        text = t("Tambah Departemen"),
                        enabled = addValid,
                        onClick = {
                            val area = areaText.toIntOrNull() ?: 1
                            vm.addDepartment(code, name, area, isFixed)
                            code = ""
                            name = ""
                            areaText = ""
                            isFixed = false
                        },
                        icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            proj.departments.forEachIndexed { idx, dept ->
                val actualCells = CraftEngine.countOf(proj.initialGrid, idx + 1)
                val pastel = Color(CraftEngine.PASTEL_PALETTE_HEX[idx % CraftEngine.PASTEL_PALETTE_HEX.size])
                val contiguous = actualCells > 0 &&
                    CraftEngine.isContiguous(proj.initialGrid, idx + 1)
                val geometry = CraftEngine.entityGeometry(
                    proj.initialGrid, idx + 1, proj.cellWidth, proj.cellHeight
                )
                val placementReady = actualCells == dept.areaCells && contiguous
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(pastel),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    dept.code,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0F172A),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Text(
                                text = dept.name,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    editingIndex = idx
                                    editingCode = dept.code
                                    editingName = dept.name
                                    editingAreaText = dept.areaCells.toString()
                                    editingFixed = dept.isFixed
                                },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.Edit,
                                    contentDescription = "Edit departemen ${dept.code}"
                                )
                            }
                            IconButton(
                                onClick = { vm.removeDepartment(idx) },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.Delete,
                                    contentDescription = "Hapus departemen ${dept.code}"
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Target ${dept.areaCells} sel • di grid $actualCells sel",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = when {
                                    actualCells == 0 -> t("Belum ditempatkan di layout.")
                                    !contiguous -> t("Terfragmentasi: sel departemen belum menyatu.")
                                    actualCells != dept.areaCells ->
                                        t("Kontinu, tetapi jumlah sel belum sesuai target.")
                                    else -> t("Kontinu dan sesuai target.")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (placementReady) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.error
                                }
                            )
                            if (geometry != null) {
                                Text(
                                    text = "Luas fisik: ${"%.2f".format(geometry.physicalArea)} " +
                                        "${proj.distanceUnit}²",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Bounding box: ${"%.2f".format(geometry.boundingWidth)} × " +
                                        "${"%.2f".format(geometry.boundingHeight)} ${proj.distanceUnit}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = !dept.isFixed,
                                onClick = {
                                    if (dept.isFixed) vm.toggleDepartmentFixed(idx)
                                },
                                label = {
                                    Text(
                                        t("Dapat Berpindah"),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = dept.isFixed,
                                onClick = {
                                    if (!dept.isFixed) vm.toggleDepartmentFixed(idx)
                                },
                                label = {
                                    Text(
                                        t("Tetap"),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }

    if (editingIndex >= 0) {
        AlertDialog(
            onDismissRequest = { editingIndex = -1 },
            title = { Text(t("Edit Departemen")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editingCode,
                        onValueChange = { editingCode = it.take(4) },
                        label = { Text(t("Kode Departemen")) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = editingName,
                        onValueChange = { editingName = it },
                        label = { Text(t("Nama Departemen")) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = editingAreaText,
                        onValueChange = { editingAreaText = it },
                        label = { Text(t("Luas Target (jumlah sel)")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(t("Tetap (tidak berpindah)"), modifier = Modifier.weight(1f))
                        Switch(checked = editingFixed, onCheckedChange = { editingFixed = it })
                    }
                    Text(
                        t("Mengubah luas target tidak mengubah grid secara otomatis. ") +
                            t("Sesuaikan sel departemen ini di menu Layout setelah menyimpan."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val editArea = editingAreaText.toIntOrNull()
                    val editValid = editingCode.isNotBlank() &&
                        proj.departments.withIndex().none {
                            it.index != editingIndex && it.value.code.equals(editingCode.trim(), ignoreCase = true)
                        } && editArea != null && editArea in 1..(proj.rows * proj.cols)
                    if (!editValid) {
                        Text("Kode harus unik dan luas harus 1–${proj.rows * proj.cols} sel.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                val editArea = editingAreaText.toIntOrNull()
                val editValid = editingCode.isNotBlank() &&
                    proj.departments.withIndex().none {
                        it.index != editingIndex && it.value.code.equals(editingCode.trim(), ignoreCase = true)
                    } && editArea != null && editArea in 1..(proj.rows * proj.cols)
                TextButton(
                    enabled = editValid,
                    onClick = {
                        vm.updateDepartment(editingIndex, editingCode, editingName, editArea ?: 1, editingFixed)
                        editingIndex = -1
                    }
                ) { Text(t("Simpan")) }
            },
            dismissButton = {
                TextButton(onClick = { editingIndex = -1 }) { Text(t("Batal")) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatrixEditorScreen(vm: CraftViewModel, isFlow: Boolean) {
    val state by vm.uiState.collectAsState()
    val proj = state.activeProject ?: run {
        NoActiveProjectScreen(vm, if (isFlow) t("Matriks Flow") else t("Matriks Cost"))
        return
    }
    val matrix = if (isFlow) proj.flowMatrix else proj.costMatrix
    var showPasteDialog by remember { mutableStateOf(false) }
    var pasteBuffer by remember { mutableStateOf("") }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val csvImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error(t("File CSV tidak dapat dibuka"))
                }.onSuccess { text ->
                    withContext(Dispatchers.Main) {
                        pasteBuffer = text
                        showPasteDialog = true
                    }
                }.onFailure { error ->
                    withContext(Dispatchers.Main) { vm.showToast("Impor CSV gagal: ${error.message}") }
                }
            }
        }
    }
    val csvExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        if (uri != null) {
            val csv = buildString {
                append("Dari\\Ke,").append(proj.departments.joinToString(",") { it.code }).append("\n")
                proj.departments.forEachIndexed { r, dept ->
                    append(dept.code)
                    proj.departments.forEachIndexed { c, _ ->
                        append(",").append(if (r == c) "0" else (matrix.getOrNull(r)?.getOrNull(c) ?: 0.0).toString())
                    }
                    append("\n")
                }
            }
            scope.launch(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(csv) }
                        ?: error(t("File tujuan tidak dapat dibuka"))
                }.onSuccess {
                    withContext(Dispatchers.Main) { vm.showToast(t("Matriks CSV tersimpan.")) }
                }.onFailure { error ->
                    withContext(Dispatchers.Main) { vm.showToast("Ekspor CSV gagal: ${error.message}") }
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Column {
                    Text(
                        text = if (isFlow) t("Matriks Flow") else t("Matriks Cost"),
                        fontWeight = FontWeight.Bold
                    )
                    Text(proj.name, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            },
            actions = {
                IconButton(
                    enabled = proj.departments.size >= 2,
                    onClick = {
                        pasteBuffer = ""
                        showPasteDialog = true
                    }
                ) {
                    Icon(Icons.Outlined.ContentPaste, contentDescription = t("Tempel dari Excel"))
                }
            }
        )
        DataSectionSwitcher(
            current = if (isFlow) AppScreen.FLOW_MATRIX else AppScreen.COST_MATRIX,
            onSelect = { vm.navigate(it) }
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
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = if (isFlow) {
                            "Tabel Flow Terarah Antar-Departemen (${proj.flowUnit})"
                        } else {
                            "Tabel Cost per Satuan Flow per Satuan Jarak (${proj.costUnit})"
                        },
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isFlow) {
                            "Satuan: ${proj.flowUnit}. Baca baris sebagai Dari dan kolom sebagai Ke; " +
                                t("arah sebaliknya diisi terpisah. Diagonal terkunci dan diabaikan.")
                        } else {
                            "Satuan: ${proj.costUnit}. Isi biaya per satuan flow per ${proj.distanceUnit}, " +
                                t("bukan OMH total per perjalanan. Diagonal terkunci dan diabaikan.")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (proj.departments.size < 2) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            t("Tambahkan minimal dua departemen terlebih dahulu. ") +
                                t("Setelah itu matriks dapat diisi manual, ditempel dari Excel, atau diimpor dari CSV."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.height(10.dp))
                        TactileButton(
                            text = t("Tambah Departemen"),
                            onClick = { vm.navigate(AppScreen.DEPARTMENT_DATA) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(Modifier.height(12.dp))

                    Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        Column {
                            Row {
                                MatrixHeaderCell(t("Dari → Ke"))
                                proj.departments.forEach { d -> MatrixHeaderCell(d.code) }
                            }
                            proj.departments.forEachIndexed { r, deptR ->
                                Row {
                                    MatrixHeaderCell(deptR.code)
                                    proj.departments.forEachIndexed { c, _ ->
                                        if (r == c) {
                                            Box(
                                                modifier = Modifier
                                                    .size(width = 68.dp, height = 46.dp)
                                                    .border(0.5.dp, MaterialTheme.colorScheme.outline)
                                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text("—", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        } else {
                                            val currentVal = matrix.getOrNull(r)?.getOrNull(c) ?: 0.0
                                            var textVal by remember(proj.id, isFlow, r, c, currentVal) {
                                                mutableStateOf(
                                                    if (currentVal % 1.0 == 0.0) currentVal.toInt().toString()
                                                    else currentVal.toString()
                                                )
                                            }
                                            OutlinedTextField(
                                                value = textVal,
                                                onValueChange = { input ->
                                                    textVal = input
                                                    val parsed = input.replace(",", ".").toDoubleOrNull()
                                                    if (parsed != null) {
                                                        vm.updateMatrixCell(isFlow, r, c, parsed)
                                                    }
                                                },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                textStyle = MaterialTheme.typography.bodySmall.copy(textAlign = TextAlign.Center),
                                                modifier = Modifier.size(width = 68.dp, height = 46.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            enabled = proj.departments.size >= 2,
                            onClick = { csvImportLauncher.launch(arrayOf("text/csv", "text/plain", "text/comma-separated-values")) },
                            modifier = Modifier.weight(1f)
                        ) { Text(t("Impor CSV")) }
                        TextButton(
                            enabled = proj.departments.size >= 2,
                            onClick = {
                                csvExportLauncher.launch(
                                    if (isFlow) "CRAFT_Matriks_Flow.csv" else "CRAFT_Matriks_Cost.csv"
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text(t("Ekspor CSV")) }
                        TextButton(
                            enabled = proj.departments.size >= 2,
                            onClick = { pasteBuffer = ""; showPasteDialog = true },
                            modifier = Modifier.weight(1f)
                        ) { Text(t("Tempel Excel")) }
                    }
                }
            }
        }
    }

    if (showPasteDialog) {
        val n = proj.departments.size
        val preview = remember(pasteBuffer, n) { parseMatrixPaste(pasteBuffer, n) }
        AlertDialog(
            onDismissRequest = { showPasteDialog = false },
            title = { Text(t("Tempel Matriks dari Excel")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Tempelkan tabel angka ${n}×${n}. Pemisah yang didukung: tab, spasi, atau titik koma. " +
                            t("Diagonal akan dikunci menjadi nol."),
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = pasteBuffer,
                        onValueChange = { pasteBuffer = it },
                        minLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (pasteBuffer.isNotBlank()) {
                        if (preview == null) {
                            Text(
                                "Pratinjau belum valid: pastikan ada $n baris, tiap baris berisi $n angka " +
                                    t("nol atau positif."),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        } else {
                            Text(t("Pratinjau yang akan diterapkan:"), fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodySmall)
                            preview.forEachIndexed { r, row ->
                                Text(
                                    "${proj.departments[r].code}: " + row.joinToString("  ") { value ->
                                        if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
                                    },
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = preview != null,
                    onClick = {
                        preview?.let { vm.applyMatrix(isFlow, it) }
                        showPasteDialog = false
                    }
                ) { Text(t("Terapkan")) }
            },
            dismissButton = {
                TextButton(onClick = { showPasteDialog = false }) { Text(t("Batal")) }
            }
        )
    }
}

private fun parseMatrixPaste(rawText: String, n: Int): List<List<Double>>? {
    var lines = rawText.trim().lines().filter { it.isNotBlank() }
    // Accept the app's own CSV export: a header row plus a department-code column.
    if (lines.size >= n + 1 && lines.first().contains("Dari")) {
        lines = lines.drop(1).map { line ->
            val comma = line.indexOf(',')
            if (comma >= 0) line.substring(comma + 1) else line
        }
    }
    if (lines.size < n) return null
    val result = mutableListOf<List<Double>>()
    for (r in 0 until n) {
        val line = lines[r].trim()
        val commaTokens = line.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val tokens = if (commaTokens.size >= n && commaTokens.take(n).all { it.toDoubleOrNull() != null }) {
            commaTokens
        } else {
            line.split(Regex("[\\t;\\s]+")).filter { it.isNotEmpty() }
        }
        if (tokens.size < n) return null
        val row = mutableListOf<Double>()
        for (c in 0 until n) {
            if (r == c) {
                row.add(0.0)
            } else {
                val value = tokens[c].replace(",", ".").toDoubleOrNull() ?: return null
                if (!value.isFinite() || value < 0.0) return null
                row.add(value)
            }
        }
        result.add(row)
    }
    return result
}
/** A layout cell changes only on a clear one-finger tap: no drag, no pinch. */
internal fun isLayoutTap(moved: Boolean, pinching: Boolean, durationMillis: Long): Boolean =
    !moved && !pinching && durationMillis in 0..1000

@Composable
private fun MatrixHeaderCell(label: String) {
    Box(
        modifier = Modifier
            .size(width = 68.dp, height = 40.dp)
            .border(0.5.dp, MaterialTheme.colorScheme.outline)
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LayoutDesignerScreen(vm: CraftViewModel) {
    val state by vm.uiState.collectAsState()
    val proj = state.activeProject ?: run {
        NoActiveProjectScreen(vm, t("Desain Layout Awal"))
        return
    }
    // Paint selection is per project; switching projects must not retain a
    // department index that may not exist in the newly active project.
    var selectedDeptOneBased by remember(proj.id, proj.departments.isEmpty()) {
        mutableIntStateOf(if (proj.departments.isEmpty()) CraftEngine.DUMMY else 1)
    }
    var cellDp by remember(proj.id) { mutableFloatStateOf(38f) }
    var undoStack by remember(proj.id) { mutableStateOf<List<List<List<Int>>>>(emptyList()) }
    var redoStack by remember(proj.id) { mutableStateOf<List<List<List<Int>>>>(emptyList()) }
    var showClearConfirm by remember(proj.id) { mutableStateOf(false) }
    var rectangleMode by remember(proj.id) { mutableStateOf(false) }
    var draftGrid by remember(proj.id, proj.initialGrid) { mutableStateOf(proj.initialGrid) }
    val validation = remember(proj, draftGrid) {
        CraftEngine.validateProject(proj.copy(initialGrid = draftGrid))
    }
    val density = LocalDensity.current
    val centroidCells = remember(proj, draftGrid, state.preferences.showCentroids) {
        if (!state.preferences.showCentroids) emptySet()
        else CraftEngine.computeCentroids(draftGrid, proj).map { centroid ->
            val col = (centroid.x / proj.cellWidth).toInt().coerceIn(0, proj.cols - 1)
            val row = (centroid.y / proj.cellHeight).toInt().coerceIn(0, proj.rows - 1)
            row to col
        }.toSet()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        CraftHeader(
            tr(state.preferences.language, "Layout", "Layout", "Susun Atur"),
            "${proj.name} • Grid ${proj.rows}×${proj.cols}"
        ) {
                IconButton(
                    enabled = undoStack.isNotEmpty(),
                    onClick = {
                        val previous = undoStack.last()
                        undoStack = undoStack.dropLast(1)
                        redoStack = redoStack + listOf(proj.initialGrid)
                        vm.replaceGrid(previous, t("Perubahan layout diurungkan."))
                    }
                ) { Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = t("Urungkan")) }
                IconButton(
                    enabled = redoStack.isNotEmpty(),
                    onClick = {
                        val next = redoStack.last()
                        redoStack = redoStack.dropLast(1)
                        undoStack = undoStack + listOf(proj.initialGrid)
                        vm.replaceGrid(next, t("Perubahan layout diulangi."))
                    }
                ) { Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = t("Ulangi")) }
                IconButton(onClick = { cellDp = (cellDp - 4f).coerceAtLeast(18f) }) {
                    Icon(Icons.Outlined.ZoomOut, contentDescription = t("Perkecil"))
                }
                IconButton(onClick = { cellDp = (cellDp + 4f).coerceAtMost(56f) }) {
                    Icon(Icons.Outlined.ZoomIn, contentDescription = t("Perbesar"))
                }
                IconButton(onClick = { showClearConfirm = true }) {
                    Icon(Icons.Outlined.Refresh, contentDescription = t("Kosongkan departemen"))
                }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(
                    tr(state.preferences.language, "Data", "Data", "Data") to AppScreen.DEPARTMENT_DATA,
                    tr(state.preferences.language, "Layout", "Layout", "Susun Atur") to AppScreen.LAYOUT_DESIGNER,
                    tr(state.preferences.language, "Matriks", "Matrix", "Matriks") to AppScreen.FLOW_MATRIX
                ).forEach { (label, screen) ->
                    val selected = screen == AppScreen.LAYOUT_DESIGNER
                    OutlinedButton(
                        onClick = { if (!selected) vm.navigate(screen) },
                        shape = RoundedCornerShape(6.dp),
                        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                            containerColor = if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.surface,
                            contentColor = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.weight(1f)
                    ) { Text(label, maxLines = 1) }
                }
            }
            Spacer(Modifier.height(12.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    if (proj.departments.isEmpty()) {
                        Text(t("Belum ada departemen"), fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            t("Tambahkan departemen pada menu Data terlebih dahulu. ") +
                                t("Grid ini masih kosong dan belum dapat dioptimasi."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.height(10.dp))
                        TactileButton(
                            text = t("Tambah Departemen"),
                            onClick = { vm.navigate(AppScreen.DEPARTMENT_DATA) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(14.dp))
                    }
                    Text(tr(state.preferences.language, "Pilih departemen, lalu ketuk sel untuk mengubahnya. Cubit dua jari untuk zoom; menyeret tidak mengubah sel.", "Select a department, then tap a cell to change it. Pinch with two fingers to zoom; dragging does not change cells.", "Pilih jabatan, kemudian ketik sel untuk mengubahnya. Cubit dua jari untuk zum; menyeret tidak mengubah sel."), fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedDeptOneBased == CraftEngine.DUMMY,
                            onClick = { selectedDeptOneBased = CraftEngine.DUMMY },
                            label = {
                                Text("Dummy (0) • ${CraftEngine.countOf(draftGrid, CraftEngine.DUMMY)} sel")
                            }
                        )
                        FilterChip(
                            selected = selectedDeptOneBased == CraftEngine.BLOCKED,
                            onClick = { selectedDeptOneBased = CraftEngine.BLOCKED },
                            label = {
                                Text("Terblokir (-1) • ${CraftEngine.countOf(draftGrid, CraftEngine.BLOCKED)} sel")
                            }
                        )
                        proj.departments.forEachIndexed { idx, d ->
                            val oneBased = idx + 1
                            val count = CraftEngine.countOf(draftGrid, oneBased)
                            FilterChip(
                                selected = selectedDeptOneBased == oneBased,
                                onClick = { selectedDeptOneBased = oneBased },
                                label = { Text("${d.code}${if (d.isFixed) " • tetap" else ""} ($count/${d.areaCells}${if (count > 0 && CraftEngine.isContiguous(draftGrid, oneBased)) "" else " • tidak kontinu"})") }
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = t("Dummy (0) adalah ruang kosong yang boleh dipertukarkan. ") +
                            t("Terblokir (-1) adalah area tetap seperti kolom/toilet/gang tetap. ") +
                            t("Departemen tetap (fixed) tidak berpindah saat simulasi."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = t("Notasi Grid: Huruf = Departemen | · = Dummy (0) | ") +
                            t(" × = Terblokir (-1) | ♦ = Tetap | ! = Error"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            cellDp = (340f / proj.cols.coerceAtLeast(1)).coerceIn(18f, 48f)
                        }) {
                            Icon(Icons.Outlined.FitScreen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(t("Pas Layar"))
                        }
                        TextButton(onClick = { showClearConfirm = true }) {
                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(t("Kosongkan"))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !rectangleMode, onClick = { rectangleMode = false },
                            label = { Text(tr(state.preferences.language, "Ketuk Sel", "Tap Cell", "Ketik Sel")) })
                        FilterChip(selected = rectangleMode, onClick = { rectangleMode = true },
                            label = { Text(tr(state.preferences.language, "Persegi (2 ketuk)", "Rectangle (2 taps)", "Segi Empat (2 ketik)")) })
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (validation.isValid) {
                            t("Validasi layout: siap disimulasikan") +
                                if (validation.warnings.isEmpty()) "." else " dengan ${validation.warnings.size} peringatan."
                        } else {
                            "Validasi layout: ${validation.errors.size} error harus diperbaiki sebelum simulasi."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (validation.isValid) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.error
                        }
                    )
                    validation.errors.forEach { error ->
                        Text(
                            text = "• $error",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    validation.warnings.forEach { warning ->
                        Text(
                            text = "Peringatan: $warning",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    Spacer(Modifier.height(14.dp))

                    Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        var rectangleStart by remember(proj.id) { mutableStateOf<Pair<Int, Int>?>(null) }
                        fun cellAt(offsetX: Float, offsetY: Float): Pair<Int, Int>? {
                            val cellPx = with(density) { cellDp.dp.toPx() }
                            if (cellPx <= 0f) return null
                            val c = (offsetX / cellPx).toInt()
                            val r = (offsetY / cellPx).toInt()
                            return if (r in 0 until proj.rows && c in 0 until proj.cols) r to c else null
                        }
                        fun painted(grid: List<List<Int>>, r: Int, c: Int): List<List<Int>> =
                            grid.mapIndexed { ri, row ->
                                row.mapIndexed { ci, value ->
                                    if (ri == r && ci == c) selectedDeptOneBased else value
                                }
                            }
                        fun rectanglePainted(
                            grid: List<List<Int>>, startCell: Pair<Int, Int>, endCell: Pair<Int, Int>
                        ): List<List<Int>> {
                            val r1 = minOf(startCell.first, endCell.first)
                            val r2 = maxOf(startCell.first, endCell.first)
                            val c1 = minOf(startCell.second, endCell.second)
                            val c2 = maxOf(startCell.second, endCell.second)
                            return grid.mapIndexed { ri, row ->
                                row.mapIndexed { ci, value ->
                                    if (ri in r1..r2 && ci in c1..c2) selectedDeptOneBased else value
                                }
                            }
                        }
                        Column(
                            modifier = Modifier.pointerInput(proj.id, selectedDeptOneBased, rectangleMode) {
                                // Tap-only painting: one-finger drag never paints,
                                // two-finger pinch only zooms (cellDp).
                                awaitPointerEventScope {
                                    while (true) {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        val downPos = down.position
                                        val downTime = down.uptimeMillis
                                        var moved = false
                                        var pinching = false
                                        var lastPinchDist = 0f
                                        var upPos = downPos
                                        var upTime = downTime
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val pressed = event.changes.filter { it.pressed }
                                            if (pressed.size >= 2) {
                                                pinching = true; moved = true
                                                val d = hypot(
                                                    pressed[0].position.x - pressed[1].position.x,
                                                    pressed[0].position.y - pressed[1].position.y
                                                )
                                                if (lastPinchDist > 0f && d > 0f) {
                                                    cellDp = (cellDp * (d / lastPinchDist)).coerceIn(18f, 64f)
                                                }
                                                lastPinchDist = d
                                                event.changes.forEach { it.consume() }
                                            } else if (pressed.size == 1) {
                                                val change = pressed[0]
                                                upPos = change.position
                                                if (hypot(change.position.x - downPos.x, change.position.y - downPos.y) > viewConfiguration.touchSlop * 1.5f) {
                                                    moved = true // drag: do not paint, let scroll handle it
                                                }
                                            }
                                            event.changes.firstOrNull { it.changedToUp() }?.let {
                                                upPos = it.position; upTime = it.uptimeMillis
                                            }
                                            if (event.changes.all { it.changedToUp() || !it.pressed }) break
                                        }
                                        // downTime/upTime are monotonic uptimeMillis;
                                        // never compare with System.currentTimeMillis().
                                        val isTap = isLayoutTap(moved, pinching, upTime - downTime)
                                        if (isTap) {
                                            val cell = cellAt(upPos.x, upPos.y)
                                            if (cell != null) {
                                                val base = draftGrid
                                                val next = if (rectangleMode) {
                                                    val startCell = rectangleStart
                                                    if (startCell == null) {
                                                        rectangleStart = cell; null
                                                    } else {
                                                        rectangleStart = null
                                                        rectanglePainted(base, startCell, cell)
                                                    }
                                                } else painted(base, cell.first, cell.second)
                                                if (next != null && next != base) {
                                                    draftGrid = next
                                                    undoStack = (undoStack + listOf(base)).takeLast(50)
                                                    redoStack = emptyList()
                                                    vm.replaceGrid(next)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        ) {
                            for (r in 0 until proj.rows) {
                                Row {
                                    for (c in 0 until proj.cols) {
                                        val k = draftGrid.getOrNull(r)?.getOrNull(c) ?: Int.MIN_VALUE
                                        val bg = when {
                                            k in 1..proj.departments.size ->
                                                Color(CraftEngine.PASTEL_PALETTE_HEX[(k - 1) % CraftEngine.PASTEL_PALETTE_HEX.size])
                                            k == CraftEngine.BLOCKED -> Color(0xFF475569)
                                            k == CraftEngine.DUMMY ->
                                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                            else -> MaterialTheme.colorScheme.error
                                        }
                                        val baseLabel = when {
                                            k in 1..proj.departments.size ->
                                                if (state.preferences.showLayoutLabels) proj.departments[k - 1].code else ""
                                            k == CraftEngine.BLOCKED -> "×"
                                            k == CraftEngine.DUMMY -> "·"
                                            else -> "!"
                                        }
                                        val label = if ((r to c) in centroidCells) {
                                            if (baseLabel.isEmpty()) "◎" else "$baseLabel◎"
                                        } else baseLabel
                                        Box(
                                            modifier = Modifier
                                                .size(cellDp.dp)
                                                .border(0.6.dp, MaterialTheme.colorScheme.outline)
                                                .background(bg),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = label,
                                                fontWeight = FontWeight.Bold,
                                                color = if (k == CraftEngine.BLOCKED ||
                                                    k !in CraftEngine.BLOCKED..proj.departments.size
                                                ) Color.White else Color(0xFF0F172A),
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    if (!validation.isValid) {
                        Text(
                            t("Perbaiki masalah di atas dulu; tombol optimasi aktif setelah layout valid."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    TactileButton(
                        text = t("Lanjut ke Pengaturan Optimasi"),
                        enabled = validation.isValid,
                        onClick = { vm.navigate(AppScreen.OPTIMIZATION_SETUP) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(t("Kosongkan Layout?")) },
            text = {
                Text(t("Semua sel departemen menjadi dummy. Sel terblokir tetap dipertahankan. ") +
                    t("Perubahan ini masih bisa diurungkan dengan tombol Urungkan."))
            },
            confirmButton = {
                TextButton(onClick = {
                    undoStack = (undoStack + listOf(proj.initialGrid)).takeLast(50)
                    redoStack = emptyList()
                    showClearConfirm = false
                    vm.clearGrid()
                }) { Text(t("Kosongkan"), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text(t("Batal")) }
            }
        )
    }
}
