import com.muhammadamin.craft.engine.CraftEngine
import com.muhammadamin.craft.model.*
import kotlinx.coroutines.runBlocking

fun main() = runBlocking {
    val project = CraftProject(
        name = "Smoke Test", rows = 2, cols = 2, cellWidth = 1.0, cellHeight = 1.0,
        maxIterations = 5,
        departments = listOf(
            Department(code = "A", name = "A", areaCells = 2, widthDim = 2.0, lengthDim = 1.0),
            Department(code = "B", name = "B", areaCells = 2, widthDim = 2.0, lengthDim = 1.0)
        ),
        flowMatrix = listOf(listOf(0.0, 10.0), listOf(10.0, 0.0)),
        costMatrix = listOf(listOf(0.0, 1.0), listOf(1.0, 0.0)),
        initialGrid = listOf(listOf(1, 1), listOf(2, 2))
    )
    check(CraftEngine.validateProject(project).isValid)
    val result = CraftEngine.runMultiStartCraft(project, starts = 3, isPaused = { false }, isCancelled = { false }, onProgress = {})
    check(result.runCount == 3)
    check(result.finalCost <= result.initialCost + 1e-9)
    check(CraftEngine.countOf(result.finalGrid, 1) == 2)
    check(CraftEngine.countOf(result.finalGrid, 2) == 2)
    println("OK method=${result.methodName} starts=${result.runCount} best=${result.bestRunNumber} initial=${result.initialCost} final=${result.finalCost} snapshots=${result.snapshots.size}")
}
