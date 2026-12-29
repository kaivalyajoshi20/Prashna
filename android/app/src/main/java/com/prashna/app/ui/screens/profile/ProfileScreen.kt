package com.prashna.app.ui.screens.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.HorizontalDivider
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
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prashna.app.core.ui.components.ConfirmSignOutDialog
import com.prashna.app.core.ui.components.DualCodedStatusLabel
import com.prashna.app.core.ui.components.InlineErrorBanner
import com.prashna.app.core.ui.components.OfflineConnectivityBanner
import com.prashna.app.core.ui.components.PrashnaBottomBar
import com.prashna.app.core.ui.components.PrashnaPrimaryButton
import com.prashna.app.core.ui.components.PrashnaSectionCard
import com.prashna.app.core.ui.components.PrashnaSecondaryButton
import com.prashna.app.core.ui.components.PrashnaTextField
import com.prashna.app.navigation.PrashnaRoute

@Composable
fun ProfileScreen(
    isOnline: Boolean,
    onNavigate: (PrashnaRoute) -> Unit,
    onSignedOut: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showSignOutDialog by remember { mutableStateOf(false) }

    if (showSignOutDialog) {
        ConfirmSignOutDialog(
            onConfirm = {
                showSignOutDialog = false
                viewModel.signOut(onSignedOut)
            },
            onDismiss = { showSignOutDialog = false },
        )
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("User Profile") }) },
        bottomBar = {
            PrashnaBottomBar(
                currentRoute = PrashnaRoute.Profile.route,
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

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                PrashnaSectionCard {
                    Text(
                        text = state.profile?.displayName ?: "Campus Member",
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        text = state.privatePii?.collegeEmail?.ifBlank { state.privatePii?.googleEmail } ?: "Not verified",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    DualCodedStatusLabel(
                        icon = Icons.Outlined.VerifiedUser,
                        label = "${state.profile?.accountType?.name ?: "UNASSIGNED"} · ${state.profile?.verificationStatus?.name ?: "UNVERIFIED"}",
                        isPositive = state.profile?.isEmailVerified == true,
                    )
                    state.profile?.let { p ->
                        Text(
                            text = listOf(p.collegeName, p.department, p.courseName, p.academicYear.displayLabel)
                                .filter { it.isNotBlank() && it != "Not set" }
                                .joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                PrashnaSectionCard {
                    Text("Edit permitted fields", style = MaterialTheme.typography.titleMedium)
                    PrashnaTextField(
                        value = state.displayNameInput,
                        onValueChange = viewModel::onNameChanged,
                        label = "Full name",
                        errorMessage = state.nameError,
                    )
                    PrashnaTextField(
                        value = state.bioInput,
                        onValueChange = viewModel::onBioChanged,
                        label = "Academic bio",
                        errorMessage = state.bioError,
                        singleLine = false,
                    )
                    Text(
                        text = "College, department, verification status, and faculty permissions are server-managed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    state.feedbackMessage?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                    state.errorMessage?.let { InlineErrorBanner(message = it) }
                    PrashnaPrimaryButton(
                        text = "Save changes",
                        enabled = isOnline,
                        loading = state.isSaving,
                        onClick = { viewModel.saveProfile() },
                    )
                }

                PrashnaSecondaryButton(
                    text = "View verification status",
                    onClick = { onNavigate(PrashnaRoute.VerificationStatus) },
                )
                PrashnaSecondaryButton(
                    text = "Sign out",
                    onClick = { showSignOutDialog = true },
                )
            }
        }
    }
}
