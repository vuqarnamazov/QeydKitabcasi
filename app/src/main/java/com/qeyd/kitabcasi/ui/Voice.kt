package com.qeyd.kitabcasi.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.qeyd.kitabcasi.R

/**
 * Telefonun öz səs tanıma pəncərəsini açır və deyilən mətni [onText]-ə verir.
 * Dil tətbiqdə seçilmiş dildir (az -> az-AZ).
 */
@Composable
fun rememberVoiceInput(vm: MainViewModel, prompt: Int = R.string.voice_prompt, onText: (String) -> Unit): () -> Unit {
    val locale = currentLocale()
    val promptText = stringResource(prompt)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            ?.takeIf { it.isNotBlank() }?.let(onText)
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
            launcher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            vm.message(R.string.no_voice)
        }
    }
}
