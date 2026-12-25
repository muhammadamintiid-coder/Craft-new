package com.muhammadamin.craft.model

/**
 * Validation and construction for a user-created project.
 *
 * A new project deliberately starts without departments, matrix values, or
 * painted layout cells. The user supplies the project dimensions here, then
 * enters departments, flow/cost data, and the initial layout themselves.
 */
object NewProjectFactory {
    const val MIN_GRID_DIMENSION = 1
    const val MAX_GRID_DIMENSION = 30

    data class FormErrors(
        val name: String? = null,
        val rows: String? = null,
        val cols: String? = null,
        val cellWidth: String? = null,
        val cellHeight: String? = null
    ) {
        val isValid: Boolean
            get() = name == null && rows == null && cols == null &&
                cellWidth == null && cellHeight == null
    }

    data class ParsedForm(
        val name: String,
        val description: String,
        val rows: Int?,
        val cols: Int?,
        val cellWidth: Double?,
        val cellHeight: Double?,
        val errors: FormErrors
    )

    fun parseForm(
        name: String,
        description: String,
        rowsText: String,
        colsText: String,
        cellWidthText: String,
        cellHeightText: String
    ): ParsedForm {
        val rows = parseGridDimension(rowsText)
        val cols = parseGridDimension(colsText)
        val cellWidth = parsePositiveDecimal(cellWidthText)
        val cellHeight = parsePositiveDecimal(cellHeightText)
        return ParsedForm(
            name = name.trim(),
            description = description.trim(),
            rows = rows,
            cols = cols,
            cellWidth = cellWidth,
            cellHeight = cellHeight,
            errors = FormErrors(
                name = if (name.isBlank()) "Nama proyek wajib diisi." else null,
                rows = gridDimensionError(rowsText, "baris"),
                cols = gridDimensionError(colsText, "kolom"),
                cellWidth = positiveDecimalError(cellWidthText, "Lebar sel"),
                cellHeight = positiveDecimalError(cellHeightText, "Tinggi sel")
            )
        )
    }

    fun create(
        form: ParsedForm,
        distanceUnit: String,
        flowUnit: String,
        costUnit: String,
        maxBoundingAspectRatio: Double?
    ): CraftProject {
        require(form.errors.isValid) { "Form proyek baru belum valid." }
        val rows = requireNotNull(form.rows)
        val cols = requireNotNull(form.cols)
        return CraftProject(
            name = form.name,
            description = form.description,
            rows = rows,
            cols = cols,
            cellWidth = requireNotNull(form.cellWidth),
            cellHeight = requireNotNull(form.cellHeight),
            distanceUnit = distanceUnit,
            flowUnit = flowUnit,
            costUnit = costUnit,
            shapePolicy = ShapePolicy(maxBoundingAspectRatio = maxBoundingAspectRatio),
            departments = emptyList(),
            flowMatrix = emptyList(),
            costMatrix = emptyList(),
            initialGrid = List(rows) { List(cols) { 0 } }
        )
    }

    private fun parseGridDimension(text: String): Int? =
        text.trim().toIntOrNull()?.takeIf { it in MIN_GRID_DIMENSION..MAX_GRID_DIMENSION }

    private fun gridDimensionError(text: String, label: String): String? = when {
        text.isBlank() -> "Jumlah $label wajib diisi."
        text.trim().toIntOrNull() == null -> "Jumlah $label harus berupa bilangan bulat."
        parseGridDimension(text) == null ->
            "Jumlah $label harus antara $MIN_GRID_DIMENSION–$MAX_GRID_DIMENSION."
        else -> null
    }

    private fun parsePositiveDecimal(text: String): Double? =
        text.trim().replace(',', '.').toDoubleOrNull()
            ?.takeIf { it.isFinite() && it > 0.0 }

    private fun positiveDecimalError(text: String, label: String): String? = when {
        text.isBlank() -> "$label wajib diisi."
        text.trim().replace(',', '.').toDoubleOrNull() == null ->
            "$label harus berupa angka."
        parsePositiveDecimal(text) == null -> "$label harus lebih besar dari nol."
        else -> null
    }
}
