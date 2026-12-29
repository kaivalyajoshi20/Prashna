package com.prashna.app.ui.screens.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prashna.app.core.ui.components.CenteredLoadingBox
import com.prashna.app.core.ui.components.DualCodedStatusLabel
import com.prashna.app.core.ui.components.OfflineConnectivityBanner
import com.prashna.app.core.ui.components.PrashnaBottomBar
import com.prashna.app.core.ui.components.PrashnaPrimaryButton
import com.prashna.app.core.ui.components.PrashnaSectionCard
import com.prashna.app.domain.model.AccountType
import com.prashna.app.navigation.PrashnaRoute

@Composable
fun DashboardPlaceholderScreen(
    isOnline: Boolean,
    onNavigate: (PrashnaRoute) -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("PRASHNA") },
            )
        },
        bottomBar = {
            PrashnaBottomBar(
                currentRoute = PrashnaRoute.Dashboard.route,
                onNavigate = onNavigate,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
        ) {
            OfflineConnectivityBanner(visible = !isOnline)

            if (state.isLoading) {
                CenteredLoadingBox("Preparing workspace…")
            } else {
                val profile = state.profile
                val roleLabel = when {
                    profile?.isAuthorizedFaculty == true -> "Verified Faculty"
                    profile?.accountType == AccountType.STUDENT -> "Verified Student"
                    else -> "Pending Role Setup"
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Column(
                            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Welcome, ${profile?.displayName ?: "Campus Member"}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = listOfNotNull(roleLabel, profile?.department?.takeIf { it.isNotBlank() }).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    item {
                        PrashnaSectionCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("PRASHNA Complete", style = MaterialTheme.typography.titleMedium)
                                DualCodedStatusLabel(
                                    icon = Icons.Outlined.VerifiedUser,
                                    label = "Part 5",
                                    isPositive = true,
                                )
                            }
                            Text(
                                text = "All five modules active: verified campus identity, anonymous Q&A, project evidence reviews, confidential peer evaluation, global search, unified notifications, and super admin governance.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    items(state.modules, key = { it.id }) { slot ->
                        PrashnaSectionCard {
                            Text(
                                text = slot.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = slot.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                            if (slot.enabled && slot.id == "qa") {
                                PrashnaPrimaryButton(
                                    text = "Open Academic Q&A",
                                    onClick = { onNavigate(PrashnaRoute.QuestionFeed) },
                                )
                            } else if (slot.enabled && slot.id == "evidence") {
                                PrashnaPrimaryButton(
                                    text = if (profile?.isAuthorizedFaculty == true) "Open Approval Queue" else "Open Projects",
                                    onClick = {
                                        val dest = if (profile?.isAuthorizedFaculty == true) {
                                            PrashnaRoute.FacultyApprovalDashboard
                                        } else {
                                            PrashnaRoute.ProjectDashboard
                                        }
                                        onNavigate(dest)
                                    },
                                )
                            } else if (slot.enabled && slot.id == "peer") {
                                PrashnaPrimaryButton(
                                    text = "Open Peer Assessments",
                                    onClick = { onNavigate(PrashnaRoute.PeerAssessmentDashboard) },
                                )
                            } else if (slot.enabled && slot.id == "governance") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    PrashnaPrimaryButton(
                                        text = "Search",
                                        onClick = { onNavigate(PrashnaRoute.GlobalSearch) },
                                        modifier = Modifier.weight(1f),
                                    )
                                    PrashnaPrimaryButton(
                                        text = "Alerts",
                                        onClick = { onNavigate(PrashnaRoute.UnifiedNotifications) },
                                        modifier = Modifier.weight(1f),
                                    )
                                    PrashnaPrimaryButton(
                                        text = "Admin",
                                        onClick = { onNavigate(PrashnaRoute.AdminDashboard) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            } else {
                                Text(
                                    text = slot.partLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
