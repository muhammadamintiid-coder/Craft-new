package com.muhammadamin.craft.model

import com.muhammadamin.craft.data.ExampleCalculation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewProjectFactoryTest {

    @Test
    fun manualProjectStartsCompletelyEmpty() {
        val form = NewProjectFactory.parseForm(
            name = "Layout Produksi",
            description = "",
            rowsText = "5",
            colsText = "7",
            cellWidthText = "2,5",
            cellHeightText = "3"
        )

        assertTrue(form.errors.isValid)
        val project = NewProjectFactory.create(
            form = form,
            distanceUnit = "m",
            flowUnit = "perjalanan/hari",
            costUnit = "Rp/(perjalanan·m)",
            maxBoundingAspectRatio = 4.0
        )

        assertEquals(5, project.rows)
        assertEquals(7, project.cols)
        assertEquals(2.5, project.cellWidth, 0.0)
        assertEquals(3.0, project.cellHeight, 0.0)
        assertTrue(project.departments.isEmpty())
        assertTrue(project.flowMatrix.isEmpty())
        assertTrue(project.costMatrix.isEmpty())
        assertEquals(List(5) { List(7) { 0 } }, project.initialGrid)
    }

    @Test
    fun manualProjectFormRequiresEveryDimension() {
        val blank = NewProjectFactory.parseForm("", "", "", "", "", "")
        assertFalse(blank.errors.isValid)
        assertNotNull(blank.errors.name)
        assertNotNull(blank.errors.rows)
        assertNotNull(blank.errors.cols)
        assertNotNull(blank.errors.cellWidth)
        assertNotNull(blank.errors.cellHeight)

        val invalid = NewProjectFactory.parseForm(
            name = "Proyek",
            description = "",
            rowsText = "0",
            colsText = "31",
            cellWidthText = "abc",
            cellHeightText = "-1"
        )
        assertFalse(invalid.errors.isValid)
        assertNotNull(invalid.errors.rows)
        assertNotNull(invalid.errors.cols)
        assertNotNull(invalid.errors.cellWidth)
        assertNotNull(invalid.errors.cellHeight)
    }

    @Test
    fun exampleCalculationUsesNeutralUserFacingNames() {
        val example = ExampleCalculation.createProject()
        val visibleText = listOf(
            example.name,
            example.description
        ) + example.departments.flatMap { listOf(it.name, it.notes) }

        assertEquals("Contoh Perhitungan — 4 Departemen", example.name)
        assertTrue(visibleText.none { it.contains("Contoh Buku", ignoreCase = true) })
        assertTrue(visibleText.none { it.contains("Contoh 2", ignoreCase = true) })
        assertTrue(visibleText.none { it.contains("Hal. 241", ignoreCase = true) })
        assertTrue(visibleText.none { it.contains("template", ignoreCase = true) })
    }
}
