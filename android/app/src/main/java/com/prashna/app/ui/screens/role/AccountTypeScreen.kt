package com.prashna.app.ui.screens.role

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prashna.app.core.ui.components.PrashnaPrimaryButton
import com.prashna.app.domain.model.AccountType

@Composable
fun AccountTypeScreen(
    onProceedAsStudent: () -> Unit,
    onProceedAsFaculty: () -> Unit,
    viewModel: AccountTypeViewModel = hiltViewModel(),
) {
    val selectedType by viewModel.selectedType.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { TopAppBar(title = { Text("Account Type") }) },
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
                text = "Choose your campus role",
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = "Faculty privileges require allowlist matching or administrator approval on the backend before elevated access is granted.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            RoleOptionCard(
                title = "Student",
                description = "Join your college, department, course, and academic year.",
                selected = selectedType == AccountType.STUDENT,
                onClick = { viewModel.selectType(AccountType.STUDENT) },
            )
            RoleOptionCard(
                title = "Faculty",
                description = "Request department verification via trusted institutional approval.",
                selected = selectedType == AccountType.FACULTY,
                onClick = { viewModel.selectType(AccountType.FACULTY) },
            )

            Spacer(Modifier.weight(1f))

            PrashnaPrimaryButton(
                text = if (selectedType == AccountType.FACULTY) "Continue to faculty setup" else "Continue to student setup",
                onClick = {
                    if (selectedType == AccountType.FACULTY) onProceedAsFaculty() else onProceedAsStudent()
                },
            )
        }
    }
}

@Composable
private fun RoleOptionCard(
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            if (selected) 1.5.dp else 1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        ),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RadioButton(selected = selected, onClick = onClick)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
