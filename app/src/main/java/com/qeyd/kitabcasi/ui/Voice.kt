package com.qeyd.kitabcasi.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.SystemClock
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import com.qeyd.kitabcasi.R

/**
 * Telefonun öz səs tanıma pəncərəsini açır və deyilən mətni [onText]-ə verir.
 * Dil tətbiqdə seçilmiş dildir (az -> az-AZ).
 */
@Composable
fun rememberVoiceInput(vm: MainViewModel, prompt: Int = R.string.voice_prompt, onText: (String, Long) -> Unit): () -> Unit {
    val locale = currentLocale()
    val promptText = stringResource(prompt)
    // Danışığın təxmini müddəti: pəncərə açılandan nəticəyə qədər (açılma vaxtı çıxılır)
    val started = remember { longArrayOf(0) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            ?.takeIf { it.isNotBlank() }
            ?.let { onText(it, (SystemClock.elapsedRealtime() - started[0] - 1200).coerceIn(1000, 600_000)) }
    }
    val tag = when (locale.language) {
        "az" -> "az-AZ"
        "ru" -> "ru-RU"
        "en" -> "en-US"
        else -> locale.toLanguageTag()
    }
    return {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag)
            .putExtra(RecognizerIntent.EXTRA_PROMPT, promptText)
        try {
            started[0] = SystemClock.elapsedRealtime()
            launcher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            vm.message(R.string.no_voice)
        }
    }
}
