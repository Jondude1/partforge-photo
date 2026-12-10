package com.jondude.partforgecamera

import android.Manifest
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A short beep when the photo is taken, so you know when it's safe to touch the part again. */
private suspend fun beep() {
    val tone = runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 60) }.getOrNull() ?: return
    try { tone.startTone(ToneGenerator.TONE_PROP_BEEP, 120); delay(200) } finally { tone.release() }
}

object C {
    val bg = Color(0xFF14171C)
    val panel = Color(0xFF1B1F26)
    val card = Color(0xFF242A33)
    val text = Color(0xFFE6EAF0)
    val dim = Color(0xFF9AA4B2)
    val blue = Color(0xFF4EA3F0)
    val amber = Color(0xFFFFB84D)
    val good = Color(0xFF5CC98A)
    val bad = Color(0xFFF06A6A)
}

@Composable
fun CameraTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(primary = C.blue, onPrimary = Color.White, background = C.bg, surface = C.panel, onSurface = C.text), content = content)
}

@Composable
fun CameraApp(act: MainActivity) {
    var allowed by remember { mutableStateOf(act.hasCamera()) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }
    val conn by Tablet.conn.collectAsState()
    val update by Updater.available.collectAsState()
    val scope = rememberCoroutineScope()

    Surface(Modifier.fillMaxSize(), color = C.bg) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            update?.let { r ->
                Row(Modifier.fillMaxWidth().background(C.card).padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("PartForge Camera ${r.tag} is ready to install.", color = C.text, modifier = Modifier.weight(1f), fontSize = 14.sp)
                    TextButton(onClick = { scope.launch { Updater.downloadAndInstall(act, r) } }) { Text("Update") }
                }
            }
            if (!allowed) {
                Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("PartForge Camera takes the scan photos for PartForge on your tablet.", color = C.text, fontSize = 18.sp)
                    Spacer(Modifier.height(12.dp))
                    Text("It needs the camera to read the tablet's code and take the photos.", color = C.dim)
                    Spacer(Modifier.height(20.dp))
                    Button(onClick = { ask.launch(Manifest.permission.CAMERA) }) { Text("Allow the camera") }
                }
            } else Box(Modifier.weight(1f)) {
                when (val c = conn) {
                    is Tablet.Conn.Connected -> Shooting(act, c.tablet)
                    else -> PairScreen(act, c)
                }
            }
        }
    }
}

@Composable
private fun CameraView(act: MainActivity, modifier: Modifier) {
    val owner = LocalLifecycleOwner.current
    var error by remember { mutableStateOf<String?>(null) }
    Box(modifier) {
        AndroidView(factory = { ctx ->
            PreviewView(ctx).apply {
                scaleType = PreviewView.ScaleType.FIT_CENTER
                act.rig.bind(owner, this) { error = it }
            }
        }, modifier = Modifier.fillMaxSize())
        error?.let { Text(it, color = C.bad, modifier = Modifier.align(Alignment.Center).padding(20.dp)) }
    }
}

@Composable
private fun PairScreen(act: MainActivity, conn: Tablet.Conn) {
    DisposableEffect(Unit) {
        act.rig.onQr = { text ->
            val p = Pairing.parse(text)
            if (p != null && Tablet.conn.value !is Tablet.Conn.Connecting) {
                act.rig.onQr = null
                act.runOnUiThread { Tablet.connect(p) }
            }
        }
        onDispose { act.rig.onQr = null }
    }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().background(C.panel).padding(18.dp)) {
            Text("Connect to the tablet", color = C.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text("On the tablet, open PartForge and tap Scan. Then point this phone at the code on the tablet's screen.", color = C.dim, fontSize = 15.sp)
            when (conn) {
                is Tablet.Conn.Connecting -> Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp); Spacer(Modifier.width(8.dp)); Text("Connecting…", color = C.text)
                }
                is Tablet.Conn.Lost -> {
                    Text(conn.why, color = C.amber, fontSize = 14.sp, modifier = Modifier.padding(top = 10.dp))
                    Tablet.pairing?.let { p -> OutlinedButton(onClick = { Tablet.connect(p) }, modifier = Modifier.padding(top = 6.dp)) { Text("Reconnect") } }
                }
                else -> {}
            }
        }
        CameraView(act, Modifier.fillMaxWidth().weight(1f))
    }
}

@Composable
private fun Shooting(act: MainActivity, tablet: String) {
    val steps by Tablet.steps.collectAsState()
    val status by Tablet.status.collectAsState()
    val messages by Tablet.messages.collectAsState()
    val built by Tablet.built.collectAsState()
    val scope = rememberCoroutineScope()
    var current by remember { mutableStateOf<String?>(null) }
    var countdown by remember { mutableStateOf(0) }
    var timer by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var wantExtras by remember { mutableStateOf(false) }

    val required = steps.filter { it.required }
    val optional = steps.filter { !it.required }
    val requiredDone = required.isNotEmpty() && required.all { status[it.id] == "ok" }
    // The next step: the first required one not done; then the optional ones if wanted.
    val next = required.firstOrNull { status[it.id] != "ok" } ?: if (wantExtras) optional.firstOrNull { status[it.id] != "ok" } else null
    val step = steps.firstOrNull { it.id == current } ?: next
    LaunchedEffect(next?.id, status[current ?: ""]) {
        // Move on by itself once the tablet accepts this step's photo.
        if (current != null && status[current!!] == "ok") { delay(1200); current = null }
    }

    fun shoot(s: Tablet.Step) {
        if (busy) return
        busy = true; error = null; current = s.id
        scope.launch {
            try {
                if (timer) for (i in 3 downTo 1) { countdown = i; delay(1000) }
                countdown = 0
                val shot = act.rig.shoot()
                beep()
                if (!Tablet.send(s.id, shot.jpeg, shot.w, shot.h, shot.focal)) error = "The photo didn't reach the tablet. Reconnect and take it again."
            } catch (e: Exception) {
                error = "The photo didn't work: ${e.message}"
            } finally {
                countdown = 0; busy = false
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().background(C.panel).padding(16.dp)) {
            Text("Connected to $tablet", color = C.good, fontSize = 13.sp)
            if (step != null) {
                val n = steps.indexOf(step) + 1
                Text("Photo $n: ${step.label}", color = C.text, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                Text(step.how + " Keep it in the middle of the board.", color = C.text, fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp))
                val st = status[step.id]
                val msg = messages[step.id]
                when {
                    st == "checking" -> Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp); Spacer(Modifier.width(8.dp)); Text("The tablet is checking the photo…", color = C.dim)
                    }
                    st == "ok" -> Text(msg ?: "Got it.", color = C.good, modifier = Modifier.padding(top = 8.dp))
                    st == "retake" -> Text((msg ?: "That photo won't work.") + " Take it again.", color = C.bad, modifier = Modifier.padding(top = 8.dp))
                }
            } else if (requiredDone) {
                Text("All the photos are in.", color = C.text, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp))
                Text(built ?: "Tap Build on the tablet to make the part.", color = if (built != null) C.good else C.text, fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp))
            }
            error?.let { Text(it, color = C.bad, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp)) }
        }

        Box(Modifier.fillMaxWidth().weight(1f)) {
            CameraView(act, Modifier.fillMaxSize())
            if (countdown > 0) Text("$countdown", color = Color.White, fontSize = 96.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center))
        }

        Column(Modifier.fillMaxWidth().background(C.panel).padding(horizontal = 16.dp, vertical = 10.dp)) {
            // Progress through the steps.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                for (s in steps) {
                    val st = status[s.id]
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        when (st) {
                            "ok" -> Icon(Icons.Outlined.CheckCircle, null, tint = C.good)
                            "retake" -> Icon(Icons.Outlined.ErrorOutline, null, tint = C.bad)
                            "checking" -> CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                            else -> Icon(Icons.Outlined.RadioButtonUnchecked, null, tint = if (s.required) C.amber else C.dim)
                        }
                        TextButton(onClick = { if (!busy) current = s.id }, enabled = !busy) {
                            Text(s.label.substringBefore(' '), fontSize = 12.sp, color = if (s.id == step?.id) C.blue else C.dim)
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = timer, onCheckedChange = { timer = it })
                Spacer(Modifier.width(8.dp))
                Text("Wait 3 seconds after tapping, so the phone is still", color = C.dim, fontSize = 13.sp)
            }
            Spacer(Modifier.height(6.dp))
            if (step != null) {
                Button(
                    onClick = { shoot(step) }, enabled = !busy && status[step.id] != "checking",
                    modifier = Modifier.fillMaxWidth().height(64.dp), shape = RoundedCornerShape(32.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = C.blue)
                ) { Text(if (status[step.id] == "ok") "Take it again" else "Take the ${step.label.lowercase()} photo", fontSize = 18.sp) }
            }
            if (requiredDone && step == null && optional.any { status[it.id] != "ok" }) {
                OutlinedButton(onClick = { wantExtras = true }, modifier = Modifier.fillMaxWidth()) { Text("Add front and back photos too") }
                Text("They help when something sticks up from the top, like a peg or a tab.", color = C.dim, fontSize = 13.sp)
            }
            if (!requiredDone) {
                val left = required.count { status[it.id] != "ok" }
                Text("$left of the ${required.size} needed photos still to take: top, bottom, left and right.", color = C.dim, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}
