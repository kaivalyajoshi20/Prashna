package com.prashna.app.ui.screens.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prashna.app.core.ui.components.InlineErrorBanner
import com.prashna.app.core.ui.components.PrashnaPrimaryButton
import com.prashna.app.core.ui.components.PrashnaSectionCard
import com.prashna.app.core.ui.components.PrashnaTextField

@Composable
fun ProfileCreationScreen(
    isOnline: Boolean,
    onCompleted: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { TopAppBar(title = { Text("Complete Your Profile") }) },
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
            Text("Personalize your campus profile", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Add a short academic bio and confirm your display name. You can update these permitted fields later from Profile.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            PrashnaSectionCard {
                PrashnaTextField(
                    value = state.displayNameInput,
                    onValueChange = viewModel::onNameChanged,
                    label = "Full name",
                    errorMessage = state.nameError,
                )
                PrashnaTextField(
                    value = state.bioInput,
                    onValueChange = viewModel::onBioChanged,
                    label = "Academic bio (optional)",
                    placeholder = "Research interests, semester focus, or lab group",
                    errorMessage = state.bioError,
                    singleLine = false,
                )
            }

            state.errorMessage?.let { InlineErrorBanner(it) }

            Spacer(Modifier.weight(1f))

            PrashnaPrimaryButton(
                text = "Finish setup",
                enabled = isOnline,
                loading = state.isSaving,
                onClick = { viewModel.saveProfile(markCompleted = true, onSuccess = onCompleted) },
            )
        }
    }
}
