package com.prashna.app.ui.screens.community

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prashna.app.core.ui.components.CenteredLoadingBox
import com.prashna.app.core.ui.components.DualCodedStatusLabel
import com.prashna.app.core.ui.components.InlineErrorBanner
import com.prashna.app.core.ui.components.PrashnaPrimaryButton
import com.prashna.app.core.ui.components.PrashnaSectionCard
import com.prashna.app.core.ui.components.PrashnaSecondaryButton
import com.prashna.app.core.ui.components.PrashnaTextField
import com.prashna.app.domain.model.CommunityAnswer
import com.prashna.app.domain.model.DisclosureReasonCategory
import com.prashna.app.domain.model.ReportTargetType

/**
 * Screen 3 of Part 3: Question Detail with Answers, Share Intent, Bookmark,
 * Report, Own-Post Controls, and Audited Faculty Identity Disclosure Gate.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuestionDetailScreen(
    questionId: String,
    viewModel: CommunityViewModel,
    onBack: () -> Unit,
    onEditQuestion: (String) -> Unit,
    onWriteAnswer: (String) -> Unit,
    onOpenComments: (String) -> Unit,
    onReportContent: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showDisclosureDialog by remember { mutableStateOf(false) }
    var disclosureTarget by remember { mutableStateOf(ReportTargetType.QUESTION to questionId) }

    LaunchedEffect(questionId) {
        viewModel.openQuestion(questionId)
    }

    val question = state.activeQuestion
    val isFaculty = state.profile?.isAuthorizedFaculty == true

    if (showDisclosureDialog) {
        FacultyDisclosureDialog(
            isSubmitting = state.isSubmitting,
            onDismiss = { showDisclosureDialog = false },
            onSubmit = { category, reason ->
                viewModel.discloseAuthor(disclosureTarget.first, disclosureTarget.second, category, reason)
                showDisclosureDialog = false
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Question") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (question != null) {
                        IconButton(
                            onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, question.title)
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "${question.title}\n\n${question.body.take(280)}\n\nShared from PRASHNA (${question.subject})",
                                    )
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share academic question"))
                            },
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = "Share question")
                        }
                        IconButton(
                            onClick = { viewModel.toggleBookmark(question.questionId, question.isBookmarked) },
                        ) {
                            Icon(
                                if (question.isBookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = "Bookmark",
                            )
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        if (question == null) {
            CenteredLoadingBox("Loading question thread…")
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            state.errorMessage?.let { item { InlineErrorBanner(it) } }
            state.disclosedAuthor?.let { info ->
                item {
                    PrashnaSectionCard {
                        DualCodedStatusLabel(
                            icon = Icons.Outlined.VerifiedUser,
                            label = "Audited disclosure · Log ${info.auditLogId.take(8)}",
                            isPositive = false,
                        )
                        Text(info.authorFullName, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${info.authorCollegeEmail} · ${info.authorDepartment} · ${info.authorAcademicYear}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                PrashnaSectionCard {
                    Text(
                        text = "${question.anonymousAlias} · ${question.subject}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(question.title, style = MaterialTheme.typography.headlineSmall)
                    Text(question.body, style = MaterialTheme.typography.bodyMedium)
                    if (question.tags.isNotEmpty()) {
                        Text(
                            question.tags.joinToString("  ") { "#$it" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    question.attachments.forEach { att ->
                        Text(
                            text = "Attachment: ${att.fileName} (${att.readableSize})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { viewModel.toggleUpvote("QUESTION", question.questionId) }) {
                                Icon(Icons.Outlined.ThumbUp, contentDescription = null)
                                Text(" ${question.upvoteCount}")
                            }
                            TextButton(onClick = { onOpenComments(question.questionId) }) {
                                Text("Comments (${question.commentCount})")
                            }
                        }
                        Row {
                            if (question.isOwnPost) {
                                IconButton(onClick = { onEditQuestion(question.questionId) }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Edit question")
                                }
                                IconButton(onClick = { viewModel.deleteQuestion(question.questionId, onBack) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete question")
                                }
                            }
                            IconButton(
                                onClick = {
                                    viewModel.prepareReport(ReportTargetType.QUESTION, question.questionId)
                                    onReportContent()
                                },
                            ) {
                                Icon(Icons.Outlined.Flag, contentDescription = "Report question")
                            }
                        }
                    }

                    if (isFaculty) {
                        PrashnaSecondaryButton(
                            text = "Request audited author identity",
                            onClick = {
                                disclosureTarget = ReportTargetType.QUESTION to question.questionId
                                showDisclosureDialog = true
                            },
                        )
                    }
                }
            }

            item {
                PrashnaPrimaryButton(
                    text = "Write an anonymous answer",
                    onClick = { onWriteAnswer(question.questionId) },
                )
            }

            item {
                Text(
                    text = "Answers (${state.answers.size})",
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            if (state.answers.isEmpty()) {
                item {
                    PrashnaSectionCard {
                        Text(
                            "No answers yet. Share a helpful explanation anonymously.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                items(state.answers, key = { it.answerId }) { answer ->
                    AnswerCard(
                        answer = answer,
                        canMarkAccepted = question.isOwnPost || isFaculty,
                        isFaculty = isFaculty,
                        onUpvote = { viewModel.toggleUpvote("ANSWER", answer.answerId) },
                        onMarkHelpful = { viewModel.markAnswerStatus(answer.answerId, accept = false) },
                        onMarkAccepted = { viewModel.markAnswerStatus(answer.answerId, accept = true) },
                        onReport = {
                            viewModel.prepareReport(ReportTargetType.ANSWER, answer.answerId)
                            onReportContent()
                        },
                        onFacultyDisclose = {
                            disclosureTarget = ReportTargetType.ANSWER to answer.answerId
                            showDisclosureDialog = true
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun AnswerCard(
    answer: CommunityAnswer,
    canMarkAccepted: Boolean,
    isFaculty: Boolean,
    onUpvote: () -> Unit,
    onMarkHelpful: () -> Unit,
    onMarkAccepted: () -> Unit,
    onReport: () -> Unit,
    onFacultyDisclose: () -> Unit,
) {
    PrashnaSectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = answer.anonymousAlias,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
            )
            if (answer.isAccepted) {
                DualCodedStatusLabel(Icons.Outlined.CheckCircle, "Accepted", isPositive = true)
            } else if (answer.isHelpful) {
                DualCodedStatusLabel(Icons.Outlined.ThumbUp, "Helpful", isPositive = true)
            }
        }
        Text(answer.body, style = MaterialTheme.typography.bodyMedium)
        answer.attachments.forEach { att ->
            Text("Attachment: ${att.fileName} (${att.readableSize})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = onUpvote) { Text("Upvote (${answer.upvoteCount})") }
                if (canMarkAccepted && !answer.isHelpful) {
                    TextButton(onClick = onMarkHelpful) { Text("Helpful") }
                }
                if (canMarkAccepted && !answer.isAccepted) {
                    TextButton(onClick = onMarkAccepted) { Text("Accept") }
                }
            }
            Row {
                if (isFaculty) {
                    TextButton(onClick = onFacultyDisclose) { Text("Identify") }
                }
                IconButton(onClick = onReport) {
                    Icon(Icons.Outlined.Flag, contentDescription = "Report answer")
                }
            }
        }
    }
}

@Composable
private fun FacultyDisclosureDialog(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (DisclosureReasonCategory, String) -> Unit,
) {
    var selected by remember { mutableStateOf(DisclosureReasonCategory.ACADEMIC_INTEGRITY) }
    var justification by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Audited Identity Disclosure") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "This request is permanently recorded in identity_access_logs for administrative review.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                DisclosureReasonCategory.entries.forEach { cat ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = selected == cat, onClick = { selected = cat })
                        Text(cat.label, style = MaterialTheme.typography.bodySmall)
                    }
                }
                PrashnaTextField(
                    value = justification,
                    onValueChange = { justification = it },
                    label = "Justification (min 15 chars)",
                    singleLine = false,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSubmitting && justification.trim().length >= 15,
                onClick = { onSubmit(selected, justification) },
            ) {
                Text("Log & disclose")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
