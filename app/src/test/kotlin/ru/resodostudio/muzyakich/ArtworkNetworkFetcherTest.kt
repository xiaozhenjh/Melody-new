package ru.resodostudio.muzyakich

import android.app.Application
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.Executors

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ArtworkNetworkFetcherTest {

    // 1x1 transparent PNG
    private val tinyPngBytes: ByteArray = Base64.decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==",
        Base64.DEFAULT,
    )

    @Test
    fun singletonImageLoader_fetchesHttpArtwork() = runBlocking {
        val server = ServerSocket(0, 1, InetAddress.getLoopbackAddress())
        val executor = Executors.newSingleThreadExecutor()
        try {
            executor.submit {
                runCatching {
                    server.accept().use { socket ->
                        val input = socket.getInputStream().bufferedReader()
                        while (true) {
                            val line = input.readLine() ?: break
                            if (line.isEmpty()) break
                        }
                        val out = socket.getOutputStream()
                        val header = (
                            "HTTP/1.1 200 OK\r\n" +
                                "Content-Type: image/png\r\n" +
                                "Content-Length: ${tinyPngBytes.size}\r\n" +
                                "Connection: close\r\n\r\n"
                            ).toByteArray(Charsets.US_ASCII)
                        out.write(header)
                        out.write(tinyPngBytes)
                        out.flush()
                    }
                }
            }

            val app = ApplicationProvider.getApplicationContext<Application>()
            val imageLoader = SingletonImageLoader.get(app)
            val request = ImageRequest.Builder(app)
                .data("http://127.0.0.1:${server.localPort}/cover.png")
                .build()
            val result = imageLoader.execute(request)
            assertTrue("Expected SuccessResult but got $result", result is SuccessResult)
        } finally {
            server.close()
            executor.shutdownNow()
        }
    }
}
