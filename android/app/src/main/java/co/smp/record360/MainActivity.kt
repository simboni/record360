package co.smp.record360

import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.journeyapps.barcodescanner.ScanOptions
import com.google.zxing.integration.android.IntentIntegrator
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {
    private lateinit var status: TextView
    private lateinit var address: EditText
    private val client = OkHttpClient.Builder().pingInterval(20, TimeUnit.SECONDS).build()
    private var socket: WebSocket? = null

    private val capturePermission = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val service = Intent(this, ScreenCaptureService::class.java).apply {
                action = ScreenCaptureService.ACTION_START
                putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, result.data)
            }
            startForegroundService(service)
            status.text = "Permission granted. Capture service active (LAN video transport is the next stage)."
        } else status.text = "Screen capture permission was declined."
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        status = TextView(this).apply {
            text = "Join the same Wi-Fi as Record360 desktop. Paste the full WebSocket pairing address from the desktop app."
            textSize = 16f; setPadding(28, 28, 28, 24)
        }
        address = EditText(this).apply {
            hint = "ws://192.168.x.x:PORT/?token=PAIRING_TOKEN"
            setSingleLine(true)
        }
        val scan = Button(this).apply {
            text = "Scan desktop QR code"
            setOnClickListener {
                IntentIntegrator(this@MainActivity).apply {
                    setDesiredBarcodeFormats(IntentIntegrator.QR_CODE)
                    setPrompt("Scan the large QR code in Record360 desktop")
                    setBeepEnabled(false)
                    setOrientationLocked(false)
                }.initiateScan()
            }
        }
        val connect = Button(this).apply {
            text = "Connect to Record360"
            setOnClickListener { connectToDesktop(address.text.toString().trim()) }
        }
        val capture = Button(this).apply {
            text = "Grant screen capture permission"
            setOnClickListener {
                val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                capturePermission.launch(manager.createScreenCaptureIntent())
            }
        }
        val stop = Button(this).apply {
            text = "Stop capture"
            setOnClickListener {
                stopService(Intent(this@MainActivity, ScreenCaptureService::class.java))
                status.text = "Capture stopped."
            }
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 20, 20, 20)
            addView(status, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            addView(address, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            addView(connect); addView(capture); addView(stop)
        })
    }

    private fun connectToDesktop(endpoint: String) {
        if (!endpoint.startsWith("ws://") && !endpoint.startsWith("wss://")) {
            status.text = "Enter the complete ws:// pairing address shown in Record360 desktop."
            return
        }
        socket?.close(1000, "Reconnect")
        status.text = "Connecting to desktop on local network…"
        socket = client.newWebSocket(Request.Builder().url(endpoint).build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                webSocket.send(JSONObject().put("type", "hello").put("name", "Record360 Android").toString())
                runOnUiThread { status.text = "Network connected. Waiting for desktop pairing confirmation…" }
            }
            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val message = JSONObject(text)
                    if (message.optString("type") == "paired") {
                        runOnUiThread { status.text = "Paired successfully with Record360 desktop. Video streaming will be enabled in the next milestone." }
                    }
                } catch (_: Exception) { }
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                runOnUiThread { status.text = "Connection failed: ${t.message ?: "Check Wi-Fi, address and pairing token"}" }
            }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                runOnUiThread { status.text = "Desktop connection closed." }
            }
        })
    }

    @Deprecated("Deprecated in Android API; retained for ZXing activity-result compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val result = IntentIntegrator.parseActivityResult(requestCode, resultCode, data)
        if (result != null) {
            if (result.contents != null) {
                val scanned = result.contents.trim()
                address.setText(scanned)
                status.text = "QR scanned. Connecting to the desktop…"
                connectToDesktop(scanned)
            } else {
                status.text = "QR scan cancelled."
            }
            return
        }
        super.onActivityResult(requestCode, resultCode, data)
    }

    override fun onDestroy() {
        socket?.close(1000, "App closed")
        client.dispatcher.executorService.shutdown()
        super.onDestroy()
    }
}