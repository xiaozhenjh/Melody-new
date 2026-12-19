package ru.resodostudio.muzyakich.core.plugin

import android.annotation.SuppressLint
import android.content.Context
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.internal.http.HttpMethod
import org.json.JSONObject
import ru.resodostudio.muzyakich.core.common.Dispatcher
import ru.resodostudio.muzyakich.core.common.MuzDispatchers.IO
import ru.resodostudio.muzyakich.core.common.MuzDispatchers.Main
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class JsPluginEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient,
    @Dispatcher(IO) private val ioDispatcher: CoroutineDispatcher,
    @Dispatcher(Main) private val mainDispatcher: CoroutineDispatcher,
) {
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val initMutex = Mutex()
    private var webView: WebView? = null
    private var pageReadyDeferred: CompletableDeferred<Unit>? = null

    private val callSeq = AtomicLong(1L)
    private val pendingInvokes = ConcurrentHashMap<String, CompletableDeferred<String>>()

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun ensureWebView(): WebView {
        webView?.let { wv ->
            pageReadyDeferred?.await()
            return wv
        }
        return initMutex.withLock {
            webView?.let { wv ->
                pageReadyDeferred?.await()
                return@withLock wv
            }
            val ready = CompletableDeferred<Unit>()
            pageReadyDeferred = ready
            var created: WebView? = null
            try {
                created = withContext(mainDispatcher) {
                    WebView(context).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = true
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        addJavascriptInterface(NativeBridge(), "NativeBridge")
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                ready.complete(Unit)
                            }
                        }
                        loadUrl("file:///android_asset/plugin_runtime.html")
                    }
                }
                withTimeout(15_000L) {
                    ready.await()
                }
                webView = created
                created
            } catch (t: Throwable) {
                pageReadyDeferred = null
                webView = null
                created?.let { wv ->
                    runCatching {
                        withContext(mainDispatcher) { wv.destroy() }
                    }
                }
                throw t
            }
        }
    }

    private suspend fun evaluateJs(script: String): String {
        val wv = ensureWebView()
        val deferred = CompletableDeferred<String>()
        withContext(mainDispatcher) {
            wv.evaluateJavascript(script) { value ->
                deferred.complete(value ?: "null")
            }
        }
        return deferred.await()
    }

    private fun decodeJsStringResult(rawEvalResult: String): String {
        if (rawEvalResult == "null" || rawEvalResult == "undefined") return ""
        return runCatching {
            val elem = PluginJsonMapper.json.parseToJsonElement(rawEvalResult)
            (elem as? JsonPrimitive)?.content ?: rawEvalResult
        }.getOrDefault(rawEvalResult)
    }

    suspend fun loadPlugin(
        pluginKey: String,
        jsCode: String,
        userVariableValues: Map<String, String> = emptyMap(),
        lang: String = Locale.getDefault().language.ifBlank { "zh" },
    ): String {
        val configJson = buildJsonObject {
            put("appVersion", "1.3.0")
            put("lang", lang)
            put("userVariableValues", buildJsonObject {
                userVariableValues.forEach { (k, v) -> put(k, v) }
            })
        }.toString()

        val script = """
            (function() {
                try {
                    return JSON.stringify({ ok: true, data: window.__loadPlugin(${JSONObject.quote(pluginKey)}, ${JSONObject.quote(jsCode)}, ${JSONObject.quote(configJson)}) });
                } catch (e) {
                    return JSON.stringify({ ok: false, error: String(e && (e.message || e)) });
                }
            })();
        """.trimIndent()

        val raw = evaluateJs(script)
        val decoded = decodeJsStringResult(raw)
        val respObj = PluginJsonMapper.json.parseToJsonElement(decoded).jsonObject
        val ok = (respObj["ok"] as? JsonPrimitive)?.content == "true"
        if (!ok) {
            val error = (respObj["error"] as? JsonPrimitive)?.content ?: "Failed to load plugin"
            throw IllegalArgumentException(error)
        }
        return (respObj["data"] as? JsonPrimitive)?.content
            ?: throw IllegalStateException("Empty plugin metadata")
    }

    suspend fun updateUserVariables(pluginKey: String, values: Map<String, String>) {
        val varsJson = buildJsonObject {
            values.forEach { (k, v) -> put(k, v) }
        }.toString()
        evaluateJs("window.__updateUserVariables(${JSONObject.quote(pluginKey)}, ${JSONObject.quote(varsJson)});")
    }

    suspend fun unloadPlugin(pluginKey: String) {
        if (webView == null) return
        evaluateJs("window.__unloadPlugin(${JSONObject.quote(pluginKey)});")
    }

    suspend fun invoke(
        pluginKey: String,
        method: String,
        args: List<JsonElement>,
        timeoutMs: Long = 20_000L,
    ): String {
        val callId = "call_${callSeq.getAndIncrement()}"
        val deferred = CompletableDeferred<String>()
        pendingInvokes[callId] = deferred
        val argsJson = JsonArray(args).toString()
        val script = "window.__invokePlugin(${JSONObject.quote(callId)}, ${JSONObject.quote(pluginKey)}, ${JSONObject.quote(method)}, ${JSONObject.quote(argsJson)});"

        return try {
            evaluateJs(script)
            withTimeout(timeoutMs) {
                deferred.await()
            }
        } finally {
            pendingInvokes.remove(callId)
        }
    }

    inner class NativeBridge {

        @JavascriptInterface
        fun onInvokeResult(callId: String, success: Boolean, resultJson: String?, errorMessage: String?) {
            val deferred = pendingInvokes.remove(callId) ?: return
            if (success) {
                deferred.complete(resultJson ?: "null")
            } else {
                deferred.completeExceptionally(
                    RuntimeException(errorMessage ?: "Plugin execution failed")
                )
            }
        }

        @JavascriptInterface
        fun httpRequest(
            callId: String,
            method: String,
            url: String,
            headersJson: String?,
            bodyText: String?,
            isBase64Body: Boolean,
            responseType: String?,
            timeoutMs: Long,
        ) {
            scope.launch {
                try {
                    val parsedHeaders = runCatching {
                        Json.parseToJsonElement(headersJson ?: "{}").jsonObject
                    }.getOrNull() ?: JsonObject(emptyMap())

                    val normalizedUrl = url.trim().let {
                        if (it.startsWith("//")) "https:$it" else it
                    }
                    val builder = Request.Builder().url(normalizedUrl)
                    var contentTypeHeader: String? = null
                    for ((k, v) in parsedHeaders) {
                        val value = (v as? JsonPrimitive)?.content?.trim() ?: continue
                        if (k.equals("Content-Type", ignoreCase = true)) {
                            contentTypeHeader = value
                        }
                        runCatching { builder.header(k.trim(), value) }
                    }

                    val upperMethod = method.uppercase()
                    val requestBody = when {
                        bodyText != null -> {
                            val bytes = if (isBase64Body) {
                                Base64.decode(bodyText, Base64.DEFAULT)
                            } else {
                                bodyText.toByteArray(Charsets.UTF_8)
                            }
                            val mediaType = (contentTypeHeader ?: "application/json; charset=utf-8").toMediaTypeOrNull()
                            bytes.toRequestBody(mediaType)
                        }
                        HttpMethod.requiresRequestBody(upperMethod) -> ByteArray(0).toRequestBody(null)
                        else -> null
                    }
                    builder.method(upperMethod, requestBody)

                    val effectiveTimeout = if (timeoutMs > 0) timeoutMs else 8_000L
                    val callClient = okHttpClient.newBuilder()
                        .connectTimeout(effectiveTimeout, TimeUnit.MILLISECONDS)
                        .readTimeout(effectiveTimeout, TimeUnit.MILLISECONDS)
                        .writeTimeout(effectiveTimeout, TimeUnit.MILLISECONDS)
                        .callTimeout(effectiveTimeout, TimeUnit.MILLISECONDS)
                        .build()

                    callClient.newCall(builder.build()).execute().use { response ->
                        val respHeadersMap = buildJsonObject {
                            for (name in response.headers.names()) {
                                put(name.lowercase(), response.headers(name).joinToString(", "))
                            }
                        }
                        val sendAsBase64 = responseType.equals("arraybuffer", ignoreCase = true)
                        val payloadBody = if (sendAsBase64) {
                            val rawBytes = response.body?.bytes() ?: ByteArray(0)
                            Base64.encodeToString(rawBytes, Base64.NO_WRAP)
                        } else {
                            response.body?.string().orEmpty()
                        }
                        dispatchHttpCallback(
                            callId = callId,
                            success = true,
                            status = response.code,
                            statusText = response.message,
                            headersJson = respHeadersMap.toString(),
                            bodyText = payloadBody,
                            isBase64 = sendAsBase64,
                        )
                    }
                } catch (t: Throwable) {
                    val isTimeout = t is java.net.SocketTimeoutException || t is java.io.InterruptedIOException
                    dispatchHttpCallback(
                        callId = callId,
                        success = false,
                        status = if (isTimeout) 408 else 0,
                        statusText = t.message ?: "Network error",
                        headersJson = "{}",
                        bodyText = t.message ?: "Network error",
                        isBase64 = false,
                    )
                }
            }
        }

        private fun dispatchHttpCallback(
            callId: String,
            success: Boolean,
            status: Int,
            statusText: String,
            headersJson: String,
            bodyText: String,
            isBase64: Boolean,
        ) {
            val js = "window.__onHttpResponse(${JSONObject.quote(callId)}, $success, $status, ${JSONObject.quote(statusText)}, ${JSONObject.quote(headersJson)}, ${JSONObject.quote(bodyText)}, $isBase64);"
            scope.launch(mainDispatcher) {
                runCatching { webView?.evaluateJavascript(js, null) }
            }
        }

        @JavascriptInterface
        fun digestHex(alg: String, dataB64: String): String {
            return runCatching {
                val bytes = Base64.decode(dataB64, Base64.DEFAULT)
                val md = MessageDigest.getInstance(alg)
                md.digest(bytes).joinToString("") { "%02x".format(it) }
            }.getOrDefault("")
        }

        @JavascriptInterface
        fun hmacHex(alg: String, keyB64: String, dataB64: String): String {
            return runCatching {
                val keyBytes = Base64.decode(keyB64, Base64.DEFAULT)
                val dataBytes = Base64.decode(dataB64, Base64.DEFAULT)
                val mac = Mac.getInstance(alg)
                mac.init(SecretKeySpec(keyBytes, alg))
                mac.doFinal(dataBytes).joinToString("") { "%02x".format(it) }
            }.getOrDefault("")
        }

        @JavascriptInterface
        fun pbkdf2B64(
            passwordB64: String,
            saltB64: String,
            iterations: Int,
            keySizeBytes: Int,
            alg: String,
        ): String {
            return runCatching {
                val passChars = String(Base64.decode(passwordB64, Base64.DEFAULT), Charsets.UTF_8).toCharArray()
                val saltBytes = Base64.decode(saltB64, Base64.DEFAULT)
                val factory = SecretKeyFactory.getInstance(alg)
                val spec = PBEKeySpec(passChars, saltBytes, iterations.coerceAtLeast(1), keySizeBytes * 8)
                val secret = factory.generateSecret(spec).encoded
                Base64.encodeToString(secret, Base64.NO_WRAP)
            }.getOrDefault("")
        }

        @JavascriptInterface
        fun cipherB64(
            alg: String,
            mode: String,
            padding: String,
            keyB64: String,
            ivB64: String,
            dataB64: String,
            encrypt: Boolean,
        ): String {
            return runCatching {
                val keyBytes = Base64.decode(keyB64, Base64.DEFAULT)
                val rawData = Base64.decode(dataB64, Base64.DEFAULT)
                val isStream = alg.equals("RC4", ignoreCase = true)
                val isZeroPadding = padding.equals("ZeroPadding", ignoreCase = true)

                val transformation = if (isStream) {
                    "RC4"
                } else {
                    val jPad = when {
                        padding.equals("NoPadding", ignoreCase = true) || isZeroPadding -> "NoPadding"
                        padding.equals("ISO10126", ignoreCase = true) -> "ISO10126Padding"
                        else -> "PKCS5Padding"
                    }
                    "$alg/$mode/$jPad"
                }

                val cipher = Cipher.getInstance(transformation)
                val keySpec = SecretKeySpec(keyBytes, alg)
                val opMode = if (encrypt) Cipher.ENCRYPT_MODE else Cipher.DECRYPT_MODE
                if (!isStream && !mode.equals("ECB", ignoreCase = true) && ivB64.isNotEmpty()) {
                    val ivBytes = Base64.decode(ivB64, Base64.DEFAULT)
                    cipher.init(opMode, keySpec, IvParameterSpec(ivBytes))
                } else {
                    cipher.init(opMode, keySpec)
                }

                val inputData = if (encrypt && isZeroPadding && !isStream) {
                    val blockSize = cipher.blockSize.coerceAtLeast(8)
                    val rem = rawData.size % blockSize
                    if (rem == 0) rawData else rawData + ByteArray(blockSize - rem)
                } else {
                    rawData
                }

                var out = cipher.doFinal(inputData)
                if (!encrypt && isZeroPadding && !isStream) {
                    var end = out.size
                    while (end > 0 && out[end - 1] == 0.toByte()) end--
                    out = out.copyOf(end)
                }
                Base64.encodeToString(out, Base64.NO_WRAP)
            }.getOrDefault("")
        }
    }
}
