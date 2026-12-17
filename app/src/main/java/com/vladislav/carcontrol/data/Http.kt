package com.vladislav.carcontrol.data

import android.os.Build
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

data class HttpRequest(
    val url: String,
    val method: String = "GET",
    val headers: Map<String, String> = emptyMap(),
    val body: String? = null,
    val timeoutMs: Int = 20_000,
)

data class HttpResponse(val code: Int, val body: String, val setCookies: List<String> = emptyList())

/** Транспорт выделен, чтобы логику входа проверять в тестах без единого запроса к StarLine. */
fun interface Http {
    fun execute(req: HttpRequest): HttpResponse
}

/** Настоящий HTTP на HttpURLConnection (без лишних зависимостей). Куки не храним — slnet подставляем сами. */
class UrlConnectionHttp : Http {
    override fun execute(req: HttpRequest): HttpResponse {
        // Предохранитель: под Robolectric (тесты, рендеры) в сеть не ходим никогда
        if (isTestEnvironment) throw StarlineException.Offline()
        var c: HttpURLConnection? = null
        try {
            c = (URL(req.url).openConnection() as HttpURLConnection).apply {
                requestMethod = req.method
                connectTimeout = 15_000
                readTimeout = req.timeoutMs
                instanceFollowRedirects = false
                useCaches = false
                req.headers.forEach { (k, v) -> setRequestProperty(k, v) }
                if (req.body != null) doOutput = true
            }
            req.body?.let { b -> c.outputStream.use { it.write(b.toByteArray(Charsets.UTF_8)) } }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val bytes = stream?.use { it.readBytes() } ?: ByteArray(0)
            // спецификация обещает ISO-8859-1, на деле UTF-8 — берём UTF-8, если он корректен
            val text = bytes.toString(Charsets.UTF_8).let { if ('�' in it) bytes.toString(Charsets.ISO_8859_1) else it }
            val cookies = c.headerFields.entries.filter { it.key.equals("Set-Cookie", ignoreCase = true) }.flatMap { it.value }
            return HttpResponse(code, text, cookies)
        } catch (e: UnknownHostException) {
            throw StarlineException.Offline()
        } catch (e: SocketTimeoutException) {
            throw StarlineException.Server("StarLine не ответил вовремя. Повторите через минуту")
        } catch (e: IOException) {
            throw StarlineException.Offline()
        } finally {
            runCatching { c?.disconnect() }
        }
    }

    companion object {
        val isTestEnvironment: Boolean get() = Build.FINGERPRINT == "robolectric"
    }
}
