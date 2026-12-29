package com.prashna.app.ui.screens.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.prashna.app.core.common.UiState
import com.prashna.app.core.config.AppConfig
import com.prashna.app.core.ui.components.InlineErrorBanner
import com.prashna.app.core.ui.components.PrashnaPrimaryButton
import com.prashna.app.core.ui.components.PrashnaSectionCard
import com.prashna.app.core.ui.components.PrashnaSecondaryButton
import com.prashna.app.domain.model.AuthSignInOutcome
import kotlinx.coroutines.launch

@Composable
fun GoogleAuthScreen(
    onBack: () -> Unit,
    onAuthenticated: (AuthSignInOutcome) -> Unit,
    viewModel: GoogleAuthViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.authState.collectAsStateWithLifecycle()

    LaunchedEffect(state) {
        val current = state
        if (current is UiState.Success) {
            onAuthenticated(current.data)
        }
    }

    fun launchCredentialManager(forceAccountPicker: Boolean) {
        val clientId = AppConfig.googleWebClientId
        if (clientId.isBlank()) {
            viewModel.onCredentialFailure(
                "Add PRASHNA_GOOGLE_WEB_CLIENT_ID in local.properties and place google-services.json in app/ before signing in.",
            )
            return
        }

        scope.launch {
            try {
                val manager = CredentialManager.create(context)
                val option = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(!forceAccountPicker)
                    .setAutoSelectEnabled(!forceAccountPicker)
                    .setServerClientId(clientId)
                    .build()
                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(option)
                    .build()
                val response = manager.getCredential(context = context, request = request)
                val credential = response.credential
                if (credential is CustomCredential &&
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    val tokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                    viewModel.onGoogleIdTokenReceived(tokenCredential.idToken)
                } else {
                    viewModel.onCredentialFailure("Unexpected credential response received.")
                }
            } catch (_: GetCredentialCancellationException) {
                viewModel.onCredentialFailure("Google Sign-In was cancelled.")
            } catch (t: Throwable) {
                viewModel.onCredentialFailure(t.localizedMessage ?: "Unable to launch Google Sign-In.")
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Google Authentication") },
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
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Sign in or switch Google account",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "Google Sign-In authenticates your device session. College email ownership is verified separately before campus access is granted.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            PrashnaSectionCard {
                Text("Credential Manager readiness", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = if (viewModel.isClientIdConfigured) {
                        "Google Web Client ID is configured via BuildConfig. New accounts continue automatically to registration."
                    } else {
                        "Web Client ID missing from local.properties. See android/FIREBASE_SETUP.md to enable live Google Sign-In."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (state is UiState.Error) {
                InlineErrorBanner(
                    message = (state as UiState.Error).message,
                    onRetry = {
                        viewModel.resetError()
                        launchCredentialManager(forceAccountPicker = false)
                    },
                )
            }

            Spacer(Modifier.weight(1f))

            PrashnaPrimaryButton(
                text = "Continue with Google",
                loading = state is UiState.Loading,
                onClick = { launchCredentialManager(forceAccountPicker = false) },
            )
            PrashnaSecondaryButton(
                text = "Switch Google account",
                enabled = state !is UiState.Loading,
                onClick = {
                    viewModel.switchGoogleAccount {
                        launchCredentialManager(forceAccountPicker = true)
                    }
                },
            )
            Spacer(Modifier.height(4.dp))
        }
    }
}
