package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private data class AnnouncementConfig(
    val enabled: Boolean = false,
    val title: String = "",
    val body: String = "",
    val button: String = "我知道了",
    val titleColor: Color = Color.White,
    val bodyColor: Color = Color(0xFFEAF3FF),
    val buttonColor: Color = Color.White,
    val sparkle: Boolean = true,
    val speed: Int = 2000
)

@Composable
fun NightGlowAnnouncementPopup() {
    val context = LocalContext.current.applicationContext
    var config by remember { mutableStateOf(AnnouncementConfig()) }
    var dismissed by remember { mutableStateOf(false) }

    LaunchedEffect(context) {
        config = withContext(Dispatchers.IO) {
            runCatching {
                val connection = (URL("https://vpn.5v5.ca/api/app-settings").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 4000
                    readTimeout = 4000
                    setRequestProperty("Accept", "application/json")
                }
                val root = try {
                    if (connection.responseCode != HttpURLConnection.HTTP_OK) JSONObject()
                    else connection.inputStream.bufferedReader(Charsets.UTF_8).use { JSONObject(it.readText()) }
                } finally {
                    connection.disconnect()
                }
                val s = root.optJSONObject("settings") ?: JSONObject()
                val speed = when (s.optString("announcement_sparkle_speed", "normal")) {
                    "slow" -> 4000
                    "fast" -> 700
                    else -> 2000
                }
                fun color(key: String, fallback: Color): Color = runCatching {
                    Color(android.graphics.Color.parseColor(s.optString(key)))
                }.getOrDefault(fallback)
                AnnouncementConfig(
                    enabled = root.optBoolean("ok") && s.optString("announcement_enabled") == "1",
                    title = s.optString("announcement_title", "夜光宝盒公告"),
                    body = s.optString("announcement_body", ""),
                    button = s.optString("announcement_button", "我知道了"),
                    titleColor = color("announcement_title_color", Color.White),
                    bodyColor = color("announcement_body_color", Color(0xFFEAF3FF)),
                    buttonColor = color("announcement_button_color", Color.White),
                    sparkle = s.optString("announcement_sparkle", "1") == "1",
                    speed = speed
                )
            }.getOrDefault(AnnouncementConfig())
        }
    }

    if (config.enabled && !dismissed) {
        val transition = rememberInfiniteTransition(label = "announcement-shimmer")
        val shift by transition.animateFloat(
            initialValue = -1f,
            targetValue = 2f,
            animationSpec = infiniteRepeatable(
                animation = tween(config.speed, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "shimmer-shift"
        )
        val shimmer = Brush.linearGradient(
            colors = listOf(Color(0xFF42D9FF), Color(0xFFB66CFF), Color(0xFFFFD66B), Color(0xFF42D9FF)),
            start = androidx.compose.ui.geometry.Offset(shift * 500f, 0f),
            end = androidx.compose.ui.geometry.Offset((shift + 1f) * 500f, 100f)
        )
        Dialog(onDismissRequest = { dismissed = true }) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                color = Color(0xFF101A36),
                border = BorderStroke(1.dp, Color(0xFF38CFFF))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 26.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    val title = if (config.sparkle) buildAnnotatedString {
                        pushStyle(SpanStyle(brush = shimmer, fontWeight = FontWeight.Bold))
                        append(config.title)
                        pop()
                    } else buildAnnotatedString {
                        pushStyle(SpanStyle(color = config.titleColor, fontWeight = FontWeight.Bold))
                        append(config.title)
                        pop()
                    }
                    BasicText(title, style = androidx.compose.ui.text.TextStyle(fontSize = 22.sp, textAlign = TextAlign.Center))
                    BasicText(
                        config.body,
                        style = androidx.compose.ui.text.TextStyle(
                            color = config.bodyColor, fontSize = 16.sp, lineHeight = 25.sp,
                            textAlign = TextAlign.Start
                        )
                    )
                    Button(
                        onClick = { dismissed = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF167CBA),
                            contentColor = config.buttonColor
                        )
                    ) {
                        BasicText(config.button, style = androidx.compose.ui.text.TextStyle(
                            color = config.buttonColor, fontSize = 16.sp, fontWeight = FontWeight.SemiBold
                        ))
                    }
                }
            }
        }
    }
}
