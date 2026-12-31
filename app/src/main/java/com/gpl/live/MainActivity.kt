package com.gpl.live

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.view.SurfaceHolder
import android.view.View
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

class MainActivity : AppCompatActivity(), ConnectChecker, SurfaceHolder.Callback {

    private lateinit var openGlView: OpenGlView
    private lateinit var rtmpCamera2: RtmpCamera2
    private lateinit var overlayWebView: WebView
    private lateinit var etOverlayUrl: EditText
    private lateinit var btnToggleOverlay: Button
    private lateinit var etRtmpUrl: EditText
    private lateinit var btnStartStop: Button
    private var isOverlayVisible = false

    private val prefs by lazy {
        getSharedPreferences("GPL_LIVE_PREFS", Context.MODE_PRIVATE)
    }

    @SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        openGlView = findViewById(R.id.openGlView)
        overlayWebView = findViewById(R.id.overlayWebView)
        etOverlayUrl = findViewById(R.id.etOverlayUrl)
        btnToggleOverlay = findViewById(R.id.btnToggleOverlay)
        etRtmpUrl = findViewById(R.id.etRtmpUrl)
        btnStartStop = findViewById(R.id.btnStartStop)
        val btnSwitchCamera = findViewById<Button>(R.id.btnSwitchCamera)

        // पहले से सेव किए गए RTMP और Overlay URL वापस लोड करें
        etRtmpUrl.setText(prefs.getString("rtmp_url", ""))
        etOverlayUrl.setText(prefs.getString("overlay_url", ""))

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED ||
            ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO),
                1
            )
        }

        // ट्रांसपेरेंट ओवरले WebView सेटअप (टच पास-थ्रू के साथ ताकि बटन न दबें)
        overlayWebView.setBackgroundColor(Color.TRANSPARENT)
        overlayWebView.settings.javaScriptEnabled = true
        overlayWebView.settings.domStorageEnabled = true
        overlayWebView.webViewClient = WebViewClient()
        overlayWebView.setOnTouchListener { _, _ -> false }

        btnToggleOverlay.setOnClickListener {
            if (!isOverlayVisible) {
                val url = etOverlayUrl.text.toString().trim()
                if (url.isEmpty()) {
                    Toast.makeText(this, "पहले ऊपर Overlay URL डालें", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                prefs.edit().putString("overlay_url", url).apply()
                overlayWebView.loadUrl(url)
                overlayWebView.visibility = View.VISIBLE
                btnToggleOverlay.text = "ओवरले OFF"
                isOverlayVisible = true
            } else {
                overlayWebView.loadUrl("about:blank")
                overlayWebView.visibility = View.GONE
                btnToggleOverlay.text = "ओवरले ON"
                isOverlayVisible = false
            }
        }

        rtmpCamera2 = RtmpCamera2(openGlView, this)
        openGlView.holder.addCallback(this)

        btnStartStop.setOnClickListener {
            val url = etRtmpUrl.text.toString().trim()
            if (url.isEmpty()) {
                Toast.makeText(this, "कृपया RTMP Stream URL डालें", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            prefs.edit().putString("rtmp_url", url).apply()

            if (!rtmpCamera2.isStreaming) {
                if (rtmpCamera2.prepareAudio() && rtmpCamera2.prepareVideo()) {
                    rtmpCamera2.startStream(url)
                    btnStartStop.text = "LIVE रोकें"
                } else {
                    Toast.makeText(this, "कैमरा/माइक तैयार नहीं हो पाया", Toast.LENGTH_SHORT).show()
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
                Toast.makeText(this, "कैमरा बदलने में दिक्कत: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // ऐप खुलते ही कैमरा प्रीव्यू अपने आप चालू करने के लिए
    override fun surfaceCreated(holder: SurfaceHolder) {}

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            if (!rtmpCamera2.isOnPreview) {
                rtmpCamera2.startPreview()
            }
        }
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        if (rtmpCamera2.isStreaming) {
            rtmpCamera2.stopStream()
            btnStartStop.text = "LIVE शुरू करें"
        }
        if (rtmpCamera2.isOnPreview) {
            rtmpCamera2.stopPreview()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1 && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            if (!rtmpCamera2.isOnPreview) {
                rtmpCamera2.startPreview()
            }
        }
    }

    override fun onConnectionStarted(url: String) {}
    override fun onConnectionSuccess() {
        runOnUiThread { Toast.makeText(this, "लाइव शुरू हो गया!", Toast.LENGTH_SHORT).show() }
    }
    override fun onConnectionFailed(reason: String) {
        runOnUiThread {
            Toast.makeText(this, "कनेक्शन फेल: $reason", Toast.LENGTH_SHORT).show()
            rtmpCamera2.stopStream()
            btnStartStop.text = "LIVE शुरू करें"
        }
    }
    override fun onNewBitrate(bitrate: Long) {}
    override fun onDisconnect() {
        runOnUiThread {
            Toast.makeText(this, "स्ट्रीम डिस्कनेक्ट हुई", Toast.LENGTH_SHORT).show()
            btnStartStop.text = "LIVE शुरू करें"
        }
    }
    override fun onAuthError() {
        runOnUiThread { Toast.makeText(this, "Stream Key गलत है", Toast.LENGTH_SHORT).show() }
    }
    override fun onAuthSuccess() {}
}
