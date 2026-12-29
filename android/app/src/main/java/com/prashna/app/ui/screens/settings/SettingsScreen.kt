package com.prashna.app.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prashna.app.core.config.AppConfig
import com.prashna.app.core.preferences.ThemeMode
import com.prashna.app.core.ui.components.ConfirmSignOutDialog
import com.prashna.app.core.ui.components.PrashnaBottomBar
import com.prashna.app.core.ui.components.PrashnaSectionCard
import com.prashna.app.core.ui.components.PrashnaSecondaryButton
import com.prashna.app.navigation.PrashnaRoute

@Composable
fun SettingsScreen(
    onNavigate: (PrashnaRoute) -> Unit,
    onSignedOut: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val notificationsOptIn by viewModel.notificationsOptIn.collectAsStateWithLifecycle()
    val securityAlertsOptIn by viewModel.securityAlertsOptIn.collectAsStateWithLifecycle()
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
        topBar = { TopAppBar(title = { Text("Settings") }) },
        bottomBar = {
            PrashnaBottomBar(
                currentRoute = PrashnaRoute.Settings.route,
                onNavigate = onNavigate,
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
                Text("Appearance", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Choose how PRASHNA renders across light and dark environments.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ThemeMode.entries.forEachIndexed { index, mode ->
                        val label = when (mode) {
                            ThemeMode.SYSTEM -> "System"
                            ThemeMode.LIGHT -> "Light"
                            ThemeMode.DARK -> "Dark"
                        }
                        SegmentedButton(
                            selected = themeMode == mode,
                            onClick = { viewModel.setThemeMode(mode) },
                            shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                        ) {
                            Text(label)
                        }
                    }
                }
            }

            PrashnaSectionCard {
                Text("Notifications", style = MaterialTheme.typography.titleMedium)
                SettingToggleRow(
                    title = "Campus announcements",
                    subtitle = "Firebase Cloud Messaging topic subscription.",
                    checked = notificationsOptIn,
                    onCheckedChange = viewModel::setNotificationsOptIn,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                SettingToggleRow(
                    title = "Verification & security alerts",
                    subtitle = "Receive sign-in and college email approval updates.",
                    checked = securityAlertsOptIn,
                    onCheckedChange = viewModel::setSecurityAlertsOptIn,
                )
            }

            PrashnaSectionCard {
                Text("Account & verification", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Review your backend college email verification status, faculty review progress, or switch Google accounts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PrashnaSecondaryButton(
                    text = "Unified notification center",
                    onClick = { onNavigate(PrashnaRoute.UnifiedNotifications) },
                )
                PrashnaSecondaryButton(
                    text = "Q&A notification preferences",
                    onClick = { onNavigate(PrashnaRoute.Notifications) },
                )
                PrashnaSecondaryButton(
                    text = "Global campus search",
                    onClick = { onNavigate(PrashnaRoute.GlobalSearch) },
                )
                PrashnaSecondaryButton(
                    text = "Verification status",
                    onClick = { onNavigate(PrashnaRoute.VerificationStatus) },
                )
                PrashnaSecondaryButton(
                    text = "Switch Google account",
                    onClick = { onNavigate(PrashnaRoute.GoogleAuth) },
                )
                PrashnaSecondaryButton(
                    text = "Super admin console",
                    onClick = { onNavigate(PrashnaRoute.AdminDashboard) },
                )
            }

            PrashnaSectionCard {
                Text("Privacy & governance", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Questions are anonymous to peers while authorized faculty retain audited, logged disclosure access. Peer assessments stay strictly confidential.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Privacy Policy: ${AppConfig.PRIVACY_POLICY_URL}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Terms & Conditions: ${AppConfig.TERMS_CONDITIONS_URL}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "${AppConfig.APP_NAME} · ${AppConfig.PART_VERSION}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            PrashnaSecondaryButton(
                text = "Sign out",
                onClick = { showSignOutDialog = true },
            )
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
