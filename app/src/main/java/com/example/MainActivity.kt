package com.example

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.MidnightBlack
import com.example.ui.theme.MidnightCharcoal
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.TextPrimaryDark

class MainActivity : ComponentActivity() {

    private var webViewRef: WebView? = null
    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private var pendingWebPermissionRequest: PermissionRequest? = null
    private var customVideoView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null

    private var isDarkTheme by mutableStateOf(true)
    private var isPageLoaded by mutableStateOf(false)
    private var activePanel by mutableStateOf("user")
    private var fullscreenOverlayView by mutableStateOf<View?>(null)

    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val callback = filePathCallback
        filePathCallback = null
        if (callback == null) return@registerForActivityResult

        if (result.resultCode != Activity.RESULT_OK || result.data == null) {
            callback.onReceiveValue(null)
            return@registerForActivityResult
        }

        val data = result.data!!
        val uris = mutableListOf<Uri>()
        data.clipData?.let { clip ->
            for (i in 0 until clip.itemCount) {
                clip.getItemAt(i).uri?.let { uris.add(it) }
            }
        }
        data.data?.let { uris.add(it) }
        callback.onReceiveValue(if (uris.isEmpty()) null else uris.toTypedArray())
    }

    private val mediaPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val req = pendingWebPermissionRequest
        pendingWebPermissionRequest = null
        if (req == null) return@registerForActivityResult

        val grantedResources = req.resources.filter { res ->
            when (res) {
                PermissionRequest.RESOURCE_AUDIO_CAPTURE ->
                    grants[Manifest.permission.RECORD_AUDIO] == true
                PermissionRequest.RESOURCE_VIDEO_CAPTURE ->
                    grants[Manifest.permission.CAMERA] == true
                else -> false
            }
        }.toTypedArray()

        if (grantedResources.isNotEmpty()) {
            req.grant(grantedResources)
        } else {
            req.deny()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applySystemBars(dark = true)

        setContent {
            MyApplicationTheme(darkTheme = isDarkTheme) {
                CreatorStudioHostScreen(
                    isDarkTheme = isDarkTheme,
                    isPageLoaded = isPageLoaded,
                    fullscreenView = fullscreenOverlayView,
                    onWebViewCreated = { webView ->
                        webViewRef = webView
                        configureWebView(webView)
                        webView.loadUrl(USER_PANEL_URL)
                    },
                    onBackPressed = { handleBackPress() }
                )
            }
        }
    }

    private fun applySystemBars(dark: Boolean) {
        val barStyle = if (dark) {
            SystemBarStyle.dark(AndroidColor.parseColor("#08080F"))
        } else {
            SystemBarStyle.light(
                AndroidColor.parseColor("#F6F7FB"),
                AndroidColor.parseColor("#08080F"),
            )
        }
        enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
    }

    private fun switchPanel(panel: String) {
        val target = if (panel == "admin") ADMIN_PANEL_URL else USER_PANEL_URL
        activePanel = if (panel == "admin") "admin" else "user"
        isPageLoaded = false
        webViewRef?.loadUrl(target)
    }

    private fun handleBackPress() {
        val customView = customVideoView
        if (customView != null) {
            customViewCallback?.onCustomViewHidden()
            customVideoView = null
            customViewCallback = null
            fullscreenOverlayView = null
            return
        }

        val wv = webViewRef
        if (wv == null) {
            finish()
            return
        }

        wv.evaluateJavascript(
            "(function(){ return (window.handleAndroidBack && window.handleAndroidBack()) ? 'handled' : 'unhandled'; })()"
        ) { result ->
            if (result != "\"handled\"") {
                if (activePanel == "admin") {
                    switchPanel("user")
                } else if (wv.canGoBack()) {
                    wv.goBack()
                } else {
                    finish()
                }
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configureWebView(webView: WebView) {
        webView.setBackgroundColor(AndroidColor.parseColor("#08080F"))
        webView.overScrollMode = View.OVER_SCROLL_NEVER

        with(webView.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = true
            allowContentAccess = true
            mediaPlaybackRequiresUserGesture = false
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = false
            displayZoomControls = false
            cacheMode = WebSettings.LOAD_DEFAULT
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            javaScriptCanOpenWindowsAutomatically = false
        }

        val bridge = StudioBridge(
            context = this,
            onSwitchPanel = { panel -> switchPanel(panel) },
            onThemeUpdate = { dark ->
                isDarkTheme = dark
                applySystemBars(dark)
                webView.setBackgroundColor(
                    AndroidColor.parseColor(if (dark) "#08080F" else "#F6F7FB")
                )
            }
        )
        webView.addJavascriptInterface(bridge, "AndroidBridge")

        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                val uri = request?.url ?: return null
                if (uri.host != LOCAL_HOST) return null

                val path = uri.path?.trimStart('/') ?: "index.html"
                val headers = mapOf(
                    "Access-Control-Allow-Origin" to "*",
                    "Cache-Control" to "no-cache"
                )

                return try {
                    when (path) {
                        "", "index.html" -> WebResourceResponse(
                            "text/html",
                            "UTF-8",
                            200,
                            "OK",
                            headers,
                            assets.open("index.html")
                        )
                        "admin.html" -> WebResourceResponse(
                            "text/html",
                            "UTF-8",
                            200,
                            "OK",
                            headers,
                            assets.open("admin.html")
                        )
                        "fonts/poppins.ttf" -> WebResourceResponse(
                            "font/ttf",
                            null,
                            200,
                            "OK",
                            headers,
                            resources.openRawResource(R.font.poppins)
                        )
                        "fonts/inter.ttf" -> WebResourceResponse(
                            "font/ttf",
                            null,
                            200,
                            "OK",
                            headers,
                            resources.openRawResource(R.font.inter)
                        )
                        else -> null
                    }
                } catch (_: Exception) {
                    null
                }
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val uri = request?.url ?: return false
                if (uri.host == LOCAL_HOST) {
                    val path = uri.path?.trimStart('/') ?: ""
                    if (path == "admin.html") activePanel = "admin"
                    if (path == "index.html" || path.isEmpty()) activePanel = "user"
                    return false
                }
                // Open external links in system browser safely
                if (uri.scheme == "http" || uri.scheme == "https") {
                    try {
                        startActivity(Intent(Intent.ACTION_VIEW, uri))
                    } catch (_: Exception) {
                    }
                    return true
                }
                return false
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                isPageLoaded = true
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                this@MainActivity.filePathCallback?.onReceiveValue(null)
                this@MainActivity.filePathCallback = filePathCallback

                val acceptTypes = fileChooserParams?.acceptTypes
                    ?.filter { it.isNotBlank() }
                    ?.toTypedArray()
                    ?: arrayOf("*/*")

                val primaryType = when {
                    acceptTypes.size == 1 && acceptTypes[0].contains("/") -> acceptTypes[0]
                    acceptTypes.any { it.startsWith("image/") } && acceptTypes.none { it.startsWith("video/") || it.startsWith("audio/") } -> "image/*"
                    acceptTypes.any { it.startsWith("video/") } && acceptTypes.none { it.startsWith("image/") || it.startsWith("audio/") } -> "video/*"
                    acceptTypes.any { it.startsWith("audio/") } && acceptTypes.none { it.startsWith("image/") || it.startsWith("video/") } -> "audio/*"
                    else -> "*/*"
                }

                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = primaryType
                    if (acceptTypes.size > 1) {
                        val validMimes = acceptTypes.filter { it.contains("/") }.toTypedArray()
                        if (validMimes.isNotEmpty()) {
                            putExtra(Intent.EXTRA_MIME_TYPES, validMimes)
                        }
                    }
                    if (fileChooserParams?.mode == FileChooserParams.MODE_OPEN_MULTIPLE) {
                        putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                    }
                }

                return try {
                    fileChooserLauncher.launch(intent)
                    true
                } catch (_: Exception) {
                    this@MainActivity.filePathCallback = null
                    false
                }
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                if (request == null) return
                val needed = mutableListOf<String>()
                for (res in request.resources) {
                    if (res == PermissionRequest.RESOURCE_AUDIO_CAPTURE &&
                        ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.RECORD_AUDIO
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        needed.add(Manifest.permission.RECORD_AUDIO)
                    }
                    if (res == PermissionRequest.RESOURCE_VIDEO_CAPTURE &&
                        ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.CAMERA
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        needed.add(Manifest.permission.CAMERA)
                    }
                }

                if (needed.isEmpty()) {
                    request.grant(request.resources)
                } else {
                    pendingWebPermissionRequest = request
                    mediaPermissionLauncher.launch(needed.toTypedArray())
                }
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (customVideoView != null) {
                    callback?.onCustomViewHidden()
                    return
                }
                customVideoView = view
                customViewCallback = callback
                fullscreenOverlayView = view
            }

            override fun onHideCustomView() {
                customVideoView = null
                customViewCallback?.onCustomViewHidden()
                customViewCallback = null
                fullscreenOverlayView = null
            }
        }
    }

    override fun onDestroy() {
        webViewRef?.apply {
            stopLoading()
            destroy()
        }
        webViewRef = null
        super.onDestroy()
    }

    companion object {
        private const val LOCAL_HOST = "creatorstudio.local"
        private const val USER_PANEL_URL = "https://$LOCAL_HOST/index.html"
        private const val ADMIN_PANEL_URL = "https://$LOCAL_HOST/admin.html"
    }
}

@Composable
private fun CreatorStudioHostScreen(
    isDarkTheme: Boolean,
    isPageLoaded: Boolean,
    fullscreenView: View?,
    onWebViewCreated: (WebView) -> Unit,
    onBackPressed: () -> Unit,
) {
    BackHandler(enabled = true) {
        onBackPressed()
    }

    val containerBg = if (isDarkTheme) MidnightBlack else Color(0xFFF6F7FB)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(containerBg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("creator_studio_root")
    ) {
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .testTag("creator_studio_webview"),
            factory = { context ->
                WebView(context).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    onWebViewCreated(this)
                }
            },
        )

        if (fullscreenView != null) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                factory = { context ->
                    FrameLayout(context).apply {
                        (fullscreenView.parent as? ViewGroup)?.removeView(fullscreenView)
                        addView(
                            fullscreenView,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                        )
                    }
                },
            )
        }

        AnimatedVisibility(
            visible = !isPageLoaded,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(MidnightBlack, MidnightCharcoal, MidnightBlack)
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(
                        color = ElectricViolet,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(44.dp),
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.loading_studio),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimaryDark,
                    )
                }
            }
        }
    }
}
