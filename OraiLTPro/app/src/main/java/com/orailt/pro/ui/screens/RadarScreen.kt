package com.orailt.pro.ui.screens

import android.graphics.Color
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private val radarHttp = OkHttpClient.Builder().callTimeout(12, TimeUnit.SECONDS).build()

@Composable
fun RadarScreen() {
    var html by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf("Gaunami radaro duomenys…") }
    var retry by remember { mutableIntStateOf(0) }

    LaunchedEffect(retry) {
        message = "Gaunami radaro duomenys…"
        html = null
        val result = withContext(Dispatchers.IO) { fetchLatestRadarTiles() }
        val tile = result.first
        if (tile == null) {
            message = "RADARO UŽKLAUSA: ${result.second ?: "nežinoma klaida"}"
        } else {
            html = radarHtml.replace("__RADAR_TILE_URL__", tile)
            message = "Kraunamas žemėlapis…"
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Kritulių radaras", style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = { retry++ }) { Text("Atnaujinti") }
        }

        if (html == null) {
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                verticalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator()
                Spacer(Modifier.height(16.dp))
                Text(message)
            }
        } else {
            Text(
                message,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2
            )
            AndroidView(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                factory = { context ->
                    val page = html.orEmpty()
                    WebView(context).apply {
                        setBackgroundColor(Color.rgb(220, 229, 235))
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.loadsImagesAutomatically = true
                        settings.blockNetworkImage = false
                        settings.allowContentAccess = true
                        settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        settings.userAgentString = settings.userAgentString + " OraiLTPro/1.5"
                        webChromeClient = object : WebChromeClient() {
                            override fun onConsoleMessage(consoleMessage: android.webkit.ConsoleMessage): Boolean {
                                post {
                                    message = "ŽEMĖLAPIO JS: ${consoleMessage.message().take(140)}"
                                }
                                return true
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                post { message = "Žemėlapio puslapis įkeltas; tikrinamos plytelės…" }
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: android.webkit.WebResourceError?
                            ) {
                                if (request?.isForMainFrame == true) {
                                    post {
                                        message = "WEBVIEW ${error?.errorCode}: ${error?.description}"
                                    }
                                }
                            }

                            override fun onReceivedHttpError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                errorResponse: android.webkit.WebResourceResponse?
                            ) {
                                val status = errorResponse?.statusCode ?: return
                                if (status >= 400) {
                                    val host = request?.url?.host ?: "serveris"
                                    post { message = "HTTP $status · $host" }
                                }
                            }
                        }
                        tag = page.hashCode()
                        loadDataWithBaseURL(
                            "https://www.openstreetmap.org/",
                            page,
                            "text/html",
                            "UTF-8",
                            null
                        )
                    }
                },
                update = { view ->
                    val page = html
                    if (page != null && view.tag != page.hashCode()) {
                        view.tag = page.hashCode()
                        view.loadDataWithBaseURL(
                            "https://www.openstreetmap.org/",
                            page,
                            "text/html",
                            "UTF-8",
                            null
                        )
                    }
                }
            )
        }
    }
}

private fun fetchLatestRadarTiles(): Pair<String?, String?> {
    return try {
        val req = Request.Builder()
            .url("https://api.rainviewer.com/public/weather-maps.json")
            .header("User-Agent", "OraiLTPro/1.5")
            .build()
        radarHttp.newCall(req).execute().use { response ->
            if (!response.isSuccessful) return null to "RainViewer HTTP ${response.code}"
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) return null to "RainViewer grąžino tuščią atsakymą"
            val json = JSONObject(body)
            val host = json.optString("host").trimEnd('/')
            val frames = json.optJSONObject("radar")?.optJSONArray("past")
                ?: return null to "Atsakyme nėra radar.past"
            if (host.isBlank()) return null to "Atsakyme nėra serverio adreso"
            if (frames.length() == 0) return null to "RainViewer nepateikė radaro kadrų"
            val path = frames.optJSONObject(frames.length() - 1)
                ?.optString("path")?.trimEnd('/')
                ?: return null to "Naujausiame kadre nėra kelio"
            if (!path.startsWith("/v2/radar/")) return null to "Netikėtas radaro kelias: $path"
            "$host$path/256/{z}/{x}/{y}/2/1_1.png" to null
        }
    } catch (e: Exception) {
        null to "${e.javaClass.simpleName}: ${e.message ?: "be papildomos informacijos"}"
    }
}

private val radarHtml = """<!doctype html>
<html><head>
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no">
<style>
html,body,#map{height:100%;width:100%;margin:0;padding:0;overflow:hidden;background:#dce5eb}
#map{position:relative;touch-action:none}.layer{position:absolute;inset:0;overflow:hidden}
.tile{position:absolute;width:256px;height:256px;max-width:none;user-select:none;-webkit-user-drag:none}
#radar .tile{opacity:.78}
#controls{position:absolute;z-index:10;right:12px;top:12px;display:flex;flex-direction:column;gap:7px}
button{width:42px;height:42px;border:0;border-radius:9px;background:white;color:#18212b;font-size:24px;box-shadow:0 2px 8px #0004}
#status{position:absolute;z-index:11;left:10px;right:10px;bottom:12px;background:#fffffff2;color:#18212b;padding:9px 12px;border-radius:10px;font:13px Arial,sans-serif;box-shadow:0 2px 8px #0003}
</style></head><body>
<div id="map"><div class="layer" id="base"></div><div class="layer" id="radar"></div>
<div id="controls"><button id="plus">+</button><button id="minus">−</button><button id="home">⌂</button></div>
<div id="status">Kraunamas žemėlapis…</div></div>
<script>
(function(){
var lat=55.25,lon=24.0,z=6,baseOk=0,baseFail=0,radarOk=0,radarFail=0;
var map=document.getElementById('map'),base=document.getElementById('base'),radar=document.getElementById('radar'),status=document.getElementById('status');
var radarUrl='__RADAR_TILE_URL__';
function say(t){status.textContent=t;} function clamp(v,a,b){return Math.max(a,Math.min(b,v));}
function project(a,o,k){var n=Math.pow(2,k),r=a*Math.PI/180;return{x:(o+180)/360*n*256,y:(1-Math.log(Math.tan(r)+1/Math.cos(r))/Math.PI)/2*n*256};}
function unproject(x,y,k){var n=Math.pow(2,k),q=Math.PI-2*Math.PI*y/256/n;return{lat:180/Math.PI*Math.atan(Math.sinh(q)),lon:x/256/n*360-180};}
function layer(el,template,type){
el.innerHTML='';var s=map.getBoundingClientRect(),c=project(lat,lon,z),l=c.x-s.width/2,t=c.y-s.height/2,n=Math.pow(2,z);
var x0=Math.floor(l/256),x1=Math.floor((l+s.width)/256),y0=Math.max(0,Math.floor(t/256)),y1=Math.min(n-1,Math.floor((t+s.height)/256));
for(var y=y0;y<=y1;y++)for(var x=x0;x<=x1;x++){var xx=((x%n)+n)%n,u=template.replace('{z}',z).replace('{x}',xx).replace('{y}',y),im=document.createElement('img');
im.className='tile';im.alt='';im.style.left=(x*256-l)+'px';im.style.top=(y*256-t)+'px';
im.onload=function(){if(type==='base'){baseOk++;if(baseOk===1)say('Žemėlapis įkeltas. Kraunamas kritulių radaras…');}else{radarOk++;say('Žemėlapis ir kritulių radaras veikia.');}};
im.onerror=function(){if(type==='base'){baseFail++;if(baseOk===0)say('Žemėlapio plytelės nepasiekiamos (OSM).');}else{radarFail++;if(radarOk===0)say('Žemėlapis veikia, bet RainViewer radaro plytelės nepasiekiamos.');}};
im.src=u;el.appendChild(im);}
}
function render(){layer(base,'https://tile.openstreetmap.org/{z}/{x}/{y}.png','base');layer(radar,radarUrl,'radar');}
function setZoom(v){z=clamp(v,4,7);render();}
document.getElementById('plus').onclick=function(){setZoom(z+1);};
document.getElementById('minus').onclick=function(){setZoom(z-1);};
document.getElementById('home').onclick=function(){lat=55.25;lon=24;z=6;render();};
var drag=null;
map.addEventListener('pointerdown',function(e){if(e.target.tagName==='BUTTON')return;drag={x:e.clientX,y:e.clientY,p:project(lat,lon,z)};map.setPointerCapture(e.pointerId);});
map.addEventListener('pointerup',function(e){if(!drag)return;var q=unproject(drag.p.x-(e.clientX-drag.x),drag.p.y-(e.clientY-drag.y),z);lat=clamp(q.lat,-80,80);lon=q.lon;drag=null;render();});
map.addEventListener('wheel',function(e){e.preventDefault();setZoom(z+(e.deltaY<0?1:-1));},{passive:false});
window.addEventListener('resize',render);say('Kraunamos žemėlapio plytelės…');render();
setTimeout(function(){if(baseOk===0&&baseFail===0)say('Laukiama žemėlapio serverio atsakymo…');else if(baseOk>0&&radarOk===0&&radarFail===0)say('Žemėlapis įkeltas. Laukiama radaro duomenų…');},7000);
})();
</script></body></html>""".trimIndent()
