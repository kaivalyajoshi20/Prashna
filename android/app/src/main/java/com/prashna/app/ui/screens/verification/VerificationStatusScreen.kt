package com.prashna.app.ui.screens.verification

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.prashna.app.core.ui.components.DualCodedStatusLabel
import com.prashna.app.core.ui.components.PrashnaPrimaryButton
import com.prashna.app.core.ui.components.PrashnaSectionCard
import com.prashna.app.core.ui.components.PrashnaSecondaryButton
import com.prashna.app.domain.model.FacultyApprovalStatus
import com.prashna.app.domain.model.UserProfile
import com.prashna.app.domain.model.VerificationStatus

@Composable
fun VerificationStatusScreen(
    profile: UserProfile?,
    onBack: () -> Unit,
    onRetryVerification: () -> Unit,
    onContinueOnboarding: () -> Unit,
) {
    val emailStatus = profile?.verificationStatus ?: VerificationStatus.UNVERIFIED
    val facultyStatus = profile?.facultyApprovalStatus ?: FacultyApprovalStatus.NONE

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Verification Status") },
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
                text = "Campus identity & role status",
                style = MaterialTheme.typography.headlineMedium,
            )

            PrashnaSectionCard {
                Text("College email ownership", style = MaterialTheme.typography.titleMedium)
                val emailPositive = emailStatus == VerificationStatus.VERIFIED
                DualCodedStatusLabel(
                    icon = when (emailStatus) {
                        VerificationStatus.VERIFIED -> Icons.Outlined.VerifiedUser
                        VerificationStatus.EXPIRED, VerificationStatus.REJECTED -> Icons.Outlined.WarningAmber
                        else -> Icons.Outlined.HourglassTop
                    },
                    label = emailStatus.name.replace('_', ' '),
                    isPositive = emailPositive,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Text(
                    text = when (emailStatus) {
                        VerificationStatus.VERIFIED -> "Your institutional email was validated by backend Cloud Functions."
                        VerificationStatus.EXPIRED -> "Your verification code expired. Request a new 6-digit code to finish verification."
                        VerificationStatus.REJECTED -> "Verification could not be completed. Check your approved college domain."
                        else -> "Complete college email verification separately from your Google login."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (facultyStatus != FacultyApprovalStatus.NONE) {
                PrashnaSectionCard {
                    Text("Faculty approval review", style = MaterialTheme.typography.titleMedium)
                    DualCodedStatusLabel(
                        icon = if (facultyStatus == FacultyApprovalStatus.APPROVED) Icons.Outlined.VerifiedUser else Icons.Outlined.HourglassTop,
                        label = facultyStatus.name.replace('_', ' '),
                        isPositive = facultyStatus == FacultyApprovalStatus.APPROVED,
                    )
                    Text(
                        text = when (facultyStatus) {
                            FacultyApprovalStatus.APPROVED -> "Verified faculty permissions are active for your college."
                            FacultyApprovalStatus.PENDING_REVIEW -> "Pending trusted administrator review. Privileged faculty views remain locked."
                            FacultyApprovalStatus.REJECTED -> "Your faculty request was declined. Contact your institution administrator."
                            FacultyApprovalStatus.NONE -> ""
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            if (emailStatus != VerificationStatus.VERIFIED) {
                PrashnaPrimaryButton(
                    text = "Verify college email",
                    onClick = onRetryVerification,
                )
            } else if (profile?.onboardingCompleted == false) {
                PrashnaPrimaryButton(
                    text = "Continue onboarding",
                    onClick = onContinueOnboarding,
                )
            } else {
                PrashnaSecondaryButton(
                    text = "Back",
                    onClick = onBack,
                )
            }
        }
    }
}
