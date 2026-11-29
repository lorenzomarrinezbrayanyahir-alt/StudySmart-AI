package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.AiNoteAttachment
import com.example.ai.ExamAiGenerator
import com.example.viewmodel.AiExamGenState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiExamGeneratorDialog(
    state: AiExamGenState,
    onAddAttachments: (List<AiNoteAttachment>) -> Unit,
    onAddCapturedBitmap: (Bitmap) -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onNotesChanged: (String) -> Unit,
    onQuestionCountChanged: (Int) -> Unit,
    onDifficultyChanged: (String) -> Unit,
    onGenerate: () -> Unit,
    onStartGeneratedExam: () -> Unit,
    onInspectGeneratedDeck: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5),
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            val metas = uris.map { ExamAiGenerator.resolveAttachmentMeta(context, it) }
            onAddAttachments(metas)
        }
    }

    val pdfAndDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            val metas = uris.map { ExamAiGenerator.resolveAttachmentMeta(context, it) }
            onAddAttachments(metas)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview(),
    ) { bitmap: Bitmap? ->
        if (bitmap != null) {
            onAddCapturedBitmap(bitmap)
        }
    }

    val generatedDeck = state.generatedDeck
    if (generatedDeck != null && state.generatedQuestions.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text("¡Examen listo!")
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = generatedDeck.subject,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = generatedDeck.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${state.generatedQuestions.size} preguntas · ${generatedDeck.durationMinutes} min · Guardado en tus exámenes",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }

                    Text(
                        text = "Vista previa:",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    state.generatedQuestions.take(2).forEachIndexed { idx, q ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "${idx + 1}. ${q.prompt}",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = onStartGeneratedExam,
                    modifier = Modifier.testTag("start_ai_generated_exam_button"),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Iniciar examen")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { onInspectGeneratedDeck(generatedDeck.id) },
                ) {
                    Text("Ver preguntas")
                }
            },
        )
        return
    }

    AlertDialog(
        onDismissRequest = { if (!state.isGenerating) onDismiss() },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                )
                Text("Crear examen con IA")
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Sube fotos de tus apuntes, imágenes de pizarrón o PDFs. La IA leerá el material y armará el examen.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !state.isGenerating,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("ai_pick_photos_button"),
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Fotos / Galería")
                    }

                    FilledTonalButton(
                        onClick = { cameraLauncher.launch(null) },
                        enabled = !state.isGenerating,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("ai_take_photo_button"),
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tomar foto")
                    }

                    OutlinedButton(
                        onClick = {
                            pdfAndDocLauncher.launch(arrayOf("application/pdf", "image/*"))
                        },
                        enabled = !state.isGenerating,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("ai_pick_pdf_button"),
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Subir PDF")
                    }
                }

                if (state.attachments.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Archivos adjuntos (${state.attachments.size}/8):",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        state.attachments.forEach { file ->
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = if (file.isPdf) Icons.Filled.PictureAsPdf else Icons.Filled.Description,
                                        contentDescription = null,
                                        tint = if (file.isPdf) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = file.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = { onRemoveAttachment(file.id) },
                                        enabled = !state.isGenerating,
                                        modifier = Modifier.minimumInteractiveComponentSize(),
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = "Quitar archivo")
                                    }
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = state.notesText,
                    onValueChange = onNotesChanged,
                    enabled = !state.isGenerating,
                    label = { Text("Apuntes o indicaciones (opcional si subes archivo)") },
                    placeholder = { Text("Ej. Enfócate en las definiciones de las fotos o pega tus apuntes aquí...") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_notes_input"),
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Cantidad de preguntas", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 8, 10, 12).forEach { count ->
                            FilterChip(
                                selected = state.questionCount == count,
                                onClick = { if (!state.isGenerating) onQuestionCountChanged(count) },
                                label = { Text("$count") },
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Dificultad", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Básico", "Intermedio", "Avanzado").forEach { level ->
                            FilterChip(
                                selected = state.difficulty == level,
                                onClick = { if (!state.isGenerating) onDifficultyChanged(level) },
                                label = { Text(level) },
                            )
                        }
                    }
                }

                if (state.isGenerating) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                            Text(
                                text = "Leyendo tus apuntes y creando preguntas con IA...",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }

                if (!state.errorMessage.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = state.errorMessage,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onGenerate,
                enabled = !state.isGenerating && (state.attachments.isNotEmpty() || state.notesText.trim().isNotEmpty()),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                ),
                modifier = Modifier.testTag("confirm_generate_ai_exam_button"),
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (state.isGenerating) "Generando..." else "Generar examen")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !state.isGenerating,
            ) {
                Text("Cancelar")
            }
        },
    )
}
