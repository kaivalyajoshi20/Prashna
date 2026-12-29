package com.prashna.app.ui.screens.community

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prashna.app.core.ui.components.InlineErrorBanner
import com.prashna.app.core.ui.components.PrashnaPrimaryButton
import com.prashna.app.core.ui.components.PrashnaSectionCard
import com.prashna.app.core.ui.components.PrashnaTextField
import com.prashna.app.domain.model.ReportCategory

/**
 * Screen 11 of Part 3: Notifications & Preferences Screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    viewModel: CommunityViewModel,
    onBack: () -> Unit,
    onOpenQuestion: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs = state.preferences

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Notifications") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (prefs != null) {
                item(key = "prefs") {
                    PrashnaSectionCard {
                        Text("Alert preferences", style = MaterialTheme.typography.titleMedium)
                        PrefRow("New answers", prefs.newAnswers) {
                            viewModel.updateNotificationPrefs(prefs.copy(newAnswers = it))
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        PrefRow("Comment replies", prefs.commentReplies) {
                            viewModel.updateNotificationPrefs(prefs.copy(commentReplies = it))
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        PrefRow("Helpful & accepted marks", prefs.helpfulMarks && prefs.acceptedAnswers) {
                            viewModel.updateNotificationPrefs(prefs.copy(helpfulMarks = it, acceptedAnswers = it))
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        PrefRow("Academic discussions", prefs.discussionUpdates) {
                            viewModel.updateNotificationPrefs(prefs.copy(discussionUpdates = it))
                        }
                    }
                }
            }

            item { Text("Recent activity", style = MaterialTheme.typography.titleMedium) }

            if (state.notifications.isEmpty()) {
                item {
                    PrashnaSectionCard {
                        Text(
                            "You are all caught up.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                items(state.notifications, key = { it.notificationId }) { notif ->
                    PrashnaSectionCard(
                        modifier = Modifier.clickable {
                            viewModel.markNotificationRead(notif.notificationId)
                            if (notif.questionId.isNotBlank()) onOpenQuestion(notif.questionId)
                        },
                    ) {
                        Text(
                            text = notif.title,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = if (notif.isRead) FontWeight.Normal else FontWeight.SemiBold,
                            ),
                            color = if (notif.isRead) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = notif.body,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrefRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/**
 * Screen 12 of Part 3: Report Content Screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportContentScreen(
    viewModel: CommunityViewModel,
    onBack: () -> Unit,
    onSubmitted: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedCategory by remember { mutableStateOf(ReportCategory.SPAM) }
    var details by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Report Content") },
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

            PrashnaSectionCard {
                Text("Select violation category", style = MaterialTheme.typography.titleMedium)
                ReportCategory.entries.forEach { category ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedCategory = category },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = selectedCategory == category, onClick = { selectedCategory = category })
                        Text(category.label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            PrashnaTextField(
                value = details,
                onValueChange = { details = it },
                label = "Additional context (optional)",
                placeholder = "Describe why this content violates community guidelines.",
                singleLine = false,
            )

            PrashnaPrimaryButton(
                text = "Submit report",
                loading = state.isSubmitting,
                onClick = { viewModel.submitReport(selectedCategory, details, onSubmitted) },
            )
        }
    }
}
