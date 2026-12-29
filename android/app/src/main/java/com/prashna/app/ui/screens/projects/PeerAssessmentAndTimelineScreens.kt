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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import kotlin.math.roundToInt

// 11. Peer Assessment Dashboard
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeerAssessmentDashboardScreen(
    viewModel: ProjectAssessmentViewModel,
    onBack: () -> Unit,
    onStartEvaluation: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Peer Assessment") },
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
                PrashnaSectionCard {
                    DualCodedStatusLabel(Icons.Outlined.Lock, "Evaluator identity is strictly confidential", isPositive = true)
                    Text(
                        "Peer evaluations use opaque IDs and rounded timestamps. Self-evaluation and duplicate reviews are blocked server-side.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (state.peerAssignments.isEmpty()) {
                item {
                    PrashnaSectionCard {
                        Text("No peer reviews assigned", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Assigned projects from your verified college appear here once a peer assessment campaign opens.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                items(state.peerAssignments, key = { it.assignmentId }) { assignment ->
                    PrashnaSectionCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(assignment.projectTitle, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            DualCodedStatusLabel(
                                icon = if (assignment.status == "COMPLETED") Icons.Outlined.CheckCircle else Icons.Outlined.RateReview,
                                label = assignment.status,
                                isPositive = assignment.status == "COMPLETED",
                            )
                        }
                        if (assignment.status != "COMPLETED") {
                            PrashnaPrimaryButton(
                                text = "Evaluate Confidentially",
                                onClick = { onStartEvaluation(assignment.assignmentId) },
                            )
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

// 12. Peer Evaluation Form
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeerEvaluationFormScreen(
    assignmentId: String,
    viewModel: ProjectAssessmentViewModel,
    onBack: () -> Unit,
    onSubmitted: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val assignment = state.peerAssignments.firstOrNull { it.assignmentId == assignmentId }
        ?: state.peerAssignments.firstOrNull()
    val scores = remember {
        mutableStateMapOf<String, Int>().apply {
            state.criteria.forEach { put(it.criterionId, 4) }
        }
    }
    var writtenFeedback by remember { mutableStateOf("") }
    var improvement by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Confidential Evaluation") },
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
                    DualCodedStatusLabel(Icons.Outlined.Shield, "Your name and UID are never attached to this review", isPositive = true)
                    Text(assignment?.projectTitle ?: "Assigned Project", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Peer scores contribute constructive feedback only and cannot grant official faculty approval.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(state.criteria, key = { it.criterionId }) { criterion ->
                val value = scores[criterion.criterionId] ?: 4
                PrashnaSectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("${criterion.label} (${criterion.weightPercent}%)", style = MaterialTheme.typography.titleSmall)
                        Text("$value / ${criterion.maxScore}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = value.toFloat(),
                        onValueChange = { scores[criterion.criterionId] = it.roundToInt().coerceIn(1, criterion.maxScore) },
                        valueRange = 1f..criterion.maxScore.toFloat(),
                        steps = criterion.maxScore - 2,
                    )
                }
            }
            item {
                PrashnaSectionCard {
                    PrashnaTextField(
                        value = writtenFeedback,
                        onValueChange = { writtenFeedback = it },
                        label = "Constructive Feedback",
                        placeholder = "Strengths observed in the submitted evidence",
                        singleLine = false,
                    )
                    PrashnaTextField(
                        value = improvement,
                        onValueChange = { improvement = it },
                        label = "Improvement Suggestion",
                        placeholder = "Specific next steps to strengthen the work",
                        singleLine = false,
                    )
                }
            }
            item {
                PrashnaPrimaryButton(
                    text = "Submit Confidential Evaluation",
                    loading = state.isSubmitting,
                    onClick = {
                        viewModel.submitPeerEvaluation(
                            campaignId = assignment?.campaignId ?: "camp_default",
                            projectId = assignment?.projectId ?: state.selectedProjectId,
                            submissionId = assignment?.submissionId ?: state.selectedSubmissionId,
                            criterionScores = scores.toMap(),
                            writtenFeedback = writtenFeedback,
                            improvementSuggestion = improvement,
                            onSubmitted = onSubmitted,
                        )
                    },
                )
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

// 13. Assessment Results (k-anonymous student-visible view)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssessmentResultsScreen(
    projectId: String,
    viewModel: ProjectAssessmentViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Assessment Results") },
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
            if (state.aggregatedResults.isEmpty()) {
                item {
                    PrashnaSectionCard {
                        DualCodedStatusLabel(Icons.Outlined.Lock, "Protected by minimum peer threshold", isPositive = false)
                        Text(
                            "Aggregated peer feedback becomes visible only after the minimum number of confidential evaluations are received (k-anonymity).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                items(state.aggregatedResults, key = { it.resultId }) { result ->
                    PrashnaSectionCard {
                        Text("Campaign: ${result.campaignId}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (!result.thresholdMet) {
                            DualCodedStatusLabel(
                                icon = Icons.Outlined.Lock,
                                label = "Hidden (${result.evaluationCount}/${result.minEvaluationsRequired} reviews)",
                                isPositive = false,
                            )
                            LinearProgressIndicator(
                                progress = { (result.evaluationCount.toFloat() / result.minEvaluationsRequired.coerceAtLeast(1)).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                "To protect reviewer anonymity, scores and comments stay withheld until the minimum threshold is met.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            DualCodedStatusLabel(
                                icon = Icons.Outlined.CheckCircle,
                                label = "Aggregated from ${result.evaluationCount} confidential reviews",
                                isPositive = true,
                            )
                            Text(
                                "Weighted Average: ${"%.2f".format(result.averageOverallScore)} / 5.00",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            result.criterionAverages.forEach { (key, avg) ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(key.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodySmall)
                                    Text("${"%.2f".format(avg)} / 5", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            if (result.improvementSuggestions.isNotEmpty()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                Text("Constructive Improvement Themes", style = MaterialTheme.typography.titleSmall)
                                result.improvementSuggestions.forEach { tip ->
                                    Text("• $tip", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

// 14. Faculty Evaluation Dashboard
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FacultyEvaluationDashboardScreen(
    projectId: String,
    viewModel: ProjectAssessmentViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val campaignId = state.aggregatedResults.firstOrNull()?.campaignId ?: "camp_default"

    LaunchedEffect(projectId, campaignId) {
        if (state.isAuthorizedFaculty) {
            viewModel.loadFacultyEvaluations(campaignId, projectId)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Faculty Evaluation View") },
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
                item { InlineErrorBanner("Restricted to authorized faculty assigned to this project.") }
            } else {
                item {
                    PrashnaSectionCard {
                        DualCodedStatusLabel(Icons.Outlined.Shield, "De-identified & audit-logged access", isPositive = true)
                        Text(
                            "Individual submissions omit evaluator UIDs and exact timestamps to protect confidentiality while allowing faculty quality review.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                state.errorMessage?.let { item { InlineErrorBanner(it) } }
                items(state.facultyEvaluations, key = { it.evaluationId }) { eval ->
                    PrashnaSectionCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Review ${eval.evaluationId.take(10)}", style = MaterialTheme.typography.titleSmall)
                            Text("${"%.2f".format(eval.overallScore)} / 5", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(eval.writtenFeedback, style = MaterialTheme.typography.bodySmall)
                        if (eval.improvementSuggestion.isNotBlank()) {
                            Text("Suggestion: ${eval.improvementSuggestion}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

// 15. Project Progress Timeline
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectProgressTimelineScreen(
    projectId: String,
    viewModel: ProjectAssessmentViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Progress Timeline") },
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
            if (state.activityLogs.isEmpty()) {
                item {
                    PrashnaSectionCard {
                        Icon(Icons.Outlined.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("No timeline activity yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Every project update, milestone completion, evidence version, and official faculty decision is recorded here chronologically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                items(state.activityLogs, key = { it.logId }) { log ->
                    PrashnaSectionCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(log.action.replace("_", " "), style = MaterialTheme.typography.titleSmall)
                            Text(log.actorRole, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(log.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
