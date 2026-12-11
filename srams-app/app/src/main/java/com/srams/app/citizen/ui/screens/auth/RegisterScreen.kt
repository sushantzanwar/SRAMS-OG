package com.srams.app.citizen.ui.screens.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.srams.app.citizen.di.AppContainer
import com.srams.app.citizen.ui.components.PrimaryButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(
    onBack: () -> Unit,
    onRegisterValid: () -> Unit,
    onGoToLogin: () -> Unit,
    viewModel: CitizenRegisterViewModel = viewModel(factory = AppContainer.citizenRegisterViewModelFactory)
) {
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var mobileNumber by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var consentChecked by rememberSaveable { mutableStateOf(false) }
    var submittedOnce by rememberSaveable { mutableStateOf(false) }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val localNameError = if (submittedOnce && name.trim().length !in 2..120) {
        "Full name must be between 2 and 120 characters."
    } else null
    val localEmailError = if (submittedOnce && !isValidEmail(email)) {
        "Enter a valid email address."
    } else null
    val localMobileError = if (submittedOnce && mobileNumber.trim().length !in 7..20) {
        "Mobile number must be between 7 and 20 characters."
    } else null
    val localPasswordError = if (submittedOnce && password.length !in 8..128) {
        "Password must be between 8 and 128 characters."
    } else null
    val consentError = if (submittedOnce && !consentChecked) {
        "Please accept the terms to create your account."
    } else null

    val nameError = uiState.fieldErrors["full_name"] ?: localNameError
    val emailError = uiState.fieldErrors["email"] ?: localEmailError
    val mobileError = uiState.fieldErrors["mobile_number"] ?: localMobileError
    val passwordError = uiState.fieldErrors["password"] ?: localPasswordError

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Create account") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                navigationIcon = {
                    IconButton(onClick = onBack, enabled = !uiState.isLoading) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Citizen registration",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    viewModel.clearFieldError("full_name")
                },
                label = { Text("Full name") },
                enabled = !uiState.isLoading,
                isError = nameError != null,
                supportingText = nameError?.let { { Text(it) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = email,
                onValueChange = {
                    email = it
                    viewModel.clearFieldError("email")
                },
                label = { Text("Email") },
                enabled = !uiState.isLoading,
                isError = emailError != null,
                supportingText = emailError?.let { { Text(it) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = mobileNumber,
                onValueChange = {
                    mobileNumber = it
                    viewModel.clearFieldError("mobile_number")
                },
                label = { Text("Mobile number") },
                enabled = !uiState.isLoading,
                isError = mobileError != null,
                supportingText = mobileError?.let { { Text(it) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    viewModel.clearFieldError("password")
                },
                label = { Text("Password") },
                enabled = !uiState.isLoading,
                isError = passwordError != null,
                supportingText = passwordError?.let { { Text(it) } },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth()
            )

            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = consentChecked,
                        enabled = !uiState.isLoading,
                        onCheckedChange = { consentChecked = it }
                    )
                    Text(
                        text = "I agree to share road issue details with the selected municipal department.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                if (consentError != null) {
                    Text(
                        text = consentError,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(start = 12.dp)
                    )
                }
            }

            if (uiState.errorMessage != null) {
                Text(
                    text = uiState.errorMessage.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            PrimaryButton(
                text = if (uiState.isLoading) "Creating account..." else "Create account",
                enabled = !uiState.isLoading,
                onClick = {
                    submittedOnce = true
                    if (name.trim().length in 2..120 &&
                        isValidEmail(email) &&
                        mobileNumber.trim().length in 7..20 &&
                        password.length in 8..128 &&
                        consentChecked
                    ) {
                        viewModel.register(
                            fullName = name,
                            email = email,
                            mobileNumber = mobileNumber,
                            password = password,
                            onSuccess = onRegisterValid
                        )
                    }
                }
            )

            TextButton(
                onClick = onGoToLogin,
                enabled = !uiState.isLoading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Already have an account? Log in")
            }
        }
    }
}
