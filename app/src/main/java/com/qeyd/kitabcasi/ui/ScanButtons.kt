package com.qeyd.kitabcasi.ui

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.qeyd.kitabcasi.R
import com.qeyd.kitabcasi.app

/** Şəkil mənbələri: kamera və qalereya. */
class PhotoSource(val camera: () -> Unit, val gallery: () -> Unit)

/** Kamera və ya qalereyadan bir şəkil alıb [onPhoto]-ya verir. */
@Composable
fun rememberPhotoSource(vm: MainViewModel, onPhoto: (Uri) -> Unit): PhotoSource {
    val context = LocalContext.current
    var cameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { if (it != null) onPhoto(it) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        cameraUri?.takeIf { taken }?.let(onPhoto)
    }
    return PhotoSource(
        camera = {
            val uri = context.app.files.newCameraUri()
            cameraUri = uri
            try { camera.launch(uri) } catch (_: ActivityNotFoundException) { vm.message(R.string.no_camera) }
        },
        gallery = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
    )
}

/** Ödənişlər ekranının yuxarısındakı skan düymələri. */
@Composable
fun ScanButtons(source: PhotoSource, enabled: Boolean, modifier: Modifier = Modifier) =
    Row(modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        GlowButton(stringResource(R.string.scan_receipt), Modifier.weight(1.4f), Icons.Outlined.DocumentScanner, enabled, source.camera)
        GlowButton(stringResource(R.string.gallery), Modifier.weight(1f), Icons.Outlined.PhotoLibrary, enabled, source.gallery)
    }
