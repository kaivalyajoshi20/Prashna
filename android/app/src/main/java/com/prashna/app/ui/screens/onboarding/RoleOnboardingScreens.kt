package com.prashna.app.ui.screens.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prashna.app.core.ui.components.InlineErrorBanner
import com.prashna.app.core.ui.components.PrashnaPrimaryButton
import com.prashna.app.core.ui.components.PrashnaSectionCard
import com.prashna.app.core.ui.components.PrashnaTextField
import com.prashna.app.domain.model.UserProfile
import com.prashna.app.ui.screens.college.CollegeEcosystemViewModel

@Composable
fun StudentOnboardingScreen(
    isOnline: Boolean,
    viewModel: CollegeEcosystemViewModel,
    onBack: () -> Unit,
    onCompleted: (UserProfile) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.completedProfile) {
        val profile = state.completedProfile ?: return@LaunchedEffect
        onCompleted(profile)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Student Onboarding") },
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
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Confirm student profile", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Your college membership will be bound strictly to your verified institution and academic program.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            PrashnaSectionCard {
                Text("Selected campus hierarchy", style = MaterialTheme.typography.titleMedium)
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Text("College: ${state.selectedCollege?.name ?: "Verified Institution"}", style = MaterialTheme.typography.bodySmall)
                Text("Department: ${state.selectedDepartment?.name ?: "Not selected"}", style = MaterialTheme.typography.bodySmall)
                Text("Course: ${state.selectedCourse?.name ?: "Not selected"}", style = MaterialTheme.typography.bodySmall)
                Text("Year: ${state.selectedAcademicYear.displayLabel}", style = MaterialTheme.typography.bodySmall)
            }

            PrashnaTextField(
                value = state.fullName,
                onValueChange = { viewModel.updateStudentDetails(it, state.rollNumber) },
                label = "Full name",
                placeholder = "Aarav Kulkarni",
            )
            PrashnaTextField(
                value = state.rollNumber,
                onValueChange = { viewModel.updateStudentDetails(state.fullName, it) },
                label = "Roll number / Student ID (optional)",
                placeholder = "CS2026041",
            )

            state.errorMessage?.let {
                InlineErrorBanner(message = it, onRetry = viewModel::submitStudentOnboarding)
            }

            Spacer(Modifier.weight(1f))

            PrashnaPrimaryButton(
                text = "Activate student membership",
                enabled = isOnline,
                loading = state.isLoading,
                onClick = viewModel::submitStudentOnboarding,
            )
        }
    }
}

@Composable
fun FacultyOnboardingScreen(
    isOnline: Boolean,
    viewModel: CollegeEcosystemViewModel,
    onBack: () -> Unit,
    onSubmitted: (UserProfile) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.completedProfile) {
        val profile = state.completedProfile ?: return@LaunchedEffect
        onSubmitted(profile)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Faculty Onboarding") },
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
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Request faculty verification", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Faculty privileges cannot be self-granted. Requests are verified against your institution's allowlist or approved by a trusted administrator.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            PrashnaSectionCard {
                Text("Institution assignment", style = MaterialTheme.typography.titleMedium)
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Text("College: ${state.selectedCollege?.name ?: "Verified Institution"}", style = MaterialTheme.typography.bodySmall)
                Text("Department: ${state.selectedDepartment?.name ?: "Not selected"}", style = MaterialTheme.typography.bodySmall)
            }

            PrashnaTextField(
                value = state.fullName,
                onValueChange = { viewModel.updateFacultyDetails(it, state.designation, state.employeeId) },
                label = "Full name",
                placeholder = "Dr. Meera Deshmukh",
            )
            PrashnaTextField(
                value = state.designation,
                onValueChange = { viewModel.updateFacultyDetails(state.fullName, it, state.employeeId) },
                label = "Designation",
                placeholder = "Assistant Professor",
            )
            PrashnaTextField(
                value = state.employeeId,
                onValueChange = { viewModel.updateFacultyDetails(state.fullName, state.designation, it) },
                label = "Employee ID (optional)",
                placeholder = "FAC-2026-109",
            )

            state.errorMessage?.let {
                InlineErrorBanner(message = it, onRetry = { viewModel.submitFacultyOnboarding() })
            }

            Spacer(Modifier.weight(1f))

            PrashnaPrimaryButton(
                text = "Submit for faculty review",
                enabled = isOnline,
                loading = state.isLoading,
                onClick = { viewModel.submitFacultyOnboarding() },
            )
        }
    }
}
