package com.muhammadamin.craft.pdf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfTextLayoutTest {
    // Deterministic fake font: every character is 5 units wide.
    private val measure: (String) -> Float = { it.length * 5f }

    @Test
    fun wrapText_wrapsLongEvaluationStatusWithoutLosingText() {
        val status =
            "Berdekatan; dipilih (penurunan biaya terbesar) [TERPILIH] " +
                "[utama: potong vertikal, sisi akhir dipertahankan]"

        val lines = PdfTextLayout.wrapText(status, maxWidth = 150f, measure = measure)

        assertTrue(lines.size > 1)
        assertTrue(lines.all { measure(it) <= 150f })
        assertEquals(status, lines.joinToString(" "))
        assertTrue(lines.last().endsWith("dipertahankan]"))
    }

    @Test
    fun wrapText_breaksSingleWordLongerThanCell() {
        val lines = PdfTextLayout.wrapText(
            "PertukaranDepartemenDenganNamaSangatPanjang",
            maxWidth = 50f,
            measure = measure
        )

        assertTrue(lines.size > 1)
        assertTrue(lines.all { measure(it) <= 50f })
        assertEquals(
            "PertukaranDepartemenDenganNamaSangatPanjang",
            lines.joinToString("")
        )
    }

    @Test
    fun ellipsize_longProjectNameFitsAndShowsEllipsis() {
        val projectName =
            "Perancangan Tata Letak Fasilitas Produksi dengan Nama Proyek Sangat Panjang"

        val result = PdfTextLayout.ellipsize(projectName, maxWidth = 120f, measure = measure)

        assertTrue(measure(result) <= 120f)
        assertTrue(result.endsWith("…"))
        assertTrue(projectName.startsWith(result.removeSuffix("…")))
    }

    @Test
    fun ellipsize_textThatAlreadyFitsIsUnchanged() {
        assertEquals(
            "Proyek A",
            PdfTextLayout.ellipsize("Proyek A", maxWidth = 120f, measure = measure)
        )
    }
}
