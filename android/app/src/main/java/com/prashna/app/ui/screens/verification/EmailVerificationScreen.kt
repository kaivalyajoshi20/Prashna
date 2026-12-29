package com.prashna.app.ui.screens.verification

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MarkEmailRead
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prashna.app.core.ui.components.DualCodedStatusLabel
import com.prashna.app.core.ui.components.InlineErrorBanner
import com.prashna.app.core.ui.components.OfflineConnectivityBanner
import com.prashna.app.core.ui.components.PrashnaPrimaryButton
import com.prashna.app.core.ui.components.PrashnaSectionCard
import com.prashna.app.core.ui.components.PrashnaTextField
import com.prashna.app.domain.model.UserProfile

@Composable
fun EmailVerificationScreen(
    isOnline: Boolean,
    onVerified: (UserProfile) -> Unit,
    onSignOut: () -> Unit,
    viewModel: EmailVerificationViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.verifiedProfile) {
        val profile = state.verifiedProfile ?: return@LaunchedEffect
        onVerified(profile)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Verify College Email") },
                actions = {
                    TextButton(onClick = onSignOut) {
                        Text("Sign out")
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
            OfflineConnectivityBanner(visible = !isOnline)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = "Confirm institutional access",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Client checks are for guidance only. Domain allowlisting and one-time verification codes are enforced strictly by trusted backend logic.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                PrashnaSectionCard {
                    PrashnaTextField(
                        value = state.email,
                        onValueChange = viewModel::onEmailChanged,
                        label = "College email address",
                        placeholder = "student@college.ac.in",
                        errorMessage = state.emailError,
                        enabled = !state.isLoading,
                    )

                    if (state.codeSent) {
                        DualCodedStatusLabel(
                            icon = Icons.Outlined.MarkEmailRead,
                            label = "Verification code sent",
                            isPositive = true,
                        )
                        state.statusMessage?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        PrashnaTextField(
                            value = state.code,
                            onValueChange = viewModel::onCodeChanged,
                            label = "6-digit verification code",
                            placeholder = "000000",
                            errorMessage = state.codeError,
                            enabled = !state.isLoading,
                        )
                    }
                }

                state.errorMessage?.let { error ->
                    InlineErrorBanner(
                        message = error,
                        onRetry = if (state.codeSent) viewModel::confirmCode else viewModel::sendVerificationCode,
                    )
                }

                Spacer(Modifier.height(4.dp))

                PrashnaPrimaryButton(
                    text = if (state.codeSent) "Verify code" else "Send verification code",
                    enabled = isOnline,
                    loading = state.isLoading,
                    onClick = if (state.codeSent) viewModel::confirmCode else viewModel::sendVerificationCode,
                )

                if (state.codeSent) {
                    TextButton(
                        enabled = isOnline && !state.isLoading,
                        onClick = viewModel::sendVerificationCode,
                    ) {
                        Text("Resend code")
                    }
                }
            }
        }
    }
}
