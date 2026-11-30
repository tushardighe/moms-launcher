package app.momslauncher.domain

data class GridShape(val columns: Int, val rows: Int)

/** Grid shape by tile count (PRD 6.1). Counts outside 1..6 are clamped into that range. */
fun gridShape(tileCount: Int, landscape: Boolean): GridShape =
    when (tileCount.coerceIn(1, 6)) {
        1 -> GridShape(1, 1)
        2 -> if (landscape) GridShape(2, 1) else GridShape(1, 2)
        3 -> if (landscape) GridShape(3, 1) else GridShape(1, 3)
        4 -> GridShape(2, 2)
        else -> if (landscape) GridShape(3, 2) else GridShape(2, 3)
    }
