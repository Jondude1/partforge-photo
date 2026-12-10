package com.jondude.partforgecamera

import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.Socket

/** The connection to PartForge on the tablet. */
object Tablet {
    class Step(val id: String, val label: String, val how: String, val required: Boolean)

    sealed class Conn {
        object None : Conn()
        object Connecting : Conn()
        class Connected(val tablet: String) : Conn()
        class Lost(val why: String) : Conn()
    }

    /** One photo's state, as the tablet last said: missing, checking, ok or retake. */
    val conn = MutableStateFlow<Conn>(Conn.None)
    val steps = MutableStateFlow<List<Step>>(emptyList())
    val status = MutableStateFlow<Map<String, String>>(emptyMap())
    /** The tablet's words about each step's last photo. */
    val messages = MutableStateFlow<Map<String, String>>(emptyMap())
    val built = MutableStateFlow<String?>(null)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var socket: Socket? = null
    @Volatile private var out: DataOutputStream? = null
    var pairing: Pairing? = null
        private set

    fun connect(p: Pairing) {
        disconnect()
        pairing = p
        conn.value = Conn.Connecting
        built.value = null
        scope.launch {
            var lastError = "the tablet didn't answer"
            for (host in p.hosts) {
                val s = Socket()
                try {
                    s.connect(InetSocketAddress(Pairing.address(host), p.port), 4000)
                    s.tcpNoDelay = true
                    val o = DataOutputStream(BufferedOutputStream(s.getOutputStream(), 1 shl 16))
                    val inp = DataInputStream(BufferedInputStream(s.getInputStream(), 1 shl 14))
                    Link.write(o, JSONObject().put("t", "hello").put("key", p.key).put("device", deviceName()).put("app", BuildConfig.VERSION_NAME).toString())
                    s.soTimeout = 10_000
                    val first = JSONObject(Link.read(inp).header)
                    if (first.optString("t") != "welcome") {
                        lastError = first.optString("why").ifBlank { "the tablet said no" }
                        s.close(); continue
                    }
                    s.soTimeout = 0
                    val arr = first.optJSONArray("steps")
                    steps.value = (0 until (arr?.length() ?: 0)).mapNotNull { i ->
                        arr?.optJSONObject(i)?.let { Step(it.optString("id"), it.optString("label"), it.optString("how"), it.optBoolean("required")) }
                    }.filter { it.id.isNotBlank() }
                    socket = s; out = o
                    conn.value = Conn.Connected(first.optString("tablet").ifBlank { "the tablet" }.take(60))
                    listen(s, inp)
                    return@launch
                } catch (e: Exception) {
                    lastError = e.message ?: "the tablet didn't answer"
                    runCatching { s.close() }
                }
            }
            conn.value = Conn.Lost("Couldn't reach the tablet: $lastError. Check that both are on the same Wi-Fi and the tablet's Scan screen is open.")
        }
    }

    private fun listen(s: Socket, inp: DataInputStream) {
        try {
            while (!s.isClosed) {
                val h = JSONObject(Link.read(inp).header)
                when (h.optString("t")) {
                    "checked" -> {
                        val id = h.optString("step")
                        messages.value = messages.value + (id to h.optString("message"))
                        status.value = status.value + (id to if (h.optBoolean("ok")) "ok" else "retake")
                    }
                    "status" -> {
                        val st = h.optJSONObject("steps") ?: continue
                        status.value = st.keys().asSequence().associateWith { st.optString(it) }
                    }
                    "built" -> built.value = h.optString("message")
                }
            }
        } catch (e: Exception) {
            // Falls through to the lost state below.
        }
        if (socket === s) {
            socket = null; out = null
            conn.value = Conn.Lost("The connection to the tablet ended. Open the Scan screen on the tablet, then reconnect.")
        }
    }

    /** Sends one photo for [step]. [focal] is in pixels for the JPEG's own size, or 0 if unknown. */
    suspend fun send(step: String, jpeg: ByteArray, w: Int, h: Int, focal: Double?): Boolean = withContext(Dispatchers.IO) {
        val o = out ?: return@withContext false
        status.value = status.value + (step to "checking")
        messages.value = messages.value - step
        try {
            Link.write(o, JSONObject().put("t", "photo").put("step", step).put("w", w).put("h", h).put("focal", focal ?: 0.0).toString(), jpeg)
            true
        } catch (e: Exception) {
            status.value = status.value + (step to "missing")
            false
        }
    }

    fun disconnect() {
        val o = out; val s = socket
        socket = null; out = null
        if (s != null) scope.launch {
            if (o != null) runCatching { Link.write(o, """{"t":"bye"}""") }
            runCatching { s.close() }
        }
        conn.value = Conn.None
        status.value = emptyMap(); messages.value = emptyMap(); steps.value = emptyList()
    }

    private fun deviceName(): String = Build.MODEL.ifBlank { "Phone" }
}
