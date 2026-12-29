package com.prashna.app.ui.screens.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prashna.app.core.ui.components.CenteredLoadingBox
import com.prashna.app.core.ui.components.InlineErrorBanner
import com.prashna.app.core.ui.components.PrashnaPrimaryButton
import com.prashna.app.core.ui.components.PrashnaSecondaryButton
import com.prashna.app.core.ui.components.PrashnaSectionCard
import com.prashna.app.core.ui.components.PrashnaTextField
import com.prashna.app.domain.model.UnifiedNotificationCategory

// 9. Global Campus Search (Questions, Subjects, Departments, Projects)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalSearchScreen(
    viewModel: AdminAndPlatformViewModel,
    onBack: () -> Unit,
    onOpenRoute: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf(state.searchQuery) }
    val scopes = listOf("ALL", "QUESTIONS", "SUBJECTS", "DEPARTMENTS", "PROJECTS")

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Global Search") },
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
            item {
                PrashnaSectionCard {
                    PrashnaTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = "Search questions, subjects, departments, projects",
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        scopes.forEach { scope ->
                            FilterChip(
                                selected = state.searchScope == scope,
                                onClick = { viewModel.runGlobalSearch(query, scope) },
                                label = { Text(scope.lowercase().replaceFirstChar { it.uppercase() }) },
                            )
                        }
                    }
                    PrashnaPrimaryButton(
                        text = "Search Campus",
                        loading = state.isSearching,
                        onClick = { viewModel.runGlobalSearch(query, state.searchScope) },
                    )
                }
            }

            if (state.recentSearches.isNotEmpty() && state.searchResults.isEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Recent searches", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            state.recentSearches.forEach { recent ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        query = recent
                                        viewModel.runGlobalSearch(recent, state.searchScope)
                                    },
                                    label = { Text(recent) },
                                )
                            }
                        }
                    }
                }
            }

            state.errorMessage?.let { item { InlineErrorBanner(it) } }

            if (state.isSearching) {
                item { CenteredLoadingBox("Searching your verified college…") }
            } else if (state.searchResults.isEmpty()) {
                item {
                    PrashnaSectionCard {
                        Icon(Icons.Outlined.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Scoped to your verified college", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Cross-college data is never returned. Try searching for a subject, department code, project title, or question keyword.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                items(state.searchResults, key = { "${it.type}_${it.id}" }) { result ->
                    PrashnaSectionCard {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(result.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Text(result.type, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(result.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        PrashnaSecondaryButton(text = "Open", onClick = { onOpenRoute(result.route) })
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

// 10. Unified Notification Hub (Categorized with Deep Links)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnifiedNotificationsScreen(
    viewModel: AdminAndPlatformViewModel,
    onBack: () -> Unit,
    onOpenLegacyNotifications: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Notification Center") },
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
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    UnifiedNotificationCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = state.selectedNotificationCategory == cat,
                            onClick = { viewModel.selectNotificationCategory(cat) },
                            label = { Text(cat.label) },
                        )
                    }
                }
            }
            item {
                PrashnaSectionCard {
                    Icon(Icons.Outlined.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Deduplicated FCM & In-App Alerts", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Filters: ${state.selectedNotificationCategory.label}. Covers account verification, faculty approval, Q&A replies, project submissions, peer review assignments, moderation notices, and security alerts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    PrashnaPrimaryButton(
                        text = "Manage Preferences & Inbox",
                        onClick = onOpenLegacyNotifications,
                    )
                }
            }
        }
    }
}
