package com.maritime.app.map

import android.content.Context
import com.maritime.app.regions.MapProvider
import java.io.File
import okhttp3.Cache
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import okhttp3.Response
import org.maplibre.android.MapLibre
import org.maplibre.android.module.http.HttpRequestUtil

/** Call on the main thread once the native library has loaded. Calling it again changes nothing. */
fun setUpMapLibre(context: Context) {
    MapLibre.getInstance(context)
    // MapLibre logs the address of every tile, which tells what area the user looks at.
    HttpRequestUtil.setLogEnabled(false)
    HttpRequestUtil.setOkHttpClient(MapHttp.client(context))
}

/** MapLibre has one client for the map and for downloads, so the provider's download limit applies to both. */
object MapHttp {
    /** Called on a network thread for every tile that arrives, with its size in bytes. */
    @Volatile
    var onTile: ((MapTile, Long) -> Unit)? = null

    private var client: OkHttpClient? = null

    @Synchronized
    fun client(context: Context): OkHttpClient = client ?: build(File(context.cacheDir, "map-http")).also { client = it }

    internal fun build(cacheFolder: File): OkHttpClient = OkHttpClient.Builder()
        .dispatcher(Dispatcher().apply { maxRequestsPerHost = MapProvider.MAX_PARALLEL_REQUESTS })
        // MapLibre stores a download 64 tiles at a time and drops the unstored ones on a pause. From here they come back without the network.
        .cache(Cache(cacheFolder, CACHE_BYTES))
        .addInterceptor { chain -> chain.proceed(chain.request()).also(::report) }
        .build()

    private fun report(response: Response) {
        if (!response.isSuccessful) return
        val (zoom, x, y) = response.request.url.pathSegments.takeLast(3).map { it.substringBefore('.').toIntOrNull() ?: return }
            .also { if (it.size < 3) return }
        // OkHttp hides the length of a body it unpacks, but the raw answer still has it.
        val raw = response.networkResponse ?: response.cacheResponse ?: response
        onTile?.invoke(MapTile(zoom, x, y), raw.header("Content-Length")?.toLongOrNull() ?: 0L)
    }

    private const val CACHE_BYTES = 20_000_000L
}
