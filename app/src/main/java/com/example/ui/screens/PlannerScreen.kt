package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.StudyBlock
import com.example.data.model.StudyPriority
import com.example.ui.state.UiState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.PomodoroMode
import com.example.viewmodel.PomodoroState
import com.example.viewmodel.StudyViewModel

private val dayLabels = listOf(
    1L to "Lun",
    2L to "Mar",
    3L to "Mié",
    4L to "Jue",
    5L to "Vie",
    6L to "Sáb",
    7L to "Dom",
)

@Composable
fun PlannerScreen(
    viewModel: StudyViewModel,
    modifier: Modifier = Modifier,
) {
    val blocksState by viewModel.studyBlocksState.collectAsStateWithLifecycle()
    val selectedDay by viewModel.selectedDayOfWeek.collectAsStateWithLifecycle()
    val pomodoroState by viewModel.pomodoroState.collectAsStateWithLifecycle()
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_study_block_fab"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Agregar bloque de estudio")
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Organizador de Estudio",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Gestiona tus bloques diarios y activa el cronómetro de enfoque.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                item {
                    PomodoroTimerCard(
                        state = pomodoroState,
                        onSelectMode = viewModel::setPomodoroMode,
                        onToggleRun = viewModel::togglePomodoroRunning,
                        onReset = viewModel::resetPomodoro,
                        onFinishEarly = viewModel::finishPomodoroEarly,
                    )
                }

                item {
                    val allBlocks = (blocksState as? UiState.Success)?.data.orEmpty()
                    val totalFocusMins = allBlocks.sumOf { it.focusMinutesLogged }
                    val completedCount = allBlocks.count { it.completed }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        StatMetricCard(
                            title = "Completados",
                            value = "$completedCount / ${allBlocks.size}",
                            modifier = Modifier.weight(1f),
                        )
                        StatMetricCard(
                            title = "Tiempo enfocado",
                            value = "${totalFocusMins} min",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Horario semanal",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            dayLabels.forEach { (dayNum, label) ->
                                FilterChip(
                                    selected = selectedDay == dayNum,
                                    onClick = { viewModel.selectDayOfWeek(dayNum) },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("day_chip_$dayNum"),
                                )
                            }
                        }
                    }
                }

                when (val state = blocksState) {
                    is UiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                    is UiState.Error -> {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = state.message,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                        }
                    }
                    is UiState.Success -> {
                        val dayBlocks = state.data.filter { it.dayOfWeek == selectedDay }
                        if (dayBlocks.isEmpty()) {
                            item {
                                EmptyDayCard(
                                    dayName = dayLabels.firstOrNull { it.first == selectedDay }?.second ?: "hoy",
                                    onAddClick = { showAddDialog = true },
                                )
                            }
                        } else {
                            items(dayBlocks, key = { it.id }) { block ->
                                StudyBlockCard(
                                    block = block,
                                    onToggleComplete = {
                                        viewModel.toggleBlockCompleted(block.id, !block.completed)
                                    },
                                    onStartFocus = { viewModel.linkBlockToPomodoro(block) },
                                    onDelete = { viewModel.deleteStudyBlock(block.id) },
                                )
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(72.dp)) }
            }
        }
    }

    if (showAddDialog) {
        AddStudyBlockDialog(
            initialDay = selectedDay,
            onDismiss = { showAddDialog = false },
            onConfirm = { title, subject, day, time, mins, priority ->
                viewModel.addStudyBlock(title, subject, day, time, mins, priority)
                showAddDialog = false
            },
        )
    }
}

@Composable
private fun PomodoroTimerCard(
    state: PomodoroState,
    onSelectMode: (PomodoroMode) -> Unit,
    onToggleRun: () -> Unit,
    onReset: () -> Unit,
    onFinishEarly: () -> Unit,
) {
    val progress = if (state.totalSeconds > 0) {
        state.remainingSeconds.toFloat() / state.totalSeconds.toFloat()
    } else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 350),
        label = "pomodoroProgress",
    )

    val isBreak = state.mode == PomodoroMode.SHORT_BREAK || state.mode == PomodoroMode.LONG_BREAK
    val ringColor by animateColorAsState(
        targetValue = if (isBreak) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
        label = "ringColor",
    )
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    val mins = state.remainingSeconds / 60
    val secs = state.remainingSeconds % 60
    val timeText = "%02d:%02d".format(mins, secs)

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Timer,
                        contentDescription = null,
                        tint = ringColor,
                    )
                    Text(
                        text = state.linkedBlockTitle ?: "Temporizador de Enfoque",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(50),
                ) {
                    Text(
                        text = "${state.completedCycles} ciclos",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PomodoroMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.mode == mode,
                        onClick = { onSelectMode(mode) },
                        label = { Text(mode.label) },
                        modifier = Modifier.testTag("pomodoro_mode_${mode.name}"),
                    )
                }
            }

            Box(
                modifier = Modifier.size(176.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round)
                    drawArc(
                        color = trackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = stroke,
                    )
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = 360f * animatedProgress,
                        useCenter = false,
                        style = stroke,
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = timeText,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 36.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (isBreak) "Descanso" else "Concentración",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onReset,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("pomodoro_reset_button"),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Reiniciar temporizador")
                }

                Button(
                    onClick = onToggleRun,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("pomodoro_toggle_button"),
                ) {
                    Icon(
                        imageVector = if (state.isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = null,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (state.isRunning) "Pausar" else "Iniciar")
                }

                if (state.remainingSeconds < state.totalSeconds) {
                    FilledTonalButton(
                        onClick = onFinishEarly,
                        modifier = Modifier.height(48.dp).testTag("pomodoro_finish_button"),
                    ) {
                        Text("Registrar")
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMetricCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun StudyBlockCard(
    block: StudyBlock,
    onToggleComplete: () -> Unit,
    onStartFocus: () -> Unit,
    onDelete: () -> Unit,
) {
    val priority = StudyPriority.fromRaw(block.priority)
    val badgeBg = when (priority) {
        StudyPriority.ALTA -> MaterialTheme.colorScheme.secondaryContainer
        StudyPriority.MEDIA -> MaterialTheme.colorScheme.primaryContainer
        StudyPriority.BAJA -> MaterialTheme.colorScheme.tertiaryContainer
    }
    val badgeFg = when (priority) {
        StudyPriority.ALTA -> MaterialTheme.colorScheme.onSecondaryContainer
        StudyPriority.MEDIA -> MaterialTheme.colorScheme.onPrimaryContainer
        StudyPriority.BAJA -> MaterialTheme.colorScheme.onTertiaryContainer
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (block.completed) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (block.completed) 0.dp else 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("study_block_card_${block.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            IconButton(
                onClick = onToggleComplete,
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Icon(
                    imageVector = if (block.completed) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                    contentDescription = if (block.completed) "Marcar pendiente" else "Marcar completado",
                    tint = if (block.completed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        color = badgeBg,
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(
                            text = block.subject,
                            style = MaterialTheme.typography.labelMedium,
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Flag,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = badgeFg,
                        )
                        Text(
                            text = priority.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Text(
                    text = block.title,
                    style = MaterialTheme.typography.titleMedium,
                    textDecoration = if (block.completed) TextDecoration.LineThrough else TextDecoration.None,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "${block.startTime} · ${block.durationMinutes} min",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (block.focusMinutesLogged > 0L) {
                        Text(
                            text = "• ${block.focusMinutesLogged}m log",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .clickable(onClick = onStartFocus),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "Iniciar enfoque para este bloque",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Eliminar bloque",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun EmptyDayCard(
    dayName: String,
    onAddClick: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Schedule,
                contentDescription = null,
                modifier = Modifier.size(36.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "Sin bloques para $dayName",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = "Organiza tus sesiones por materia para mantener tu ritmo antes del examen.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FilledTonalButton(onClick = onAddClick) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Agregar bloque")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddStudyBlockDialog(
    initialDay: Long,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Long, String, Long, StudyPriority) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var selectedDay by remember { mutableLongStateOf(initialDay) }
    var startTime by remember { mutableStateOf("16:00") }
    var durationText by remember { mutableStateOf("45") }
    var priority by remember { mutableStateOf(StudyPriority.MEDIA) }

    val duration = durationText.toLongOrNull()?.coerceIn(5L, 300L) ?: 45L
    val isValid = title.trim().isNotEmpty() && subject.trim().isNotEmpty() && startTime.trim().length in 4..10

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nuevo bloque de estudio") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(80) },
                    label = { Text("Tema o actividad") },
                    placeholder = { Text("Ej. Repaso de derivadas") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("block_title_input"),
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it.take(50) },
                    label = { Text("Materia") },
                    placeholder = { Text("Ej. Matemáticas") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("block_subject_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startTime,
                        onValueChange = { startTime = it.take(10) },
                        label = { Text("Hora") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = durationText,
                        onValueChange = { durationText = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text("Minutos") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Text("Día", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    dayLabels.forEach { (num, label) ->
                        FilterChip(
                            selected = selectedDay == num,
                            onClick = { selectedDay = num },
                            label = { Text(label) },
                        )
                    }
                }
                Text("Prioridad", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudyPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.label) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title, subject, selectedDay, startTime, duration, priority) },
                enabled = isValid,
                modifier = Modifier.testTag("save_study_block_button"),
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        },
    )
}
