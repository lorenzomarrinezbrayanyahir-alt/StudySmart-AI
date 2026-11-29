package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.ByteArrayOutputStream

data class AiNoteAttachment(
    val id: String,
    val displayName: String,
    val mimeType: String,
    val uriString: String? = null,
    val capturedBitmap: Bitmap? = null,
    val sizeBytes: Long = 0L,
) {
    val isPdf: Boolean get() = mimeType.equals("application/pdf", ignoreCase = true)
}

data class GeneratedQuestionDraft(
    val prompt: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
)

data class GeneratedExamDraft(
    val title: String,
    val subject: String,
    val durationMinutes: Int,
    val questions: List<GeneratedQuestionDraft>,
)

class ExamAiGenerator(private val appContext: Context) {

    companion object {
        private const val TAG = "ExamAiGenerator"
        private const val MODEL_NAME = "gemini-3.8-flash"
        private const val TIMEOUT_MS = 60_000L
        private const val MAX_IMAGE_DIM = 1600
        private const val MAX_TOTAL_BYTES = 18 * 1024 * 1024L
        private const val MAX_SINGLE_PDF_BYTES = 15 * 1024 * 1024L

        fun resolveAttachmentMeta(context: Context, uri: Uri): AiNoteAttachment {
            val resolver = context.contentResolver
            val mimeType = resolver.getType(uri) ?: "application/octet-stream"
            var displayName = "Archivo adjunto"
            var sizeBytes = 0L
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) {
                        displayName = cursor.getString(nameIdx)?.takeIf { it.isNotBlank() } ?: displayName
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        sizeBytes = cursor.getLong(sizeIdx)
                    }
                }
            }
            return AiNoteAttachment(
                id = uri.toString() + "_" + System.nanoTime(),
                displayName = displayName,
                mimeType = mimeType,
                uriString = uri.toString(),
                sizeBytes = sizeBytes,
            )
        }
    }

    private val examSchema = Schema.obj(
        mapOf(
            "title" to Schema.string("Título corto del examen basado en el contenido, máximo 70 caracteres."),
            "subject" to Schema.string("Materia o tema principal, máximo 40 caracteres."),
            "durationMinutes" to Schema.integer("Duración sugerida en minutos entre 5 y 60."),
            "questions" to Schema.array(
                items = Schema.obj(
                    mapOf(
                        "prompt" to Schema.string("Enunciado claro de la pregunta de opción múltiple, máximo 260 caracteres."),
                        "options" to Schema.array(
                            items = Schema.string("Texto de la opción de respuesta, máximo 110 caracteres."),
                            description = "Exactamente 4 opciones de respuesta distintas y plausibles."
                        ),
                        "correctIndex" to Schema.integer("Índice basado en cero (0 a 3) de la opción correcta."),
                        "explanation" to Schema.string("Explicación breve de por qué la respuesta es correcta, máximo 260 caracteres."),
                    )
                ),
                description = "Lista de preguntas de examen generadas fielmente a partir de los apuntes."
            ),
        )
    )

    private val generativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.35f
                responseMimeType = "application/json"
                responseSchema = examSchema
            },
        )
    }

    suspend fun generateExam(
        attachments: List<AiNoteAttachment>,
        notesOrTopic: String,
        questionCount: Int,
        difficulty: String,
    ): GeneratedExamDraft = withContext(Dispatchers.IO) {
        val trimmedNotes = notesOrTopic.trim()
        require(attachments.isNotEmpty() || trimmedNotes.isNotEmpty()) {
            "Sube al menos una imagen, foto, PDF o escribe tus apuntes para generar el examen."
        }

        val safeCount = questionCount.coerceIn(3, 15)
        val preparedParts = prepareMediaParts(attachments)

        val promptText = buildString {
            appendLine("Eres un profesor experto creando un examen de práctica en español para un estudiante universitario o de preparatoria.")
            appendLine("Analiza cuidadosamente TODOS los archivos adjuntos (fotos de apuntes, imágenes de pizarrón, diagramas, documentos PDF) y las indicaciones del estudiante.")
            appendLine("Genera un examen de exactamente $safeCount preguntas de opción múltiple (4 opciones por pregunta) con dificultad '$difficulty'.")
            appendLine("Reglas estrictas:")
            appendLine("- Todas las preguntas, opciones y explicaciones deben estar en español claro y correcto.")
            appendLine("- Basa las preguntas fielmente en los conceptos, definiciones, fórmulas, fechas o procesos presentes en los archivos o apuntes proporcionados.")
            appendLine("- No inventes datos que contradigan los apuntes; si hay texto manuscrito o tablas en imágenes, léelos con precisión.")
            appendLine("- Varía el índice correcto (correctIndex entre 0 y 3) para que no todas las respuestas correctas estén en la misma posición.")
            appendLine("- Mantén el título <= 70 caracteres, la materia <= 40 caracteres, cada pregunta <= 260 caracteres, cada opción <= 110 caracteres y cada explicación <= 260 caracteres.")
            if (trimmedNotes.isNotEmpty()) {
                appendLine()
                appendLine("Notas o instrucciones del estudiante:")
                appendLine(trimmedNotes.take(4000))
            }
        }

        val requestContent = content {
            for (part in preparedParts) {
                when (part) {
                    is PreparedPart.InlineImage -> inlineData(part.bytes, "image/jpeg")
                    is PreparedPart.InlinePdf -> inlineData(part.bytes, "application/pdf")
                }
            }
            text(promptText)
        }

        val rawResponse = try {
            withTimeout(TIMEOUT_MS) {
                generativeModel.generateContent(requestContent).text
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Timeout generating exam with Gemini", e)
            throw IllegalStateException("La IA tardó demasiado en analizar tus archivos. Intenta con menos páginas o imágenes más ligeras.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error calling Firebase AI Logic", e)
            val detail = e.localizedMessage?.takeIf { it.isNotBlank() } ?: "Error desconocido"
            throw IllegalStateException("No se pudo generar el examen con IA: $detail", e)
        }

        val jsonText = rawResponse?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: throw IllegalStateException("La IA devolvió una respuesta vacía. Intenta de nuevo con apuntes más claros.")

        parseExamJson(jsonText, safeCount)
    }

    private sealed interface PreparedPart {
        class InlineImage(val bytes: ByteArray) : PreparedPart
        class InlinePdf(val bytes: ByteArray) : PreparedPart
    }

    private fun prepareMediaParts(attachments: List<AiNoteAttachment>): List<PreparedPart> {
        val parts = mutableListOf<PreparedPart>()
        var runningTotalBytes = 0L

        for (attachment in attachments) {
            if (attachment.capturedBitmap != null) {
                val jpegBytes = compressBitmapToJpeg(attachment.capturedBitmap)
                runningTotalBytes += jpegBytes.size
                checkTotalBudget(runningTotalBytes)
                parts.add(PreparedPart.InlineImage(jpegBytes))
                continue
            }

            val uriStr = attachment.uriString ?: continue
            val uri = Uri.parse(uriStr)

            if (attachment.isPdf) {
                val pdfBytes = readBytesWithLimit(uri, MAX_SINGLE_PDF_BYTES)
                runningTotalBytes += pdfBytes.size
                checkTotalBudget(runningTotalBytes)
                parts.add(PreparedPart.InlinePdf(pdfBytes))
            } else {
                val jpegBytes = decodeAndCompressImageUri(uri)
                runningTotalBytes += jpegBytes.size
                checkTotalBudget(runningTotalBytes)
                parts.add(PreparedPart.InlineImage(jpegBytes))
            }
        }
        return parts
    }

    private fun checkTotalBudget(totalBytes: Long) {
        if (totalBytes > MAX_TOTAL_BYTES) {
            throw IllegalArgumentException(
                "Los archivos seleccionados superan el límite total de 18 MB. Sube menos archivos o un PDF más ligero."
            )
        }
    }

    private fun readBytesWithLimit(uri: Uri, maxBytes: Long): ByteArray {
        val resolver = appContext.contentResolver
        val input = resolver.openInputStream(uri)
            ?: throw IllegalArgumentException("No se pudo abrir el archivo seleccionado.")
        return input.use { stream ->
            val buffer = ByteArrayOutputStream()
            val chunk = ByteArray(16 * 1024)
            var total = 0L
            while (true) {
                val read = stream.read(chunk)
                if (read <= 0) break
                total += read
                if (total > maxBytes) {
                    throw IllegalArgumentException("El archivo PDF supera el límite de 15 MB.")
                }
                buffer.write(chunk, 0, read)
            }
            val bytes = buffer.toByteArray()
            if (bytes.isEmpty()) {
                throw IllegalArgumentException("El archivo PDF está vacío.")
            }
            bytes
        }
    }

    private fun decodeAndCompressImageUri(uri: Uri): ByteArray {
        val resolver = appContext.contentResolver
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        } ?: throw IllegalArgumentException("No se pudo leer la imagen seleccionada.")

        val sampleSize = calculateInSampleSize(
            boundsOptions.outWidth,
            boundsOptions.outHeight,
            MAX_IMAGE_DIM,
            MAX_IMAGE_DIM,
        )

        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val bitmap = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: throw IllegalArgumentException("Formato de imagen no compatible.")

        return try {
            compressBitmapToJpeg(bitmap)
        } finally {
            bitmap.recycle()
        }
    }

    private fun compressBitmapToJpeg(source: Bitmap): ByteArray {
        val scaled = scaleBitmapIfNeeded(source, MAX_IMAGE_DIM)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
        if (scaled !== source) {
            scaled.recycle()
        }
        return out.toByteArray()
    }

    private fun scaleBitmapIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDim && height <= maxDim) return bitmap
        val ratio = minOf(maxDim.toFloat() / width, maxDim.toFloat() / height)
        val newW = (width * ratio).toInt().coerceAtLeast(1)
        val newH = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    private fun calculateInSampleSize(width: Int, height: Int, reqW: Int, reqH: Int): Int {
        var inSampleSize = 1
        if (height > reqH || width > reqW) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while ((halfHeight / inSampleSize) >= reqH && (halfWidth / inSampleSize) >= reqW) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    private fun parseExamJson(rawJson: String, requestedCount: Int): GeneratedExamDraft {
        val root = try {
            JSONObject(rawJson)
        } catch (e: Exception) {
            Log.e(TAG, "Malformed JSON from Gemini: $rawJson", e)
            throw IllegalStateException("La IA no devolvió un formato válido. Intenta generar nuevamente.")
        }

        val title = root.optString("title").trim().take(80).ifEmpty { "Examen generado con IA" }
        val subject = root.optString("subject").trim().take(50).ifEmpty { "Apuntes IA" }
        val questionsArray = root.optJSONArray("questions")
            ?: throw IllegalStateException("No se encontraron preguntas en la respuesta de la IA.")

        val parsedQuestions = mutableListOf<GeneratedQuestionDraft>()
        for (i in 0 until questionsArray.length()) {
            val qObj = questionsArray.optJSONObject(i) ?: continue
            val prompt = qObj.optString("prompt").trim().take(300)
            val optsArray = qObj.optJSONArray("options") ?: continue
            val options = mutableListOf<String>()
            for (j in 0 until optsArray.length()) {
                val optText = optsArray.optString(j).trim().take(120)
                if (optText.isNotEmpty() && options.size < 4) {
                    options.add(optText)
                }
            }
            if (prompt.isEmpty() || options.size < 2) continue
            val rawCorrect = qObj.optInt("correctIndex", 0)
            val correctIdx = rawCorrect.coerceIn(0, options.size - 1)
            val explanation = qObj.optString("explanation").trim().take(300)
            parsedQuestions.add(
                GeneratedQuestionDraft(
                    prompt = prompt,
                    options = options,
                    correctIndex = correctIdx,
                    explanation = explanation,
                )
            )
        }

        if (parsedQuestions.isEmpty()) {
            throw IllegalStateException("No se pudieron extraer preguntas válidas del contenido proporcionado.")
        }

        val rawDuration = root.optInt("durationMinutes", parsedQuestions.size * 2)
        val duration = rawDuration.coerceIn(5, 180)
        return GeneratedExamDraft(
            title = title,
            subject = subject,
            durationMinutes = duration,
            questions = parsedQuestions.take(requestedCount.coerceAtLeast(parsedQuestions.size)),
        )
    }
}
