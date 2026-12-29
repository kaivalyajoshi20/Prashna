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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import com.prashna.app.core.ui.components.CenteredLoadingBox
import com.prashna.app.core.ui.components.DualCodedStatusLabel
import com.prashna.app.core.ui.components.InlineErrorBanner
import com.prashna.app.core.ui.components.OfflineConnectivityBanner
import com.prashna.app.core.ui.components.PrashnaBottomBar
import com.prashna.app.core.ui.components.PrashnaPrimaryButton
import com.prashna.app.core.ui.components.PrashnaSecondaryButton
import com.prashna.app.core.ui.components.PrashnaSectionCard
import com.prashna.app.core.ui.components.PrashnaTextField
import com.prashna.app.domain.model.SubmissionStatus
import com.prashna.app.navigation.PrashnaRoute

// 1. Project Dashboard
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectDashboardScreen(
    isOnline: Boolean,
    viewModel: ProjectAssessmentViewModel,
    onNavigate: (PrashnaRoute) -> Unit,
    onOpenProject: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Projects") },
                actions = {
                    IconButton(onClick = { onNavigate(PrashnaRoute.CreateProject) }) {
                        Icon(Icons.Outlined.Add, contentDescription = "Create Project")
                    }
                },
            )
        },
        bottomBar = {
            PrashnaBottomBar(
                currentRoute = PrashnaRoute.ProjectDashboard.route,
                onNavigate = onNavigate,
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding),
        ) {
            OfflineConnectivityBanner(visible = !isOnline)
            if (state.isLoading) {
                CenteredLoadingBox("Loading academic projects…")
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PrashnaPrimaryButton(
                                text = "New Project",
                                onClick = { onNavigate(PrashnaRoute.CreateProject) },
                                modifier = Modifier.weight(1f),
                            )
                            PrashnaSecondaryButton(
                                text = "Peer Reviews",
                                onClick = { onNavigate(PrashnaRoute.PeerAssessmentDashboard) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    if (state.isAuthorizedFaculty) {
                        item {
                            PrashnaSecondaryButton(
                                text = "Faculty Approval Queue (${state.facultyProjects.size})",
                                onClick = { onNavigate(PrashnaRoute.FacultyApprovalDashboard) },
                            )
                        }
                    }

                    state.statusMessage?.let { msg ->
                        item {
                            PrashnaSectionCard {
                                DualCodedStatusLabel(Icons.Outlined.CheckCircle, msg, isPositive = true)
                            }
                        }
                    }

                    if (state.myProjects.isEmpty()) {
                        item {
                            PrashnaSectionCard {
                                Icon(Icons.Outlined.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("No projects yet", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Create an individual or group project to define milestones, submit versioned evidence, and request official faculty approval.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        items(state.myProjects, key = { it.projectId }) { project ->
                            PrashnaSectionCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(project.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                    DualCodedStatusLabel(
                                        icon = if (project.latestApprovalStatus == SubmissionStatus.APPROVED) Icons.Outlined.CheckCircle else Icons.Outlined.HourglassTop,
                                        label = project.latestApprovalStatus.displayLabel,
                                        isPositive = project.latestApprovalStatus == SubmissionStatus.APPROVED,
                                    )
                                }
                                Text(
                                    "${project.subject} · ${project.semester} · ${if (project.isGroupProject) "Group" else "Individual"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                LinearProgressIndicator(
                                    progress = { (project.progressPercent.coerceIn(0, 100)) / 100f },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Text(
                                    "${project.completedMilestones}/${project.milestoneCount} milestones · ${project.submissionCount} versions",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                PrashnaSecondaryButton(
                                    text = "Open Project",
                                    onClick = {
                                        viewModel.selectProject(project.projectId)
                                        onOpenProject(project.projectId)
                                    },
                                )
                            }
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }
}

// 2. Create Project
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateProjectScreen(
    viewModel: ProjectAssessmentViewModel,
    onBack: () -> Unit,
    onCreated: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var semester by remember { mutableStateOf("Semester 6") }
    var objectives by remember { mutableStateOf("") }
    var isGroup by remember { mutableStateOf(true) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Create Project") },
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
            state.errorMessage?.let { msg ->
                item { InlineErrorBanner(message = msg) }
            }
            item {
                PrashnaSectionCard {
                    PrashnaTextField(value = title, onValueChange = { title = it }, label = "Project Title", placeholder = "Smart Campus Energy Monitor")
                    PrashnaTextField(value = subject, onValueChange = { subject = it }, label = "Subject", placeholder = "Embedded Systems")
                    PrashnaTextField(value = semester, onValueChange = { semester = it }, label = "Academic Semester", placeholder = "Semester 6")
                    PrashnaTextField(value = description, onValueChange = { description = it }, label = "Description", singleLine = false)
                    PrashnaTextField(
                        value = objectives,
                        onValueChange = { objectives = it },
                        label = "Objectives (one per line)",
                        singleLine = false,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("Group Project", style = MaterialTheme.typography.titleSmall)
                            Text("Allows adding verified college teammates", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = isGroup, onCheckedChange = { isGroup = it })
                    }
                }
            }
            item {
                PrashnaPrimaryButton(
                    text = "Create Project",
                    loading = state.isSubmitting,
                    onClick = {
                        val deadline = System.currentTimeMillis() + 30L * 24L * 3600L * 1000L
                        viewModel.createProject(
                            title = title,
                            description = description,
                            subject = subject,
                            semester = semester,
                            objectivesText = objectives,
                            isGroupProject = isGroup,
                            deadlineEpochMs = deadline,
                            onCreated = onCreated,
                        )
                    },
                )
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

// 3. Project Details
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectDetailsScreen(
    projectId: String,
    viewModel: ProjectAssessmentViewModel,
    onBack: () -> Unit,
    onOpenTeam: (String) -> Unit,
    onOpenMilestones: (String) -> Unit,
    onOpenSubmitEvidence: (String) -> Unit,
    onOpenHistory: (String) -> Unit,
    onOpenResults: (String) -> Unit,
    onOpenTimeline: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val project = (state.myProjects + state.facultyProjects).firstOrNull { it.projectId == projectId } ?: state.activeProject

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Project Details") },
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
            if (project == null) {
                item { CenteredLoadingBox("Loading project…") }
            } else {
                item {
                    PrashnaSectionCard {
                        Text(project.title, style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "${project.subject} · ${project.semester} · ${project.departmentName.ifBlank { project.departmentId }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        DualCodedStatusLabel(
                            icon = if (project.latestApprovalStatus == SubmissionStatus.APPROVED) Icons.Outlined.CheckCircle else Icons.Outlined.Schedule,
                            label = "Official status: ${project.latestApprovalStatus.displayLabel}",
                            isPositive = project.latestApprovalStatus == SubmissionStatus.APPROVED,
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        Text(project.description, style = MaterialTheme.typography.bodyMedium)
                        if (project.objectives.isNotEmpty()) {
                            Text("Objectives", style = MaterialTheme.typography.titleSmall)
                            project.objectives.forEach { obj ->
                                Text("• $obj", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                item {
                    PrashnaSectionCard {
                        Text("Progress", style = MaterialTheme.typography.titleMedium)
                        LinearProgressIndicator(
                            progress = { project.progressPercent.coerceIn(0, 100) / 100f },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            "${project.progressPercent}% complete · ${project.completedMilestones}/${project.milestoneCount} milestones · ${project.submissionCount} versions",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                item {
                    PrashnaPrimaryButton(text = "Submit Project Evidence", onClick = { onOpenSubmitEvidence(project.projectId) })
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrashnaSecondaryButton(text = "Team", onClick = { onOpenTeam(project.projectId) }, modifier = Modifier.weight(1f))
                        PrashnaSecondaryButton(text = "Milestones", onClick = { onOpenMilestones(project.projectId) }, modifier = Modifier.weight(1f))
                    }
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrashnaSecondaryButton(text = "History", onClick = { onOpenHistory(project.projectId) }, modifier = Modifier.weight(1f))
                        PrashnaSecondaryButton(text = "Timeline", onClick = { onOpenTimeline(project.projectId) }, modifier = Modifier.weight(1f))
                    }
                }
                item {
                    PrashnaSecondaryButton(text = "Assessment Results (k-Anonymous)", onClick = { onOpenResults(project.projectId) })
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

// 4. Team Management
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamManagementScreen(
    projectId: String,
    viewModel: ProjectAssessmentViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var memberUid by remember { mutableStateOf("") }
    var memberRole by remember { mutableStateOf("Developer") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Team Management") },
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
                    Text("Add Verified Teammate", style = MaterialTheme.typography.titleMedium)
                    PrashnaTextField(value = memberUid, onValueChange = { memberUid = it }, label = "Student User ID", placeholder = "stu_verified_104")
                    PrashnaTextField(value = memberRole, onValueChange = { memberRole = it }, label = "Team Role", placeholder = "Research Lead / Developer")
                    PrashnaPrimaryButton(
                        text = "Add Member",
                        loading = state.isSubmitting,
                        onClick = {
                            viewModel.addTeamMember(projectId, memberUid, memberRole)
                            memberUid = ""
                        },
                    )
                }
            }
            items(state.members, key = { it.memberId }) { member ->
                PrashnaSectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Group, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text(member.displayName.ifBlank { member.uid }, style = MaterialTheme.typography.titleSmall)
                                Text(member.role, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text(member.status, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

// 5. Project Milestones
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectMilestonesScreen(
    projectId: String,
    viewModel: ProjectAssessmentViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var title by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Project Milestones") },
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
                    Text("Add Milestone", style = MaterialTheme.typography.titleMedium)
                    PrashnaTextField(value = title, onValueChange = { title = it }, label = "Milestone Title", placeholder = "System Architecture Report")
                    PrashnaPrimaryButton(
                        text = "Save Milestone",
                        loading = state.isSubmitting,
                        onClick = {
                            val due = System.currentTimeMillis() + 14L * 24L * 3600L * 1000L
                            viewModel.saveMilestone(projectId, "", title, due, false)
                            title = ""
                        },
                    )
                }
            }
            items(state.milestones, key = { it.milestoneId }) { milestone ->
                PrashnaSectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Checkbox(
                                checked = milestone.completed,
                                onCheckedChange = { checked ->
                                    viewModel.saveMilestone(projectId, milestone.milestoneId, milestone.title, milestone.dueEpochMs, checked)
                                },
                            )
                            Text(milestone.title, style = MaterialTheme.typography.titleSmall)
                        }
                        Icon(
                            imageVector = if (milestone.completed) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (milestone.completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
