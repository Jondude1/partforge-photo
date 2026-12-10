package com.jondude.partforgecamera

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

/**
 * PartForge Camera: takes the scan photos for PartForge on the tablet. The phone sits in its
 * holder looking straight down at the printed board; the part is turned between photos.
 */
class MainActivity : ComponentActivity() {
    lateinit var rig: CameraRig

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The phone sits untouched in its holder between photos; keep the screen on.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        rig = CameraRig(this)
        setContent { CameraTheme { CameraApp(this) } }
        lifecycleScope.launch { Updater.check() }
    }

    fun hasCamera() = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) { Tablet.disconnect(); rig.close() }
    }
}
