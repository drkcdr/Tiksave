package com.example.tiktoksaver

import android.app.Activity
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.Gravity
import android.view.View
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var store: LinkStore
    private lateinit var listPanel: LinearLayout
    private lateinit var browserPanel: LinearLayout
    private lateinit var webView: WebView
    private val selected = linkedSetOf<String>()
    private var queue = mutableListOf<LinkItem>()
    private var index = 0
    private var active: LinkItem? = null
    private var pendingUrl = ""
    private var currentUrl = ""
    private var automationInstalled = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = LinkStore(this)
        buildUi()
        receive(intent)
        render()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent); setIntent(intent); receive(intent); render()
    }

    private fun receive(i: Intent?) {
        val url = when (i?.action) {
            Intent.ACTION_SEND -> LinkStore.extract(i.getStringExtra(Intent.EXTRA_TEXT))
            Intent.ACTION_VIEW -> i.dataString?.takeIf { LinkStore.isTikTokUrl(it) }
            else -> null
        }
        if (url != null) {
            val added = store.add(url)
            Toast.makeText(this, if (added) "TikTok link saved" else "Link already saved", Toast.LENGTH_SHORT).show()
        }
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(18, 18, 18, 12) }
        root.addView(TextView(this).apply { text = "TikTok Saver"; textSize = 26f; setPadding(0, 8, 0, 16) })
        listPanel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        browserPanel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        root.addView(listPanel, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(browserPanel, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        buildBrowser()
    }

    private fun buildBrowser() {
        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        bar.addView(Button(this).apply { text = "← Links"; setOnClickListener { showList() } })
        bar.addView(Button(this).apply { text = "Resume"; setOnClickListener { resumeAutomation() } })
        browserPanel.addView(bar)
        browserPanel.addView(TextView(this).apply {
            text = "TikWM is open inside this app. Complete any Cloudflare check manually, then tap Resume."
            textSize = 13f; setPadding(4, 6, 4, 8)
        })
        webView = WebView(this)
        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.settings.javaScriptCanOpenWindowsAutomatically = false
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)
        webView.addJavascriptInterface(Bridge(), "AndroidBridge")
        webView.webChromeClient = WebChromeClient()
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                currentUrl = url
                if (url.contains("tiktok.com", true) && !url.contains("tikwm.com", true)) {
                    view.evaluateJavascript(
                        "(function(){var c=document.querySelector('link[rel=canonical]')?.href||location.href;AndroidBridge.onTikTokResolved(c);})()", null)
                } else if (url.contains("tikwm.com", true)) {
                    installTikwmAutomation()
                }
            }
        }
        browserPanel.addView(webView, LinearLayout.LayoutParams(-1, 0, 1f))
    }

    private inner class Bridge {
        @JavascriptInterface fun onTikTokResolved(url: String) {
            runOnUiThread {
                val full = normalize(url)
                if (full != null && active != null) {
                    active = active!!.copy(url = full, status = "Opening TikWM")
                    store.update(active!!)
                    pendingUrl = full
                    webView.loadUrl("https://www.tikwm.com/originalDownloader.html")
                } else failAndNext("Could not resolve TikTok video URL")
            }
        }
        @JavascriptInterface fun onStatus(s: String) { runOnUiThread { setStatus(s) } }
        @JavascriptInterface fun onDownloadUrl(url: String) { runOnUiThread { download(url) } }
        @JavascriptInterface fun onVerification() {
            runOnUiThread { setStatus("Complete Cloudflare verification, then tap Resume") }
        }
    }

    private fun normalize(raw: String): String? = try {
        val u = URL(raw)
        val m = Regex("/@([^/?]+)/video/(\\\\d+)").find(u.path) ?: return null
        "https://www.tiktok.com/@${m.groupValues[1]}/video/${m.groupValues[2]}"
    } catch (_: Exception) { null }

    private fun installTikwmAutomation() {
        if (pendingUrl.isBlank()) return
        automationInstalled = true
        val quoted = org.json.JSONObject.quote(pendingUrl)
        val js = """
          (function(){
            if(window.__saverRun) return; window.__saverRun=true;
            var videoUrl=$quoted, submitted=false, sent=false;
            function cf(){
              var t=(document.title+' '+(document.body?document.body.innerText:'')).toLowerCase();
              return t.includes('just a moment')||t.includes('attention required')||
                t.includes('verify you are human')||t.includes('checking your browser')||
                !!document.querySelector('iframe[src*="challenges.cloudflare.com"]');
            }
            function run(){
              if(sent) return;
              if(cf()){AndroidBridge.onVerification();return;}
              var input=document.querySelector('#params'), btn=document.querySelector('.btn-submit');
              if(input&&btn&&!submitted){
                var setter=Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,'value').set;
                setter.call(input,videoUrl);
                input.dispatchEvent(new Event('input',{bubbles:true}));
                input.dispatchEvent(new Event('change',{bubbles:true}));
                submitted=true; AndroidBridge.onStatus('Submitting TikTok link');
                setTimeout(function(){if(document.contains(btn))btn.click();},500);
              }
              var a=document.querySelector('a.btn.btn-success[href]');
              if(submitted&&a&&a.href&&a.getAttribute('href')!=='#'){
                sent=true;AndroidBridge.onDownloadUrl(a.href);
              }
            }
            new MutationObserver(run).observe(document.documentElement,{childList:true,subtree:true,attributes:true,attributeFilter:['href','class','src']});
            setInterval(run,1000);run();
          })();
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    private fun resumeAutomation() {
        if (currentUrl.contains("tikwm.com", true)) {
            webView.evaluateJavascript("window.__saverRun=false;", null)
            installTikwmAutomation()
        } else if (active != null) webView.loadUrl(active!!.url)
    }

    private fun startBatch() {
        queue = store.all().filter { selected.contains(it.id) }.toMutableList()
        if (queue.isEmpty()) { toast("Select at least one link"); return }
        index = 0; active = queue[index]
        showBrowser()
        webView.loadUrl(active!!.url)
    }

    private fun download(url: String) {
        val item = active ?: return
        val m = Regex("/@([^/]+)/video/(\\\\d+)").find(item.url)
        val username = (m?.groupValues?.get(1) ?: "TikTok")
            .replace(Regex("[<>:\\"/\\\\\\\\|?*\\\\x00-\\\\x1F]"), "_")
        val videoId = m?.groupValues?.get(2) ?: System.currentTimeMillis().toString()
        val filename = "${username}_$videoId.mp4"
        try {
            val req = DownloadManager.Request(Uri.parse(url))
                .setTitle(filename)
                .setDescription("TikTok video")
                .setMimeType("video/mp4")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, filename)
                .addRequestHeader("Referer", "https://www.tikwm.com/")
            val cookie = CookieManager.getInstance().getCookie("https://www.tikwm.com/")
            if (!cookie.isNullOrBlank()) req.addRequestHeader("Cookie", cookie)
            val dm = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            dm.enqueue(req)
            store.update(item.copy(status = "Download queued", username = username, videoId = videoId, filename = filename))
            setStatus("Queued $filename")
            next()
        } catch (e: Exception) { failAndNext("Download failed: ${e.message}") }
    }

    private fun next() {
        index++
        if (index >= queue.size) {
            active = null; toast("Batch queued. Check your Downloads folder."); showList(); return
        }
        active = queue[index]
        webView.loadUrl(active!!.url)
    }

    private fun failAndNext(message: String) { setStatus(message); next() }
    private fun setStatus(s: String) {
        active?.let { active = it.copy(status = s); store.update(active!!) }
    }

    private fun showBrowser() { listPanel.visibility = View.GONE; browserPanel.visibility = View.VISIBLE }
    private fun showList() { browserPanel.visibility = View.GONE; listPanel.visibility = View.VISIBLE; render() }

    private fun render() {
        listPanel.removeAllViews()
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(Button(this).apply { text = "Select all"; setOnClickListener { selected.clear(); selected.addAll(store.all().map { it.id }); render() } })
        actions.addView(Button(this).apply { text = "Clear"; setOnClickListener { selected.clear(); render() } })
        actions.addView(Button(this).apply { text = "Download selected"; setOnClickListener { startBatch() } })
        listPanel.addView(actions)
        val scroll = ScrollView(this)
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        var previous = ""
        val items = store.all()
        if (items.isEmpty()) body.addView(TextView(this).apply {
            text = "No links saved yet. In TikTok, tap Share and choose TikTok Saver."
            textSize = 16f; setPadding(8, 24, 8, 24)
        })
        items.forEach { item ->
            val date = dateFormat.format(Date(item.addedAt))
            if (date != previous) {
                body.addView(TextView(this).apply { text = date; textSize = 18f; setPadding(0, 18, 0, 8) })
                previous = date
            }
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            row.addView(CheckBox(this).apply {
                text = item.url; isChecked = selected.contains(item.id)
                setOnCheckedChangeListener { _, checked -> if (checked) selected.add(item.id) else selected.remove(item.id) }
            }, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(TextView(this).apply { text = item.status; textSize = 11f })
            body.addView(row)
            body.addView(View(this).apply { setBackgroundColor(0xFFE3E3E3.toInt()) }, LinearLayout.LayoutParams(-1, 1))
        }
        scroll.addView(body)
        listPanel.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
}
