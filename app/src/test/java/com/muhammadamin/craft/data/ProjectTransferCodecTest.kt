package com.muhammadamin.craft.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ProjectTransferCodecTest {

    @Test
    fun exportImportRoundTripAssignsFreshIdsAndPreservesData() {
        val original = ExampleCalculation.createProject()
        val imported = ProjectTransferCodec.importProjects(
            ProjectTransferCodec.exportProject(original)
        ).single()

        assertNotEquals(original.id, imported.id)
        assertEquals(original.name, imported.name)
        assertEquals(original.rows, imported.rows)
        assertEquals(original.cols, imported.cols)
        assertEquals(original.departments.map { it.code }, imported.departments.map { it.code })
        assertEquals(original.flowMatrix, imported.flowMatrix)
        assertEquals(original.costMatrix, imported.costMatrix)
        assertEquals(original.initialGrid, imported.initialGrid)
        assertTrue(imported.departments.zip(original.departments).all { (a, b) -> a.id != b.id })
    }

    @Test
    fun backupRoundTripPreservesAllProjects() {
        val first = ExampleCalculation.createProject()
        val second = first.copy(name = "Proyek Kedua")
        val imported = ProjectTransferCodec.importProjects(
            ProjectTransferCodec.exportBackup(listOf(first, second))
        )
        assertEquals(listOf(first.name, second.name), imported.map { it.name })
    }

    @Test
    fun importRejectsUnknownFormat() {
        try {
            ProjectTransferCodec.importProjects("""{"format":"lain","version":1,"projects":[]}""")
            fail("Format tidak dikenal harus ditolak")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message.orEmpty().contains("tidak dikenali"))
        }
    }
}
