package com.example.kidoquest.story

import android.content.Context
import android.app.Notification
import android.app.NotificationManager
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.AudioAttributes
import android.os.PowerManager
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.BufferedReader
import java.io.Closeable
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.sin

@RunWith(AndroidJUnit4::class)
class StoryPlaybackServiceTest {
    @Test
    fun playbackContinuesWithScreenOffAndPausesForAudioFocus() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val audioServer = FixtureAudioServer()
        val client = StoryPlaybackClient(context)
        val audioManager = context.getSystemService(AudioManager::class.java)
        val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setOnAudioFocusChangeListener {}
            .build()
        val powerManager = context.getSystemService(PowerManager::class.java)
        var screenOff = false
        try {
            withContext(Dispatchers.Main.immediate) { client.connect() }
            withTimeout(CONNECTION_TIMEOUT_MS) { client.snapshot.first { it.connected } }
            withContext(Dispatchers.Main.immediate) {
                client.setStory(
                    url = audioServer.url,
                    mediaId = "pilot:focus-fixture",
                    title = "Focus fixture",
                    sceneLabel = "Scene 1",
                    startPositionMs = 0L,
                )
            }
            withTimeout(CONNECTION_TIMEOUT_MS) { client.snapshot.first { it.durationMs > 0L } }
            withContext(Dispatchers.Main.immediate) { client.playPause() }
            withTimeout(CONNECTION_TIMEOUT_MS) { client.snapshot.first { it.isPlaying } }

            InstrumentationRegistry.getInstrumentation().uiAutomation
                .executeShellCommand("input keyevent KEYCODE_POWER")
                .close()
            withTimeout(CONNECTION_TIMEOUT_MS) {
                while (powerManager.isInteractive) delay(50L)
            }
            screenOff = true
            delay(1_000L)
            withTimeout(CONNECTION_TIMEOUT_MS) {
                // No Compose clock is polling the controller while the screen is off.
                do {
                    val playback = withContext(Dispatchers.Main.immediate) {
                        client.refreshSnapshot()
                        client.snapshot.value
                    }
                    if (playback.isPlaying && playback.positionMs > 0L) break
                    delay(100L)
                } while (true)
            }
            assertTrue(
                "The media-session notification should remain available with the screen off",
                context.getSystemService(NotificationManager::class.java).activeNotifications.any {
                    it.notification.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString() == "Focus fixture"
                },
            )

            InstrumentationRegistry.getInstrumentation().uiAutomation
                .executeShellCommand("input keyevent KEYCODE_POWER")
                .close()
            withTimeout(CONNECTION_TIMEOUT_MS) {
                while (!powerManager.isInteractive) delay(50L)
            }
            screenOff = false
            assertTrue(
                "The competing media client should receive audio focus",
                audioManager.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED,
            )
            withTimeout(CONNECTION_TIMEOUT_MS) {
                client.snapshot.first { !it.isPlaying }
            }
            audioManager.abandonAudioFocusRequest(focusRequest)
            withTimeout(CONNECTION_TIMEOUT_MS) {
                client.snapshot.first { it.isPlaying }
            }
        } finally {
            audioManager.abandonAudioFocusRequest(focusRequest)
            if (screenOff) {
                InstrumentationRegistry.getInstrumentation().uiAutomation
                    .executeShellCommand("input keyevent KEYCODE_POWER")
                    .close()
            }
            withContext(Dispatchers.Main.immediate) { client.release() }
            audioServer.close()
        }
        Unit
    }

    @Test
    fun playbackContinuesWhenUiControllerReconnects() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val audioServer = FixtureAudioServer()
        val firstClient = StoryPlaybackClient(context)
        var secondClient: StoryPlaybackClient? = null
        try {
            withContext(Dispatchers.Main.immediate) { firstClient.connect() }
            withTimeout(CONNECTION_TIMEOUT_MS) {
                firstClient.snapshot.first { it.connected }
            }
            withContext(Dispatchers.Main.immediate) {
                firstClient.setStory(
                    url = audioServer.url,
                    mediaId = "pilot:fixture",
                    title = "Fixture story",
                    sceneLabel = "Scene 1",
                    startPositionMs = 0L,
                )
            }
            withTimeout(CONNECTION_TIMEOUT_MS) {
                firstClient.snapshot.first { it.durationMs > 0L }
            }
            withContext(Dispatchers.Main.immediate) { firstClient.playPause() }
            withTimeout(CONNECTION_TIMEOUT_MS) {
                firstClient.snapshot.first { it.isPlaying }
            }
            val hasMediaNotification = context.getSystemService(NotificationManager::class.java)
                .activeNotifications
                .any {
                    it.notification.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString() == "Fixture story"
                }
            assertTrue("Playback should publish its media-session notification", hasMediaNotification)

            withContext(Dispatchers.Main.immediate) { firstClient.setSpeed(1.25f) }
            withTimeout(CONNECTION_TIMEOUT_MS) {
                firstClient.snapshot.first { it.speed == 1.25f }
            }
            withContext(Dispatchers.Main.immediate) { firstClient.seekTo(1_200L) }
            withTimeout(CONNECTION_TIMEOUT_MS) {
                firstClient.snapshot.first { it.positionMs in 1_000L..2_000L }
            }

            withContext(Dispatchers.Main.immediate) { firstClient.release() }
            secondClient = StoryPlaybackClient(context)
            withContext(Dispatchers.Main.immediate) { secondClient.connect() }
            withTimeout(CONNECTION_TIMEOUT_MS) {
                secondClient.snapshot.first {
                    it.connected && it.mediaId == "pilot:fixture" && it.isPlaying
                }
            }

            withContext(Dispatchers.Main.immediate) { secondClient.playPause() }
            withTimeout(CONNECTION_TIMEOUT_MS) {
                secondClient.snapshot.first { !it.isPlaying }
            }
        } finally {
            withContext(Dispatchers.Main.immediate) {
                secondClient?.release()
                firstClient.release()
            }
            audioServer.close()
        }
        Unit
    }

    private companion object {
        const val CONNECTION_TIMEOUT_MS = 15_000L
    }
}

private class FixtureAudioServer : Closeable {
    private val audio = createWav()
    private val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
    private val executor = Executors.newSingleThreadExecutor()
    @Volatile
    private var closed = false

    val url: String = "http://127.0.0.1:${server.localPort}/fixture.wav"

    init {
        executor.execute {
            while (!closed) {
                try {
                    server.accept().use(::serve)
                } catch (error: SocketException) {
                    if (!closed) throw error
                }
            }
        }
    }

    override fun close() {
        closed = true
        server.close()
        executor.shutdownNow()
    }

    private fun serve(socket: Socket) {
        val reader = BufferedReader(InputStreamReader(socket.getInputStream(), StandardCharsets.ISO_8859_1))
        var rangeStart = 0
        var isRangeRequest = false
        if (reader.readLine() == null) return
        while (true) {
            val line = reader.readLine() ?: break
            if (line.isEmpty()) break
            if (line.startsWith("Range:", ignoreCase = true)) {
                isRangeRequest = true
                rangeStart = line.substringAfter("bytes=").substringBefore('-').toIntOrNull() ?: 0
            }
        }

        if (rangeStart !in audio.indices) return
        val body = audio.copyOfRange(rangeStart, audio.size)
        val responseCode = if (isRangeRequest) "206 Partial Content" else "200 OK"
        val output = socket.getOutputStream()
        output.write("HTTP/1.1 $responseCode\r\n".toByteArray(StandardCharsets.ISO_8859_1))
        output.write("Content-Type: audio/wav\r\n".toByteArray(StandardCharsets.ISO_8859_1))
        output.write("Accept-Ranges: bytes\r\n".toByteArray(StandardCharsets.ISO_8859_1))
        output.write("Content-Length: ${body.size}\r\n".toByteArray(StandardCharsets.ISO_8859_1))
        if (isRangeRequest) {
            output.write(
                "Content-Range: bytes $rangeStart-${audio.lastIndex}/${audio.size}\r\n"
                    .toByteArray(StandardCharsets.ISO_8859_1),
            )
        }
        output.write("Connection: close\r\n\r\n".toByteArray(StandardCharsets.ISO_8859_1))
        output.write(body)
        output.flush()
    }

    private fun createWav(): ByteArray {
        val sampleRate = 16_000
        val dataLength = sampleRate * 2 * AUDIO_SECONDS
        val buffer = ByteBuffer.allocate(44 + dataLength).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put("RIFF".toByteArray(StandardCharsets.US_ASCII))
        buffer.putInt(36 + dataLength)
        buffer.put("WAVEfmt ".toByteArray(StandardCharsets.US_ASCII))
        buffer.putInt(16)
        buffer.putShort(1)
        buffer.putShort(1)
        buffer.putInt(sampleRate)
        buffer.putInt(sampleRate * 2)
        buffer.putShort(2)
        buffer.putShort(16)
        buffer.put("data".toByteArray(StandardCharsets.US_ASCII))
        buffer.putInt(dataLength)
        repeat(sampleRate * AUDIO_SECONDS) { index ->
            val sample = (sin(2.0 * PI * 440.0 * index / sampleRate) * Short.MAX_VALUE * 0.2).toInt()
            buffer.putShort(sample.toShort())
        }
        return buffer.array()
    }

    private companion object {
        // Keep the source alive while the emulator turns the screen off and changes audio focus.
        const val AUDIO_SECONDS = 45
    }
}
