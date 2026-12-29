package com.prashna.app.ui.screens.community

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prashna.app.core.ui.components.InlineErrorBanner
import com.prashna.app.core.ui.components.PrashnaPrimaryButton
import com.prashna.app.core.ui.components.PrashnaSectionCard
import com.prashna.app.core.ui.components.PrashnaTextField
import com.prashna.app.domain.model.AttachmentItem
import com.prashna.app.domain.model.DiscussionComment
import com.prashna.app.domain.model.ReportTargetType

/**
 * Screen 4 of Part 3: Answer Submission & Edit Screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubmitAnswerScreen(
    questionId: String,
    viewModel: CommunityViewModel,
    editingAnswerId: String? = null,
    onBack: () -> Unit,
    onSubmitted: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val existing = state.answers.firstOrNull { it.answerId == editingAnswerId }
    var body by remember(existing) { mutableStateOf(existing?.body ?: "") }
    val attachments = remember { mutableStateListOf<AttachmentItem>() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val resolver = context.contentResolver
        val mime = resolver.getType(uri) ?: "application/pdf"
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return@rememberLauncherForActivityResult
        viewModel.uploadAttachment("answer_${System.currentTimeMillis()}.pdf", bytes, mime) {
            attachments.add(it)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (existing != null) "Edit Answer" else "Write Answer") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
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

            state.activeQuestion?.let { q ->
                PrashnaSectionCard {
                    Text(q.subject, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    Text(q.title, style = MaterialTheme.typography.titleMedium)
                }
            }

            PrashnaTextField(
                value = body,
                onValueChange = { body = it },
                label = "Your explanation",
                placeholder = "Structure your steps clearly with worked examples or references.",
                singleLine = false,
            )

            PrashnaSectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Supporting files (${attachments.size}/5)", style = MaterialTheme.typography.titleSmall)
                    TextButton(
                        onClick = { picker.launch(arrayOf("application/pdf", "image/png", "image/jpeg", "image/webp")) },
                    ) {
                        Icon(Icons.Outlined.AttachFile, contentDescription = null)
                        Text(" Attach")
                    }
                }
                attachments.forEach { att ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${att.fileName} (${att.readableSize})", style = MaterialTheme.typography.bodySmall)
                        IconButton(onClick = { attachments.remove(att) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove")
                        }
                    }
                }
            }

            PrashnaPrimaryButton(
                text = if (existing != null) "Save changes" else "Post anonymous answer",
                loading = state.isSubmitting,
                onClick = {
                    viewModel.submitAnswer(questionId, body, attachments.toList(), editingAnswerId, onSubmitted)
                },
            )
        }
    }
}

/**
 * Screen 5 of Part 3: Threaded Comments & Replies Screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsThreadScreen(
    questionId: String,
    viewModel: CommunityViewModel,
    onBack: () -> Unit,
    onReportContent: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var composerText by remember { mutableStateOf("") }
    var replyingTo by remember { mutableStateOf<DiscussionComment?>(null) }

    val topLevel = state.comments.filter { it.parentCommentId.isNullOrBlank() }
    val repliesByParent = state.comments.filter { !it.parentCommentId.isNullOrBlank() }.groupBy { it.parentCommentId }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Discussion (${state.comments.size})") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
        ) {
            state.errorMessage?.let {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) { InlineErrorBanner(it) }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (topLevel.isEmpty()) {
                    item {
                        PrashnaSectionCard {
                            Text(
                                "No comments yet. Ask for clarification or discuss edge cases anonymously.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    items(topLevel, key = { it.commentId }) { parent ->
                        CommentCard(
                            comment = parent,
                            isReply = false,
                            onReply = { replyingTo = parent },
                            onDelete = { viewModel.deleteComment(parent.commentId) },
                            onReport = {
                                viewModel.prepareReport(ReportTargetType.COMMENT, parent.commentId)
                                onReportContent()
                            },
                        )
                        val children = repliesByParent[parent.commentId].orEmpty()
                        children.forEach { reply ->
                            CommentCard(
                                comment = reply,
                                isReply = true,
                                onReply = { replyingTo = parent },
                                onDelete = { viewModel.deleteComment(reply.commentId) },
                                onReport = {
                                    viewModel.prepareReport(ReportTargetType.COMMENT, reply.commentId)
                                    onReportContent()
                                },
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                replyingTo?.let { target ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Replying to ${target.anonymousAlias}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        TextButton(onClick = { replyingTo = null }) { Text("Cancel") }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PrashnaTextField(
                        value = composerText,
                        onValueChange = { composerText = it },
                        label = "Add comment",
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = {
                            if (composerText.isNotBlank()) {
                                viewModel.postComment(questionId, composerText, replyingTo?.commentId)
                                composerText = ""
                                replyingTo = null
                            }
                        },
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send comment")
                    }
                }
            }
        }
    }
}

@Composable
private fun CommentCard(
    comment: DiscussionComment,
    isReply: Boolean,
    onReply: () -> Unit,
    onDelete: () -> Unit,
    onReport: () -> Unit,
) {
    PrashnaSectionCard(
        modifier = Modifier.padding(start = if (isReply) 28.dp else 0.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = comment.anonymousAlias,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
            )
            Row {
                if (comment.isOwnPost) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete comment")
                    }
                }
                IconButton(onClick = onReport) {
                    Icon(Icons.Outlined.Flag, contentDescription = "Report comment")
                }
            }
        }
        Text(comment.body, style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = onReply) { Text("Reply") }
    }
}
