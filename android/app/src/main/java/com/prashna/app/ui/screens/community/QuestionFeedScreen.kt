package com.prashna.app.ui.screens.community

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prashna.app.core.ui.components.CenteredLoadingBox
import com.prashna.app.core.ui.components.InlineErrorBanner
import com.prashna.app.core.ui.components.OfflineConnectivityBanner
import com.prashna.app.core.ui.components.PrashnaBottomBar
import com.prashna.app.core.ui.components.PrashnaSectionCard
import com.prashna.app.domain.model.AnonymousQuestion
import com.prashna.app.domain.model.FeedSortMode
import com.prashna.app.navigation.PrashnaRoute

/**
 * Screen 1 of Part 3: Main Anonymous Academic Question Feed.
 * Supports pull-to-refresh, infinite pagination, sorting, bookmarks, and quick discovery links.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuestionFeedScreen(
    isOnline: Boolean,
    viewModel: CommunityViewModel,
    onNavigate: (PrashnaRoute) -> Unit,
    onOpenQuestion: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val unreadCount = state.notifications.count { !it.isRead }

    // Infinite scroll trigger when user nears the bottom of the feed
    val shouldLoadMore by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 3
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore && state.hasMore && !state.isLoadingMore) {
            viewModel.loadFeed(reset = false)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Academic Q&A")
                        Text(
                            text = state.profile?.collegeName?.ifBlank { "Verified campus" } ?: "Verified campus",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { onNavigate(PrashnaRoute.SearchQuestions) }) {
                        Icon(Icons.Outlined.Search, contentDescription = "Search questions")
                    }
                    IconButton(onClick = { onNavigate(PrashnaRoute.FilterQuestions) }) {
                        Icon(Icons.Outlined.FilterList, contentDescription = "Filter questions")
                    }
                    IconButton(onClick = { onNavigate(PrashnaRoute.Notifications) }) {
                        Icon(
                            Icons.Outlined.Notifications,
                            contentDescription = if (unreadCount > 0) "$unreadCount unread notifications" else "Notifications",
                            tint = if (unreadCount > 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onNavigate(PrashnaRoute.AskQuestion) },
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text("Ask") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        },
        bottomBar = {
            PrashnaBottomBar(
                currentRoute = PrashnaRoute.QuestionFeed.route,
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

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FeedSortMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.filter.sortMode == mode,
                        onClick = { viewModel.setSortMode(mode) },
                        label = { Text(mode.label) },
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(onClick = { onNavigate(PrashnaRoute.SubjectFeed) }) { Text("Subjects") }
                TextButton(onClick = { onNavigate(PrashnaRoute.DepartmentFeed) }) { Text("Departments") }
                TextButton(onClick = { onNavigate(PrashnaRoute.Bookmarks) }) {
                    Text("Saved (${state.bookmarkedIds.size})")
                }
            }

            state.errorMessage?.let {
                BoxErrorPadding(it) { viewModel.loadFeed(reset = true) }
            }

            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = { viewModel.loadFeed(reset = true, isPullToRefresh = true) },
                modifier = Modifier.fillMaxSize(),
            ) {
                if (state.isLoadingFeed && state.questions.isEmpty()) {
                    CenteredLoadingBox("Loading campus questions…")
                } else if (state.questions.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("No questions match yet", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Post an academic doubt anonymously to start a discussion in your college.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        state.myPersona?.let { persona ->
                            item(key = "anon_banner") {
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Your campus alias", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(persona.alias, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                        }
                                        Text(
                                            text = "Hidden from peers",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }

                        items(state.questions, key = { it.questionId }) { q ->
                            QuestionCard(
                                question = q,
                                onClick = { onOpenQuestion(q.questionId) },
                                onToggleUpvote = { viewModel.toggleUpvote("QUESTION", q.questionId) },
                                onToggleBookmark = { viewModel.toggleBookmark(q.questionId, q.isBookmarked) },
                            )
                        }

                        if (state.isLoadingMore) {
                            item(key = "loading_more") {
                                CenteredLoadingBox("Loading more questions…")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun QuestionCard(
    question: AnonymousQuestion,
    onClick: () -> Unit,
    onToggleUpvote: () -> Unit,
    onToggleBookmark: () -> Unit,
) {
    PrashnaSectionCard(modifier = Modifier.clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = question.anonymousAlias,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "${question.subject} · ${question.departmentName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (question.hasAcceptedAnswer) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = "Has accepted answer",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Text(
            text = question.title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = question.body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )

        if (question.tags.isNotEmpty()) {
            Text(
                text = question.tags.joinToString("  ") { "#$it" },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                MetricButton(
                    icon = Icons.Outlined.ThumbUp,
                    label = question.upvoteCount.toString(),
                    active = question.isUpvotedByMe,
                    onClick = onToggleUpvote,
                )
                MetricReadonly(Icons.Outlined.QuestionAnswer, question.answerCount.toString())
                MetricReadonly(Icons.Outlined.ChatBubbleOutline, question.commentCount.toString())
                MetricReadonly(Icons.Outlined.Visibility, question.viewCount.toString())
            }
            IconButton(onClick = onToggleBookmark, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = if (question.isBookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = if (question.isBookmarked) "Remove bookmark" else "Bookmark question",
                    tint = if (question.isBookmarked) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MetricButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.clickable(onClick = onClick).padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun MetricReadonly(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun BoxErrorPadding(message: String, onRetry: () -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        InlineErrorBanner(message = message, onRetry = onRetry)
    }
}
