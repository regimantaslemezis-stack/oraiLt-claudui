package com.orailt.pro.ui.screens

import android.graphics.Color
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

private val radarClient = OkHttpClient.Builder().callTimeout(15, TimeUnit.SECONDS).build()
private const val SATELLITE_PAGE = "https://www.meteo.lt/dabar/palydovu-informacija/"
private val satellitePattern = Regex("""(?:https?:)?//new\.meteo\.lt/meteo_jobs/palydovu_informacija/sat_[0-9]{4}_[0-9]{2}_[0-9]{2}_[0-9]{4}\.JPEG|/meteo_jobs/palydovu_informacija/sat_[0-9]{4}_[0-9]{2}_[0-9]{2}_[0-9]{4}\.JPEG""", RegexOption.IGNORE_CASE)

private fun fetchRainViewerTile(): Pair<String?, String?> {
    return try {
        val request = Request.Builder().url("https://api.rainviewer.com/public/weather-maps.json")
            .header("User-Agent", "OraiLTPro/1.0").build()
        radarClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null to "RainViewer HTTP ${response.code}"
            val json = JSONObject(response.body?.string().orEmpty())
            val host = json.optString("host").trimEnd('/')
            val frames = json.optJSONObject("radar")?.optJSONArray("past")
                ?: return null to "Radaras nepateikė kadrų"
            if (host.isBlank() || frames.length() == 0) return null to "Radaro duomenų šiuo metu nėra"
            val path = frames.optJSONObject(frames.length() - 1)?.optString("path")?.trimEnd('/')
                ?: return null to "Nerastas naujausias radaro kadras"
            if (!path.startsWith("/v2/radar/")) return null to "Netinkamas radaro kadro adresas"
            "$host$path/256/{z}/{x}/{y}/2/1_1.png" to null
        }
    } catch (e: Exception) {
        null to "Radaro klaida: ${e.message ?: e.javaClass.simpleName}"
    }
}

private suspend fun fetchSatelliteImage(): Pair<String?, String?> = withContext(Dispatchers.IO) {
    var connection: HttpURLConnection? = null
    try {
        connection = (URL(SATELLITE_PAGE).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 15000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36")
            setRequestProperty("Accept-Language", "lt-LT,lt;q=0.9,en;q=0.8")
        }
        val html = connection.inputStream.bufferedReader().use { it.readText() }
        val match = satellitePattern.find(html)?.value
            ?: return@withContext null to "Meteo.lt puslapyje nerastas palydovo vaizdas"
        val image = when {
            match.startsWith("http") -> match
            match.startsWith("//") -> "https:$match"
            else -> "https://new.meteo.lt$match"
        }
        image to null
    } catch (e: Exception) {
        null to "Palydovo klaida: ${e.message ?: e.javaClass.simpleName}"
    } finally {
        connection?.disconnect()
    }
}

private fun satelliteHtml(url: String) = """
<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=5,user-scalable=yes">
<style>html,body{margin:0;width:100%;height:100%;background:#dce5eb;overflow:auto}body{display:flex;align-items:center;justify-content:center}img{max-width:100%;max-height:100%;object-fit:contain}</style>
</head><body><img src="$url" alt="Meteo.lt palydovo vaizdas"></body></html>
""".trimIndent()

private fun radarHtml(tileUrl: String) = """
<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no">
<style>html,body,#map{height:100%;width:100%;margin:0;padding:0;overflow:hidden;background:#dce5eb}#map{position:relative;touch-action:none}.layer{position:absolute;inset:0;overflow:hidden}.tile{position:absolute;width:256px;height:256px;max-width:none;user-select:none;-webkit-user-drag:none}#radar .tile{opacity:.82}#controls{position:absolute;z-index:10;right:12px;top:12px;display:flex;flex-direction:column;gap:7px}button{width:42px;height:42px;border:0;border-radius:9px;background:white;color:#18212b;font-size:24px;box-shadow:0 2px 8px #0004}#status{position:absolute;z-index:11;left:10px;right:10px;bottom:12px;background:#fffffff2;color:#18212b;padding:9px 12px;border-radius:10px;font:13px Arial,sans-serif}#attribution{position:absolute;z-index:9;right:5px;bottom:5px;background:#ffffffd9;padding:3px 6px;border-radius:4px;font:10px Arial,sans-serif;color:#24313b}#attribution a{color:#24313b;text-decoration:none}</style>
</head><body><div id="map"><div class="layer" id="base"></div><div class="layer" id="radar"></div><div id="controls"><button id="plus">+</button><button id="minus">−</button><button id="home">⌂</button></div><div id="status">Kraunamas žemėlapis…</div><div id="attribution">© <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a></div></div>
<script>
(function(){var lat=55.25,lon=24,z=6,baseOk=0,radarOk=0,baseFail=0,radarFail=0,map=document.getElementById('map'),base=document.getElementById('base'),radar=document.getElementById('radar'),status=document.getElementById('status'),template='$tileUrl';
function say(t){status.textContent=t}function clamp(v,a,b){return Math.max(a,Math.min(b,v))}
function project(a,o,k){var n=Math.pow(2,k),r=a*Math.PI/180;return{x:(o+180)/360*n*256,y:(1-Math.log(Math.tan(r)+1/Math.cos(r))/Math.PI)/2*n*256}}
function unproject(x,y,k){var n=Math.pow(2,k),q=Math.PI-2*Math.PI*y/256/n;return{lat:180/Math.PI*Math.atan(Math.sinh(q)),lon:x/256/n*360-180}}
function draw(el,url,type){el.innerHTML='';var s=map.getBoundingClientRect(),c=project(lat,lon,z),l=c.x-s.width/2,t=c.y-s.height/2,n=Math.pow(2,z),x0=Math.floor(l/256),x1=Math.floor((l+s.width)/256),y0=Math.max(0,Math.floor(t/256)),y1=Math.min(n-1,Math.floor((t+s.height)/256));
for(var y=y0;y<=y1;y++)for(var x=x0;x<=x1;x++){var xx=((x%n)+n)%n,u=url.replace('{z}',z).replace('{x}',xx).replace('{y}',y),im=document.createElement('img');im.className='tile';im.alt='';im.style.left=(x*256-l)+'px';im.style.top=(y*256-t)+'px';im.onload=function(){if(type==='base'){baseOk++;if(baseOk===1)say('Žemėlapis įkeltas. Kraunamas radaras…')}else{radarOk++;say('Kritulių radaras veikia.')}};im.onerror=function(){if(type==='base'){baseFail++;if(baseOk===0)say('Nepasiekiamas žemėlapio pagrindas')}else{radarFail++;if(radarOk===0)say('Radaro plytelės nepasiekiamos')}};im.src=u;el.appendChild(im)}}
function render(){draw(base,'https://tile.openstreetmap.org/{z}/{x}/{y}.png','base');draw(radar,template,'radar')}
function zoom(v){z=clamp(v,4,8);render()}document.getElementById('plus').onclick=function(){zoom(z+1)};document.getElementById('minus').onclick=function(){zoom(z-1)};document.getElementById('home').onclick=function(){lat=55.25;lon=24;z=6;render()};
var drag=null;map.addEventListener('pointerdown',function(e){if(e.target.tagName==='BUTTON')return;drag={x:e.clientX,y:e.clientY,p:project(lat,lon,z)};map.setPointerCapture(e.pointerId)});map.addEventListener('pointerup',function(e){if(!drag)return;var q=unproject(drag.p.x-(e.clientX-drag.x),drag.p.y-(e.clientY-drag.y),z);lat=clamp(q.lat,-80,80);lon=q.lon;drag=null;render()});map.addEventListener('wheel',function(e){e.preventDefault();zoom(z+(e.deltaY<0?1:-1))},{passive:false});window.addEventListener('resize',render);render();setTimeout(function(){if(!radarOk)say('Žemėlapis rodomas, bet radaras neatsako. Bandyk Atnaujinti.')},9000)})();
</script></body></html>
""".trimIndent()

@Composable
fun RadarScreen() {
    val lifecycleOwner = LocalLifecycleOwner.current
    var selected by remember { mutableIntStateOf(0) }
    var reload by remember { mutableIntStateOf(0) }
    var html by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf("Kraunami duomenys…") }
    var webView by remember { mutableStateOf<WebView?>(null) }

    LaunchedEffect(selected, reload) {
        loading = true
        message = if (selected == 0) "Gaunami kritulių radaro duomenys…" else "Ieškomas naujausias palydovo vaizdas…"
        html = null
        val result = if (selected == 0) withContext(Dispatchers.IO) { fetchRainViewerTile() } else fetchSatelliteImage()
        if (result.first == null) {
            message = result.second ?: "Duomenų gauti nepavyko"
            loading = false
        } else {
            html = if (selected == 0) radarHtml(result.first!!) else satelliteHtml(result.first!!)
            message = if (selected == 0) "Kraunamas kritulių žemėlapis…" else "Kraunamas debesų palydovo vaizdas…"
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Orų žemėlapiai", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
            TextButton(onClick = { reload++ }) { Text("Atnaujinti") }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = { selected = 0 }) { Text(if (selected == 0) "● Kritulių radaras" else "Kritulių radaras") }
            TextButton(onClick = { selected = 1 }) { Text(if (selected == 1) "● Debesų palydovas" else "Debesų palydovas") }
        }
        if (loading) Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CircularProgressIndicator(Modifier.height(16.dp), strokeWidth = 2.dp)
            Text(message, style = MaterialTheme.typography.bodySmall)
        }
        if (html != null) {
            AndroidView(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                factory = { context ->
                    WebView(context).apply {
                        setBackgroundColor(Color.rgb(220, 229, 235))
                        settings.javaScriptEnabled = selected == 0
                        // OSM requires a stable, app-identifying User-Agent for tile requests.
                        settings.userAgentString = settings.userAgentString + " OraiLTPro/1.0 (Android)"
                        settings.domStorageEnabled = true
                        settings.loadsImagesAutomatically = true
                        settings.blockNetworkImage = false
                        settings.setSupportZoom(true)
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        webChromeClient = WebChromeClient()
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) { loading = false }
                            override fun onReceivedError(view: WebView?, request: android.webkit.WebResourceRequest?, error: android.webkit.WebResourceError?) {
                                if (request?.isForMainFrame == true) { loading = false; message = "WebView: ${error?.description}" }
                            }
                            override fun onReceivedHttpError(view: WebView?, request: android.webkit.WebResourceRequest?, response: android.webkit.WebResourceResponse?) {
                                if (request?.isForMainFrame == true && (response?.statusCode ?: 200) >= 400) { loading = false; message = "Serverio klaida HTTP ${response?.statusCode}" }
                            }
                        }
                        webView = this
                        tag = html.hashCode()
                        loadDataWithBaseURL(if (selected == 0) "https://www.openstreetmap.org/" else "https://new.meteo.lt/", html!!, "text/html", "UTF-8", null)
                    }
                },
                update = { view ->
                    webView = view
                    val page = html
                    if (page != null && view.tag != page.hashCode()) {
                        view.tag = page.hashCode()
                        view.settings.javaScriptEnabled = selected == 0
                        view.settings.userAgentString = view.settings.userAgentString + " OraiLTPro/1.0 (Android)"
                        view.loadDataWithBaseURL(if (selected == 0) "https://www.openstreetmap.org/" else "https://new.meteo.lt/", page, "text/html", "UTF-8", null)
                    }
                }
            )
        } else if (!loading) {
            Column(Modifier.weight(1f).fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.Center) {
                Text(message, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { reload++ }) { Text("Bandyti dar kartą") }
            }
        }
        Text(
            if (selected == 0) "Radaro šaltinis: RainViewer · žemėlapis: OpenStreetMap"
            else "Palydovo šaltinis: Meteo.lt / EUMETSAT",
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall
        )
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) { Lifecycle.Event.ON_RESUME -> webView?.onResume(); Lifecycle.Event.ON_PAUSE -> webView?.onPause(); else -> Unit }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer); webView?.stopLoading(); webView?.destroy(); webView = null }
    }
}
