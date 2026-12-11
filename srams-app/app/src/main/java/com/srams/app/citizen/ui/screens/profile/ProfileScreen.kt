package com.srams.app.citizen.ui.screens.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.srams.app.citizen.di.AppContainer
import com.srams.app.citizen.navigation.Routes
import com.srams.app.citizen.ui.components.EmptyState
import com.srams.app.citizen.ui.components.ErrorState
import com.srams.app.citizen.ui.components.LoadingState
import com.srams.app.citizen.ui.components.PrimaryButton
import com.srams.app.citizen.ui.components.SramsBottomBar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onLogout: () -> Unit,
    onBottomNavigate: (String) -> Unit,
    viewModel: CitizenProfileViewModel = viewModel(factory = AppContainer.citizenProfileViewModelFactory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var isEditing by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }

    var showPasswordSection by rememberSaveable { mutableStateOf(false) }
    var currentPassword by rememberSaveable { mutableStateOf("") }
    var newPassword by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(uiState.citizen) {
        val citizen = uiState.citizen
        if (citizen != null && !isEditing) {
            name = citizen.fullName
            phone = citizen.mobileNumber
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Profile") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = { SramsBottomBar(currentRoute = Routes.PROFILE, onNavigate = onBottomNavigate) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when {
                uiState.isLoading -> LoadingState("Loading profile...")
                uiState.loadError != null -> ErrorState(
                    message = uiState.loadError.orEmpty(),
                    onRetry = { viewModel.loadProfile() }
                )
                uiState.citizen == null -> EmptyState(
                    title = "No profile loaded",
                    message = "Sign in again to view your citizen details."
                )
                else -> {
                    val citizen = uiState.citizen!!
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("Citizen details", style = MaterialTheme.typography.titleLarge)
                            if (isEditing) {
                                val nameError = uiState.fieldErrors["full_name"]
                                val phoneError = uiState.fieldErrors["mobile_number"]
                                OutlinedTextField(
                                    value = name,
                                    onValueChange = {
                                        name = it
                                        viewModel.clearProfileFieldError("full_name")
                                    },
                                    label = { Text("Full name") },
                                    enabled = !uiState.isSaving,
                                    isError = nameError != null,
                                    supportingText = nameError?.let { { Text(it) } },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = phone,
                                    onValueChange = {
                                        phone = it
                                        viewModel.clearProfileFieldError("mobile_number")
                                    },
                                    label = { Text("Mobile number") },
                                    enabled = !uiState.isSaving,
                                    isError = phoneError != null,
                                    supportingText = phoneError?.let { { Text(it) } },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                ProfileItem("Email", citizen.email)
                                ProfileItem("Account status", citizen.accountStatus)
                            } else {
                                ProfileItem("Name", citizen.fullName)
                                ProfileItem("Email", citizen.email)
                                ProfileItem("Mobile number", citizen.mobileNumber)
                                ProfileItem("Account status", citizen.accountStatus)
                            }
                        }
                    }

                    if (uiState.statusMessage != null) {
                        Text(
                            text = uiState.statusMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (uiState.actionError != null) {
                        Text(
                            text = uiState.actionError.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    if (isEditing) {
                        PrimaryButton(
                            text = if (uiState.isSaving) "Saving..." else "Save changes",
                            enabled = !uiState.isSaving,
                            onClick = {
                                viewModel.saveProfile(
                                    fullName = name,
                                    mobileNumber = phone,
                                    onSuccess = { isEditing = false }
                                )
                            }
                        )
                        TextButton(
                            onClick = {
                                isEditing = false
                                name = citizen.fullName
                                phone = citizen.mobileNumber
                            },
                            enabled = !uiState.isSaving,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Cancel")
                        }
                    } else {
                        PrimaryButton(
                            text = "Edit profile",
                            onClick = { isEditing = true }
                        )
                    }

                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("Security", style = MaterialTheme.typography.titleMedium)
                            if (showPasswordSection) {
                                val curErr = uiState.passwordFieldErrors["current_password"]
                                val newErr = uiState.passwordFieldErrors["new_password"]
                                OutlinedTextField(
                                    value = currentPassword,
                                    onValueChange = {
                                        currentPassword = it
                                        viewModel.clearPasswordFieldError("current_password")
                                    },
                                    label = { Text("Current password") },
                                    enabled = !uiState.isUpdatingPassword,
                                    isError = curErr != null,
                                    supportingText = curErr?.let { { Text(it) } },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = newPassword,
                                    onValueChange = {
                                        newPassword = it
                                        viewModel.clearPasswordFieldError("new_password")
                                    },
                                    label = { Text("New password") },
                                    enabled = !uiState.isUpdatingPassword,
                                    isError = newErr != null,
                                    supportingText = newErr?.let { { Text(it) } },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (uiState.passwordError != null) {
                                    Text(
                                        text = uiState.passwordError.orEmpty(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                                if (uiState.passwordMessage != null) {
                                    Text(
                                        text = uiState.passwordMessage.orEmpty(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                PrimaryButton(
                                    text = if (uiState.isUpdatingPassword) "Updating..." else "Update password",
                                    enabled = !uiState.isUpdatingPassword,
                                    onClick = {
                                        viewModel.changePassword(
                                            currentPassword = currentPassword,
                                            newPassword = newPassword,
                                            onSuccess = {
                                                currentPassword = ""
                                                newPassword = ""
                                                showPasswordSection = false
                                            }
                                        )
                                    }
                                )
                            } else {
                                if (uiState.passwordMessage != null) {
                                    Text(
                                        text = uiState.passwordMessage.orEmpty(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                OutlinedButton(
                                    onClick = { showPasswordSection = true },
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Change password")
                                }
                            }

                            OutlinedButton(
                                onClick = { viewModel.toggleAccountStatus(onDisabled = onLogout) },
                                enabled = !uiState.isUpdatingStatus,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (uiState.isUpdatingStatus) {
                                        "Updating status..."
                                    } else if (citizen.accountStatus.equals("ACTIVE", ignoreCase = true)) {
                                        "Disable account"
                                    } else {
                                        "Activate account"
                                    },
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    OutlinedButton(
                        onClick = { viewModel.logout(onComplete = onLogout) },
                        enabled = !uiState.isLoggingOut,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                    ) {
                        Text(
                            text = if (uiState.isLoggingOut) "Signing out..." else "Log out",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileItem(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(text = value, style = MaterialTheme.typography.bodyLarge)
    }
}
