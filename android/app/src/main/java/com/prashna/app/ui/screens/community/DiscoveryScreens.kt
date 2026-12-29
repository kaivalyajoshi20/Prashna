package com.prashna.app.ui.screens.community

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prashna.app.core.ui.components.PrashnaPrimaryButton
import com.prashna.app.core.ui.components.PrashnaSectionCard
import com.prashna.app.core.ui.components.PrashnaSecondaryButton
import com.prashna.app.core.ui.components.PrashnaTextField
import com.prashna.app.domain.model.FeedSortMode

private val ACADEMIC_SUBJECTS = listOf(
    "Algorithms", "Data Structures", "Operating Systems",
    "DBMS", "Computer Networks", "Linear Algebra", "Thermodynamics",
)

/**
 * Screen 6 of Part 3: Search Questions Screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchQuestionsScreen(
    viewModel: CommunityViewModel,
    onBack: () -> Unit,
    onOpenQuestion: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Search Questions") },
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PrashnaTextField(
                    value = state.filter.searchQuery,
                    onValueChange = viewModel::setSearchQuery,
                    label = "Search title, topic, tag, or dept",
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = viewModel::runSearch) {
                    Icon(Icons.Outlined.Search, contentDescription = "Run search")
                }
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                items(state.questions, key = { it.questionId }) { q ->
                    QuestionCard(
                        question = q,
                        onClick = { onOpenQuestion(q.questionId) },
                        onToggleUpvote = { viewModel.toggleUpvote("QUESTION", q.questionId) },
                        onToggleBookmark = { viewModel.toggleBookmark(q.questionId, q.isBookmarked) },
                    )
                }
            }
        }
    }
}

/**
 * Screen 7 of Part 3: Filter Questions Screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterQuestionsScreen(
    viewModel: CommunityViewModel,
    onBack: () -> Unit,
    onApplied: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedSort by remember { mutableStateOf(state.filter.sortMode) }
    var selectedSubject by remember { mutableStateOf(state.filter.subject.orEmpty()) }
    var selectedDeptId by remember { mutableStateOf(state.filter.departmentId.orEmpty()) }
    var unansweredOnly by remember { mutableStateOf(state.filter.unansweredOnly) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Filter Feed") },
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            PrashnaSectionCard {
                Text("Sort order", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FeedSortMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedSort == mode,
                            onClick = { selectedSort = mode },
                            label = { Text(mode.label) },
                        )
                    }
                }
            }

            PrashnaSectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Unanswered only", style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = unansweredOnly, onCheckedChange = { unansweredOnly = it })
                }
            }

            PrashnaSectionCard {
                Text("Subject", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = selectedSubject.isBlank(),
                        onClick = { selectedSubject = "" },
                        label = { Text("All") },
                    )
                    ACADEMIC_SUBJECTS.forEach { subj ->
                        FilterChip(
                            selected = selectedSubject == subj,
                            onClick = { selectedSubject = subj },
                            label = { Text(subj) },
                        )
                    }
                }
            }

            PrashnaSectionCard {
                Text("Department", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = selectedDeptId.isBlank(),
                        onClick = { selectedDeptId = "" },
                        label = { Text("All") },
                    )
                    state.departments.forEach { dept ->
                        FilterChip(
                            selected = selectedDeptId == dept.departmentId,
                            onClick = { selectedDeptId = dept.departmentId },
                            label = { Text(dept.code) },
                        )
                    }
                }
            }

            PrashnaPrimaryButton(
                text = "Apply filters",
                onClick = {
                    viewModel.applyFilter {
                        it.copy(
                            sortMode = selectedSort,
                            subject = selectedSubject.ifBlank { null },
                            departmentId = selectedDeptId.ifBlank { null },
                            unansweredOnly = unansweredOnly,
                        )
                    }
                    onApplied()
                },
            )
            PrashnaSecondaryButton(
                text = "Reset filters",
                onClick = {
                    selectedSort = FeedSortMode.LATEST
                    selectedSubject = ""
                    selectedDeptId = ""
                    unansweredOnly = false
                    viewModel.applyFilter {
                        it.copy(
                            sortMode = FeedSortMode.LATEST,
                            subject = null,
                            departmentId = null,
                            unansweredOnly = false,
                            searchQuery = "",
                        )
                    }
                    onApplied()
                },
            )
        }
    }
}

/**
 * Screen 8 of Part 3: Bookmarks Screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksScreen(
    viewModel: CommunityViewModel,
    onBack: () -> Unit,
    onOpenQuestion: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val bookmarked = state.questions.filter { it.questionId in state.bookmarkedIds }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Saved Questions (${bookmarked.size})") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        if (bookmarked.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("No saved questions", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Bookmark useful exam prep threads to revisit them here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(bookmarked, key = { it.questionId }) { q ->
                    QuestionCard(
                        question = q,
                        onClick = { onOpenQuestion(q.questionId) },
                        onToggleUpvote = { viewModel.toggleUpvote("QUESTION", q.questionId) },
                        onToggleBookmark = { viewModel.toggleBookmark(q.questionId, true) },
                    )
                }
            }
        }
    }
}

/**
 * Screen 9 of Part 3: Subject-Based Feed Screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubjectFeedScreen(
    viewModel: CommunityViewModel,
    onBack: () -> Unit,
    onOpenQuestion: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var activeSubject by remember { mutableStateOf(state.filter.subject ?: ACADEMIC_SUBJECTS.first()) }

    LaunchedEffect(activeSubject) {
        viewModel.applyFilter { it.copy(subject = activeSubject, departmentId = null) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("By Subject") },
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ACADEMIC_SUBJECTS.forEach { subj ->
                    FilterChip(
                        selected = activeSubject == subj,
                        onClick = { activeSubject = subj },
                        label = { Text(subj) },
                    )
                }
            }
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.questions, key = { it.questionId }) { q ->
                    QuestionCard(
                        question = q,
                        onClick = { onOpenQuestion(q.questionId) },
                        onToggleUpvote = { viewModel.toggleUpvote("QUESTION", q.questionId) },
                        onToggleBookmark = { viewModel.toggleBookmark(q.questionId, q.isBookmarked) },
                    )
                }
            }
        }
    }
}

/**
 * Screen 10 of Part 3: Department-Based Feed Screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DepartmentFeedScreen(
    viewModel: CommunityViewModel,
    onBack: () -> Unit,
    onOpenQuestion: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var activeDeptId by remember {
        mutableStateOf(state.filter.departmentId ?: state.profile?.departmentId.orEmpty())
    }

    LaunchedEffect(activeDeptId) {
        if (activeDeptId.isNotBlank()) {
            viewModel.applyFilter { it.copy(departmentId = activeDeptId, subject = null) }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("By Department") },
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.departments.forEach { dept ->
                    FilterChip(
                        selected = activeDeptId == dept.departmentId,
                        onClick = { activeDeptId = dept.departmentId },
                        label = { Text(dept.code) },
                    )
                }
            }
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.questions, key = { it.questionId }) { q ->
                    QuestionCard(
                        question = q,
                        onClick = { onOpenQuestion(q.questionId) },
                        onToggleUpvote = { viewModel.toggleUpvote("QUESTION", q.questionId) },
                        onToggleBookmark = { viewModel.toggleBookmark(q.questionId, q.isBookmarked) },
                    )
                }
            }
        }
    }
}
