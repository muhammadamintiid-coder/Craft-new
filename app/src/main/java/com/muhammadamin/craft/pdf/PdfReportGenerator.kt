package com.muhammadamin.craft.pdf

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.muhammadamin.craft.engine.CraftEngine
import com.muhammadamin.craft.model.CraftProject
import com.muhammadamin.craft.model.IterationSnapshot
import com.muhammadamin.craft.model.PairEvaluation
import com.muhammadamin.craft.model.ReportType
import com.muhammadamin.craft.model.SavedReport
import com.muhammadamin.craft.model.SimulationResult
import com.muhammadamin.craft.model.UserProfile
import java.io.File
import java.io.FileOutputStream
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfReportGenerator {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_L = 42f
    private const val MARGIN_R = 42f
    private const val MARGIN_T = 56f
    private const val MARGIN_B = 54f
    private const val CONTENT_W = PAGE_WIDTH - MARGIN_L - MARGIN_R

    private val numFmt = DecimalFormat("#,##0.00", DecimalFormatSymbols(Locale("id", "ID")))
    private val coordFmt = DecimalFormat("0.0#", DecimalFormatSymbols(Locale.US))
    private val dateFmt = SimpleDateFormat("dd MMMM yyyy, HH:mm 'WIB'", Locale("id", "ID"))

    fun generateReport(
        context: Context,
        project: CraftProject,
        result: SimulationResult,
        profile: UserProfile,
        reportType: ReportType
    ): SavedReport {
        val now = System.currentTimeMillis()
        val reportCode = "CRAFT-${reportType.code}-${SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(now))}"
        val reportsDir = File(context.filesDir, "reports").apply { mkdirs() }
        val outFile = File(reportsDir, "$reportCode.pdf")

        val doc = PdfDocument()
        val writer = A4PageWriter(
            doc = doc,
            projectName = project.name,
            reportCode = reportCode
        )

        writer.drawCoverBlock(
            reportType = reportType,
            project = project,
            profile = profile,
            reportCode = reportCode,
            timestamp = now
        )

        writer.drawSectionHeader("1. Ringkasan Eksekutif & Parameter Optimasi")
        writer.drawKeyValueRow("Metode Optimasi", result.method.displayName)
        writer.drawKeyValueRow("Mode Pertukaran", result.exchangeMode.displayName)
        writer.drawKeyValueRow(
            "Strategi Pencarian",
            if (result.startsRequested == 1) {
                "Single-start"
            } else {
                "Multi-start acak terseed"
            } + "; seed ${result.seed}; start selesai " +
                "${result.startsCompleted}/${result.startsRequested}; " +
                "start terbaik ${result.bestStartNumber}"
        )
        if (result.bandWidthCells != null) {
            writer.drawKeyValueRow("Lebar Band Sequential", "${result.bandWidthCells} sel")
        }
        if (result.finalSequence.isNotEmpty()) {
            writer.drawKeyValueRow(
                "Urutan Akhir",
                result.finalSequence.joinToString(" → ")
            )
        }
        writer.drawKeyValueRow(
            "Status Hasil",
            if (result.isCancelled) "Dibatalkan — hasil sementara" else "Selesai — optimum lokal"
        )
        writer.drawKeyValueRow("Alasan Berhenti", result.stopReason ?: "-")
        writer.drawKeyValueRow("Satuan Jarak", project.distanceUnit)
        writer.drawKeyValueRow("Satuan Flow", project.flowUnit)
        writer.drawKeyValueRow("Satuan Cost", "${project.costUnit} (per satuan flow per satuan jarak)")
        writer.drawKeyValueRow(
            "Kebijakan Bentuk",
            "Kontinu wajib; aspek rasio maks. " +
                (project.shapePolicy.maxBoundingAspectRatio?.let { "${coordFmt.format(it)}:1" } ?: "nonaktif")
        )
        writer.drawKeyValueRow(
            "Dummy / Terblokir",
            "${CraftEngine.countOf(result.initialGrid, CraftEngine.DUMMY)} sel dummy; " +
                "${CraftEngine.countOf(result.initialGrid, CraftEngine.BLOCKED)} sel terblokir"
        )
        writer.drawKeyValueRow("Ukuran Grid & Sel", "${project.rows} Baris × ${project.cols} Kolom (sel ${coordFmt.format(project.cellWidth)} × ${coordFmt.format(project.cellHeight)} ${project.distanceUnit})")
        writer.drawKeyValueRow("Jumlah Departemen", "${project.departments.size} Departemen")
        writer.drawKeyValueRow(
            "Biaya Awal Antar-Departemen",
            numFmt.format(result.initialDepartmentCost)
        )
        writer.drawKeyValueRow(
            "Biaya Awal Titik Tetap",
            numFmt.format(result.initialFixedPointCost)
        )
        writer.drawKeyValueRow("Total Biaya Awal", numFmt.format(result.initialCost))
        writer.drawKeyValueRow(
            "Biaya Akhir Antar-Departemen",
            numFmt.format(result.finalDepartmentCost)
        )
        writer.drawKeyValueRow(
            "Biaya Akhir Titik Tetap",
            numFmt.format(result.finalFixedPointCost)
        )
        writer.drawKeyValueRow("Total Biaya Akhir", numFmt.format(result.finalCost))
        writer.drawKeyValueRow(
            "Penghematan Biaya",
            "${numFmt.format(result.absoluteSavings)} (${numFmt.format(result.percentageSavings)}%) dalam ${result.iterationCount} iterasi"
        )
        result.warnings.forEach { warning ->
            writer.drawParagraph("Peringatan: $warning")
        }
        writer.advanceY(10f)

        writer.drawSectionHeader("2. Perbandingan Visual Tata Letak Awal vs Tata Letak Akhir")
        writer.drawDualGridDiagram(
            project = project,
            initialGrid = result.initialGrid,
            finalGrid = result.finalGrid,
            initialCost = result.initialCost,
            finalCost = result.finalCost,
            finalLabel = if (result.isCancelled) "Tata Letak Sementara" else "Tata Letak Akhir (Optimum Lokal)",
            fixedPoints = result.fixedPoints
        )
        writer.drawParagraph("Legenda grid: kode = departemen, · = dummy (0) yang dapat dipertukarkan, × = sel terblokir (-1) yang tetap, ◆ = titik tetap eksternal.")
        if (result.fixedPoints.isNotEmpty()) {
            writer.drawSectionHeader("Titik Tetap Eksternal")
            writer.drawFixedPointTable(project, result)
        }
        if (result.alternatives.isNotEmpty()) {
            writer.drawSectionHeader("Alternatif Terbaik Unik")
            writer.drawAlternativeTable(result)
        }

        if (reportType == ReportType.QUICK) {
            writer.drawSectionHeader("3. Ringkasan Pertukaran & Kesimpulan")
            writer.drawSummaryCostTable(result.snapshots)
            writer.advanceY(6f)
            val conclusion = when {
                result.isCancelled ->
                    "Simulasi dibatalkan setelah ${result.iterationCount} iterasi. Tata letak yang ditampilkan adalah hasil sementara dan tidak dinyatakan sebagai optimum lokal maupun optimum global."
                result.absoluteSavings > 0.0 ->
                    "Berdasarkan ${result.method.displayName} sebanyak ${result.iterationCount} iterasi pada start terbaik, diperoleh optimum lokal/terbaik yang ditemukan, menurunkan total biaya sebesar ${numFmt.format(result.absoluteSavings)} (${numFmt.format(result.percentageSavings)}%). Hasil ini bukan jaminan optimum global."
                else ->
                    "Tata letak awal sudah berada pada optimum lokal karena tidak ditemukan pertukaran sah yang menurunkan total biaya."
            }
            writer.drawParagraph(conclusion)
        } else {
            writer.drawSectionHeader("3. Data Departemen")
            writer.drawDepartmentTable(project, result)

            writer.drawSectionHeader("4. Matriks Flow (${project.flowUnit})")
            writer.drawSquareMatrix(
                project = project,
                matrix = result.flowMatrix,
                includeTotals = false
            )

            writer.drawSectionHeader("5. Matriks Cost (${project.costUnit})")
            writer.drawSquareMatrix(
                project = project,
                matrix = result.unitCostMatrix,
                includeTotals = false
            )

            writer.drawSectionHeader("6. Dokumentasi Perhitungan")
            writer.drawParagraph("Titik pusat departemen dihitung dari rata-rata koordinat pusat seluruh sel yang ditempati departemen tersebut. Jarak antar departemen menggunakan jarak rectilinear (Manhattan).")
            writer.drawParagraph("Jarak(i,j) = |xᵢ − xⱼ| + |yᵢ − yⱼ|")
            writer.drawParagraph("Biaya(i,j) = Flow(i,j) × Cost(i,j) × Jarak(i,j)")
            writer.drawParagraph("Total biaya = biaya antar-departemen + biaya titik tetap eksternal dua arah. Setiap komponen adalah flow × cost × jarak rectilinear.")
            writer.drawParagraph(
                if (result.method.name == "SEQUENTIAL") {
                    "Sequential membangun layout serpentine dari urutan departemen pada band selebar ${result.bandWidthCells ?: "-"} sel, lalu mengevaluasi 2-change" +
                        if (result.exchangeMode.name == "TWO_AND_THREE_WAY") {
                            " dan 3-change terbatas"
                        } else {
                            ""
                        } +
                        ". Departemen fixed mempertahankan indeks urutan dan lokasi tergambar; sel terblokir tidak dipakai. Konstruksi yang terfragmentasi atau melanggar aspek rasio ditolak dengan alasan."
                } else {
                    "CRAFT Tradisional mengevaluasi pertukaran 2-way" +
                        if (result.exchangeMode.name == "TWO_AND_THREE_WAY") {
                            " dan kandidat 3-way terbatas"
                        } else {
                            ""
                        } +
                        ". Pasangan 2-way hanya movable (termasuk dummy 0) yang luasnya sama atau berbatasan sisi. Departemen fixed dan sel terblokir (-1) tidak berubah. Kandidat yang memfragmentasi departemen nyata atau melanggar batas aspek rasio ditolak; dummy boleh terfragmentasi."
                }
            )
            writer.drawParagraph("Cost adalah biaya per satuan flow per satuan jarak, sehingga total biaya mengikuti periode pada satuan flow. Seed ${result.seed}; start selesai ${result.startsCompleted}/${result.startsRequested}; start terbaik ${result.bestStartNumber}. Hasil adalah optimum lokal/terbaik yang ditemukan, bukan optimum global dan bukan pengganti evaluasi ARC, keselamatan, sanitasi, jalur aisle operasional, atau kelayakan operasional.")

            result.snapshots.forEachIndexed { idx, snap ->
                val secNum = 7 + idx
                writer.drawSectionHeader("$secNum. ${snap.title} — Total Biaya = ${numFmt.format(snap.totalCost)}")

                if (snap.sequence.isNotEmpty()) {
                    writer.drawParagraph(
                        "Urutan: ${snap.sequence.joinToString(" → ")}"
                    )
                }
                writer.drawParagraph(
                    "Rincian biaya: antar-departemen ${numFmt.format(snap.departmentCost)} + " +
                        "titik tetap ${numFmt.format(snap.fixedPointCost)} = " +
                        numFmt.format(snap.totalCost)
                )
                if (snap.evaluations.isNotEmpty()) {
                    writer.drawEvaluationTable(snap.evaluations)
                }

                if (snap.stopReason != null) {
                    writer.drawParagraph(snap.stopReason, bold = true)
                } else {
                    if (snap.iterationNumber > 0) {
                        writer.drawParagraph(
                            "Terpilih: ${snap.swapDescription} -> total biaya = ${numFmt.format(snap.totalCost)}",
                            bold = true
                        )
                    }
                    writer.drawSingleGridAndCentroids(project, snap)
                    writer.drawParagraph("Matriks Jarak (Rectilinear antar Centroid):", bold = true)
                    writer.drawSquareMatrix(project, snap.distanceMatrix, includeTotals = false)
                    writer.drawParagraph("Matriks Total Biaya = Flow × Biaya × Jarak:", bold = true)
                    writer.drawSquareMatrix(project, snap.totalCostMatrix, includeTotals = true)
                }
            }

            val finalSec = 7 + result.snapshots.size
            writer.drawSectionHeader("$finalSec. Ringkasan Total Biaya & Kesimpulan Akhir")
            writer.drawSummaryCostTable(result.snapshots)
            writer.advanceY(6f)
            val conclusion = when {
                result.isCancelled ->
                    "Simulasi dibatalkan setelah ${result.iterationCount} iterasi. Hasil sementara berbiaya ${numFmt.format(result.finalCost)} dan tidak dinyatakan selesai, optimum lokal, atau optimum global."
                result.absoluteSavings > 0.0 ->
                    "${result.method.displayName} selesai dalam ${result.iterationCount} iterasi pada start terbaik ${result.bestStartNumber} sebagai optimum lokal/terbaik yang ditemukan. Total biaya berkurang dari ${numFmt.format(result.initialCost)} menjadi ${numFmt.format(result.finalCost)} (${numFmt.format(result.percentageSavings)}%)."
                else ->
                    "Evaluasi selesai; tata letak awal sudah optimum lokal dengan total biaya ${numFmt.format(result.initialCost)}."
            }
            writer.drawParagraph(conclusion)
        }

        writer.finishDocument()
        FileOutputStream(outFile).use { fos ->
            doc.writeTo(fos)
        }
        doc.close()

        return SavedReport(
            reportCode = reportCode,
            simulationId = result.id,
            projectId = project.id,
            projectName = project.name,
            reportType = reportType,
            filePath = outFile.absolutePath,
            authorName = profile.fullName,
            authorInstitution = profile.institution,
            authorNim = profile.nim,
            initialCost = result.initialCost,
            finalCost = result.finalCost,
            percentageSavings = result.percentageSavings,
            createdAt = now
        )
    }

    private class A4PageWriter(
        private val doc: PdfDocument,
        private val projectName: String,
        private val reportCode: String
    ) {
        private var pageNumber = 0
        private var currentPage: PdfDocument.Page? = null
        private var canvas: Canvas? = null
        private var y = MARGIN_T

        private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        private val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val smallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8f
        }
        private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 0.8f
            style = Paint.Style.STROKE
        }
        private val fillHeaderPaint = Paint().apply {
            color = Color.parseColor("#F1F5F9")
            style = Paint.Style.FILL
        }

        init {
            startNewPage()
        }

        private fun startNewPage() {
            currentPage?.let { doc.finishPage(it) }
            pageNumber++
            val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            val page = doc.startPage(info)
            currentPage = page
            canvas = page.canvas

            // Logo aplikasi lama (4 blok) di atas setiap halaman.
            drawCraftLogo(MARGIN_L, 12f, 20f)
            val leftHeader = "CRAFT — Computerized Relative Allocation of Facilities Technique"
            val headerTextX = MARGIN_L + 28f
            val leftHeaderWidth = 28f + smallPaint.measureText(leftHeader)
            canvas?.drawText(leftHeader, headerTextX, 28f, smallPaint)
            // Reserve the left title plus a gap; ellipsize the project name to
            // the measured space that remains instead of truncating by count.
            val rightHeaderWidth = (CONTENT_W - leftHeaderWidth - 18f).coerceAtLeast(60f)
            val rightHeader = PdfTextLayout.ellipsize(projectName, rightHeaderWidth) {
                smallPaint.measureText(it)
            }
            val rw = smallPaint.measureText(rightHeader)
            canvas?.drawText(rightHeader, PAGE_WIDTH - MARGIN_R - rw, 28f, smallPaint)
            canvas?.drawLine(MARGIN_L, 35f, PAGE_WIDTH - MARGIN_R, 35f, linePaint)

            val footerY = PAGE_HEIGHT - 24f
            canvas?.drawLine(MARGIN_L, footerY - 12f, PAGE_WIDTH - MARGIN_R, footerY - 12f, linePaint)
            val pageLabel = "Hal. $pageNumber | $reportCode"
            val pw = smallPaint.measureText(pageLabel)
            val footerLeftWidth = (CONTENT_W - pw - 18f).coerceAtLeast(60f)
            val footerLeft = PdfTextLayout.ellipsize(
                "Licensed by Muhammad Amin",
                footerLeftWidth
            ) { smallPaint.measureText(it) }
            canvas?.drawText(footerLeft, MARGIN_L, footerY, smallPaint)
            canvas?.drawText(pageLabel, PAGE_WIDTH - MARGIN_R - pw, footerY, smallPaint)

            y = MARGIN_T
        }

        private fun drawCraftLogo(x: Float, y: Float, size: Float) {
            val gap = size * 0.07f
            val half = (size - gap) / 2f
            val radius = size * 0.11f
            val colours = listOf("#2563EB", "#14B8A6", "#EA580C", "#38BDF8")
            val positions = listOf(
                x to y,
                (x + half + gap) to y,
                x to (y + half + gap),
                (x + half + gap) to (y + half + gap)
            )
            positions.forEachIndexed { index, (left, top) ->
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor(colours[index])
                    style = Paint.Style.FILL
                }
                canvas?.drawRoundRect(
                    RectF(left, top, left + half, top + half),
                    radius, radius, paint
                )
            }
        }

        private fun ensureSpace(neededHeight: Float) {
            if (y + neededHeight > PAGE_HEIGHT - MARGIN_B) {
                startNewPage()
            }
        }

        private fun wrap(text: String, maxWidth: Float, paint: Paint): List<String> =
            PdfTextLayout.wrapText(text, maxWidth) { paint.measureText(it) }

        private fun ellipsize(text: String, maxWidth: Float, paint: Paint): String =
            PdfTextLayout.ellipsize(text, maxWidth) { paint.measureText(it) }

        /** Returns a copy of [base] scaled down only as far as needed to fit. */
        private fun fittedPaint(
            base: Paint,
            texts: Collection<String>,
            maxWidth: Float,
            minTextSize: Float = 4.5f
        ): Paint {
            val widest = texts.maxOfOrNull { base.measureText(it) } ?: 0f
            if (widest <= maxWidth || widest == 0f) return Paint(base)
            return Paint(base).apply {
                textSize = (base.textSize * maxWidth / widest).coerceAtLeast(minTextSize)
            }
        }

        fun advanceY(delta: Float) {
            y += delta
        }

        fun drawCoverBlock(
            reportType: ReportType,
            project: CraftProject,
            profile: UserProfile,
            reportCode: String,
            timestamp: Long
        ) {
            val innerW = CONTENT_W - 28f
            val blocks = listOf(
                wrap("LAPORAN OPTIMASI TATA LETAK FASILITAS (CRAFT)", innerW, titlePaint) to titlePaint,
                wrap(reportType.displayName, innerW, sectionPaint) to sectionPaint,
                wrap("Proyek: ${project.name}", innerW, boldPaint) to boldPaint,
                wrap("Nama Mahasiswa / Peneliti : ${profile.fullName}", innerW, bodyPaint) to bodyPaint,
                wrap("Institusi / Universitas : ${profile.institution}", innerW, bodyPaint) to bodyPaint,
                wrap("NIM / Nomor Induk : ${profile.nim}", innerW, bodyPaint) to bodyPaint,
                wrap(
                    "Waktu & ID Dokumen : ${dateFmt.format(Date(timestamp))} ($reportCode)",
                    innerW,
                    smallPaint
                ) to smallPaint
            )
            val lineHeights = listOf(19f, 16f, 15f, 14f, 14f, 14f, 13f)
            val boxH = 18f + blocks.indices.sumOf {
                (blocks[it].first.size * lineHeights[it]).toDouble()
            }.toFloat() + 8f
            if (boxH > PAGE_HEIGHT - MARGIN_T - MARGIN_B) {
                // Extremely long identity/project fields: omit the fixed box
                // and let the wrapped lines flow across pages.
                blocks.forEachIndexed { index, (lines, paint) ->
                    lines.forEach { line ->
                        ensureSpace(lineHeights[index])
                        canvas?.drawText(line, MARGIN_L, y + 12f, paint)
                        y += lineHeights[index]
                    }
                }
                y += 14f
                return
            }
            ensureSpace(boxH)
            val rect = RectF(MARGIN_L, y, PAGE_WIDTH - MARGIN_R, y + boxH)
            canvas?.drawRoundRect(rect, 8f, 8f, fillHeaderPaint)
            canvas?.drawRoundRect(rect, 8f, 8f, linePaint)
            var cy = y + 20f
            blocks.forEachIndexed { index, (lines, paint) ->
                lines.forEach { line ->
                    canvas?.drawText(line, MARGIN_L + 14f, cy, paint)
                    cy += lineHeights[index]
                }
            }
            y += boxH + 14f
        }

        fun drawSectionHeader(title: String) {
            val lines = wrap(title, CONTENT_W, sectionPaint)
            val height = lines.size * 15f + 11f
            ensureSpace(height)
            var cy = y + 12f
            lines.forEach { line ->
                canvas?.drawText(line, MARGIN_L, cy, sectionPaint)
                cy += 15f
            }
            canvas?.drawLine(MARGIN_L, cy - 11f, PAGE_WIDTH - MARGIN_R, cy - 11f, linePaint)
            y += height
        }

        fun drawKeyValueRow(label: String, value: String) {
            val labelW = 155f
            val valueX = MARGIN_L + 165f
            val valueW = PAGE_WIDTH - MARGIN_R - valueX
            val labelLines = wrap(label, labelW, bodyPaint)
            val valueLines = wrap(": $value", valueW, boldPaint)
            val lineCount = maxOf(labelLines.size, valueLines.size)
            for (i in 0 until lineCount) {
                ensureSpace(15f)
                labelLines.getOrNull(i)?.let {
                    canvas?.drawText(it, MARGIN_L, y + 10f, bodyPaint)
                }
                valueLines.getOrNull(i)?.let {
                    canvas?.drawText(it, valueX, y + 10f, boldPaint)
                }
                y += 15f
            }
        }

        fun drawParagraph(text: String, bold: Boolean = false) {
            val p = if (bold) boldPaint else bodyPaint
            wrap(text, CONTENT_W, p).forEach { line ->
                ensureSpace(15f)
                canvas?.drawText(line, MARGIN_L, y + 10f, p)
                y += 14f
            }
            y += 1f
        }

        fun drawDepartmentTable(project: CraftProject, result: SimulationResult) {
            val colWidths = floatArrayOf(38f, 122f, 54f, 76f, 142f, 79f)
            val headers = arrayOf(
                "Kode",
                "Nama Departemen",
                "Luas Sel",
                "Luas Fisik",
                "Bounding Box Awal -> Akhir",
                "Status"
            )
            val rows = project.departments.mapIndexed { index, d ->
                val initial = CraftEngine.entityGeometry(
                    result.initialGrid, index + 1, project.cellWidth, project.cellHeight
                )
                val final = CraftEngine.entityGeometry(
                    result.finalGrid, index + 1, project.cellWidth, project.cellHeight
                )
                fun bbox(g: com.muhammadamin.craft.model.EntityGeometry?): String =
                    if (g == null) "-" else
                        "${coordFmt.format(g.boundingWidth)}×${coordFmt.format(g.boundingHeight)}"
                arrayOf(
                    d.code,
                    d.name,
                    "${d.areaCells} grid",
                    "${coordFmt.format(initial?.physicalArea ?: 0.0)} ${project.distanceUnit}²",
                    "${bbox(initial)} -> ${bbox(final)} ${project.distanceUnit}",
                    if (d.isFixed) "Tetap" else "Dapat berpindah"
                )
            }
            drawWrappedTable(headers, rows, colWidths, rightAlignCols = setOf(2, 3))
            y += 10f
        }

        /**
         * Draws a table whose cells wrap and whose row height follows the
         * tallest cell. A row taller than the remaining page is split into
         * bordered chunks, repeating the header on each new page.
         */
        private fun drawWrappedTable(
            headers: Array<String>,
            rows: List<Array<String>>,
            colWidths: FloatArray,
            rightAlignCols: Set<Int> = emptySet(),
            centerAlignCols: Set<Int> = emptySet(),
            boldRows: Set<Int> = emptySet()
        ) {
            require(headers.size == colWidths.size)
            val lineHeight = 12f
            val verticalPadding = 7f
            val horizontalPadding = 4f

            fun wrappedCells(cells: Array<String>, paint: Paint): List<List<String>> =
                cells.mapIndexed { index, text ->
                    wrap(text, colWidths[index] - horizontalPadding * 2f, paint)
                }

            fun drawChunk(
                wrapped: List<List<String>>,
                offset: Int,
                lineCount: Int,
                paint: Paint,
                isHeader: Boolean
            ) {
                val rowH = maxOf(17f, lineCount * lineHeight + verticalPadding)
                var cx = MARGIN_L
                wrapped.forEachIndexed { index, lines ->
                    val w = colWidths[index]
                    val rect = RectF(cx, y, cx + w, y + rowH)
                    if (isHeader) canvas?.drawRect(rect, fillHeaderPaint)
                    canvas?.drawRect(rect, linePaint)
                    var ty = y + 12f
                    lines.drop(offset).take(lineCount).forEach { line ->
                        val tx = when {
                            index in rightAlignCols ->
                                cx + w - horizontalPadding - paint.measureText(line)
                            index in centerAlignCols ->
                                cx + (w - paint.measureText(line)) / 2f
                            else -> cx + horizontalPadding
                        }
                        canvas?.drawText(line, tx, ty, paint)
                        ty += lineHeight
                    }
                    cx += w
                }
                y += rowH
            }

            fun drawHeader() {
                val wrapped = wrappedCells(headers, boldPaint)
                val lineCount = wrapped.maxOf { it.size }
                ensureSpace(maxOf(17f, lineCount * lineHeight + verticalPadding))
                drawChunk(wrapped, 0, lineCount, boldPaint, isHeader = true)
            }

            drawHeader()
            rows.forEachIndexed { rowIndex, row ->
                val paint = if (rowIndex in boldRows) boldPaint else bodyPaint
                val wrapped = wrappedCells(row, paint)
                val totalLines = wrapped.maxOf { it.size }
                var offset = 0
                while (offset < totalLines) {
                    val availableHeight = PAGE_HEIGHT - MARGIN_B - y
                    val linesThatFit = ((availableHeight - verticalPadding) / lineHeight)
                        .toInt()
                    if (linesThatFit < 1) {
                        startNewPage()
                        drawHeader()
                        continue
                    }
                    val chunkLines = minOf(totalLines - offset, linesThatFit)
                    drawChunk(wrapped, offset, chunkLines, paint, isHeader = false)
                    offset += chunkLines
                    if (offset < totalLines) {
                        startNewPage()
                        drawHeader()
                    }
                }
            }
        }

        fun drawSquareMatrix(
            project: CraftProject,
            matrix: List<List<Double>>,
            includeTotals: Boolean
        ) {
            val n = project.departments.size
            if (n == 0) return
            val rowH = 17f

            // Precompute totals once; column blocks below still show the true
            // whole-row total and grand total, not block subtotals.
            val rowTotals = DoubleArray(n)
            val colTotals = DoubleArray(n)
            for (i in 0 until n) {
                for (j in 0 until n) {
                    if (i == j) continue
                    val v = matrix.getOrNull(i)?.getOrNull(j) ?: 0.0
                    rowTotals[i] += v
                    colTotals[j] += v
                }
            }
            val grandTotal = rowTotals.sum()

            // Split wide matrices into column blocks rather than shrinking
            // every number until it is unreadable or letting it overflow.
            // Seven department columns plus row label/total keeps each cell
            // wide enough for ordinary formatted values.
            val maxDeptColsPerBlock = 7
            val blocks = (0 until n step maxDeptColsPerBlock).map { start ->
                start until minOf(n, start + maxDeptColsPerBlock)
            }

            blocks.forEachIndexed { blockIndex, columns ->
                val columnList = columns.toList()
                val totalCols = columnList.size + 1 + if (includeTotals) 1 else 0
                val colW = minOf(64f, CONTENT_W / totalCols)
                val tableW = colW * totalCols

                if (blocks.size > 1) {
                    val first = project.departments[columnList.first()].code
                    val last = project.departments[columnList.last()].code
                    drawParagraph(
                        "Kolom $first–$last (bagian ${blockIndex + 1} dari ${blocks.size}):",
                        bold = true
                    )
                }

                // Scale the numeric font to the widest value/header actually
                // shown in this block, so exact values stay inside their cells.
                val shownTexts = mutableListOf("Dari/Ke", "Total")
                columnList.forEach { j -> shownTexts += project.departments[j].code }
                for (i in 0 until n) {
                    shownTexts += project.departments[i].code
                    columnList.forEach { j ->
                        if (i != j) {
                            shownTexts += numFmt.format(
                                matrix.getOrNull(i)?.getOrNull(j) ?: 0.0
                            )
                        }
                    }
                    if (includeTotals) shownTexts += numFmt.format(rowTotals[i])
                }
                if (includeTotals) {
                    columnList.forEach { j -> shownTexts += numFmt.format(colTotals[j]) }
                    shownTexts += numFmt.format(grandTotal)
                }
                val cellPaint = fittedPaint(bodyPaint, shownTexts, colW - 6f)
                val cellBoldPaint = fittedPaint(boldPaint, shownTexts, colW - 6f)

                fun drawCell(
                    x: Float,
                    text: String,
                    paint: Paint,
                    header: Boolean = false,
                    alignRight: Boolean = false,
                    highlight: Boolean = false
                ) {
                    val rect = RectF(x, y, x + colW, y + rowH)
                    when {
                        highlight -> canvas?.drawRect(
                            rect,
                            Paint().apply { color = Color.parseColor("#FFF2CC") }
                        )
                        header -> canvas?.drawRect(rect, fillHeaderPaint)
                    }
                    canvas?.drawRect(rect, linePaint)
                    val fitted = ellipsize(text, colW - 6f, paint)
                    val tx = if (alignRight) {
                        x + colW - 3f - paint.measureText(fitted)
                    } else {
                        x + (colW - paint.measureText(fitted)) / 2f
                    }
                    canvas?.drawText(fitted, tx, y + 12f, paint)
                }

                fun drawHeader() {
                    var cx = MARGIN_L
                    drawCell(cx, "Dari/Ke", cellBoldPaint, header = true)
                    cx += colW
                    columnList.forEach { j ->
                        drawCell(
                            cx,
                            project.departments[j].code,
                            cellBoldPaint,
                            header = true
                        )
                        cx += colW
                    }
                    if (includeTotals) {
                        drawCell(cx, "Total", cellBoldPaint, header = true)
                    }
                    y += rowH
                }

                ensureSpace(rowH * 2)
                drawHeader()

                for (i in 0 until n) {
                    if (y + rowH > PAGE_HEIGHT - MARGIN_B) {
                        startNewPage()
                        drawHeader()
                    }
                    var cx = MARGIN_L
                    drawCell(
                        cx,
                        project.departments[i].code,
                        cellBoldPaint,
                        header = true
                    )
                    cx += colW
                    columnList.forEach { j ->
                        if (i == j) {
                            drawCell(cx, "-", cellPaint)
                        } else {
                            drawCell(
                                cx,
                                numFmt.format(matrix.getOrNull(i)?.getOrNull(j) ?: 0.0),
                                cellPaint,
                                alignRight = true
                            )
                        }
                        cx += colW
                    }
                    if (includeTotals) {
                        drawCell(
                            cx,
                            numFmt.format(rowTotals[i]),
                            cellBoldPaint,
                            alignRight = true
                        )
                    }
                    y += rowH
                }

                if (includeTotals) {
                    if (y + rowH > PAGE_HEIGHT - MARGIN_B) {
                        startNewPage()
                        drawHeader()
                    }
                    var cx = MARGIN_L
                    drawCell(cx, "Total", cellBoldPaint, header = true)
                    cx += colW
                    columnList.forEach { j ->
                        drawCell(
                            cx,
                            numFmt.format(colTotals[j]),
                            cellBoldPaint,
                            alignRight = true
                        )
                        cx += colW
                    }
                    val isLastBlock = blockIndex == blocks.lastIndex
                    drawCell(
                        cx,
                        if (isLastBlock) numFmt.format(grandTotal) else "—",
                        cellBoldPaint,
                        alignRight = isLastBlock,
                        highlight = isLastBlock
                    )
                    y += rowH
                }
                // tableW is intentionally <= CONTENT_W; keep the assertion in
                // code form for future column-count changes.
                check(tableW <= CONTENT_W + 0.01f)
                y += if (blockIndex == blocks.lastIndex) 10f else 6f
            }
        }

        fun drawEvaluationTable(evals: List<PairEvaluation>) {
            // Give Status the space formerly wasted by an over-wide cost
            // column; the generic table wraps it and grows the row.
            val colWidths = floatArrayOf(78f, 323f, 110f)
            val headers = arrayOf("Pertukaran", "Status Evaluasi", "Total Biaya")
            val rows = evals.map { ev ->
                arrayOf(
                    ev.candidateLabel ?: "${ev.deptICode} - ${ev.deptJCode}",
                    (if (ev.isSelected) "${ev.status} [TERPILIH]" else ev.status) +
                        (ev.variant?.let { " [$it]" } ?: ""),
                    ev.totalCost?.let { numFmt.format(it) } ?: "-"
                )
            }
            val selectedRows = evals.indices.filter { evals[it].isSelected }.toSet()
            drawWrappedTable(
                headers,
                rows,
                colWidths,
                rightAlignCols = setOf(2),
                boldRows = selectedRows
            )
            y += 8f
        }

        fun drawFixedPointTable(project: CraftProject, result: SimulationResult) {
            val colWidths = floatArrayOf(110f, 105f, 148f, 148f)
            val headers = arrayOf(
                "Nama",
                "Koordinat X; Y",
                "Titik → Departemen (flow; cost)",
                "Departemen → Titik (flow; cost)"
            )
            fun valuesText(
                flows: List<Double>,
                costs: List<Double>
            ): String = project.departments.mapIndexed { index, department ->
                "${department.code}: ${numFmt.format(flows.getOrNull(index) ?: 0.0)}; " +
                    numFmt.format(costs.getOrNull(index) ?: 0.0)
            }.joinToString(" | ")
            val rows = result.fixedPoints.map { point ->
                arrayOf(
                    point.name,
                    "${numFmt.format(point.x)}; ${numFmt.format(point.y)} " +
                        project.distanceUnit,
                    valuesText(point.flowToDepartments, point.costToDepartments),
                    valuesText(point.flowFromDepartments, point.costFromDepartments)
                )
            }
            drawWrappedTable(headers, rows, colWidths)
            y += 10f
        }

        fun drawAlternativeTable(result: SimulationResult) {
            val colWidths = floatArrayOf(42f, 48f, 96f, 96f, 96f, 133f)
            val headers = arrayOf(
                "Rank",
                "Start",
                "Total",
                "Antar-Dept",
                "Titik Tetap",
                "Urutan / Status"
            )
            val rows = result.alternatives.map { alternative ->
                arrayOf(
                    alternative.rank.toString(),
                    alternative.startNumber.toString(),
                    numFmt.format(alternative.totalCost),
                    numFmt.format(alternative.departmentCost),
                    numFmt.format(alternative.fixedPointCost),
                    listOf(
                        alternative.sequence.joinToString(" → "),
                        if (alternative.isCancelled) {
                            "Sementara/dibatalkan"
                        } else {
                            alternative.stopReason ?: "Selesai"
                        }
                    ).filter { it.isNotBlank() }.joinToString(" — ")
                )
            }
            drawWrappedTable(
                headers,
                rows,
                colWidths,
                rightAlignCols = setOf(2, 3, 4),
                centerAlignCols = setOf(0, 1),
                boldRows = setOf(0)
            )
            y += 10f
        }


        fun drawDualGridDiagram(
            project: CraftProject,
            initialGrid: List<List<Int>>,
            finalGrid: List<List<Int>>,
            initialCost: Double,
            finalCost: Double,
            finalLabel: String,
            fixedPoints: List<com.muhammadamin.craft.model.FixedPoint> = emptyList()
        ) {
            val halfW = CONTENT_W / 2f - 8f
            // No minimum cell size that could push a wide/tall grid outside
            // its half of the page; scale down for large grids instead.
            val cellSize = minOf(
                24f,
                halfW / project.cols.coerceAtLeast(1),
                300f / project.rows.coerceAtLeast(1)
            )
            val gridH = cellSize * project.rows
            val leftLabel = wrap(
                "Tata Letak Awal (${numFmt.format(initialCost)})",
                halfW,
                boldPaint
            )
            val rightLabel = wrap(
                "$finalLabel (${numFmt.format(finalCost)})",
                halfW,
                boldPaint
            )
            val labelH = maxOf(leftLabel.size, rightLabel.size) * 14f + 4f
            ensureSpace(labelH + gridH + 6f)

            var cy = y + 11f
            leftLabel.forEach { line ->
                canvas?.drawText(line, MARGIN_L, cy, boldPaint)
                cy += 14f
            }
            val rightX = MARGIN_L + CONTENT_W / 2f + 8f
            cy = y + 11f
            rightLabel.forEach { line ->
                canvas?.drawText(line, rightX, cy, boldPaint)
                cy += 14f
            }
            drawGridBox(project, initialGrid, MARGIN_L, y + labelH, cellSize, fixedPoints)
            drawGridBox(project, finalGrid, rightX, y + labelH, cellSize, fixedPoints)
            y += labelH + gridH + 6f
        }

        fun drawSingleGridAndCentroids(project: CraftProject, snap: IterationSnapshot) {
            val centroidLines = snap.centroids.map { c ->
                "Centroid ${c.deptCode}: (${coordFmt.format(c.x)} ; " +
                    "${coordFmt.format(c.y)}) ${project.distanceUnit} — luas ${c.cellCount} grid"
            }
            val preferredCellSize = minOf(
                20f,
                300f / project.rows.coerceAtLeast(1)
            )
            val preferredGridW = preferredCellSize * project.cols
            val sideTextW = CONTENT_W - preferredGridW - 16f
            val widestCentroid = centroidLines.maxOfOrNull { bodyPaint.measureText(it) } ?: 0f

            if (sideTextW >= 170f && widestCentroid <= sideTextW) {
                // Compact grid: centroids can safely sit beside it.
                val gridH = preferredCellSize * project.rows
                val textH = centroidLines.size * 14f
                ensureSpace(maxOf(gridH, textH) + 8f)
                drawGridBox(
                    project, snap.grid, MARGIN_L, y, preferredCellSize,
                    project.fixedPoints
                )
                var cy = y + 11f
                centroidLines.forEach { line ->
                    canvas?.drawText(
                        line,
                        MARGIN_L + preferredGridW + 16f,
                        cy,
                        bodyPaint
                    )
                    cy += 14f
                }
                y += maxOf(gridH, textH) + 8f
            } else {
                // Wide grid or long centroid text: use the full page width for
                // the grid and put wrapped centroids underneath it.
                val cellSize = minOf(
                    20f,
                    CONTENT_W / project.cols.coerceAtLeast(1),
                    300f / project.rows.coerceAtLeast(1)
                )
                val gridH = cellSize * project.rows
                ensureSpace(gridH + 8f)
                drawGridBox(
                    project, snap.grid, MARGIN_L, y, cellSize, project.fixedPoints
                )
                y += gridH + 6f
                centroidLines.forEach { line ->
                    wrap(line, CONTENT_W, bodyPaint).forEach { wrappedLine ->
                        ensureSpace(14f)
                        canvas?.drawText(wrappedLine, MARGIN_L, y + 10f, bodyPaint)
                        y += 14f
                    }
                }
                y += 4f
            }
        }

        private fun drawGridBox(
            project: CraftProject,
            grid: List<List<Int>>,
            startX: Float,
            startY: Float,
            cellSize: Float,
            fixedPoints: List<com.muhammadamin.craft.model.FixedPoint> = emptyList()
        ) {
            val cellFill = Paint(Paint.ANTI_ALIAS_FLAG)
            val codePaint = Paint(boldPaint).apply {
                textSize = minOf(9.5f, cellSize * 0.48f).coerceAtLeast(3.5f)
            }
            val whiteCodePaint = Paint(codePaint).apply { color = Color.WHITE }
            fun drawCentered(text: String, rect: RectF, paint: Paint) {
                val fitted = ellipsize(text, (cellSize - 2f).coerceAtLeast(1f), paint)
                val tw = paint.measureText(fitted)
                canvas?.drawText(
                    fitted,
                    rect.centerX() - tw / 2f,
                    rect.centerY() + paint.textSize * 0.36f,
                    paint
                )
            }
            for (r in 0 until project.rows) {
                for (c in 0 until project.cols) {
                    val deptIdx = grid.getOrNull(r)?.getOrNull(c) ?: 0
                    val rect = RectF(
                        startX + c * cellSize,
                        startY + r * cellSize,
                        startX + (c + 1) * cellSize,
                        startY + (r + 1) * cellSize
                    )
                    when {
                        deptIdx in 1..project.departments.size -> {
                            val hex = CraftEngine.PASTEL_PALETTE_HEX[
                                (deptIdx - 1) % CraftEngine.PASTEL_PALETTE_HEX.size
                            ]
                            cellFill.color = hex.toInt()
                            canvas?.drawRect(rect, cellFill)
                            drawCentered(
                                project.departments[deptIdx - 1].code,
                                rect,
                                codePaint
                            )
                        }
                        deptIdx == CraftEngine.BLOCKED -> {
                            cellFill.color = Color.parseColor("#475569")
                            canvas?.drawRect(rect, cellFill)
                            drawCentered("×", rect, whiteCodePaint)
                        }
                        else -> {
                            cellFill.color = Color.parseColor("#F1F5F9")
                            canvas?.drawRect(rect, cellFill)
                            drawCentered("·", rect, codePaint)
                        }
                    }
                    canvas?.drawRect(rect, linePaint)
                }
            }
            val markerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#DC2626")
                style = Paint.Style.FILL
            }
            val markerTextPaint = Paint(boldPaint).apply {
                color = Color.WHITE
                textSize = 7f
            }
            fixedPoints.forEach { point ->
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
                if (colPosition in -1.0..(project.cols + 1.0) &&
                    rowFromBottom in -1.0..(project.rows + 1.0)
                ) {
                    val cx = startX + colPosition.coerceIn(0.0, project.cols.toDouble())
                        .toFloat() * cellSize
                    val cy = startY + (project.rows -
                        rowFromBottom.coerceIn(0.0, project.rows.toDouble()).toFloat()) *
                        cellSize
                    canvas?.drawCircle(cx, cy, 6f, markerPaint)
                    val label = "◆"
                    canvas?.drawText(
                        label,
                        cx - markerTextPaint.measureText(label) / 2f,
                        cy + 2.5f,
                        markerTextPaint
                    )
                }
            }
        }

        fun drawSummaryCostTable(snapshots: List<IterationSnapshot>) {
            // No unused spacer column: description gets the width, cost stays
            // right-aligned in a column sized for formatted totals.
            val colWidths = floatArrayOf(42f, 359f, 110f)
            val headers = arrayOf("No", "Awal / Pertukaran", "Total Biaya")
            val rows = snapshots.filter { it.stopReason == null }
                .mapIndexed { index, snap ->
                    arrayOf(
                        "${index + 1}",
                        snap.swapDescription,
                        numFmt.format(snap.totalCost)
                    )
                }
            drawWrappedTable(
                headers,
                rows,
                colWidths,
                rightAlignCols = setOf(2),
                centerAlignCols = setOf(0)
            )
            y += 8f
        }

        fun finishDocument() {
            currentPage?.let { doc.finishPage(it) }
        }
    }
}
