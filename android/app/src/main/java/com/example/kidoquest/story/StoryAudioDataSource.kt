package com.example.kidoquest.story

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.HttpUtil
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/** Streams one backend scene, without ever forwarding its credentials through a redirect. */
@UnstableApi
internal class StoryAudioDataSource(
    private val apiBaseUrl: String,
    private val accessToken: () -> String?,
    private val refresh: (String) -> String?,
) : BaseDataSource(true) {
    private var connection: HttpURLConnection? = null
    private var stream: InputStream? = null
    private var opened = false
    private var remaining = C.LENGTH_UNSET.toLong()
    private var requestUrl: String? = null

    override fun open(dataSpec: DataSpec): Long {
        val url = dataSpec.uri.toString()
        val authenticated = apiBaseUrl.isNotBlank() && url.startsWith("$apiBaseUrl/api/v1/")
        if ((dataSpec.uri.scheme != "http" && dataSpec.uri.scheme != "https") ||
            dataSpec.httpMethod != DataSpec.HTTP_METHOD_GET
        ) {
            throw IOException("Invalid scene audio request")
        }
        transferInitializing(dataSpec)
        try {
            val token = if (authenticated) {
                accessToken() ?: throw IOException("No session for scene audio")
            } else {
                null
            }
            requestUrl = url
            var response = connect(dataSpec, url, token)
            if (authenticated && response.responseCode == HttpURLConnection.HTTP_UNAUTHORIZED) {
                response.disconnect()
                connection = null
                response = connect(
                    dataSpec,
                    url,
                    refresh(checkNotNull(token)) ?: throw IOException("Scene audio session expired"),
                )
            }
            val code = response.responseCode
            if (code != HttpURLConnection.HTTP_OK && code != HttpURLConnection.HTTP_PARTIAL) {
                throw HttpDataSource.InvalidResponseCodeException(
                    code, response.responseMessage, null, response.headerFields, dataSpec, byteArrayOf(),
                )
            }
            if (dataSpec.position > 0 && code != HttpURLConnection.HTTP_PARTIAL) {
                throw IOException("Backend did not honor the audio byte range")
            }
            val contentLength = HttpUtil.getContentLength(
                response.getHeaderField("Content-Length"), response.getHeaderField("Content-Range"),
            )
            remaining = if (dataSpec.length != C.LENGTH_UNSET.toLong()) dataSpec.length else contentLength
            stream = response.inputStream
            opened = true
            transferStarted(dataSpec)
            return remaining
        } catch (error: IOException) {
            close()
            throw error
        }
    }

    private fun connect(spec: DataSpec, url: String, token: String?): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).also { http ->
            connection = http
            http.instanceFollowRedirects = false
            http.connectTimeout = 5000
            http.readTimeout = 8000
            token?.let { http.setRequestProperty("Authorization", "Bearer $it") }
            http.setRequestProperty("Accept-Encoding", "identity")
            HttpUtil.buildRangeRequestHeader(spec.position, spec.length)?.let { http.setRequestProperty("Range", it) }
        }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (remaining == 0L) return C.RESULT_END_OF_INPUT
        val count = if (remaining == C.LENGTH_UNSET.toLong()) length else minOf(remaining, length.toLong()).toInt()
        val read = checkNotNull(stream).read(buffer, offset, count)
        if (read == -1) return C.RESULT_END_OF_INPUT
        if (remaining != C.LENGTH_UNSET.toLong()) remaining -= read
        bytesTransferred(read)
        return read
    }

    override fun getUri(): Uri? = connection?.let { Uri.parse(requestUrl.orEmpty()) }

    override fun getResponseHeaders(): Map<String, List<String>> =
        connection?.headerFields?.filterKeys { it != null }.orEmpty()

    override fun close() {
        try {
            stream?.close()
        } finally {
            stream = null
            connection?.disconnect()
            connection = null
            requestUrl = null
            if (opened) {
                opened = false
                transferEnded()
            }
        }
    }
}
