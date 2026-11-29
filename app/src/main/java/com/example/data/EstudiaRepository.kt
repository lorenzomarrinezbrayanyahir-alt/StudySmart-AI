package com.example.data

import android.content.Context
import com.example.R
import com.example.ai.GeneratedQuestionDraft
import com.example.data.model.CustomWordPack
import com.example.data.model.ExamAttempt
import com.example.data.model.ExamDeck
import com.example.data.model.ExamQuestion
import com.example.data.model.StudyBlock
import com.example.data.model.StudyPriority
import com.example.data.model.WordSearchScore
import com.example.data.model.WordSearchStreak
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class EstudiaRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("El estudiante debe iniciar sesión con Google antes de acceder a Firestore.")
    }

    private fun <T> observeSubcollection(
        userId: String,
        collectionPath: String,
        queryBuilder: () -> Query,
        mapper: (List<DocumentSnapshot>) -> List<T>,
    ): Flow<List<T>> = flow {
        require(userId.isNotBlank()) { "userId no puede estar vacío" }
        emitAll(
            queryBuilder()
                .snapshots()
                .map { snapshot -> mapper(snapshot.documents) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, collectionPath)
                    }
                    throw error
                }
        )
    }

    // ---- STUDY BLOCKS ----

    fun observeStudyBlocks(userId: String): Flow<List<StudyBlock>> {
        val path = "users/$userId/studyBlocks"
        return observeSubcollection(
            userId = userId,
            collectionPath = path,
            queryBuilder = {
                db.collection("users").document(userId).collection("studyBlocks")
            },
            mapper = { docs ->
                docs.mapNotNull { doc ->
                    doc.toObject(StudyBlock::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.sortedWith(compareBy<StudyBlock> { it.dayOfWeek }.thenBy { it.startTime })
            },
        )
    }

    suspend fun addStudyBlock(
        title: String,
        subject: String,
        dayOfWeek: Long,
        startTime: String,
        durationMinutes: Long,
        priority: StudyPriority,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/studyBlocks"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(80)
            val cleanSubject = subject.trim().take(50)
            val cleanTime = startTime.trim().take(10)
            require(cleanTitle.isNotEmpty()) { "El título del bloque es obligatorio." }
            require(cleanSubject.isNotEmpty()) { "La materia es obligatoria." }
            require(dayOfWeek in 1L..7L) { "Día inválido." }
            require(cleanTime.length in 4..10) { "Hora inválida." }
            require(durationMinutes in 5L..300L) { "Duración entre 5 y 300 min." }

            val docRef = db.collection("users").document(uid).collection("studyBlocks").document()
            docPath = docRef.path
            val payload = mapOf(
                "title" to cleanTitle,
                "subject" to cleanSubject,
                "dayOfWeek" to dayOfWeek,
                "startTime" to cleanTime,
                "durationMinutes" to durationMinutes,
                "completed" to false,
                "focusMinutesLogged" to 0L,
                "priority" to priority.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleStudyBlockCompleted(blockId: String, completed: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/studyBlocks/$blockId"
        return try {
            val uid = requireUserId()
            require(blockId.isNotBlank()) { "ID de bloque inválido." }
            val docRef = db.collection("users").document(uid).collection("studyBlocks").document(blockId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "completed" to completed,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun logFocusMinutes(blockId: String, newTotalMinutes: Long, markCompleted: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/studyBlocks/$blockId"
        return try {
            val uid = requireUserId()
            require(blockId.isNotBlank()) { "ID de bloque inválido." }
            val clampedMinutes = newTotalMinutes.coerceIn(0L, 10000L)
            val docRef = db.collection("users").document(uid).collection("studyBlocks").document(blockId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "focusMinutesLogged" to clampedMinutes,
                    "completed" to markCompleted,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteStudyBlock(blockId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/studyBlocks/$blockId"
        return try {
            val uid = requireUserId()
            require(blockId.isNotBlank()) { "ID de bloque inválido." }
            val docRef = db.collection("users").document(uid).collection("studyBlocks").document(blockId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // ---- EXAM DECKS & QUESTIONS ----

    fun observeExamDecks(userId: String): Flow<List<ExamDeck>> {
        val path = "users/$userId/examDecks"
        return observeSubcollection(
            userId = userId,
            collectionPath = path,
            queryBuilder = {
                db.collection("users").document(userId).collection("examDecks")
            },
            mapper = { docs ->
                docs.mapNotNull { doc ->
                    doc.toObject(ExamDeck::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.sortedByDescending { it.createdAt?.seconds ?: 0L }
            },
        )
    }

    fun observeDeckQuestions(userId: String, deckId: String): Flow<List<ExamQuestion>> {
        val path = "users/$userId/examDecks/$deckId/questions"
        return observeSubcollection(
            userId = userId,
            collectionPath = path,
            queryBuilder = {
                db.collection("users").document(userId)
                    .collection("examDecks").document(deckId)
                    .collection("questions")
            },
            mapper = { docs ->
                docs.mapNotNull { doc ->
                    doc.toObject(ExamQuestion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.sortedBy { it.createdAt?.seconds ?: 0L }
            },
        )
    }

    suspend fun createExamDeck(title: String, subject: String, durationMinutes: Long): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/examDecks"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(80)
            val cleanSubject = subject.trim().take(50)
            require(cleanTitle.isNotEmpty()) { "El título del examen es obligatorio." }
            require(cleanSubject.isNotEmpty()) { "La materia es obligatoria." }
            require(durationMinutes in 1L..180L) { "Duración entre 1 y 180 minutos." }

            val docRef = db.collection("users").document(uid).collection("examDecks").document()
            docPath = docRef.path
            val payload = mapOf(
                "title" to cleanTitle,
                "subject" to cleanSubject,
                "durationMinutes" to durationMinutes,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveGeneratedExamDeck(
        title: String,
        subject: String,
        durationMinutes: Long,
        questions: List<GeneratedQuestionDraft>,
    ): Result<Pair<ExamDeck, List<ExamQuestion>>> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/examDecks"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(80).ifEmpty { "Examen generado con IA" }
            val cleanSubject = subject.trim().take(50).ifEmpty { "Apuntes IA" }
            val safeDuration = durationMinutes.coerceIn(1L, 180L)

            val sanitizedQuestions = questions.mapNotNull { q ->
                val cleanPrompt = q.prompt.trim().take(300)
                val cleanOptions = q.options.map { it.trim().take(120) }.filter { it.isNotEmpty() }.take(4)
                if (cleanPrompt.isEmpty() || cleanOptions.size < 2) return@mapNotNull null
                val safeCorrect = q.correctIndex.coerceIn(0, cleanOptions.size - 1).toLong()
                val cleanExplanation = q.explanation.trim().take(300)
                Triple(cleanPrompt, cleanOptions, safeCorrect to cleanExplanation)
            }
            require(sanitizedQuestions.isNotEmpty()) { "No hay preguntas válidas para guardar." }

            val deckRef = db.collection("users").document(uid).collection("examDecks").document()
            docPath = deckRef.path
            val batch = db.batch()
            batch.set(
                deckRef,
                mapOf(
                    "title" to cleanTitle,
                    "subject" to cleanSubject,
                    "durationMinutes" to safeDuration,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )

            val savedQuestions = sanitizedQuestions.map { (prompt, options, pair) ->
                val (correctIdx, explanation) = pair
                val qRef = deckRef.collection("questions").document()
                batch.set(
                    qRef,
                    mapOf(
                        "prompt" to prompt,
                        "options" to options,
                        "correctIndex" to correctIdx,
                        "explanation" to explanation,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                ExamQuestion(
                    id = qRef.id,
                    prompt = prompt,
                    options = options,
                    correctIndex = correctIdx,
                    explanation = explanation,
                )
            }

            batch.commit().await()
            val savedDeck = ExamDeck(
                id = deckRef.id,
                title = cleanTitle,
                subject = cleanSubject,
                durationMinutes = safeDuration,
            )
            Result.success(savedDeck to savedQuestions)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addExamQuestion(
        deckId: String,
        prompt: String,
        options: List<String>,
        correctIndex: Long,
        explanation: String,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/examDecks/$deckId/questions"
        return try {
            val uid = requireUserId()
            require(deckId.isNotBlank()) { "ID de examen inválido." }
            val cleanPrompt = prompt.trim().take(300)
            val cleanOptions = options.map { it.trim() }.filter { it.isNotEmpty() }.take(4)
            val cleanExplanation = explanation.trim().take(300)
            require(cleanPrompt.isNotEmpty()) { "La pregunta es obligatoria." }
            require(cleanOptions.size in 2..4) { "Agrega entre 2 y 4 opciones." }
            require(correctIndex in 0L until cleanOptions.size.toLong()) { "Índice de respuesta inválido." }

            val docRef = db.collection("users").document(uid)
                .collection("examDecks").document(deckId)
                .collection("questions").document()
            docPath = docRef.path
            val payload = mapOf(
                "prompt" to cleanPrompt,
                "options" to cleanOptions,
                "correctIndex" to correctIndex,
                "explanation" to cleanExplanation,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteExamDeck(deckId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/examDecks/$deckId"
        return try {
            val uid = requireUserId()
            require(deckId.isNotBlank()) { "ID de examen inválido." }
            val deckRef = db.collection("users").document(uid).collection("examDecks").document(deckId)
            docPath = deckRef.path
            // Clean up child questions first so no orphan subcollection documents remain
            val childDocs = deckRef.collection("questions").get().await()
            for (child in childDocs.documents) {
                child.reference.delete().await()
            }
            deckRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteExamQuestion(deckId: String, questionId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/examDecks/$deckId/questions/$questionId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("examDecks").document(deckId)
                .collection("questions").document(questionId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // ---- EXAM ATTEMPTS ----

    fun observeExamAttempts(userId: String): Flow<List<ExamAttempt>> {
        val path = "users/$userId/examAttempts"
        return observeSubcollection(
            userId = userId,
            collectionPath = path,
            queryBuilder = {
                db.collection("users").document(userId).collection("examAttempts")
            },
            mapper = { docs ->
                docs.mapNotNull { doc ->
                    doc.toObject(ExamAttempt::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.sortedByDescending { it.createdAt?.seconds ?: 0L }
            },
        )
    }

    suspend fun saveExamAttempt(
        deckTitle: String,
        subject: String,
        score: Long,
        totalQuestions: Long,
        elapsedSeconds: Long,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/examAttempts"
        return try {
            val uid = requireUserId()
            val cleanTitle = deckTitle.trim().take(80)
            val cleanSubject = subject.trim().take(50)
            val safeTotal = totalQuestions.coerceIn(1L, 200L)
            val safeScore = score.coerceIn(0L, safeTotal)
            val safeElapsed = elapsedSeconds.coerceIn(0L, 36000L)
            val passed = (safeScore * 100L) >= (safeTotal * 60L)

            val docRef = db.collection("users").document(uid).collection("examAttempts").document()
            docPath = docRef.path
            val payload = mapOf(
                "deckTitle" to cleanTitle,
                "subject" to cleanSubject,
                "score" to safeScore,
                "totalQuestions" to safeTotal,
                "elapsedSeconds" to safeElapsed,
                "passed" to passed,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // ---- WORD SEARCH SCORES & CUSTOM WORD PACKS ----

    fun observeWordSearchScores(userId: String): Flow<List<WordSearchScore>> {
        val path = "users/$userId/wordSearchScores"
        return observeSubcollection(
            userId = userId,
            collectionPath = path,
            queryBuilder = {
                db.collection("users").document(userId).collection("wordSearchScores")
            },
            mapper = { docs ->
                docs.mapNotNull { doc ->
                    doc.toObject(WordSearchScore::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.sortedByDescending { it.createdAt?.seconds ?: 0L }
            },
        )
    }

    suspend fun saveWordSearchScore(
        category: String,
        wordsFound: Long,
        totalWords: Long,
        elapsedSeconds: Long,
        hintsUsed: Long,
        scorePoints: Long,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/wordSearchScores"
        return try {
            val uid = requireUserId()
            val cleanCategory = category.trim().take(60).ifEmpty { "General" }
            val safeTotal = totalWords.coerceIn(1L, 30L)
            val safeFound = wordsFound.coerceIn(1L, safeTotal)
            val safeElapsed = elapsedSeconds.coerceIn(1L, 36000L)
            val safeHints = hintsUsed.coerceIn(0L, 30L)
            val safePoints = scorePoints.coerceIn(0L, 100000L)

            val docRef = db.collection("users").document(uid).collection("wordSearchScores").document()
            docPath = docRef.path
            val payload = mapOf(
                "category" to cleanCategory,
                "wordsFound" to safeFound,
                "totalWords" to safeTotal,
                "elapsedSeconds" to safeElapsed,
                "hintsUsed" to safeHints,
                "scorePoints" to safePoints,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observeCustomWordPacks(userId: String): Flow<List<CustomWordPack>> {
        val path = "users/$userId/customWordPacks"
        return observeSubcollection(
            userId = userId,
            collectionPath = path,
            queryBuilder = {
                db.collection("users").document(userId).collection("customWordPacks")
            },
            mapper = { docs ->
                docs.mapNotNull { doc ->
                    doc.toObject(CustomWordPack::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.sortedByDescending { it.createdAt?.seconds ?: 0L }
            },
        )
    }

    suspend fun addCustomWordPack(title: String, rawWords: List<String>): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/customWordPacks"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(60)
            val cleanWords = rawWords
                .map { it.trim().uppercase().filter { ch -> ch.isLetter() } }
                .filter { it.length in 3..10 }
                .distinct()
                .take(10)
            require(cleanTitle.isNotEmpty()) { "El título del paquete es obligatorio." }
            require(cleanWords.size in 3..12) { "Ingresa entre 3 y 10 palabras válidas (3 a 10 letras)." }

            val docRef = db.collection("users").document(uid).collection("customWordPacks").document()
            docPath = docRef.path
            val payload = mapOf(
                "title" to cleanTitle,
                "words" to cleanWords,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomWordPack(packId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/customWordPacks/$packId"
        return try {
            val uid = requireUserId()
            require(packId.isNotBlank()) { "ID de paquete inválido." }
            val docRef = db.collection("users").document(uid).collection("customWordPacks").document(packId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // ---- WORD SEARCH STREAKS ----

    fun observeWordSearchStreak(userId: String): Flow<WordSearchStreak> = flow {
        require(userId.isNotBlank()) { "userId no puede estar vacío" }
        val docRef = db.collection("users").document(userId).collection("gameStats").document("wordSearch")
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    snapshot.toObject(WordSearchStreak::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: WordSearchStreak(id = "wordSearch")
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertWordSearchStreak(
        streakEnabled: Boolean,
        currentStreak: Long,
        bestStreak: Long,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/gameStats/wordSearch"
        return try {
            val uid = requireUserId()
            val safeCurrent = currentStreak.coerceIn(0L, 10000L)
            val safeBest = bestStreak.coerceIn(safeCurrent, 10000L)
            val docRef = db.collection("users").document(uid).collection("gameStats").document("wordSearch")
            docPath = docRef.path
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                docRef.set(
                    mapOf(
                        "streakEnabled" to streakEnabled,
                        "currentStreak" to safeCurrent,
                        "bestStreak" to safeBest,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "streakEnabled" to streakEnabled,
                        "currentStreak" to safeCurrent,
                        "bestStreak" to safeBest,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
