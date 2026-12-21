package com.qeyd.kitabcasi.ui.screens

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.qeyd.kitabcasi.R
import com.qeyd.kitabcasi.data.Settings
import com.qeyd.kitabcasi.ui.IconBadge
import com.qeyd.kitabcasi.ui.MainViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** PIN və (açıqdırsa) barmaq izi / üz ilə giriş. */
@Composable
fun LockScreen(vm: MainViewModel, settings: Settings) {
    val activity = LocalContext.current as FragmentActivity
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var blockedUntil by remember { mutableLongStateOf(vm.settingsStore.blockedUntil) }
    var secondsLeft by remember { mutableLongStateOf(0L) }
    val biometric = settings.biometric && canUseBiometric(activity)

    fun submit() {
        if (pin.isBlank() || checking || secondsLeft > 0) return
        scope.launch {
            checking = true
            wrong = !vm.tryPin(pin)
            pin = ""
            checking = false
            blockedUntil = vm.settingsStore.blockedUntil
        }
    }

    // Çox səhv cəhddən sonra geri sayım
    LaunchedEffect(blockedUntil) {
        while (true) {
            secondsLeft = ((blockedUntil - System.currentTimeMillis() + 999) / 1000).coerceAtLeast(0)
            if (secondsLeft == 0L) break
            delay(500)
        }
    }
    LaunchedEffect(Unit) { if (biometric) showBiometric(activity, vm::unlock) }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        IconBadge(Icons.Outlined.Lock, MaterialTheme.colorScheme.primary, 72)
        Text(stringResource(R.string.lock_title), style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(
            pin, { pin = it.filter(Char::isDigit).take(12); wrong = false }, Modifier.widthIn(max = 280.dp),
            label = { Text("PIN") }, singleLine = true, enabled = secondsLeft == 0L,
            isError = wrong || secondsLeft > 0,
            supportingText = {
                when {
                    secondsLeft > 0 -> Text(stringResource(R.string.pin_wait, secondsLeft.toInt()))
                    wrong -> Text(stringResource(R.string.pin_wrong))
                }
            },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
        )
        Button(::submit, enabled = pin.isNotBlank() && !checking && secondsLeft == 0L) {
            Text(stringResource(R.string.unlock))
        }
        if (biometric) TextButton({ showBiometric(activity, vm::unlock) }) {
            Icon(Icons.Outlined.Fingerprint, null, Modifier.padding(end = 8.dp))
            Text(stringResource(R.string.biometric))
        }
    }
}

fun canUseBiometric(activity: FragmentActivity): Boolean =
    BiometricManager.from(activity).canAuthenticate(BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS

fun showBiometric(activity: FragmentActivity, onSuccess: () -> Unit) {
    val callback = object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
    }
    BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), callback).authenticate(
        BiometricPrompt.PromptInfo.Builder()
            .setTitle(activity.getString(R.string.lock_title))
            .setNegativeButtonText(activity.getString(R.string.use_pin))
            .setAllowedAuthenticators(BIOMETRIC_WEAK)
            .build(),
    )
}
