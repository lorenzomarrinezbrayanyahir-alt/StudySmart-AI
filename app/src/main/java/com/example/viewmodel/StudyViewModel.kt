package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiNoteAttachment
import com.example.ai.ExamAiGenerator
import com.example.data.BuiltInExam
import com.example.data.EstudiaRepository
import com.example.data.StarterStudyContent
import com.example.data.model.CustomWordPack
import com.example.data.model.ExamAttempt
import com.example.data.model.ExamDeck
import com.example.data.model.ExamQuestion
import com.example.data.model.StudyBlock
import com.example.data.model.StudyPriority
import com.example.data.model.WordSearchScore
import com.example.data.model.WordSearchStreak
import com.example.ui.state.UiState
import com.example.wordsearch.GridCell
import com.example.wordsearch.WordSearchEngine
import com.example.wordsearch.WordSearchPuzzle
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar

enum class PomodoroMode(val label: String, val minutes: Int) {
    FOCUS("Enfoque 25m", 25),
    DEEP_STUDY("Bloque 45m", 45),
    SHORT_BREAK("Descanso 5m", 5),
    LONG_BREAK("Pausa 15m", 15),
}

data class PomodoroState(
    val mode: PomodoroMode = PomodoroMode.FOCUS,
    val totalSeconds: Int = PomodoroMode.FOCUS.minutes * 60,
    val remainingSeconds: Int = PomodoroMode.FOCUS.minutes * 60,
    val isRunning: Boolean = false,
    val linkedBlockId: String? = null,
    val linkedBlockTitle: String? = null,
    val completedCycles: Int = 0,
)

data class ActiveExamSession(
    val title: String,
    val subject: String,
    val questions: List<ExamQuestion>,
    val currentIndex: Int = 0,
    val selectedAnswers: Map<Int, Int> = emptyMap(),
    val flaggedIndices: Set<Int> = emptySet(),
    val totalSeconds: Int,
    val remainingSeconds: Int,
    val isSubmitted: Boolean = false,
    val score: Int = 0,
) {
    val elapsedSeconds: Int get() = (totalSeconds - remainingSeconds).coerceAtLeast(1)
}

data class WordSearchGameState(
    val puzzle: WordSearchPuzzle,
    val sourceWords: List<String>,
    val foundWords: Set<String> = emptySet(),
    val hintCell: GridCell? = null,
    val hintsUsed: Int = 0,
    val elapsedSeconds: Int = 0,
    val isCompleted: Boolean = false,
    val lastPointsEarned: Int = 0,
)

data class AiExamGenState(
    val attachments: List<AiNoteAttachment> = emptyList(),
    val notesText: String = "",
    val questionCount: Int = 8,
    val difficulty: String = "Intermedio",
    val isGenerating: Boolean = false,
    val errorMessage: String? = null,
    val generatedDeck: ExamDeck? = null,
    val generatedQuestions: List<ExamQuestion> = emptyList(),
)

class StudyViewModel(
    private val repository: EstudiaRepository,
    private val currentUserId: String,
    private val aiGenerator: ExamAiGenerator? = null,
) : ViewModel() {

    private companion object {
        const val TAG = "StudyViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }

    private fun <T> Flow<T>.toUiStateFlow(errorLabel: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, errorLabel, rootError)
                emit(UiState.Error(rootError.localizedMessage ?: errorLabel))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading,
            )

    val studyBlocksState: StateFlow<UiState<List<StudyBlock>>> =
        repository.observeStudyBlocks(currentUserId)
            .toUiStateFlow("Error al cargar bloques de estudio")

    val examDecksState: StateFlow<UiState<List<ExamDeck>>> =
        repository.observeExamDecks(currentUserId)
            .toUiStateFlow("Error al cargar exámenes personalizados")

    val examAttemptsState: StateFlow<UiState<List<ExamAttempt>>> =
        repository.observeExamAttempts(currentUserId)
            .toUiStateFlow("Error al cargar historial de exámenes")

    val wordSearchScoresState: StateFlow<UiState<List<WordSearchScore>>> =
        repository.observeWordSearchScores(currentUserId)
            .toUiStateFlow("Error al cargar puntajes de sopa de letras")

    val customWordPacksState: StateFlow<UiState<List<CustomWordPack>>> =
        repository.observeCustomWordPacks(currentUserId)
            .toUiStateFlow("Error al cargar paquetes de palabras")

    val wordSearchStreakState: StateFlow<UiState<WordSearchStreak>> =
        repository.observeWordSearchStreak(currentUserId)
            .toUiStateFlow("Error al cargar racha de sopa de letras")

    private val _inspectedDeckId = MutableStateFlow<String?>(null)
    val inspectedDeckId: StateFlow<String?> = _inspectedDeckId.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val inspectedDeckQuestionsState: StateFlow<UiState<List<ExamQuestion>>> =
        _inspectedDeckId.flatMapLatest { deckId ->
            if (deckId.isNullOrBlank()) {
                flowOf(emptyList())
            } else {
                repository.observeDeckQuestions(currentUserId, deckId)
            }
        }.toUiStateFlow("Error al cargar preguntas del examen")

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    // ---- PLANNER & POMODORO ----

    private val _selectedDayOfWeek = MutableStateFlow(currentIsoDayOfWeek())
    val selectedDayOfWeek: StateFlow<Long> = _selectedDayOfWeek.asStateFlow()

    private val _pomodoroState = MutableStateFlow(PomodoroState())
    val pomodoroState: StateFlow<PomodoroState> = _pomodoroState.asStateFlow()
    private var pomodoroJob: Job? = null

    fun selectDayOfWeek(day: Long) {
        _selectedDayOfWeek.value = day.coerceIn(1L, 7L)
    }

    fun setPomodoroMode(mode: PomodoroMode) {
        pomodoroJob?.cancel()
        val secs = mode.minutes * 60
        _pomodoroState.update {
            it.copy(
                mode = mode,
                totalSeconds = secs,
                remainingSeconds = secs,
                isRunning = false,
            )
        }
    }

    fun linkBlockToPomodoro(block: StudyBlock) {
        pomodoroJob?.cancel()
        val minutes = block.durationMinutes.toInt().coerceIn(5, 120)
        val secs = minutes * 60
        _pomodoroState.update {
            it.copy(
                mode = PomodoroMode.FOCUS,
                totalSeconds = secs,
                remainingSeconds = secs,
                isRunning = true,
                linkedBlockId = block.id,
                linkedBlockTitle = block.title,
            )
        }
        startPomodoroTicker()
        emitMessage("Temporizador vinculado a: ${block.title}")
    }

    fun togglePomodoroRunning() {
        val current = _pomodoroState.value
        if (current.isRunning) {
            pomodoroJob?.cancel()
            _pomodoroState.update { it.copy(isRunning = false) }
        } else {
            _pomodoroState.update { it.copy(isRunning = true) }
            startPomodoroTicker()
        }
    }

    fun resetPomodoro() {
        pomodoroJob?.cancel()
        _pomodoroState.update {
            it.copy(
                remainingSeconds = it.totalSeconds,
                isRunning = false,
            )
        }
    }

    fun finishPomodoroEarly() {
        val state = _pomodoroState.value
        val elapsedMins = ((state.totalSeconds - state.remainingSeconds) / 60).coerceAtLeast(1)
        pomodoroJob?.cancel()
        completeFocusCycle(elapsedMins)
    }

    private fun startPomodoroTicker() {
        pomodoroJob?.cancel()
        pomodoroJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val state = _pomodoroState.value
                if (!state.isRunning) break
                if (state.remainingSeconds <= 1) {
                    val completedMins = (state.totalSeconds / 60).coerceAtLeast(1)
                    completeFocusCycle(completedMins)
                    break
                } else {
                    _pomodoroState.update { it.copy(remainingSeconds = it.remainingSeconds - 1) }
                }
            }
        }
    }

    private fun completeFocusCycle(minutesEarned: Int) {
        val prev = _pomodoroState.value
        val isFocus = prev.mode == PomodoroMode.FOCUS || prev.mode == PomodoroMode.DEEP_STUDY
        val nextMode = if (isFocus) PomodoroMode.SHORT_BREAK else PomodoroMode.FOCUS
        val nextSecs = nextMode.minutes * 60
        _pomodoroState.update {
            it.copy(
                mode = nextMode,
                totalSeconds = nextSecs,
                remainingSeconds = nextSecs,
                isRunning = false,
                completedCycles = if (isFocus) it.completedCycles + 1 else it.completedCycles,
            )
        }

        if (isFocus && !prev.linkedBlockId.isNullOrBlank()) {
            val blocks = (studyBlocksState.value as? UiState.Success)?.data.orEmpty()
            val linked = blocks.firstOrNull { it.id == prev.linkedBlockId }
            val newTotal = (linked?.focusMinutesLogged ?: 0L) + minutesEarned.toLong()
            viewModelScope.launch {
                repository.logFocusMinutes(
                    blockId = prev.linkedBlockId,
                    newTotalMinutes = newTotal,
                    markCompleted = true,
                ).onSuccess {
                    emitMessage("¡Bloque completado! +$minutesEarned min registrados.")
                }.onFailure {
                    emitMessage("Sesión terminada (no se pudo sincronizar minutos).")
                }
            }
        } else {
            emitMessage(
                if (isFocus) "¡Sesión de enfoque terminada! Toma un descanso."
                else "Descanso finalizado. ¡Listo para continuar!"
            )
        }
    }

    fun addStudyBlock(
        title: String,
        subject: String,
        dayOfWeek: Long,
        startTime: String,
        durationMinutes: Long,
        priority: StudyPriority,
    ) {
        viewModelScope.launch {
            repository.addStudyBlock(title, subject, dayOfWeek, startTime, durationMinutes, priority)
                .onSuccess { emitMessage("Bloque de estudio guardado") }
                .onFailure { emitMessage(it.localizedMessage ?: "No se pudo guardar el bloque") }
        }
    }

    fun toggleBlockCompleted(blockId: String, completed: Boolean) {
        viewModelScope.launch {
            repository.toggleStudyBlockCompleted(blockId, completed)
                .onFailure { emitMessage("No se pudo actualizar el bloque") }
        }
    }

    fun deleteStudyBlock(blockId: String) {
        viewModelScope.launch {
            repository.deleteStudyBlock(blockId)
                .onSuccess { emitMessage("Bloque eliminado") }
                .onFailure { emitMessage("No se pudo eliminar el bloque") }
        }
    }

    // ---- AI EXAM GENERATION ----

    private val _aiExamGenState = MutableStateFlow(AiExamGenState())
    val aiExamGenState: StateFlow<AiExamGenState> = _aiExamGenState.asStateFlow()

    fun updateAiNotesText(text: String) {
        _aiExamGenState.update { it.copy(notesText = text.take(4000), errorMessage = null) }
    }

    fun setAiQuestionCount(count: Int) {
        _aiExamGenState.update { it.copy(questionCount = count.coerceIn(3, 15)) }
    }

    fun setAiDifficulty(difficulty: String) {
        _aiExamGenState.update { it.copy(difficulty = difficulty) }
    }

    fun addAiAttachments(newItems: List<AiNoteAttachment>) {
        if (newItems.isEmpty()) return
        _aiExamGenState.update { state ->
            val merged = (state.attachments + newItems).take(8)
            state.copy(attachments = merged, errorMessage = null)
        }
    }

    fun addAiCapturedBitmap(bitmap: Bitmap) {
        val item = AiNoteAttachment(
            id = "cam_${System.nanoTime()}",
            displayName = "Foto de apuntes ${(_aiExamGenState.value.attachments.size + 1)}",
            mimeType = "image/jpeg",
            capturedBitmap = bitmap,
        )
        addAiAttachments(listOf(item))
    }

    fun removeAiAttachment(attachmentId: String) {
        _aiExamGenState.update { state ->
            state.copy(attachments = state.attachments.filterNot { it.id == attachmentId })
        }
    }

    fun resetAiExamState() {
        _aiExamGenState.value = AiExamGenState()
    }

    fun generateExamFromNotes() {
        val generator = aiGenerator
        if (generator == null) {
            _aiExamGenState.update {
                it.copy(errorMessage = "El generador de IA no está disponible en este momento.")
            }
            return
        }
        val snapshot = _aiExamGenState.value
        if (snapshot.isGenerating) return
        if (snapshot.attachments.isEmpty() && snapshot.notesText.trim().isEmpty()) {
            _aiExamGenState.update {
                it.copy(errorMessage = "Sube al menos una imagen, foto, PDF o escribe tus apuntes.")
            }
            return
        }

        _aiExamGenState.update {
            it.copy(
                isGenerating = true,
                errorMessage = null,
                generatedDeck = null,
                generatedQuestions = emptyList(),
            )
        }

        viewModelScope.launch {
            try {
                val draft = generator.generateExam(
                    attachments = snapshot.attachments,
                    notesOrTopic = snapshot.notesText,
                    questionCount = snapshot.questionCount,
                    difficulty = snapshot.difficulty,
                )
                val savedResult = repository.saveGeneratedExamDeck(
                    title = draft.title,
                    subject = draft.subject,
                    durationMinutes = draft.durationMinutes.toLong(),
                    questions = draft.questions,
                )
                savedResult.onSuccess { (deck, savedQuestions) ->
                    _aiExamGenState.update {
                        it.copy(
                            isGenerating = false,
                            generatedDeck = deck,
                            generatedQuestions = savedQuestions,
                            errorMessage = null,
                        )
                    }
                    emitMessage("¡Examen '${deck.title}' creado con ${savedQuestions.size} preguntas!")
                }.onFailure { err ->
                    _aiExamGenState.update {
                        it.copy(
                            isGenerating = false,
                            errorMessage = err.localizedMessage ?: "La IA generó el examen, pero no se pudo guardar en la nube.",
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI exam generation failed", e)
                _aiExamGenState.update {
                    it.copy(
                        isGenerating = false,
                        errorMessage = e.localizedMessage ?: "No se pudo generar el examen con IA.",
                    )
                }
            }
        }
    }

    fun launchGeneratedExam() {
        val state = _aiExamGenState.value
        val deck = state.generatedDeck ?: return
        val questions = state.generatedQuestions
        if (questions.isEmpty()) return
        _aiExamGenState.value = AiExamGenState()
        startCustomExam(deck, questions)
    }

    // ---- EXAMS & CUSTOM DECKS ----

    private val _activeExamSession = MutableStateFlow<ActiveExamSession?>(null)
    val activeExamSession: StateFlow<ActiveExamSession?> = _activeExamSession.asStateFlow()
    private var examTimerJob: Job? = null

    fun inspectCustomDeck(deckId: String?) {
        _inspectedDeckId.value = deckId
    }

    fun startBuiltInExam(exam: BuiltInExam) {
        startExamWithQuestions(
            title = exam.title,
            subject = exam.subject,
            durationMinutes = exam.durationMinutes,
            questions = exam.questions,
        )
    }

    fun startCustomExam(deck: ExamDeck, questions: List<ExamQuestion>) {
        if (questions.isEmpty()) {
            emitMessage("Agrega al menos una pregunta antes de iniciar este examen.")
            return
        }
        startExamWithQuestions(
            title = deck.title,
            subject = deck.subject,
            durationMinutes = deck.durationMinutes.toInt(),
            questions = questions,
        )
    }

    private fun startExamWithQuestions(
        title: String,
        subject: String,
        durationMinutes: Int,
        questions: List<ExamQuestion>,
    ) {
        val totalSecs = (durationMinutes.coerceIn(1, 180)) * 60
        _activeExamSession.value = ActiveExamSession(
            title = title,
            subject = subject,
            questions = questions,
            totalSeconds = totalSecs,
            remainingSeconds = totalSecs,
        )
        startExamTimer()
    }

    private fun startExamTimer() {
        examTimerJob?.cancel()
        examTimerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val session = _activeExamSession.value ?: break
                if (session.isSubmitted) break
                if (session.remainingSeconds <= 1) {
                    _activeExamSession.update { it?.copy(remainingSeconds = 0) }
                    submitExam()
                    break
                } else {
                    _activeExamSession.update { it?.copy(remainingSeconds = it.remainingSeconds - 1) }
                }
            }
        }
    }

    fun selectExamAnswer(questionIndex: Int, optionIndex: Int) {
        _activeExamSession.update { session ->
            if (session == null || session.isSubmitted) return@update session
            session.copy(selectedAnswers = session.selectedAnswers + (questionIndex to optionIndex))
        }
    }

    fun goToExamQuestion(index: Int) {
        _activeExamSession.update { session ->
            if (session == null) return@update null
            session.copy(currentIndex = index.coerceIn(0, (session.questions.size - 1).coerceAtLeast(0)))
        }
    }

    fun toggleFlagQuestion(index: Int) {
        _activeExamSession.update { session ->
            if (session == null || session.isSubmitted) return@update session
            val next = if (index in session.flaggedIndices) {
                session.flaggedIndices - index
            } else {
                session.flaggedIndices + index
            }
            session.copy(flaggedIndices = next)
        }
    }

    fun submitExam() {
        val session = _activeExamSession.value ?: return
        if (session.isSubmitted) return
        examTimerJob?.cancel()

        val score = session.questions.indices.count { idx ->
            session.selectedAnswers[idx]?.toLong() == session.questions[idx].correctIndex
        }
        val finished = session.copy(isSubmitted = true, score = score)
        _activeExamSession.value = finished

        viewModelScope.launch {
            repository.saveExamAttempt(
                deckTitle = finished.title,
                subject = finished.subject,
                score = score.toLong(),
                totalQuestions = finished.questions.size.toLong(),
                elapsedSeconds = finished.elapsedSeconds.toLong(),
            ).onFailure {
                emitMessage("No se pudo guardar el resultado en la nube")
            }
        }
    }

    fun exitExamSession() {
        examTimerJob?.cancel()
        _activeExamSession.value = null
    }

    fun createExamDeck(title: String, subject: String, durationMinutes: Long, onCreated: (String) -> Unit = {}) {
        viewModelScope.launch {
            repository.createExamDeck(title, subject, durationMinutes)
                .onSuccess { newId ->
                    emitMessage("Examen creado. ¡Agrega tus preguntas!")
                    onCreated(newId)
                }
                .onFailure { emitMessage(it.localizedMessage ?: "No se pudo crear el examen") }
        }
    }

    fun addExamQuestion(
        deckId: String,
        prompt: String,
        options: List<String>,
        correctIndex: Long,
        explanation: String,
    ) {
        viewModelScope.launch {
            repository.addExamQuestion(deckId, prompt, options, correctIndex, explanation)
                .onSuccess { emitMessage("Pregunta agregada") }
                .onFailure { emitMessage(it.localizedMessage ?: "No se pudo agregar la pregunta") }
        }
    }

    fun deleteExamDeck(deckId: String) {
        viewModelScope.launch {
            if (_inspectedDeckId.value == deckId) {
                _inspectedDeckId.value = null
            }
            repository.deleteExamDeck(deckId)
                .onSuccess { emitMessage("Examen eliminado") }
                .onFailure { emitMessage("No se pudo eliminar el examen") }
        }
    }

    fun deleteExamQuestion(deckId: String, questionId: String) {
        viewModelScope.launch {
            repository.deleteExamQuestion(deckId, questionId)
                .onSuccess { emitMessage("Pregunta eliminada") }
                .onFailure { emitMessage("No se pudo eliminar la pregunta") }
        }
    }

    // ---- WORD SEARCH (SOPA DE LETRAS) ----

    private val initialCategory = StarterStudyContent.wordSearchCategories.first()
    private val _wordSearchGame = MutableStateFlow(
        WordSearchGameState(
            puzzle = WordSearchEngine.generatePuzzle(initialCategory.title, initialCategory.words),
            sourceWords = initialCategory.words,
        )
    )
    val wordSearchGame: StateFlow<WordSearchGameState> = _wordSearchGame.asStateFlow()
    private var wordSearchTimerJob: Job? = null
    private var isWordSearchTabVisible = false

    fun setWordSearchActive(visible: Boolean) {
        isWordSearchTabVisible = visible
        if (visible && !_wordSearchGame.value.isCompleted) {
            ensureWordSearchTimerRunning()
        } else {
            wordSearchTimerJob?.cancel()
        }
    }

    private fun ensureWordSearchTimerRunning() {
        if (wordSearchTimerJob?.isActive == true) return
        wordSearchTimerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val state = _wordSearchGame.value
                if (!isWordSearchTabVisible || state.isCompleted) break
                _wordSearchGame.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1) }
            }
        }
    }

    fun startWordSearch(title: String, words: List<String>) {
        wordSearchTimerJob?.cancel()
        val puzzle = WordSearchEngine.generatePuzzle(title, words)
        _wordSearchGame.value = WordSearchGameState(
            puzzle = puzzle,
            sourceWords = words,
        )
        if (isWordSearchTabVisible) {
            ensureWordSearchTimerRunning()
        }
    }

    fun restartCurrentPuzzle() {
        val current = _wordSearchGame.value
        val streak = (wordSearchStreakState.value as? UiState.Success)?.data
        if (streak != null && streak.streakEnabled && current.foundWords.isNotEmpty() && !current.isCompleted && streak.currentStreak > 0L) {
            viewModelScope.launch {
                repository.upsertWordSearchStreak(
                    streakEnabled = true,
                    currentStreak = 0L,
                    bestStreak = streak.bestStreak,
                )
            }
            emitMessage("Racha reiniciada al cambiar de tablero antes de terminarlo")
        }
        startWordSearch(current.puzzle.categoryTitle, current.sourceWords)
    }

    fun toggleWordSearchStreak(enabled: Boolean) {
        val current = (wordSearchStreakState.value as? UiState.Success)?.data ?: WordSearchStreak()
        viewModelScope.launch {
            repository.upsertWordSearchStreak(
                streakEnabled = enabled,
                currentStreak = current.currentStreak,
                bestStreak = current.bestStreak,
            ).onSuccess {
                emitMessage(
                    if (enabled) "¡Rachas ganadas activadas! Suma bonos por victorias seguidas."
                    else "Modo de rachas pausado."
                )
            }.onFailure {
                emitMessage("No se pudo actualizar la configuración de rachas")
            }
        }
    }

    fun submitWordSelection(selectedCells: List<GridCell>): Boolean {
        val state = _wordSearchGame.value
        if (state.isCompleted || selectedCells.size < 3) return false

        val matched = state.puzzle.placedWords.firstOrNull { placed ->
            placed.normalizedWord !in state.foundWords &&
                (placed.cells == selectedCells || placed.cells.asReversed() == selectedCells)
        } ?: return false

        val nextFound = state.foundWords + matched.normalizedWord
        val allFound = nextFound.size >= state.puzzle.placedWords.size
        val streak = (wordSearchStreakState.value as? UiState.Success)?.data ?: WordSearchStreak()

        val nextStreakValue = if (allFound && streak.streakEnabled) streak.currentStreak + 1L else streak.currentStreak
        val nextBestStreak = maxOf(streak.bestStreak, nextStreakValue)
        val streakBonus = if (allFound && streak.streakEnabled) (nextStreakValue * 50L).toInt() else 0

        val earnedPoints = if (allFound) {
            val base = state.puzzle.placedWords.size * 120
            val speedBonus = (300 - state.elapsedSeconds).coerceAtLeast(0)
            val hintPenalty = state.hintsUsed * 40
            (base + speedBonus - hintPenalty + streakBonus).coerceAtLeast(50)
        } else {
            0
        }

        _wordSearchGame.update {
            it.copy(
                foundWords = nextFound,
                hintCell = null,
                isCompleted = allFound,
                lastPointsEarned = earnedPoints,
            )
        }

        if (allFound) {
            wordSearchTimerJob?.cancel()
            val finalState = _wordSearchGame.value
            viewModelScope.launch {
                repository.saveWordSearchScore(
                    category = finalState.puzzle.categoryTitle,
                    wordsFound = finalState.foundWords.size.toLong(),
                    totalWords = finalState.puzzle.placedWords.size.toLong(),
                    elapsedSeconds = finalState.elapsedSeconds.coerceAtLeast(1).toLong(),
                    hintsUsed = finalState.hintsUsed.toLong(),
                    scorePoints = earnedPoints.toLong(),
                )
                if (streak.streakEnabled) {
                    repository.upsertWordSearchStreak(
                        streakEnabled = true,
                        currentStreak = nextStreakValue,
                        bestStreak = nextBestStreak,
                    )
                    emitMessage("¡Racha de $nextStreakValue ganadas! +$streakBonus pts extra")
                }
            }
        }
        return true
    }

    fun useWordHint() {
        val state = _wordSearchGame.value
        if (state.isCompleted) return
        val unfound = state.puzzle.placedWords.firstOrNull { it.normalizedWord !in state.foundWords }
            ?: return
        val firstCell = unfound.cells.firstOrNull() ?: return
        _wordSearchGame.update {
            it.copy(
                hintCell = firstCell,
                hintsUsed = it.hintsUsed + 1,
            )
        }
        emitMessage("Pista: busca '${unfound.displayWord}' desde la casilla resaltada")
    }

    fun addCustomWordPack(title: String, rawWordsInput: String) {
        val words = rawWordsInput
            .split(",", "\n", ";", " ")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        viewModelScope.launch {
            repository.addCustomWordPack(title, words)
                .onSuccess { emitMessage("Lista de palabras guardada") }
                .onFailure { emitMessage(it.localizedMessage ?: "Ingresa entre 3 y 10 palabras (3 a 10 letras)") }
        }
    }

    fun deleteCustomWordPack(packId: String) {
        viewModelScope.launch {
            repository.deleteCustomWordPack(packId)
                .onSuccess { emitMessage("Lista eliminada") }
                .onFailure { emitMessage("No se pudo eliminar la lista") }
        }
    }

    private fun emitMessage(text: String) {
        _messages.tryEmit(text)
    }

    private fun currentIsoDayOfWeek(): Long {
        return when (Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1L
            Calendar.TUESDAY -> 2L
            Calendar.WEDNESDAY -> 3L
            Calendar.THURSDAY -> 4L
            Calendar.FRIDAY -> 5L
            Calendar.SATURDAY -> 6L
            Calendar.SUNDAY -> 7L
            else -> 1L
        }
    }

    override fun onCleared() {
        super.onCleared()
        pomodoroJob?.cancel()
        examTimerJob?.cancel()
        wordSearchTimerJob?.cancel()
    }
}
