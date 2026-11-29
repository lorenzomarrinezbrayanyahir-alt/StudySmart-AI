package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.BuiltInExam
import com.example.data.StarterStudyContent
import com.example.data.model.ExamAttempt
import com.example.data.model.ExamDeck
import com.example.data.model.ExamQuestion
import com.example.ui.state.UiState
import com.example.viewmodel.StudyViewModel

@Composable
fun ExamHubScreen(
    viewModel: StudyViewModel,
    modifier: Modifier = Modifier,
) {
    val decksState by viewModel.examDecksState.collectAsStateWithLifecycle()
    val attemptsState by viewModel.examAttemptsState.collectAsStateWithLifecycle()
    val inspectedDeckId by viewModel.inspectedDeckId.collectAsStateWithLifecycle()
    val inspectedQuestionsState by viewModel.inspectedDeckQuestionsState.collectAsStateWithLifecycle()
    val aiExamGenState by viewModel.aiExamGenState.collectAsStateWithLifecycle()

    var showCreateDeckDialog by remember { mutableStateOf(false) }
    var showAiGeneratorDialog by remember { mutableStateOf(false) }

    val customDecks = (decksState as? UiState.Success)?.data.orEmpty()
    val inspectedDeck = customDecks.firstOrNull { it.id == inspectedDeckId }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDeckDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("create_exam_deck_fab"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Crear examen personalizado")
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
                            text = "Simulador de Exámenes",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Practica con exámenes cronometrados o diseña tus propios cuestionarios.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                item {
                    val attempts = (attemptsState as? UiState.Success)?.data.orEmpty()
                    val avgPercent = if (attempts.isNotEmpty()) {
                        attempts.map { (it.score * 100.0 / it.totalQuestions.coerceAtLeast(1L)) }.average().toInt()
                    } else 0
                    val passedCount = attempts.count { it.passed }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ExamMetricBanner(
                            label = "Promedio",
                            value = if (attempts.isEmpty()) "—" else "$avgPercent%",
                            modifier = Modifier.weight(1f),
                        )
                        ExamMetricBanner(
                            label = "Aprobados",
                            value = "$passedCount / ${attempts.size}",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                item {
                    AiExamPromoCard(
                        onClick = { showAiGeneratorDialog = true },
                    )
                }

                item {
                    Text(
                        text = "Mis exámenes personalizados",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }

                when (val state = decksState) {
                    is UiState.Loading -> {
                        item {
                            Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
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
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                        }
                    }
                    is UiState.Success -> {
                        if (state.data.isEmpty()) {
                            item {
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(18.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Quiz,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(32.dp),
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Crea tu primer examen", style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                "Añade preguntas de tus apuntes para repasar antes de clase.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        FilledTonalButton(onClick = { showCreateDeckDialog = true }) {
                                            Text("Crear")
                                        }
                                    }
                                }
                            }
                        } else {
                            items(state.data, key = { it.id }) { deck ->
                                CustomDeckCard(
                                    deck = deck,
                                    onInspect = { viewModel.inspectCustomDeck(deck.id) },
                                    onDelete = { viewModel.deleteExamDeck(deck.id) },
                                )
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "Exámenes de práctica incluidos",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }

                items(StarterStudyContent.builtInExams, key = { it.id }) { exam ->
                    BuiltInExamCard(
                        exam = exam,
                        onStart = { viewModel.startBuiltInExam(exam) },
                    )
                }

                val attempts = (attemptsState as? UiState.Success)?.data.orEmpty()
                if (attempts.isNotEmpty()) {
                    item {
                        Text(
                            text = "Historial de resultados",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    items(attempts.take(8), key = { it.id }) { attempt ->
                        AttemptHistoryCard(attempt = attempt)
                    }
                }

                item { Spacer(Modifier.height(72.dp)) }
            }
        }
    }

    if (showCreateDeckDialog) {
        CreateExamDeckDialog(
            onDismiss = { showCreateDeckDialog = false },
            onConfirm = { title, subject, duration ->
                showCreateDeckDialog = false
                viewModel.createExamDeck(title, subject, duration) { createdId ->
                    viewModel.inspectCustomDeck(createdId)
                }
            },
        )
    }

    if (inspectedDeck != null) {
        val questions = (inspectedQuestionsState as? UiState.Success)?.data.orEmpty()
        ManageCustomDeckDialog(
            deck = inspectedDeck,
            questions = questions,
            isLoading = inspectedQuestionsState is UiState.Loading,
            onDismiss = { viewModel.inspectCustomDeck(null) },
            onStartExam = {
                viewModel.inspectCustomDeck(null)
                viewModel.startCustomExam(inspectedDeck, questions)
            },
            onAddQuestion = { prompt, options, correctIdx, explanation ->
                viewModel.addExamQuestion(inspectedDeck.id, prompt, options, correctIdx, explanation)
            },
            onDeleteQuestion = { qId ->
                viewModel.deleteExamQuestion(inspectedDeck.id, qId)
            },
        )
    }

    if (showAiGeneratorDialog) {
        AiExamGeneratorDialog(
            state = aiExamGenState,
            onAddAttachments = viewModel::addAiAttachments,
            onAddCapturedBitmap = viewModel::addAiCapturedBitmap,
            onRemoveAttachment = viewModel::removeAiAttachment,
            onNotesChanged = viewModel::updateAiNotesText,
            onQuestionCountChanged = viewModel::setAiQuestionCount,
            onDifficultyChanged = viewModel::setAiDifficulty,
            onGenerate = viewModel::generateExamFromNotes,
            onStartGeneratedExam = {
                showAiGeneratorDialog = false
                viewModel.launchGeneratedExam()
            },
            onInspectGeneratedDeck = { deckId ->
                showAiGeneratorDialog = false
                viewModel.resetAiExamState()
                viewModel.inspectCustomDeck(deckId)
            },
            onDismiss = {
                showAiGeneratorDialog = false
                viewModel.resetAiExamState()
            },
        )
    }
}

@Composable
private fun AiExamPromoCard(
    onClick: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_exam_promo_card"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.secondary,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondary,
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Crear examen con IA",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = "Sube fotos de tus apuntes, imágenes o PDFs y genera preguntas automáticamente.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.88f),
                )
            }
            Button(
                onClick = onClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("open_ai_exam_generator_button"),
            ) {
                Text("Subir")
            }
        }
    }
}

@Composable
private fun ExamMetricBanner(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun BuiltInExamCard(
    exam: BuiltInExam,
    onStart: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("builtin_exam_card_${exam.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.School,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(50),
                ) {
                    Text(
                        text = exam.subject,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
                Text(
                    text = exam.title,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "${exam.questions.size} preguntas · ${exam.durationMinutes} min",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Button(
                onClick = onStart,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("start_builtin_exam_${exam.id}"),
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("Iniciar")
            }
        }
    }
}

@Composable
private fun CustomDeckCard(
    deck: ExamDeck,
    onInspect: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.size(46.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.MenuBook,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(deck.subject, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text(deck.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Duración: ${deck.durationMinutes} min",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FilledTonalButton(
                onClick = onInspect,
                modifier = Modifier.height(48.dp),
            ) {
                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Abrir")
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = "Eliminar examen")
            }
        }
    }
}

@Composable
private fun AttemptHistoryCard(attempt: ExamAttempt) {
    val pct = ((attempt.score * 100.0) / attempt.totalQuestions.coerceAtLeast(1L)).toInt()
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = if (attempt.passed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(attempt.deckTitle, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${attempt.subject} · ${attempt.score}/${attempt.totalQuestions} aciertos · ${attempt.elapsedSeconds}s",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Surface(
                color = if (attempt.passed) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(50),
            ) {
                Text(
                    text = "$pct%",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (attempt.passed) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun CreateExamDeckDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, Long) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var durationText by remember { mutableStateOf("15") }
    val duration = durationText.toLongOrNull()?.coerceIn(1L, 180L) ?: 15L
    val isValid = title.trim().isNotEmpty() && subject.trim().isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Crear examen personalizado") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(80) },
                    label = { Text("Título del examen") },
                    placeholder = { Text("Ej. Parcial de Química") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("deck_title_input"),
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it.take(50) },
                    label = { Text("Materia") },
                    placeholder = { Text("Ej. Química") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("deck_subject_input"),
                )
                OutlinedTextField(
                    value = durationText,
                    onValueChange = { durationText = it.filter { ch -> ch.isDigit() }.take(3) },
                    label = { Text("Tiempo límite (minutos)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title, subject, duration) },
                enabled = isValid,
                modifier = Modifier.testTag("confirm_create_deck_button"),
            ) {
                Text("Crear")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}

@Composable
private fun ManageCustomDeckDialog(
    deck: ExamDeck,
    questions: List<ExamQuestion>,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onStartExam: () -> Unit,
    onAddQuestion: (String, List<String>, Long, String) -> Unit,
    onDeleteQuestion: (String) -> Unit,
) {
    var showAddQuestion by remember { mutableStateOf(false) }

    if (showAddQuestion) {
        AddQuestionDialog(
            onDismiss = { showAddQuestion = false },
            onConfirm = { prompt, options, correctIdx, explanation ->
                onAddQuestion(prompt, options, correctIdx, explanation)
                showAddQuestion = false
            },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(deck.title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "${deck.subject} · ${questions.size} preguntas · ${deck.durationMinutes} min",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (isLoading) {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    }
                } else if (questions.isEmpty()) {
                    Text(
                        text = "Aún no hay preguntas. Agrega la primera para poder iniciar este examen.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    questions.forEachIndexed { idx, q ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${idx + 1}. ${q.prompt}", style = MaterialTheme.typography.labelLarge)
                                    val correctText = q.options.getOrNull(q.correctIndex.toInt()) ?: ""
                                    Text(
                                        text = "Correcta: $correctText",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.tertiary,
                                    )
                                }
                                IconButton(onClick = { onDeleteQuestion(q.id) }) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Eliminar pregunta")
                                }
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = { showAddQuestion = true },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Agregar pregunta")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onStartExam,
                enabled = questions.isNotEmpty(),
            ) {
                Text("Iniciar examen")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        },
    )
}

@Composable
private fun AddQuestionDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, List<String>, Long, String) -> Unit,
) {
    var prompt by remember { mutableStateOf("") }
    var optA by remember { mutableStateOf("") }
    var optB by remember { mutableStateOf("") }
    var optC by remember { mutableStateOf("") }
    var optD by remember { mutableStateOf("") }
    var correctIndex by remember { mutableIntStateOf(0) }
    var explanation by remember { mutableStateOf("") }

    val options = listOf(optA, optB, optC, optD).map { it.trim() }.filter { it.isNotEmpty() }
    val safeCorrect = correctIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0))
    val isValid = prompt.trim().isNotEmpty() && options.size >= 2

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nueva pregunta") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it.take(300) },
                    label = { Text("Pregunta") },
                    modifier = Modifier.fillMaxWidth(),
                )
                listOf(
                    0 to Pair("Opción A *", optA),
                    1 to Pair("Opción B *", optB),
                    2 to Pair("Opción C (opcional)", optC),
                    3 to Pair("Opción D (opcional)", optD),
                ).forEach { (idx, pair) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        RadioButton(
                            selected = correctIndex == idx,
                            onClick = { correctIndex = idx },
                        )
                        OutlinedTextField(
                            value = pair.second,
                            onValueChange = { newVal ->
                                when (idx) {
                                    0 -> optA = newVal.take(120)
                                    1 -> optB = newVal.take(120)
                                    2 -> optC = newVal.take(120)
                                    else -> optD = newVal.take(120)
                                }
                            },
                            label = { Text(pair.first) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                OutlinedTextField(
                    value = explanation,
                    onValueChange = { explanation = it.take(300) },
                    label = { Text("Explicación (opcional)") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(prompt, options, safeCorrect.toLong(), explanation) },
                enabled = isValid,
            ) {
                Text("Agregar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}
