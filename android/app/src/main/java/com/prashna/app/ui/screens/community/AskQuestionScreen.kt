package com.prashna.app.ui.screens.community

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Preview
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prashna.app.core.ui.components.InlineErrorBanner
import com.prashna.app.core.ui.components.PrashnaPrimaryButton
import com.prashna.app.core.ui.components.PrashnaSectionCard
import com.prashna.app.core.ui.components.PrashnaSecondaryButton
import com.prashna.app.core.ui.components.PrashnaTextField
import com.prashna.app.core.validation.CommunityValidators
import com.prashna.app.domain.model.AttachmentItem
import java.util.UUID

/**
 * Screen 2 of Part 3: Ask a Question (with Drafts, Live Preview, Attachment Validation & Edit Mode).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AskQuestionScreen(
    viewModel: CommunityViewModel,
    editingQuestionId: String? = null,
    onBack: () -> Unit,
    onPublished: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val existing = remember(editingQuestionId, state.activeQuestion) {
        if (!editingQuestionId.isNullOrBlank()) state.activeQuestion else null
    }

    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var body by remember(existing) { mutableStateOf(existing?.body ?: "") }
    var subject by remember(existing) { mutableStateOf(existing?.subject ?: "") }
    var selectedDeptId by remember(existing, state.profile) {
        mutableStateOf(existing?.departmentId ?: state.profile?.departmentId.orEmpty())
    }
    var rawTags by remember(existing) { mutableStateOf(existing?.tags?.joinToString(", ") ?: "") }
    var showPreview by remember { mutableStateOf(false) }
    var deptMenuOpen by remember { mutableStateOf(false) }
    val attachments = remember { mutableStateListOf<AttachmentItem>().apply { existing?.attachments?.let(::addAll) } }
    val draftId = remember { UUID.randomUUID().toString() }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val resolver = context.contentResolver
        val mime = resolver.getType(uri) ?: "application/octet-stream"
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return@rememberLauncherForActivityResult
        val safeName = "academic_${System.currentTimeMillis()}.${extensionForMime(mime)}"
        viewModel.uploadAttachment(safeName, bytes, mime) { uploaded ->
            attachments.add(uploaded)
        }
    }

    val selectedDeptName = state.departments.firstOrNull { it.departmentId == selectedDeptId }?.name
        ?: state.profile?.department
        ?: "Select department"

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (existing != null) "Edit Question" else "Ask Anonymously") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(onClick = { showPreview = !showPreview }) {
                        Icon(Icons.Outlined.Preview, contentDescription = null)
                        Text(if (showPreview) " Edit" else " Preview")
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            state.errorMessage?.let { InlineErrorBanner(it) }

            PrashnaSectionCard {
                Text(
                    text = "Posting as ${state.myPersona?.alias ?: "your college alias"}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Peers never see your name or email. Only authorized faculty can request audited identity disclosure for safety or integrity reviews.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (showPreview) {
                PrashnaSectionCard {
                    Text("Preview", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    Text(title.ifBlank { "Untitled question" }, style = MaterialTheme.typography.headlineSmall)
                    Text("$subject · $selectedDeptName", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Text(body.ifBlank { "Your formatted question description appears here." }, style = MaterialTheme.typography.bodyMedium)
                    val parsedTags = CommunityValidators.parseTags(rawTags)
                    if (parsedTags.isNotEmpty()) {
                        Text(parsedTags.joinToString("  ") { "#$it" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            } else {
                PrashnaTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = "Question title",
                    placeholder = "e.g., Why does Dijkstra fail with negative edge weights?",
                )
                PrashnaTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = "Detailed description",
                    placeholder = "Include equations, assumptions, code snippets, or steps you already tried.",
                    singleLine = false,
                )
                PrashnaTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = "Subject / Course topic",
                    placeholder = "e.g., Algorithms, Thermodynamics, Linear Algebra",
                )

                ExposedDropdownMenuBox(
                    expanded = deptMenuOpen,
                    onExpandedChange = { deptMenuOpen = !deptMenuOpen },
                ) {
                    OutlinedTextField(
                        value = selectedDeptName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Department") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(deptMenuOpen) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(),
                    )
                    ExposedDropdownMenu(
                        expanded = deptMenuOpen,
                        onDismissRequest = { deptMenuOpen = false },
                    ) {
                        state.departments.forEach { dept ->
                            DropdownMenuItem(
                                text = { Text(dept.name) },
                                onClick = {
                                    selectedDeptId = dept.departmentId
                                    deptMenuOpen = false
                                },
                            )
                        }
                    }
                }

                PrashnaTextField(
                    value = rawTags,
                    onValueChange = { rawTags = it },
                    label = "Tags (comma separated, max 6)",
                    placeholder = "graphs, midsem, greedy",
                )

                PrashnaSectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Attachments (${attachments.size}/5)", style = MaterialTheme.typography.titleSmall)
                        TextButton(
                            onClick = {
                                filePicker.launch(
                                    arrayOf(
                                        "application/pdf",
                                        "image/png",
                                        "image/jpeg",
                                        "image/webp",
                                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                        "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                                    ),
                                )
                            },
                            enabled = attachments.size < 5,
                        ) {
                            Icon(Icons.Outlined.AttachFile, contentDescription = null)
                            Text(" Add file")
                        }
                    }
                    Text(
                        "PDF, PNG, JPEG, WEBP, DOCX, XLSX, or PPTX up to 15 MB. Uploaded under an opaque ID with no real name.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    attachments.forEach { att ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("${att.fileName} (${att.readableSize})", style = MaterialTheme.typography.bodySmall)
                            IconButton(onClick = { attachments.remove(att) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove attachment")
                            }
                        }
                    }
                }
            }

            PrashnaPrimaryButton(
                text = if (existing != null) "Save changes" else "Publish anonymously",
                loading = state.isSubmitting,
                onClick = {
                    viewModel.publishQuestion(
                        title = title,
                        body = body,
                        subject = subject,
                        departmentId = selectedDeptId,
                        rawTags = rawTags,
                        attachments = attachments.toList(),
                        draftId = draftId,
                        editingQuestionId = editingQuestionId,
                        onSuccess = onPublished,
                    )
                },
            )

            if (existing == null) {
                PrashnaSecondaryButton(
                    text = "Save privately as draft",
                    onClick = {
                        viewModel.saveDraft(draftId, title, body, subject, selectedDeptId, rawTags, attachments.toList())
                    },
                )
            }
        }
    }
}

private fun extensionForMime(mime: String): String = when (mime.lowercase()) {
    "application/pdf" -> "pdf"
    "image/png" -> "png"
    "image/jpeg" -> "jpg"
    "image/webp" -> "webp"
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> "docx"
    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" -> "xlsx"
    "application/vnd.openxmlformats-officedocument.presentationml.presentation" -> "pptx"
    else -> "bin"
}
