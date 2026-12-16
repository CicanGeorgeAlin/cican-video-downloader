package com.cican.videodownloader

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    private var sharedText by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sharedText = incomingText(intent)
        setContent {
            MaterialTheme {
                DownloaderScreen(
                    initialUrl = sharedText,
                    onPaste = { readClipboard() },
                    onShareTextConsumed = { sharedText = "" }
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
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        return clipboard.primaryClip
            ?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)
            ?.coerceToText(this)
            ?.toString()
            .orEmpty()
    }
}

@Composable
private fun DownloaderScreen(
    initialUrl: String,
    onPaste: () -> String,
    onShareTextConsumed: () -> Unit
) {
    var url by androidx.compose.runtime.remember { mutableStateOf(initialUrl) }
    var message by androidx.compose.runtime.remember {
        mutableStateOf("Paste a public video link to get started.")
    }

    androidx.compose.runtime.LaunchedEffect(initialUrl) {
        if (initialUrl.isNotBlank()) {
            url = initialUrl.trim()
            message = "Link received. Video analysis will be added in the next build stage."
            onShareTextConsumed()
        }
    }

    val background = Color(0xFF050505)
    val panel = Color(0xFF151515)
    val white = Color(0xFFF7F7F7)
    val muted = Color(0xFF9A9A9A)

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Spacer(Modifier.height(24.dp))
            Text(
                text = "CICAN",
                color = white,
                fontSize = 34.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 5.sp
            )
            Text(
                text = "VIDEO DOWNLOADER",
                color = muted,
                fontSize = 12.sp,
                letterSpacing = 3.sp
            )

            Spacer(Modifier.height(52.dp))
            Text(
                text = "Your video.\nYour device.",
                color = white,
                fontSize = 32.sp,
                lineHeight = 38.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Save public videos you are authorised to download.",
                color = muted,
                fontSize = 14.sp
            )

            Spacer(Modifier.height(32.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(panel, RoundedCornerShape(18.dp))
                    .padding(18.dp)
            ) {
                Text("VIDEO LINK", color = muted, fontSize = 11.sp, letterSpacing = 2.sp)
                Spacer(Modifier.height(14.dp))
                BasicTextField(
                    value = url,
                    onValueChange = { url = it; message = "Ready when you are." },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = androidx.compose.ui.text.TextStyle(
                        color = white,
                        fontSize = 15.sp
                    ),
                    minLines = 2,
                    decorationBox = { inner ->
                        if (url.isEmpty()) {
                            Text("Paste a video URL here…", color = Color(0xFF777777))
                        }
                        inner()
                    }
                )
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            val pasted = onPaste()
                            if (pasted.isNotBlank()) {
                                url = pasted.trim()
                                message = "Link pasted. Ready for analysis."
                            } else {
                                message = "Your clipboard is empty."
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF292929),
                            contentColor = white
                        )
                    ) {
                        Text("PASTE")
                    }
                    Button(
                        onClick = {
                            message = when {
                                url.isBlank() -> "Paste a video link first."
                                !url.trim().startsWith("https://") &&
                                    !url.trim().startsWith("http://") ->
                                    "Please enter a valid web link."
                                else ->
                                    "The download engine is the next development stage. No download has started yet."
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = white,
                            contentColor = Color.Black
                        )
                    ) {
                        Text("ANALYSE")
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Text(
                text = message,
                color = muted,
                fontSize = 13.sp
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "FREE  •  NO ACCOUNT  •  NO SUBSCRIPTION",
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
