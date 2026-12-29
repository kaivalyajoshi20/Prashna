package com.prashna.app.ui.screens.admin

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
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.prashna.app.core.ui.components.PrashnaPrimaryButton
import com.prashna.app.core.ui.components.PrashnaSecondaryButton
import com.prashna.app.core.ui.components.PrashnaSectionCard
import com.prashna.app.core.ui.components.PrashnaTextField
import com.prashna.app.domain.model.AccountStatus
import com.prashna.app.domain.model.ModerationDecision
import com.prashna.app.domain.model.PlatformSettingsRecord
import com.prashna.app.navigation.PrashnaRoute

// 1. Platform Super Admin Dashboard
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    viewModel: AdminAndPlatformViewModel,
    onBack: () -> Unit,
    onNavigate: (PrashnaRoute) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Super Admin Console") },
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
            if (state.isCheckingRole) {
                item { CenteredLoadingBox("Verifying super admin claim…") }
            } else if (!state.isSuperAdmin) {
                item {
                    InlineErrorBanner("Access denied. Platform super administrator privileges are provisioned exclusively via trusted backend scripts.")
                }
            } else {
                item {
                    PrashnaSectionCard {
                        DualCodedStatusLabel(Icons.Outlined.AdminPanelSettings, "Single platform-wide super admin active", isPositive = true)
                        Text(
                            "Every college update, faculty approval, read-only account restriction, and moderation decision is written to immutable audit logs.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                item {
                    PrashnaPrimaryButton(
                        text = "Colleges, Domains & Academic Units",
                        onClick = { onNavigate(PrashnaRoute.AdminColleges) },
                    )
                }
                item {
                    PrashnaSecondaryButton(
                        text = "Faculty Approval Queue",
                        onClick = { onNavigate(PrashnaRoute.AdminFacultyApprovals) },
                    )
                }
                item {
                    PrashnaSecondaryButton(
                        text = "User Read-Only Restrictions",
                        onClick = { onNavigate(PrashnaRoute.AdminUserModeration) },
                    )
                }
                item {
                    PrashnaSecondaryButton(
                        text = "Content Moderation Queue",
                        onClick = { onNavigate(PrashnaRoute.AdminContentModeration) },
                    )
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrashnaSecondaryButton(
                            text = "Moderation Log",
                            onClick = { onNavigate(PrashnaRoute.AdminModerationHistory) },
                            modifier = Modifier.weight(1f),
                        )
                        PrashnaSecondaryButton(
                            text = "Security Logs",
                            onClick = { onNavigate(PrashnaRoute.AdminSecurityLogs) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                item {
                    PrashnaSecondaryButton(
                        text = "Platform Settings",
                        onClick = { onNavigate(PrashnaRoute.AdminPlatformSettings) },
                    )
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

// 2. College & Approved Domain Management
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollegeAndDomainManagementScreen(
    viewModel: AdminAndPlatformViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var collegeId by remember { mutableStateOf("") }
    var collegeCode by remember { mutableStateOf("") }
    var collegeName by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var domain by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Colleges & Domains") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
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
            state.statusMessage?.let {
                item { PrashnaSectionCard { DualCodedStatusLabel(Icons.Outlined.CheckCircle, it, isPositive = true) } }
            }
            item {
                PrashnaSectionCard {
                    Text("Add or Update College", style = MaterialTheme.typography.titleMedium)
                    PrashnaTextField(value = collegeId, onValueChange = { collegeId = it }, label = "College ID", placeholder = "iitb")
                    PrashnaTextField(value = collegeCode, onValueChange = { collegeCode = it }, label = "Short Code", placeholder = "IITB")
                    PrashnaTextField(value = collegeName, onValueChange = { collegeName = it }, label = "Institution Name")
                    PrashnaTextField(value = city, onValueChange = { city = it }, label = "City")
                    PrashnaPrimaryButton(
                        text = "Save College",
                        loading = state.isSubmitting,
                        onClick = { viewModel.upsertCollege(collegeId, collegeCode, collegeName, city) },
                    )
                }
            }
            item {
                PrashnaSectionCard {
                    Text("Approve Institutional Email Domain", style = MaterialTheme.typography.titleMedium)
                    PrashnaTextField(value = domain, onValueChange = { domain = it }, label = "Domain", placeholder = "iitb.ac.in")
                    PrashnaPrimaryButton(
                        text = "Approve Domain",
                        loading = state.isSubmitting,
                        onClick = { viewModel.upsertDomain(domain, collegeId, collegeName) },
                    )
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

// 3. Faculty Approval Queue (Super Admin)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FacultyApprovalQueueScreen(
    viewModel: AdminAndPlatformViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var approvalId by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Faculty Approvals") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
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
            state.statusMessage?.let {
                item { PrashnaSectionCard { DualCodedStatusLabel(Icons.Outlined.CheckCircle, it, isPositive = true) } }
            }
            item {
                PrashnaSectionCard {
                    Text("Review Faculty Request", style = MaterialTheme.typography.titleMedium)
                    PrashnaTextField(value = approvalId, onValueChange = { approvalId = it }, label = "Approval ID ({uid}_{collegeId})")
                    PrashnaTextField(value = notes, onValueChange = { notes = it }, label = "Verification Notes", singleLine = false)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrashnaPrimaryButton(
                            text = "Approve Faculty",
                            loading = state.isSubmitting,
                            onClick = { viewModel.reviewFaculty(approvalId, true, notes) },
                            modifier = Modifier.weight(1f),
                        )
                        PrashnaSecondaryButton(
                            text = "Reject",
                            onClick = { viewModel.reviewFaculty(approvalId, false, notes) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

// 4. User Moderation & Immediate Read-Only Restriction Screen
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserModerationScreen(
    viewModel: AdminAndPlatformViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var targetUid by remember { mutableStateOf("") }
    var selectedStatus by remember { mutableStateOf(AccountStatus.RESTRICTED_READ_ONLY) }
    var reason by remember { mutableStateOf("") }
    var confirmDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Account Restrictions") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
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
            state.statusMessage?.let {
                item { PrashnaSectionCard { DualCodedStatusLabel(Icons.Outlined.CheckCircle, it, isPositive = true) } }
            }
            item {
                PrashnaSectionCard {
                    DualCodedStatusLabel(Icons.Outlined.Lock, "Immediate Read-Only Restriction Mode", isPositive = false)
                    Text(
                        "Restricted users can still sign in and read permitted campus records, while all writes and uploads are blocked across Firestore rules, Storage rules, and Cloud Functions until reinstated.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    PrashnaTextField(value = targetUid, onValueChange = { targetUid = it }, label = "Target User UID")
                    AccountStatus.entries.forEach { st ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = selectedStatus == st, onClick = { selectedStatus = st })
                            Text(st.displayLabel, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    PrashnaTextField(value = reason, onValueChange = { reason = it }, label = "Mandatory Audit Justification", singleLine = false)
                    PrashnaPrimaryButton(
                        text = "Apply ${selectedStatus.displayLabel}",
                        loading = state.isSubmitting,
                        onClick = { confirmDialog = true },
                    )
                }
            }
        }
    }

    if (confirmDialog) {
        AlertDialog(
            onDismissRequest = { confirmDialog = false },
            title = { Text("Confirm Account Action") },
            text = { Text("Set account $targetUid to ${selectedStatus.displayLabel}? This action is logged permanently.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDialog = false
                        viewModel.setUserAccountStatus(targetUid, selectedStatus, reason)
                    },
                ) { Text("Confirm") }
            },
            dismissButton = { TextButton(onClick = { confirmDialog = false }) { Text("Cancel") } },
        )
    }
}

// 5. Content Moderation Queue
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContentModerationQueueScreen(
    viewModel: AdminAndPlatformViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var reportId by remember { mutableStateOf("") }
    var decision by remember { mutableStateOf(ModerationDecision.REMOVE_CONTENT) }
    var reason by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Content Moderation") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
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
            state.statusMessage?.let {
                item { PrashnaSectionCard { DualCodedStatusLabel(Icons.Outlined.CheckCircle, it, isPositive = true) } }
            }
            item {
                PrashnaSectionCard {
                    DualCodedStatusLabel(Icons.Outlined.Gavel, "Apply Moderation Decision", isPositive = true)
                    PrashnaTextField(value = reportId, onValueChange = { reportId = it }, label = "Report ID")
                    ModerationDecision.entries.forEach { d ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = decision == d, onClick = { decision = d })
                            Text(d.displayLabel, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    PrashnaTextField(value = reason, onValueChange = { reason = it }, label = "Justification (min 10 chars)", singleLine = false)
                    PrashnaPrimaryButton(
                        text = "Record Decision",
                        loading = state.isSubmitting,
                        onClick = { viewModel.moderateReport(reportId, decision, reason) },
                    )
                }
            }
        }
    }
}

// 6. Moderation History
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModerationHistoryScreen(
    viewModel: AdminAndPlatformViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Moderation History") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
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
            if (state.moderationHistory.isEmpty()) {
                item {
                    PrashnaSectionCard {
                        Icon(Icons.Outlined.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("No moderation decisions recorded yet.", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            } else {
                items(state.moderationHistory, key = { it.actionId }) { act ->
                    PrashnaSectionCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(act.decision, style = MaterialTheme.typography.titleSmall)
                            Text(act.collegeId, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Text("${act.targetType} / ${act.targetId}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(act.reason, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

// 7. Security Audit Logs
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecurityAuditLogsScreen(
    viewModel: AdminAndPlatformViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Security Audit Logs") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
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
            if (state.securityLogs.isEmpty()) {
                item {
                    PrashnaSectionCard {
                        Icon(Icons.Outlined.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Immutable security logs appear here as admin and security events occur.", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            } else {
                items(state.securityLogs, key = { it.logId }) { log ->
                    PrashnaSectionCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(log.eventType.replace("_", " "), style = MaterialTheme.typography.titleSmall)
                            Text(
                                log.outcome,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (log.outcome == "SUCCESS") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            )
                        }
                        Text(log.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

// 8. Platform Settings
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlatformSettingsScreen(
    viewModel: AdminAndPlatformViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var maintenance by remember(state.platformSettings.maintenanceMode) { mutableStateOf(state.platformSettings.maintenanceMode) }
    var semester by remember(state.platformSettings.activeSemesterLabel) { mutableStateOf(state.platformSettings.activeSemesterLabel) }
    var minPeer by remember(state.platformSettings.defaultMinPeerEvaluations) { mutableStateOf(state.platformSettings.defaultMinPeerEvaluations.toString()) }
    var maxMb by remember(state.platformSettings.maxEvidenceUploadMb) { mutableStateOf(state.platformSettings.maxEvidenceUploadMb.toString()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Platform Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back") }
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
            state.statusMessage?.let {
                item { PrashnaSectionCard { DualCodedStatusLabel(Icons.Outlined.Settings, it, isPositive = true) } }
            }
            item {
                PrashnaSectionCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Maintenance Mode", style = MaterialTheme.typography.titleSmall)
                        Switch(checked = maintenance, onCheckedChange = { maintenance = it })
                    }
                    PrashnaTextField(value = semester, onValueChange = { semester = it }, label = "Active Academic Semester")
                    PrashnaTextField(value = minPeer, onValueChange = { minPeer = it }, label = "Default Peer k-Anonymity Threshold")
                    PrashnaTextField(value = maxMb, onValueChange = { maxMb = it }, label = "Max Evidence Upload (MB)")
                    PrashnaPrimaryButton(
                        text = "Save Platform Settings",
                        loading = state.isSubmitting,
                        onClick = {
                            viewModel.savePlatformSettings(
                                PlatformSettingsRecord(
                                    maintenanceMode = maintenance,
                                    activeSemesterLabel = semester,
                                    defaultMinPeerEvaluations = minPeer.toIntOrNull()?.coerceIn(2, 10) ?: 3,
                                    maxEvidenceUploadMb = maxMb.toIntOrNull()?.coerceIn(5, 50) ?: 25,
                                ),
                            )
                        },
                    )
                }
            }
        }
    }
}
