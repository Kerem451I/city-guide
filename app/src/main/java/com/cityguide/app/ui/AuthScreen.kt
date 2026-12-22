package com.cityguide.app.ui

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cityguide.app.CityGuideApp
import com.cityguide.app.R
import kotlinx.coroutines.launch

/**
 * Holds the data of the login screen. Rotating the phone destroys and recreates the
 * Activity, but the ViewModel stays alive, so the typed text is not lost.
 */
class AuthViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = (app as CityGuideApp).repository

    // mutableStateOf: the screen redraws itself when one of these values changes.
    var registering by mutableStateOf(false)
    var username by mutableStateOf("")
    var password by mutableStateOf("")
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    fun submit() {
        if (loading) return
        loading = true
        error = null
        viewModelScope.launch {
            try {
                if (registering) repository.register(username.trim(), password)
                else repository.login(username.trim(), password)
                // Success: the session changes and MainActivity shows the map.
                password = ""
            } catch (e: Exception) {
                error = repository.errorMessage(e)
            }
            loading = false
        }
    }
}

/** Screen 1: login and register with username and password. */
@Composable
fun AuthScreen(viewModel: AuthViewModel = viewModel()) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        ) {
            Text("🧭", style = MaterialTheme.typography.displayLarge)
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge)
            Text(
                stringResource(R.string.auth_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            val fieldWidth = Modifier.widthIn(max = 420.dp).fillMaxWidth()
            SingleChoiceSegmentedButtonRow(fieldWidth) {
                SegmentedButton(
                    selected = !viewModel.registering,
                    onClick = { viewModel.registering = false },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                ) { Text(stringResource(R.string.login)) }
                SegmentedButton(
                    selected = viewModel.registering,
                    onClick = { viewModel.registering = true },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                ) { Text(stringResource(R.string.register)) }
            }
            OutlinedTextField(
                value = viewModel.username,
                onValueChange = { viewModel.username = it },
                label = { Text(stringResource(R.string.username)) },
                leadingIcon = { Icon(Icons.Default.Person, null) },
                singleLine = true,
                modifier = fieldWidth,
            )
            OutlinedTextField(
                value = viewModel.password,
                onValueChange = { viewModel.password = it },
                label = { Text(stringResource(R.string.password)) },
                leadingIcon = { Icon(Icons.Default.Lock, null) },
                supportingText = {
                    if (viewModel.registering) Text(stringResource(R.string.password_hint))
                },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                modifier = fieldWidth,
            )
            viewModel.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(
                onClick = viewModel::submit,
                enabled = !viewModel.loading && viewModel.username.isNotBlank() && viewModel.password.isNotEmpty(),
                modifier = fieldWidth,
            ) {
                if (viewModel.loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                else Text(stringResource(if (viewModel.registering) R.string.register else R.string.login))
            }
        }
    }
}
