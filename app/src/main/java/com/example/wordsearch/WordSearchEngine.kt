package com.example.wordsearch

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sign
import kotlin.random.Random

data class GridCell(val row: Int, val col: Int)

data class PlacedWord(
    val displayWord: String,
    val normalizedWord: String,
    val cells: List<GridCell>,
    val colorIndex: Int,
)

data class WordSearchPuzzle(
    val id: Long,
    val categoryTitle: String,
    val gridSize: Int,
    val grid: List<List<Char>>,
    val placedWords: List<PlacedWord>,
)

object WordSearchEngine {
    const val DEFAULT_GRID_SIZE = 10

    private val directions = listOf(
        0 to 1,   // Horizontal derecha
        1 to 0,   // Vertical abajo
        1 to 1,   // Diagonal abajo-derecha
        1 to -1,  // Diagonal abajo-izquierda
        0 to -1,  // Horizontal izquierda
        -1 to 0,  // Vertical arriba
        -1 to 1,  // Diagonal arriba-derecha
        -1 to -1, // Diagonal arriba-izquierda
    )

    private const val FILLER_ALPHABET = "AAEEIIOOUUSSRNNLLTTCCDMPBGVFYH"

    fun normalizeWord(raw: String): String {
        val sb = StringBuilder()
        for (ch in raw.uppercase()) {
            val mapped = when (ch) {
                'Á', 'À', 'Ä' -> 'A'
                'É', 'È', 'Ë' -> 'E'
                'Í', 'Ì', 'Ï' -> 'I'
                'Ó', 'Ò', 'Ö' -> 'O'
                'Ú', 'Ù', 'Ü' -> 'U'
                else -> ch
            }
            if (mapped in 'A'..'Z' || mapped == 'Ñ') {
                sb.append(mapped)
            }
        }
        return sb.toString()
    }

    fun generatePuzzle(
        categoryTitle: String,
        rawWords: List<String>,
        gridSize: Int = DEFAULT_GRID_SIZE,
        seed: Long = System.currentTimeMillis(),
    ): WordSearchPuzzle {
        val random = Random(seed)
        val board = Array(gridSize) { CharArray(gridSize) { '\u0000' } }

        val preparedWords = rawWords
            .map { it.trim() to normalizeWord(it) }
            .filter { it.second.length in 3..gridSize }
            .distinctBy { it.second }
            .sortedByDescending { it.second.length }

        val placed = mutableListOf<PlacedWord>()

        for ((idx, pair) in preparedWords.withIndex()) {
            val (display, word) = pair
            var successCells: List<GridCell>? = null

            // Prefer forward directions first, then allow reverse directions
            val dirPool = directions.shuffled(random)
            for (attempt in 0 until 140) {
                val (dr, dc) = dirPool[attempt % dirPool.size]
                val startRow = random.nextInt(gridSize)
                val startCol = random.nextInt(gridSize)
                val endRow = startRow + dr * (word.length - 1)
                val endCol = startCol + dc * (word.length - 1)

                if (endRow !in 0 until gridSize || endCol !in 0 until gridSize) continue

                var fits = true
                val candidateCells = ArrayList<GridCell>(word.length)
                for (i in word.indices) {
                    val r = startRow + dr * i
                    val c = startCol + dc * i
                    val existing = board[r][c]
                    if (existing != '\u0000' && existing != word[i]) {
                        fits = false
                        break
                    }
                    candidateCells.add(GridCell(r, c))
                }

                if (fits) {
                    for (i in word.indices) {
                        val cell = candidateCells[i]
                        board[cell.row][cell.col] = word[i]
                    }
                    successCells = candidateCells
                    break
                }
            }

            if (successCells != null) {
                placed.add(
                    PlacedWord(
                        displayWord = display.uppercase(),
                        normalizedWord = word,
                        cells = successCells,
                        colorIndex = idx,
                    )
                )
            }
        }

        for (r in 0 until gridSize) {
            for (c in 0 until gridSize) {
                if (board[r][c] == '\u0000') {
                    board[r][c] = FILLER_ALPHABET[random.nextInt(FILLER_ALPHABET.length)]
                }
            }
        }

        return WordSearchPuzzle(
            id = seed,
            categoryTitle = categoryTitle,
            gridSize = gridSize,
            grid = board.map { it.toList() },
            placedWords = placed.sortedBy { it.displayWord },
        )
    }

    /**
     * Snaps a drag gesture from [start] to [current] onto the closest straight
     * horizontal, vertical, or 45-degree diagonal line within [gridSize].
     */
    fun computeSelectedLine(
        start: GridCell,
        current: GridCell,
        gridSize: Int,
    ): List<GridCell> {
        val dr = current.row - start.row
        val dc = current.col - start.col

        if (dr == 0 && dc == 0) return listOf(start)

        val absR = abs(dr)
        val absC = abs(dc)

        val stepR: Int
        val stepC: Int
        val steps: Int

        when {
            absR >= absC * 2 -> {
                stepR = dr.sign
                stepC = 0
                steps = absR
            }
            absC >= absR * 2 -> {
                stepR = 0
                stepC = dc.sign
                steps = absC
            }
            else -> {
                stepR = dr.sign
                stepC = dc.sign
                steps = max(absR, absC)
            }
        }

        val cells = ArrayList<GridCell>(steps + 1)
        for (i in 0..steps) {
            val r = start.row + stepR * i
            val c = start.col + stepC * i
            if (r !in 0 until gridSize || c !in 0 until gridSize) break
            cells.add(GridCell(r, c))
        }
        return cells
    }
}
