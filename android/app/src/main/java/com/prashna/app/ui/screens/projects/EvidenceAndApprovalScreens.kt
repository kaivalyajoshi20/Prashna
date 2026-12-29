package com.prashna.app.ui.screens.projects

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prashna.app.core.ui.components.DualCodedStatusLabel
import com.prashna.app.core.ui.components.InlineErrorBanner
import com.prashna.app.core.ui.components.PrashnaPrimaryButton
import com.prashna.app.core.ui.components.PrashnaSecondaryButton
import com.prashna.app.core.ui.components.PrashnaSectionCard
import com.prashna.app.core.ui.components.PrashnaTextField
import com.prashna.app.domain.model.SubmissionStatus

// 6. Evidence Submission
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EvidenceSubmissionScreen(
    projectId: String,
    viewModel: ProjectAssessmentViewModel,
    onBack: () -> Unit,
    onSubmitted: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var repoUrl by remember { mutableStateOf("") }
    var videoUrl by remember { mutableStateOf("") }
    var demoUrl by remember { mutableStateOf("") }
    val isResubmission = state.submissions.isNotEmpty()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isResubmission) "Resubmit Evidence" else "Submit Evidence") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            state.errorMessage?.let { item { InlineErrorBanner(it) } }
            item {
                PrashnaSectionCard {
                    Text(
                        if (isResubmission) "Creates version v${(state.submissions.maxOfOrNull { it.version } ?: 0) + 1} without overwriting prior submissions."
                        else "Upload PDFs, reports, screenshots, slides, and HTTPS links.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    PrashnaTextField(value = title, onValueChange = { title = it }, label = "Submission Title", placeholder = "Final Architecture & Demo Evidence")
                    PrashnaTextField(value = description, onValueChange = { description = it }, label = "Summary Notes", singleLine = false)
                    PrashnaTextField(value = repoUrl, onValueChange = { repoUrl = it }, label = "Source Repository URL (https://)")
                    PrashnaTextField(value = videoUrl, onValueChange = { videoUrl = it }, label = "Video Demo URL (https://)")
                    PrashnaTextField(value = demoUrl, onValueChange = { demoUrl = it }, label = "Live Demo URL (https://)")
                }
            }
            item {
                PrashnaSectionCard {
                    Text("Evidence Files (max 8 files, 25 MB each)", style = MaterialTheme.typography.titleSmall)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrashnaSecondaryButton(
                            text = "+ PDF Report",
                            onClick = { viewModel.stageEvidenceSample("project_report.pdf", "application/pdf", 2_400_000L) },
                            modifier = Modifier.weight(1f),
                        )
                        PrashnaSecondaryButton(
                            text = "+ Slides PPTX",
                            onClick = {
                                viewModel.stageEvidenceSample(
                                    "demo_deck.pptx",
                                    "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                                    3_100_000L,
                                )
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    state.stagedEvidence.forEach { file ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Outlined.AttachFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column {
                                    Text(file.fileName, style = MaterialTheme.typography.bodyMedium)
                                    Text("${file.readableSize} · v${file.version}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            IconButton(onClick = { viewModel.removeStagedEvidence(file.evidenceId) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove")
                            }
                        }
                    }
                }
            }
            item {
                PrashnaPrimaryButton(
                    text = if (isResubmission) "Submit New Version" else "Submit for Faculty Review",
                    loading = state.isSubmitting,
                    onClick = {
                        viewModel.submitEvidence(
                            projectId = projectId,
                            milestoneId = state.milestones.firstOrNull()?.milestoneId.orEmpty(),
                            title = title,
                            description = description,
                            repoUrl = repoUrl,
                            videoUrl = videoUrl,
                            demoUrl = demoUrl,
                            isResubmission = isResubmission,
                            onSubmitted = { onSubmitted(projectId) },
                        )
                    },
                )
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

// 7. Submission History
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubmissionHistoryScreen(
    projectId: String,
    viewModel: ProjectAssessmentViewModel,
    onBack: () -> Unit,
    onOpenEvidenceReview: (String) -> Unit,
    onResubmit: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Submission History") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                PrashnaPrimaryButton(text = "Upload New Version", onClick = { onResubmit(projectId) })
            }
            items(state.submissions, key = { it.submissionId }) { sub ->
                PrashnaSectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("v${sub.version} · ${sub.title}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        DualCodedStatusLabel(
                            icon = when (sub.status) {
                                SubmissionStatus.APPROVED -> Icons.Outlined.CheckCircle
                                SubmissionStatus.REJECTED, SubmissionStatus.ADDITIONAL_EVIDENCE_REQUIRED -> Icons.Outlined.ErrorOutline
                                else -> Icons.Outlined.HourglassTop
                            },
                            label = sub.status.displayLabel,
                            isPositive = sub.status == SubmissionStatus.APPROVED,
                        )
                    }
                    Text(
                        "${sub.evidenceCount} files · ${if (sub.officialApprovalGranted) "Official approval granted" else "Awaiting official faculty decision"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (sub.facultyFeedback.isNotBlank()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        Text("Faculty feedback: ${sub.facultyFeedback}", style = MaterialTheme.typography.bodySmall)
                    }
                    PrashnaSecondaryButton(
                        text = "Inspect Evidence",
                        onClick = {
                            viewModel.selectSubmission(sub.submissionId)
                            onOpenEvidenceReview(sub.submissionId)
                        },
                    )
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

// 8. Faculty Approval Dashboard
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FacultyApprovalDashboardScreen(
    viewModel: ProjectAssessmentViewModel,
    onBack: () -> Unit,
    onOpenReview: (String) -> Unit,
    onOpenFacultyEvaluations: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Faculty Approval Queue") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!state.isAuthorizedFaculty) {
                item {
                    InlineErrorBanner("Only approved faculty assigned to a project can issue official approval or rejection decisions.")
                }
            } else {
                item {
                    PrashnaSectionCard {
                        DualCodedStatusLabel(Icons.Outlined.VerifiedUser, "Assigned faculty access active", isPositive = true)
                        Text(
                            "Peer evaluations never grant official approval. Every faculty decision writes an immutable audit record in submission_approvals.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                items(state.facultyProjects, key = { it.projectId }) { project ->
                    PrashnaSectionCard {
                        Text(project.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${project.subject} · ${project.latestApprovalStatus.displayLabel} · ${project.submissionCount} versions",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PrashnaPrimaryButton(
                                text = "Review Evidence",
                                onClick = {
                                    viewModel.selectProject(project.projectId)
                                    onOpenReview(project.projectId)
                                },
                                modifier = Modifier.weight(1f),
                            )
                            PrashnaSecondaryButton(
                                text = "Peer Feedback",
                                onClick = {
                                    viewModel.selectProject(project.projectId)
                                    onOpenFacultyEvaluations(project.projectId)
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

// 9. Evidence Review Screen
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EvidenceReviewScreen(
    submissionId: String,
    viewModel: ProjectAssessmentViewModel,
    onBack: () -> Unit,
    onOpenDecision: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val submission = state.submissions.firstOrNull { it.submissionId == submissionId } ?: state.activeSubmission

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Evidence Review") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (submission == null) {
                item { InlineErrorBanner("No submission selected yet for this project.") }
            } else {
                item {
                    PrashnaSectionCard {
                        Text("v${submission.version} · ${submission.title}", style = MaterialTheme.typography.headlineSmall)
                        DualCodedStatusLabel(
                            icon = if (submission.status == SubmissionStatus.APPROVED) Icons.Outlined.CheckCircle else Icons.Outlined.Gavel,
                            label = submission.status.displayLabel,
                            isPositive = submission.status == SubmissionStatus.APPROVED,
                        )
                        Text(submission.description, style = MaterialTheme.typography.bodyMedium)
                        if (submission.evidenceInsufficient) {
                            InlineErrorBanner("Flagged as insufficient evidence. Student must submit a revised version.")
                        }
                    }
                }
                item {
                    PrashnaSectionCard {
                        Text("Submitted Links", style = MaterialTheme.typography.titleSmall)
                        listOf("Repository" to submission.repoUrl, "Video" to submission.videoUrl, "Demo" to submission.demoUrl)
                            .filter { it.second.isNotBlank() }
                            .forEach { (label, url) ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Outlined.Link, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text("$label: $url", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        Text("${submission.evidenceCount} verified file attachment(s) with SHA-256 checksums.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (state.isAuthorizedFaculty) {
                    item {
                        PrashnaPrimaryButton(
                            text = "Record Official Decision",
                            onClick = { onOpenDecision(submission.submissionId) },
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

// 10. Approval / Rejection Screen
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApprovalDecisionScreen(
    submissionId: String,
    viewModel: ProjectAssessmentViewModel,
    onBack: () -> Unit,
    onCompleted: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedDecision by remember { mutableStateOf(SubmissionStatus.APPROVED) }
    var feedback by remember { mutableStateOf("") }
    var evidenceInsufficient by remember { mutableStateOf(false) }

    val options = listOf(
        SubmissionStatus.APPROVED,
        SubmissionStatus.ADDITIONAL_EVIDENCE_REQUIRED,
        SubmissionStatus.REJECTED,
        SubmissionStatus.UNDER_REVIEW,
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Official Decision") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            state.errorMessage?.let { item { InlineErrorBanner(it) } }
            item {
                PrashnaSectionCard {
                    Text("Select Official Outcome", style = MaterialTheme.typography.titleMedium)
                    options.forEach { option ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            RadioButton(
                                selected = selectedDecision == option,
                                onClick = { selectedDecision = option },
                            )
                            Text(option.displayLabel, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = evidenceInsufficient, onCheckedChange = { evidenceInsufficient = it })
                        Text("Flag submitted evidence as insufficient", style = MaterialTheme.typography.bodySmall)
                    }
                    PrashnaTextField(
                        value = feedback,
                        onValueChange = { feedback = it },
                        label = "Structured Faculty Feedback",
                        placeholder = "Required for rejections or evidence requests (min 10 chars)",
                        singleLine = false,
                    )
                }
            }
            item {
                PrashnaPrimaryButton(
                    text = "Confirm ${selectedDecision.displayLabel}",
                    loading = state.isSubmitting,
                    onClick = {
                        viewModel.submitFacultyDecision(
                            submissionId = submissionId,
                            decision = selectedDecision,
                            feedback = feedback,
                            evidenceInsufficient = evidenceInsufficient,
                            onDone = onCompleted,
                        )
                    },
                )
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
