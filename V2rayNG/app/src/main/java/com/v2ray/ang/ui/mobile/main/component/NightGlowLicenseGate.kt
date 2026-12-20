package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.v2ray.ang.R
import com.v2ray.ang.license.ActivationError
import com.v2ray.ang.license.NightGlowLicenseManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun NightGlowLicenseGate() {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var snapshot by remember {
        mutableStateOf(NightGlowLicenseManager.Snapshot(false, false, 0L, 0L))
    }
    var card by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(true) }
    var popupSettings by remember { mutableStateOf<NightGlowLicenseManager.PopupSettings?>(null) }

    LaunchedEffect(context) {
        try {
            popupSettings = withContext(Dispatchers.IO) { NightGlowLicenseManager.fetchPopupSettings(context) }
            snapshot = withContext(Dispatchers.IO) { NightGlowLicenseManager.refresh(context) }
        } finally {
            busy = false
        }
        while (true) {
            delay(1_000L)
            snapshot = withContext(Dispatchers.IO) { NightGlowLicenseManager.cached(context) }
        }
    }

    val popup = popupSettings ?: NightGlowLicenseManager.PopupSettings(
        context.getString(R.string.nightglow_license_title),
        context.getString(R.string.nightglow_license_desc),
        context.getString(R.string.nightglow_license_hint),
        context.getString(R.string.nightglow_license_activate),
        "#FFFFFF", "#EAF3FF", "#FFFFFF", "#FFFFFF",
        "授权成功，欢迎使用夜光宝盒 VPN！"
    )
    val titleColor = popup.titleColor.toComposeColor()
    val descriptionColor = popup.descriptionColor.toComposeColor()
    val inputColor = popup.inputColor.toComposeColor()
    val buttonTextColor = popup.buttonTextColor.toComposeColor()

    if (snapshot.valid) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Surface(
                modifier = Modifier.padding(10.dp),
                color = Color(0xE6101A36),
                contentColor = Color(0xFFEAF3FF),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Color(0xFF21CFFF))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (snapshot.permanent) {
                        Text(stringResource(R.string.nightglow_license_permanent))
                    } else {
                        Text(stringResource(R.string.nightglow_license_expiry, formatExpiry(snapshot.expiresAt)))
                        Text(stringResource(R.string.nightglow_license_remaining, formatRemaining(snapshot.remainingSeconds)))
                    }
                    if (message.isNotBlank()) Text(message, color = descriptionColor)
                }
            }
        }
    } else {
        Dialog(onDismissRequest = {}) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = Color(0xFF101A36),
                contentColor = Color(0xFFEAF3FF),
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, Color(0xFF21CFFF))
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(popup.title, color = titleColor)
                    Text(popup.description, color = descriptionColor)
                    if (busy) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator()
                            Text(stringResource(R.string.nightglow_license_checking))
                        }
                    } else {
                        if (snapshot.activated) {
                            Text(stringResource(R.string.nightglow_license_needs_network))
                        }
                        OutlinedTextField(
                            value = card,
                            onValueChange = { card = it.uppercase(Locale.ROOT) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text(popup.hint, color = inputColor) },
                            colors = TextFieldDefaults.colors(
                                focusedTextColor = inputColor,
                                unfocusedTextColor = inputColor,
                                focusedLabelColor = inputColor,
                                unfocusedLabelColor = inputColor,
                                cursorColor = inputColor
                            )
                        )
                        if (message.isNotBlank()) Text(message)
                        Button(
                            onClick = {
                                scope.launch {
                                    busy = true
                                    message = ""
                                    val result = withContext(Dispatchers.IO) {
                                        NightGlowLicenseManager.activate(context, card)
                                    }
                                    snapshot = result.snapshot
                                    message = if (result.error == null && result.snapshot.valid) {
                                        popup.successMessage
                                    } else {
                                        result.error?.let { context.getString(it.toResource()) }.orEmpty()
                                    }
                                    if (snapshot.valid) card = ""
                                    busy = false
                                }
                            },
                            enabled = card.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(contentColor = buttonTextColor)
                        ) {
                            if (busy) CircularProgressIndicator()
                            else Text(popup.activateButton, color = buttonTextColor)
                        }
                        if (snapshot.activated) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        busy = true
                                        snapshot = withContext(Dispatchers.IO) {
                                            NightGlowLicenseManager.refresh(context)
                                        }
                                        if (!snapshot.valid) {
                                            message = context.getString(R.string.nightglow_license_needs_network)
                                        }
                                        busy = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(stringResource(R.string.nightglow_license_recheck))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun ActivationError.toResource(): Int = when (this) {
    ActivationError.INVALID_CARD -> R.string.nightglow_license_invalid
    ActivationError.ALREADY_USED -> R.string.nightglow_license_used
    ActivationError.NETWORK -> R.string.nightglow_license_network_error
    ActivationError.GENERAL -> R.string.nightglow_license_activation_error
}

private fun formatExpiry(epochSeconds: Long): String =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochSecond(epochSeconds))

private fun formatRemaining(seconds: Long): String {
    val hours = seconds / 3_600L
    val minutes = (seconds % 3_600L) / 60L
    val remainder = seconds % 60L
    return "%02d:%02d:%02d".format(Locale.getDefault(), hours, minutes, remainder)
}


private fun String.toComposeColor(): Color = runCatching {
    Color(android.graphics.Color.parseColor(this))
}.getOrDefault(Color.White)
