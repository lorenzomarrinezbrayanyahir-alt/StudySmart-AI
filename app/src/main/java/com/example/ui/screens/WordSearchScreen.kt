package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.StarterStudyContent
import com.example.data.model.WordSearchStreak
import com.example.ui.state.UiState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.WordHighlightColors
import com.example.viewmodel.StudyViewModel
import com.example.wordsearch.GridCell
import com.example.wordsearch.WordSearchEngine

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WordSearchScreen(
    viewModel: StudyViewModel,
    modifier: Modifier = Modifier,
) {
    val gameState by viewModel.wordSearchGame.collectAsStateWithLifecycle()
    val scoresState by viewModel.wordSearchScoresState.collectAsStateWithLifecycle()
    val customPacksState by viewModel.customWordPacksState.collectAsStateWithLifecycle()
    val streakState by viewModel.wordSearchStreakState.collectAsStateWithLifecycle()

    var showCreatePackDialog by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        viewModel.setWordSearchActive(true)
        onDispose {
            viewModel.setWordSearchActive(false)
        }
    }

    val puzzle = gameState.puzzle
    val customPacks = (customPacksState as? UiState.Success)?.data.orEmpty()
    val scores = (scoresState as? UiState.Success)?.data.orEmpty()
    val streak = (streakState as? UiState.Success)?.data ?: WordSearchStreak()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(116.dp)
                        .clip(RoundedCornerShape(22.dp)),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_wordsearch_banner),
                        contentDescription = "Ilustración de Sopa de Letras",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.82f),
                                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.72f),
                                    )
                                )
                            )
                            .padding(16.dp),
                        contentAlignment = Alignment.BottomStart,
                    ) {
                        Column {
                            Text(
                                text = "Sopa de Letras Académica",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Text(
                                text = "Desliza o toca los extremos para encontrar términos de estudio",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.94f),
                            )
                        }
                    }
                }
            }

            // Winning Streak Activation Card
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (streak.streakEnabled) {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    ),
                    border = BorderStroke(
                        width = 1.5.dp,
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.secondary,
                            )
                        )
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Surface(
                                    color = if (streak.streakEnabled) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.LocalFireDepartment,
                                            contentDescription = null,
                                            tint = if (streak.streakEnabled) {
                                                MaterialTheme.colorScheme.onSecondary
                                            } else {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            },
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "Rachas ganadas",
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        text = if (streak.streakEnabled) {
                                            "Activa: +50 pts extra por cada victoria consecutiva"
                                        } else {
                                            "Activa el modo racha para acumular victorias seguidas"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Switch(
                                checked = streak.streakEnabled,
                                onCheckedChange = viewModel::toggleWordSearchStreak,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onSecondary,
                                    checkedTrackColor = MaterialTheme.colorScheme.secondary,
                                ),
                                modifier = Modifier.testTag("wordsearch_streak_switch"),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "Racha actual: ${streak.currentStreak}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                }
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.EmojiEvents,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "Mejor racha: ${streak.bestStreak}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Category & custom pack switcher
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Temas y listas", style = MaterialTheme.typography.titleMedium)
                        FilledTonalButton(
                            onClick = { showCreatePackDialog = true },
                            modifier = Modifier.testTag("create_word_pack_button"),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Lista propia")
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StarterStudyContent.wordSearchCategories.forEach { cat ->
                            FilterChip(
                                selected = puzzle.categoryTitle == cat.title,
                                onClick = { viewModel.startWordSearch(cat.title, cat.words) },
                                label = { Text(cat.title) },
                            )
                        }
                        customPacks.forEach { pack ->
                            FilterChip(
                                selected = puzzle.categoryTitle == pack.title,
                                onClick = { viewModel.startWordSearch(pack.title, pack.words) },
                                label = { Text(pack.title) },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Eliminar lista ${pack.title}",
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable { viewModel.deleteCustomWordPack(pack.id) },
                                    )
                                },
                            )
                        }
                    }
                }
            }

            // Status bar: Timer, Found Counter, Hint, Restart
            item {
                val mins = gameState.elapsedSeconds / 60
                val secs = gameState.elapsedSeconds % 60
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(50),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Timer,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = "%02d:%02d".format(mins, secs),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = "· ${gameState.foundWords.size}/${puzzle.placedWords.size}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = viewModel::useWordHint,
                            enabled = !gameState.isCompleted,
                            modifier = Modifier.height(48.dp).testTag("wordsearch_hint_button"),
                        ) {
                            Icon(Icons.Filled.Lightbulb, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Pista")
                        }
                        IconButton(
                            onClick = viewModel::restartCurrentPuzzle,
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("wordsearch_restart_button"),
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Nueva sopa de letras")
                        }
                    }
                }
            }

            // Completion Banner
            if (gameState.isCompleted) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EmojiEvents,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(34.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "¡Sopa completada!",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                                Text(
                                    text = "+${gameState.lastPointsEarned} pts en ${gameState.elapsedSeconds}s",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                            Button(onClick = viewModel::restartCurrentPuzzle) {
                                Text("Jugar otra")
                            }
                        }
                    }
                }
            }

            // Interactive 10x10 Word Search Grid
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        WordSearchBoard(
                            puzzleId = puzzle.id,
                            grid = puzzle.grid,
                            placedWords = puzzle.placedWords,
                            foundWords = gameState.foundWords,
                            hintCell = gameState.hintCell,
                            isCompleted = gameState.isCompleted,
                            onSubmitSelection = viewModel::submitWordSelection,
                        )
                    }
                }
            }

            // Word Bank Chips
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Palabras por encontrar", style = MaterialTheme.typography.titleMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        puzzle.placedWords.forEach { pw ->
                            val found = pw.normalizedWord in gameState.foundWords
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (found) {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    if (found) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                        )
                                    }
                                    Text(
                                        text = pw.displayWord,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 13.sp,
                                        textDecoration = if (found) TextDecoration.LineThrough else TextDecoration.None,
                                        color = if (found) {
                                            MaterialTheme.colorScheme.onTertiaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (scores.isNotEmpty()) {
                item {
                    Text("Mejores puntuaciones", style = MaterialTheme.typography.titleMedium)
                }
                items(scores.take(5), key = { it.id }) { score ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(score.category, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${score.wordsFound}/${score.totalWords} palabras · ${score.elapsedSeconds}s",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = "${score.scorePoints} pts",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreatePackDialog) {
        CreateWordPackDialog(
            onDismiss = { showCreatePackDialog = false },
            onConfirm = { title, wordsText ->
                viewModel.addCustomWordPack(title, wordsText)
                showCreatePackDialog = false
            },
        )
    }
}

@Composable
private fun WordSearchBoard(
    puzzleId: Long,
    grid: List<List<Char>>,
    placedWords: List<com.example.wordsearch.PlacedWord>,
    foundWords: Set<String>,
    hintCell: GridCell?,
    isCompleted: Boolean,
    onSubmitSelection: (List<GridCell>) -> Boolean,
) {
    val gridSize = grid.size
    var dragStart by remember(puzzleId) { mutableStateOf<GridCell?>(null) }
    var selectedLine by remember(puzzleId) { mutableStateOf<List<GridCell>>(emptyList()) }
    var tapAnchor by remember(puzzleId) { mutableStateOf<GridCell?>(null) }

    val activeDragColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    val hintBgColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
    val letterColor = MaterialTheme.colorScheme.onSurface

    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        val boardDp = min(maxWidth, 400.dp)
        val density = LocalDensity.current
        val cellSizePx = with(density) { (boardDp / gridSize).toPx() }

        Box(
            modifier = Modifier
                .size(boardDp)
                .testTag("wordsearch_board")
                .pointerInput(puzzleId, isCompleted) {
                    detectTapGestures(
                        onTap = { offset ->
                            if (isCompleted) return@detectTapGestures
                            val r = (offset.y / cellSizePx).toInt().coerceIn(0, gridSize - 1)
                            val c = (offset.x / cellSizePx).toInt().coerceIn(0, gridSize - 1)
                            val tapped = GridCell(r, c)
                            val anchor = tapAnchor
                            if (anchor == null) {
                                tapAnchor = tapped
                                selectedLine = listOf(tapped)
                            } else if (anchor == tapped) {
                                tapAnchor = null
                                selectedLine = emptyList()
                            } else {
                                val line = WordSearchEngine.computeSelectedLine(anchor, tapped, gridSize)
                                onSubmitSelection(line)
                                tapAnchor = null
                                selectedLine = emptyList()
                            }
                        }
                    )
                }
                .pointerInput(puzzleId, isCompleted) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            if (isCompleted) return@detectDragGestures
                            tapAnchor = null
                            val r = (offset.y / cellSizePx).toInt().coerceIn(0, gridSize - 1)
                            val c = (offset.x / cellSizePx).toInt().coerceIn(0, gridSize - 1)
                            dragStart = GridCell(r, c)
                            selectedLine = listOf(GridCell(r, c))
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val start = dragStart ?: return@detectDragGestures
                            val r = (change.position.y / cellSizePx).toInt().coerceIn(0, gridSize - 1)
                            val c = (change.position.x / cellSizePx).toInt().coerceIn(0, gridSize - 1)
                            selectedLine = WordSearchEngine.computeSelectedLine(
                                start = start,
                                current = GridCell(r, c),
                                gridSize = gridSize,
                            )
                        },
                        onDragEnd = {
                            if (selectedLine.isNotEmpty()) {
                                onSubmitSelection(selectedLine)
                            }
                            dragStart = null
                            selectedLine = emptyList()
                        },
                        onDragCancel = {
                            dragStart = null
                            selectedLine = emptyList()
                        },
                    )
                },
        ) {
            // Capsule highlights behind letters
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cellW = size.width / gridSize
                val cellH = size.height / gridSize
                val strokeWidth = cellW * 0.72f

                fun centerOf(cell: GridCell): Offset = Offset(
                    x = (cell.col + 0.5f) * cellW,
                    y = (cell.row + 0.5f) * cellH,
                )

                placedWords.forEach { pw ->
                    if (pw.normalizedWord in foundWords && pw.cells.isNotEmpty()) {
                        val color = WordHighlightColors[pw.colorIndex % WordHighlightColors.size]
                        drawLine(
                            color = color,
                            start = centerOf(pw.cells.first()),
                            end = centerOf(pw.cells.last()),
                            strokeWidth = strokeWidth,
                            cap = StrokeCap.Round,
                        )
                    }
                }

                if (hintCell != null) {
                    drawCircle(
                        color = hintBgColor,
                        radius = cellW * 0.42f,
                        center = centerOf(hintCell),
                    )
                }

                if (selectedLine.isNotEmpty()) {
                    drawLine(
                        color = activeDragColor,
                        start = centerOf(selectedLine.first()),
                        end = centerOf(selectedLine.last()),
                        strokeWidth = strokeWidth,
                        cap = StrokeCap.Round,
                    )
                }
            }

            // Grid of letters
            Column(modifier = Modifier.fillMaxSize()) {
                for (r in 0 until gridSize) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        for (c in 0 until gridSize) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = grid[r][c].toString(),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = letterColor,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateWordPackDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var wordsInput by remember { mutableStateOf("") }
    val validCount = wordsInput.split(",", "\n", ";", " ")
        .map { it.trim().filter { ch -> ch.isLetter() } }
        .filter { it.length in 3..10 }
        .distinct()
        .size

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nueva lista de palabras") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(60) },
                    label = { Text("Nombre de la lista") },
                    placeholder = { Text("Ej. Términos de Anatomía") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = wordsInput,
                    onValueChange = { wordsInput = it },
                    label = { Text("Palabras (separadas por coma o espacio)") },
                    placeholder = { Text("NEURONA, SINAPSIS, AXON, CORTEX") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "Palabras válidas (3 a 10 letras): $validCount (mínimo 3, máximo 10)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title, wordsInput) },
                enabled = title.trim().isNotEmpty() && validCount in 3..10,
            ) {
                Text("Guardar y jugar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}
