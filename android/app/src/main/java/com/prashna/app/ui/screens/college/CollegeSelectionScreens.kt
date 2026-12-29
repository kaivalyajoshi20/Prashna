package com.prashna.app.ui.screens.college

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prashna.app.core.ui.components.CenteredLoadingBox
import com.prashna.app.core.ui.components.InlineErrorBanner
import com.prashna.app.core.ui.components.PrashnaPrimaryButton
import com.prashna.app.domain.model.AcademicYear

@Composable
fun CollegeSelectionScreen(
    viewModel: CollegeEcosystemViewModel,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        if (state.colleges.isEmpty()) viewModel.loadColleges()
    }

    SelectionScaffold(
        title = "Select College",
        subtitle = "Only verified domains can access college-scoped communities.",
        onBack = onBack,
        primaryLabel = "Continue",
        primaryEnabled = state.selectedCollege != null,
        onPrimaryClick = onNext,
    ) {
        when {
            state.isLoading -> CenteredLoadingBox("Loading institutions…")
            state.errorMessage != null -> InlineErrorBanner(state.errorMessage!!, onRetry = viewModel::loadColleges)
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                items(state.colleges, key = { it.collegeId }) { college ->
                    SelectableRow(
                        title = college.name,
                        subtitle = "${college.code} · ${college.city}",
                        selected = state.selectedCollege?.collegeId == college.collegeId,
                        onClick = { viewModel.selectCollege(college) },
                    )
                }
            }
        }
    }
}

@Composable
fun DepartmentSelectionScreen(
    viewModel: CollegeEcosystemViewModel,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    SelectionScaffold(
        title = "Select Department",
        subtitle = state.selectedCollege?.name ?: "Scoped to your verified college.",
        onBack = onBack,
        primaryLabel = "Continue",
        primaryEnabled = state.selectedDepartment != null,
        onPrimaryClick = onNext,
    ) {
        when {
            state.isLoading -> CenteredLoadingBox("Loading departments…")
            state.errorMessage != null -> InlineErrorBanner(state.errorMessage!!)
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                items(state.departments, key = { it.departmentId }) { dept ->
                    SelectableRow(
                        title = dept.name,
                        subtitle = dept.code,
                        selected = state.selectedDepartment?.departmentId == dept.departmentId,
                        onClick = { viewModel.selectDepartment(dept) },
                    )
                }
            }
        }
    }
}

@Composable
fun CourseSelectionScreen(
    viewModel: CollegeEcosystemViewModel,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    SelectionScaffold(
        title = "Select Course",
        subtitle = state.selectedDepartment?.name ?: "Programs inside your department.",
        onBack = onBack,
        primaryLabel = "Continue",
        primaryEnabled = state.selectedCourse != null,
        onPrimaryClick = onNext,
    ) {
        when {
            state.isLoading -> CenteredLoadingBox("Loading courses…")
            state.errorMessage != null -> InlineErrorBanner(state.errorMessage!!)
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                items(state.courses, key = { it.courseId }) { course ->
                    SelectableRow(
                        title = course.name,
                        subtitle = "${course.code} · ${course.durationYears} years",
                        selected = state.selectedCourse?.courseId == course.courseId,
                        onClick = { viewModel.selectCourse(course) },
                    )
                }
            }
        }
    }
}

@Composable
fun AcademicYearSelectionScreen(
    viewModel: CollegeEcosystemViewModel,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val years = listOf(
        AcademicYear.YEAR_1,
        AcademicYear.YEAR_2,
        AcademicYear.YEAR_3,
        AcademicYear.YEAR_4,
        AcademicYear.POSTGRADUATE,
        AcademicYear.DOCTORAL,
    )

    SelectionScaffold(
        title = "Academic Year",
        subtitle = state.selectedCourse?.name ?: "Choose your current study year.",
        onBack = onBack,
        primaryLabel = "Continue to onboarding",
        primaryEnabled = true,
        onPrimaryClick = onNext,
    ) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
            items(years, key = { it.name }) { year ->
                SelectableRow(
                    title = year.displayLabel,
                    subtitle = year.name.replace('_', ' '),
                    selected = state.selectedAcademicYear == year,
                    onClick = { viewModel.selectAcademicYear(year) },
                )
            }
        }
    }
}

@Composable
private fun SelectionScaffold(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    primaryLabel: String,
    primaryEnabled: Boolean,
    onPrimaryClick: () -> Unit,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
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
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
            PrashnaPrimaryButton(text = primaryLabel, enabled = primaryEnabled, onClick = onPrimaryClick)
        }
    }
}

@Composable
private fun SelectableRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            if (selected) 1.5.dp else 1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        ),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (selected) {
                Icon(Icons.Outlined.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
