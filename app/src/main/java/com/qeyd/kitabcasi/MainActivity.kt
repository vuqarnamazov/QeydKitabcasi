package com.qeyd.kitabcasi

import android.content.Context
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qeyd.kitabcasi.data.localized
import com.qeyd.kitabcasi.ui.AppRoot
import com.qeyd.kitabcasi.ui.MainViewModel
import com.qeyd.kitabcasi.ui.QeydTheme

/** Yeganə pəncərə. FragmentActivity barmaq izi dialoqu üçün lazımdır. */
class MainActivity : FragmentActivity() {
    private val vm: MainViewModel by viewModels()
    private var hiddenAt = 0L

    override fun attachBaseContext(base: Context) = super.attachBaseContext(base.localized())

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            // PIN qoyulubsa, ekran görüntüsü və "son tətbiqlər" önizləməsi gizlədilir
            LaunchedEffect(settings.hasPin) {
                val flag = WindowManager.LayoutParams.FLAG_SECURE
                if (settings.hasPin) window.addFlags(flag) else window.clearFlags(flag)
            }
            QeydTheme(settings) { AppRoot(vm, settings) }
        }
    }

    override fun onStart() {
        super.onStart()
        if (hiddenAt > 0 && SystemClock.elapsedRealtime() - hiddenAt > LOCK_AFTER_MS) vm.lock()
        vm.refreshPermissions()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) hiddenAt = SystemClock.elapsedRealtime()
    }

    private companion object {
        /** Qısa müddətə çıxanda (məsələn, şəkil seçəndə) PIN yenidən soruşulmur. */
        const val LOCK_AFTER_MS = 30_000L
    }
}
