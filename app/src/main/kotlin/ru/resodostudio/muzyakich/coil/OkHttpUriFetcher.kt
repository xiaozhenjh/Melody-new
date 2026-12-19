package ru.resodostudio.muzyakich.coil

import coil3.ImageLoader
import coil3.Uri
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okio.Buffer
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal class OkHttpUriFetcher(
    private val url: String,
    private val options: Options,
    private val callFactory: () -> Call.Factory,
) : Fetcher {

    override suspend fun fetch(): FetchResult {
        val request = Request.Builder()
            .url(url)
            .get()
            .build()

        val response = executeAsync(callFactory().newCall(request))
        if (!response.isSuccessful) {
            response.close()
            throw IOException("HTTP ${response.code}: ${response.message}")
        }

        val body = response.body ?: run {
            response.close()
            throw IOException("Empty image response for $url")
        }

        val bytes = try {
            body.use { it.bytes() }
        } finally {
            response.close()
        }

        val buffer = Buffer().write(bytes)
        val mimeType = response.header("Content-Type")
            ?.substringBefore(';')
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

        val dataSource = if (response.cacheResponse != null && response.networkResponse == null) {
            DataSource.DISK
        } else {
            DataSource.NETWORK
        }

        return SourceFetchResult(
            source = ImageSource(
                source = buffer,
                fileSystem = options.fileSystem,
            ),
            mimeType = mimeType,
            dataSource = dataSource,
        )
    }

    private suspend fun executeAsync(call: Call): Response =
        suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation {
                runCatching { call.cancel() }
            }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) {
                        continuation.resumeWithException(e)
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    if (continuation.isActive) {
                        continuation.resume(response)
                    } else {
                        response.close()
                    }
                }
            })
        }

    class Factory(
        private val callFactory: () -> Call.Factory,
    ) : Fetcher.Factory<Uri> {
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
            val scheme = data.scheme?.lowercase()
            if (scheme != "http" && scheme != "https") return null
            val url = data.toString()
            if (url.isBlank()) return null
            return OkHttpUriFetcher(
                url = url,
                options = options,
                callFactory = callFactory,
            )
        }
    }
}
