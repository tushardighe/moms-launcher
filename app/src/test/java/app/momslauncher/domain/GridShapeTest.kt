package app.momslauncher.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class GridShapeTest {

    @Test fun fullTableFromPrd() {
        // tiles -> landscape (cols, rows), portrait (cols, rows)
        val table = mapOf(
            1 to (GridShape(1, 1) to GridShape(1, 1)),
            2 to (GridShape(2, 1) to GridShape(1, 2)),
            3 to (GridShape(3, 1) to GridShape(1, 3)),
            4 to (GridShape(2, 2) to GridShape(2, 2)),
            5 to (GridShape(3, 2) to GridShape(2, 3)),
            6 to (GridShape(3, 2) to GridShape(2, 3)),
        )
        for ((count, shapes) in table) {
            assertEquals("landscape $count", shapes.first, gridShape(count, landscape = true))
            assertEquals("portrait $count", shapes.second, gridShape(count, landscape = false))
        }
    }

    @Test fun everyShapeHoldsItsTiles() {
        for (count in 1..6) for (landscape in listOf(true, false)) {
            val shape = gridShape(count, landscape)
            assert(shape.columns * shape.rows >= count)
        }
    }

    @Test fun outOfRangeCountsClamp() {
        assertEquals(GridShape(1, 1), gridShape(0, landscape = true))
        assertEquals(GridShape(3, 2), gridShape(9, landscape = true))
        assertEquals(GridShape(2, 3), gridShape(9, landscape = false))
    }
}
