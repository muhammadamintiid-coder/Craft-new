package com.muhammadamin.craft.data

import com.muhammadamin.craft.model.CraftProject
import com.muhammadamin.craft.model.Department

/**
 * Optional example calculation offered explicitly by the UI.
 *
 * It is never seeded into a fresh database: the user chooses whether to load
 * it, create an empty project, or import an existing project.
 */
object ExampleCalculation {
    fun createProject(): CraftProject {
        val departments = listOf(
            Department(
                code = "A", name = "Departemen A", areaCells = 10,
                notes = "", colorIndex = 0
            ),
            Department(
                code = "B", name = "Departemen B", areaCells = 6,
                notes = "", colorIndex = 1
            ),
            Department(
                code = "C", name = "Departemen C", areaCells = 8,
                notes = "", colorIndex = 2
            ),
            Department(
                code = "D", name = "Departemen D", areaCells = 8,
                notes = "", colorIndex = 3
            )
        )
        return CraftProject(
            name = "Contoh Perhitungan — 4 Departemen",
            description = "Data contoh perhitungan CRAFT dengan 4 departemen pada grid 4×8.",
            rows = 4,
            cols = 8,
            cellWidth = 10.0,
            cellHeight = 10.0,
            maxIterations = 100,
            distanceUnit = "m",
            flowUnit = "perjalanan/hari",
            costUnit = "satuan biaya/(perjalanan·m)",
            departments = departments,
            flowMatrix = listOf(
                listOf(0.0, 2.0, 4.0, 4.0),
                listOf(1.0, 0.0, 1.0, 3.0),
                listOf(2.0, 1.0, 0.0, 2.0),
                listOf(4.0, 1.0, 0.0, 0.0)
            ),
            costMatrix = listOf(
                listOf(0.0, 1.0, 1.0, 1.0),
                listOf(1.0, 0.0, 1.0, 1.0),
                listOf(1.0, 1.0, 0.0, 1.0),
                listOf(1.0, 1.0, 1.0, 0.0)
            ),
            initialGrid = listOf(
                listOf(1, 1, 1, 1, 1, 2, 2, 2),
                listOf(1, 1, 1, 1, 1, 2, 2, 2),
                listOf(3, 3, 3, 3, 4, 4, 4, 4),
                listOf(3, 3, 3, 3, 4, 4, 4, 4)
            )
        )
    }
}
