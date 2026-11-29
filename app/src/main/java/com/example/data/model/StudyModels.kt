package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class StudyPriority(val label: String) {
    ALTA("Alta"),
    MEDIA("Media"),
    BAJA("Baja");

    companion object {
        fun fromRaw(raw: String?): StudyPriority =
            entries.firstOrNull { it.name == raw } ?: MEDIA
    }
}

@Keep
@IgnoreExtraProperties
data class StudyBlock(
    @DocumentId val id: String = "",
    val title: String = "",
    val subject: String = "",
    val dayOfWeek: Long = 1L,
    val startTime: String = "16:00",
    val durationMinutes: Long = 45L,
    val completed: Boolean = false,
    val focusMinutesLogged: Long = 0L,
    val priority: String = StudyPriority.MEDIA.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ExamDeck(
    @DocumentId val id: String = "",
    val title: String = "",
    val subject: String = "",
    val durationMinutes: Long = 15L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ExamQuestion(
    @DocumentId val id: String = "",
    val prompt: String = "",
    val options: List<String> = listOf("", ""),
    val correctIndex: Long = 0L,
    val explanation: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ExamAttempt(
    @DocumentId val id: String = "",
    val deckTitle: String = "",
    val subject: String = "",
    val score: Long = 0L,
    val totalQuestions: Long = 1L,
    val elapsedSeconds: Long = 0L,
    val passed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WordSearchScore(
    @DocumentId val id: String = "",
    val category: String = "",
    val wordsFound: Long = 1L,
    val totalWords: Long = 1L,
    val elapsedSeconds: Long = 1L,
    val hintsUsed: Long = 0L,
    val scorePoints: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CustomWordPack(
    @DocumentId val id: String = "",
    val title: String = "",
    val words: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WordSearchStreak(
    @DocumentId val id: String = "",
    val streakEnabled: Boolean = false,
    val currentStreak: Long = 0L,
    val bestStreak: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

