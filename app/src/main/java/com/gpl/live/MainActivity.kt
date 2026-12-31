package com.gpl.live

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import com.pedro.common.ConnectChecker
import com.pedro.library.rtmp.RtmpCamera2
import com.pedro.library.view.OpenGlView

class MainActivity : AppCompatActivity(), ConnectChecker {

    private lateinit var rtmpCamera2: RtmpCamera2
    private lateinit var openGlView: OpenGlView
    private lateinit var overlayWebView: WebView
    private lateinit var etRtmpUrl: EditText
    private lateinit var btnStartStop: Button

    // यहाँ अपने लाइव स्कोरकार्ड का असली लिंक डालें
    private val OVERLAY_URL = "https://gplchandauli-art.github.io/gpl-criccast/"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        openGlView = findViewById(R.id.openGlView)
        overlayWebView = findViewById(R.id.overlayWebView)
        etRtmpUrl = findViewById(R.id.etRtmpUrl)
        btnStartStop = findViewById(R.id.btnStartStop)
        val btnSwitchCamera = findViewById<Button>(R.id.btnSwitchCamera)
        

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED ||
            ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO),
                100
            )
        }

        overlayWebView.setBackgroundColor(Color.TRANSPARENT)
        overlayWebView.settings.javaScriptEnabled = true
        overlayWebView.webViewClient = WebViewClient()
        overlayWebView.loadUrl(OVERLAY_URL)

        rtmpCamera2 = RtmpCamera2(openGlView, this)

        btnStartStop.setOnClickListener {
            if (!rtmpCamera2.isStreaming) {
                val url = etRtmpUrl.text.toString().trim()
                if (url.isEmpty()) {
                    Toast.makeText(this, "पहले RTMP URL और Stream Key डालें", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                if (rtmpCamera2.prepareAudio() && rtmpCamera2.prepareVideo(1280, 720, 30, 2500 * 1024, 0)) {
                    rtmpCamera2.startStream(url)
                    btnStartStop.text = "LIVE रोकें"
                } else {
                    Toast.makeText(this, "कैमरा/ऑडियो शुरू करने में समस्या आई", Toast.LENGTH_SHORT).show()
                }
            } else {
                rtmpCamera2.stopStream()
                btnStartStop.text = "LIVE शुरू करें"
            }
        }

        btnSwitchCamera.setOnClickListener {
            try {
                rtmpCamera2.switchCamera()
            } catch (e: Exception) {
                Toast.makeText(this, "कैमरा नहीं बदला जा सका", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onConnectionStarted(url: String) {}
    override fun onConnectionSuccess() {
        runOnUiThread { Toast.makeText(this, "Live शुरू हो गया!", Toast.LENGTH_SHORT).show() }
    }
    override fun onConnectionFailed(reason: String) {
        runOnUiThread {
            Toast.makeText(this, "कनेक्शन फेल: $reason", Toast.LENGTH_LONG).show()
            rtmpCamera2.stopStream()
            btnStartStop.text = "LIVE शुरू करें"
        }
    }
    override fun onNewBitrate(bitrate: Long) {}
    override fun onDisconnect() {
        runOnUiThread { Toast.makeText(this, "स्ट्रीम डिस्कनेक्ट हो गई", Toast.LENGTH_SHORT).show() }
    }
    override fun onAuthError() {}
    override fun onAuthSuccess() {}
}
