package com.prashna.app.ui.screens.registration

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.prashna.app.core.ui.components.PrashnaPrimaryButton
import com.prashna.app.core.ui.components.PrashnaSectionCard
import com.prashna.app.core.ui.components.PrashnaSecondaryButton

@Composable
fun RegistrationScreen(
    displayName: String,
    googleEmail: String,
    onContinueToVerification: () -> Unit,
    onSwitchAccount: () -> Unit,
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text("Create PRASHNA Account") }) },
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
                text = "Google identity linked",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            val accountLabel = googleEmail.ifBlank { "Google account" }
            Text(
                text = "Your Google account ($accountLabel) creates a unique PRASHNA session ID. Next, verify your official college email to unlock campus onboarding.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            PrashnaSectionCard {
                Text("Registration checklist", style = MaterialTheme.typography.titleMedium)
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Text("1. Verify college email ownership via OTP.", style = MaterialTheme.typography.bodyMedium)
                Text("2. Confirm your college, department, course, and year.", style = MaterialTheme.typography.bodyMedium)
                Text("3. Complete Student or Faculty onboarding.", style = MaterialTheme.typography.bodyMedium)
                Text("4. Add profile photo and short bio.", style = MaterialTheme.typography.bodyMedium)
            }

            PrashnaSectionCard {
                Text("Signed in as", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(displayName, style = MaterialTheme.typography.titleMedium)
                if (googleEmail.isNotBlank()) {
                    Text(googleEmail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Spacer(Modifier.weight(1f))

            PrashnaPrimaryButton(
                text = "Verify college email",
                onClick = onContinueToVerification,
            )
            PrashnaSecondaryButton(
                text = "Use a different Google account",
                onClick = onSwitchAccount,
            )
        }
    }
}
