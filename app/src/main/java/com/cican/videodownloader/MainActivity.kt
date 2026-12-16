package com.cican.videodownloader

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ffmpegkit_maintained.ytdlp.DownloadProgressCallback
import dev.ffmpegkit_maintained.ytdlp.YtDlp
import dev.ffmpegkit_maintained.ytdlp.YtDlpRequest
import java.io.File
import java.util.concurrent.CancellationException
import java.util.concurrent.Future

class MainActivity : ComponentActivity() {
    private var sharedText by mutableStateOf("")
    private var activeDownload: Future<*>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sharedText = incomingText(intent)
        setContent {
            MaterialTheme {
                DownloaderScreen(
                    initialUrl = sharedText,
                    onPaste = { readClipboard() },
                    onShareTextConsumed = { sharedText = "" },
                    onDownload = { url, quality, progress, finished, failed ->
                        startDownload(url, quality, progress, finished, failed)
                    },
                    onCancel = { activeDownload?.cancel(true) }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        sharedText = incomingText(intent)
    }

    private fun incomingText(intent: Intent?): String {
        if (intent == null) return ""
        return when (intent.action) {
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            Intent.ACTION_VIEW -> intent.dataString.orEmpty()
            else -> ""
        }
    }

    private fun readClipboard(): String {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        return clipboard.primaryClip
            ?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)
            ?.coerceToText(this)
            ?.toString()
            .orEmpty()
    }

    private fun startDownload(
        url: String,
        quality: String,
        onProgress: (Float, Long) -> Unit,
        onFinished: (String) -> Unit,
        onFailed: (String) -> Unit
    ) {
        if (activeDownload?.isDone == false) {
            onFailed("A download is already running.")
            return
        }

        Thread {
            try {
                YtDlp.init(applicationContext)
                val outputDir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                    ?: throw IllegalStateException("App download storage is unavailable.")
                if (!outputDir.exists()) outputDir.mkdirs()
                val before = outputDir.listFiles()?.map { it.absolutePath }?.toSet().orEmpty()
                val format = when (quality) {
                    "360p" -> "best[height<=360]/best"
                    "720p" -> "best[height<=720]/best"
                    else -> "best"
                }
                val request = YtDlpRequest(url)
                    .setOutputTemplate(File(outputDir, "%(title).160B [%(id)s].%(ext)s").absolutePath)
                    .addOption("-f", format)
                    .addOption("--no-playlist")
                    .addOption("--no-warnings")

                val future = YtDlp.executeAsync(request, DownloadProgressCallback { percent, eta, _ ->
                    runOnUiThread { onProgress(percent, eta) }
                })
                activeDownload = future
                val response = future.get()
                if (!response.isSuccess) {
                    throw IllegalStateException("yt-dlp returned exit code ${response.exitCode}. This site may block the free downloader or the link may be unavailable.")
                }
                val created = outputDir.listFiles()
                    ?.filter { it.isFile && !before.contains(it.absolutePath) }
                    ?.maxByOrNull { it.lastModified() }
                    ?: throw IllegalStateException("Download finished, but the output file could not be located.")
                val savedUri = copyToPublicDownloads(created)
                runOnUiThread { onFinished("Saved to Downloads/CICAN: ${created.name}") }
            } catch (e: CancellationException) {
                runOnUiThread { onFailed("Download cancelled.") }
            } catch (e: Exception) {
                val detail = e.cause?.message ?: e.message ?: "Unknown download error."
                runOnUiThread { onFailed(detail.take(220)) }
            }
        }.start()
    }

    private fun copyToPublicDownloads(source: File): Uri {
        val resolver = contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, source.name)
            put(MediaStore.Downloads.MIME_TYPE, "video/*")
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/CICAN")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("Android could not create the Downloads file.")
        try {
            resolver.openOutputStream(uri)?.use { output ->
                source.inputStream().use { input -> input.copyTo(output) }
            } ?: throw IllegalStateException("Could not write the downloaded video.")
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            return uri
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
    }
}

@Composable
private fun DownloaderScreen(
    initialUrl: String,
    onPaste: () -> String,
    onShareTextConsumed: () -> Unit,
    onDownload: (String, String, (Float, Long) -> Unit, (String) -> Unit, (String) -> Unit) -> Unit,
    onCancel: () -> Unit
) {
    var url by remember { mutableStateOf(initialUrl) }
    var quality by remember { mutableStateOf("720p") }
    var message by remember { mutableStateOf("Paste a public video link to get started.") }
    var progress by remember { mutableStateOf(0f) }
    var downloading by remember { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(initialUrl) {
        if (initialUrl.isNotBlank()) {
            url = initialUrl.trim()
            message = "Link received. Ready to download."
            onShareTextConsumed()
        }
    }

    val background = Color(0xFF050505)
    val panel = Color(0xFF151515)
    val white = Color(0xFFF7F7F7)
    val muted = Color(0xFF9A9A9A)

    Surface(modifier = Modifier.fillMaxSize(), color = background) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Spacer(Modifier.height(24.dp))
            Text("CICAN", color = white, fontSize = 34.sp, fontWeight = FontWeight.Black, letterSpacing = 5.sp)
            Text("VIDEO DOWNLOADER", color = muted, fontSize = 12.sp, letterSpacing = 3.sp)
            Spacer(Modifier.height(52.dp))
            Text("Your video.\nYour device.", color = white, fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Text("Save public videos you are authorised to download.", color = muted, fontSize = 14.sp)
            Spacer(Modifier.height(32.dp))
            Column(
                modifier = Modifier.fillMaxWidth().background(panel, RoundedCornerShape(18.dp)).padding(18.dp)
            ) {
                Text("VIDEO LINK", color = muted, fontSize = 11.sp, letterSpacing = 2.sp)
                Spacer(Modifier.height(14.dp))
                BasicTextField(
                    value = url,
                    onValueChange = { url = it; message = "Ready when you are." },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = TextStyle(color = white, fontSize = 15.sp),
                    minLines = 2,
                    decorationBox = { inner ->
                        if (url.isEmpty()) Text("Paste a video URL here…", color = Color(0xFF777777))
                        inner()
                    }
                )
                Spacer(Modifier.height(18.dp))
                Text("QUALITY", color = muted, fontSize = 11.sp, letterSpacing = 2.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("360p", "720p", "Best").forEach { option ->
                        val selected = quality == option
                        Button(
                            onClick = { quality = option },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selected) white else Color(0xFF292929),
                                contentColor = if (selected) Color.Black else white
                            )
                        ) { Text(option) }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            val pasted = onPaste()
                            if (pasted.isNotBlank()) { url = pasted.trim(); message = "Link pasted." }
                            else message = "Your clipboard is empty."
                        },
                        enabled = !downloading,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF292929), contentColor = white)
                    ) { Text("PASTE") }
                    Button(
                        onClick = {
                            val clean = url.trim()
                            val parsed = runCatching { Uri.parse(clean) }.getOrNull()
                            val host = parsed?.host.orEmpty()
                            val safeUrl = parsed != null &&
                                parsed.scheme.equals("https", ignoreCase = true) &&
                                host.isNotBlank() &&
                                parsed.userInfo.isNullOrBlank() &&
                                !host.equals("localhost", ignoreCase = true) &&
                                !host.endsWith(".local", ignoreCase = true)
                            if (!safeUrl) {
                                message = "Use a public HTTPS video link. Links containing embedded usernames or passwords are blocked."
                            } else {
                                downloading = true
                                progress = 0f
                                message = "Preparing download…"
                                onDownload(
                                    clean, quality,
                                    { pct, eta -> progress = pct; message = "Downloading ${pct.toInt()}% • ETA ${eta}s" },
                                    { result -> downloading = false; progress = 100f; message = result },
                                    { error -> downloading = false; message = error }
                                )
                            }
                        },
                        enabled = !downloading,
                        colors = ButtonDefaults.buttonColors(containerColor = white, contentColor = Color.Black)
                    ) { Text("DOWNLOAD") }
                }
                if (downloading) {
                    Spacer(Modifier.height(14.dp))
                    Text("Progress: ${progress.toInt()}%", color = white, fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { onCancel(); downloading = false; message = "Cancelling download…" },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF292929), contentColor = white)
                    ) { Text("CANCEL") }
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(message, color = muted, fontSize = 13.sp)
            Spacer(Modifier.weight(1f))
            Text(
                "FREE  •  NO ACCOUNT  •  NO SUBSCRIPTION",
                modifier = Modifier.fillMaxWidth(),
                color = Color(0xFF777777),
                fontSize = 10.sp,
                letterSpacing = 1.2.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}
