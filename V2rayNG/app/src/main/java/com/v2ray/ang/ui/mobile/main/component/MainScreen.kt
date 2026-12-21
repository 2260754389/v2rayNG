package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.runtime.mutableLongStateOf
import com.v2ray.ang.license.NightGlowLicenseManager
import com.v2ray.ang.AppConfig
import com.v2ray.ang.helper.MessageHelper
import com.v2ray.ang.util.Utils
import com.v2ray.ang.handler.MmkvManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.rememberDrawerState
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.ui.mobile.compose.LocalDarkTheme
import com.v2ray.ang.ui.mobile.compose.QRCodeDialog
import com.v2ray.ang.ui.mobile.compose.SubscriptionUpdateDialog
import com.v2ray.ang.ui.mobile.main.MainAction
import com.v2ray.ang.vm.MainViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun MainScreen(
    mainViewModel: MainViewModel,
    onAction: (MainAction) -> Unit,
    onNavigate: (MainDestination) -> Unit,
) {
    val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()
    val appContext = LocalContext.current
    val groups = uiState.groups
    val isLoading by mainViewModel.isLoading.collectAsStateWithLifecycle()
    val isRunning = uiState.isRunning
    var connectionElapsedSeconds by remember { mutableLongStateOf(0L) }
    LaunchedEffect(isRunning) {
        if (isRunning) {
            var startedAt = MmkvManager.decodeSettingsLong("nightglow_connection_started_at", 0L)
            if (startedAt <= 0L) {
                startedAt = System.currentTimeMillis()
                MmkvManager.encodeSettings("nightglow_connection_started_at", startedAt)
            }
            while (true) {
                connectionElapsedSeconds = ((System.currentTimeMillis() - startedAt) / 1000L).coerceAtLeast(0L)
                delay(1000)
            }
        } else {
            connectionElapsedSeconds = 0L
            MmkvManager.encodeSettings("nightglow_connection_started_at", 0L)
        }
    }
    val displayText = mainViewModel.formatStatus(uiState.status)
    val selectedGuid = uiState.selectedGuid
    val doubleColumnDisplay = uiState.doubleColumnDisplay
    val confirmRemove = uiState.confirmRemove
    val shareQRCodeBitmap = uiState.shareQRCodeBitmap
    var marqueeSettings by remember {
        mutableStateOf(NightGlowLicenseManager.MarqueeSettings(false, "欢迎使用夜光宝盒 VPN！", "#FFFFFF", 14, "normal"))
    }
    LaunchedEffect(appContext) {
        while (true) {
            val latest = withContext(Dispatchers.IO) {
                NightGlowLicenseManager.fetchMarqueeSettings(appContext)
            }
            marqueeSettings = latest
            delay(60_000)
        }
    }
    var licenseSnapshot by remember { mutableStateOf(NightGlowLicenseManager.cached(appContext)) }
    LaunchedEffect(appContext) {
        while (true) {
            licenseSnapshot = NightGlowLicenseManager.cached(appContext)
            delay(1000)
        }
    }

    val isDarkTheme = LocalDarkTheme.current
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var showSearch by rememberSaveable { mutableStateOf(false) }
    val searchQuery = uiState.searchQuery
    var showDelAllConfirm by remember { mutableStateOf(false) }
    var showDelDuplicateConfirm by remember { mutableStateOf(false) }
    var showDelInvalidConfirm by remember { mutableStateOf(false) }
    var showSubscriptionUpdateDialog by remember { mutableStateOf(false) }
    var showRemoveConfirm by rememberSaveable(stateSaver = ServerDeleteTarget.Saver) {
        mutableStateOf<ServerDeleteTarget?>(null)
    }

    var shareTarget by remember { mutableStateOf<Triple<String, ProfileItem, Boolean>?>(null) }
    val removeServer: (String, String) -> Unit = { guid, profileName ->
        if (confirmRemove) {
            showRemoveConfirm = ServerDeleteTarget(guid, profileName)
        } else {
            onAction(MainAction.RemoveServer(guid))
        }
    }

    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { groups.size.coerceAtLeast(1) }
    )

    LaunchedEffect(groups, uiState.selectedGroupId) {
        if (groups.isEmpty()) return@LaunchedEffect
        val selectedIndex = groups.indexOfFirst { it.id == uiState.selectedGroupId }
            .takeIf { it >= 0 } ?: 0
        if (!pagerState.isScrollInProgress && pagerState.settledPage != selectedIndex) {
            pagerState.scrollToPage(selectedIndex)
        }
    }

    val latestGroups by rememberUpdatedState(groups)
    // Height of the floating connection bar, so the server lists can scroll clear of it.
    var bottomBarHeightPx by remember { mutableIntStateOf(0) }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                val currentGroups = latestGroups
                if (page in currentGroups.indices) {
                    onAction(MainAction.SelectGroup(currentGroups[page].id))
                }
            }
    }

    MainDialogs(
        showDelAllConfirm = showDelAllConfirm,
        onDismissDelAll = { showDelAllConfirm = false },
        onConfirmDelAll = { showDelAllConfirm = false; onAction(MainAction.RemoveAllServers) },
        showDelDuplicateConfirm = showDelDuplicateConfirm,
        onDismissDelDuplicate = { showDelDuplicateConfirm = false },
        onConfirmDelDuplicate = { showDelDuplicateConfirm = false; onAction(MainAction.RemoveDuplicateServers) },
        showDelInvalidConfirm = showDelInvalidConfirm,
        onDismissDelInvalid = { showDelInvalidConfirm = false },
        onConfirmDelInvalid = { showDelInvalidConfirm = false; onAction(MainAction.RemoveInvalidServers) },
        showRemoveConfirm = showRemoveConfirm,
        onDismissRemove = { showRemoveConfirm = null },
        onConfirmRemove = { guid -> showRemoveConfirm = null; onAction(MainAction.RemoveServer(guid)) }
    )

    if (shareTarget != null) {
        val (guid, profile, more) = shareTarget!!
        ShareMethodDialog(
            guid = guid,
            profile = profile,
            more = more,
            onDismiss = { shareTarget = null },
            onAction = onAction,
            onRemove = removeServer,
        )
    }
    if (shareQRCodeBitmap != null) {
        QRCodeDialog(bitmap = shareQRCodeBitmap, onDismiss = { onAction(MainAction.DismissQRCodeDialog) })
    }
    if (showSubscriptionUpdateDialog) {
        SubscriptionUpdateDialog(
            onLoadingStateChanged = { loading -> mainViewModel.setLoading(loading) },
            onUpdated = {
                onAction(MainAction.RefreshGroups)
                mainViewModel.refreshSelectedGuid()
            },
            onDismiss = { showSubscriptionUpdateDialog = false }
        )
    }

    val todayKey = LocalDate.now().toString()
    var todayBytes by remember {
        mutableLongStateOf(
            if (MmkvManager.decodeSettingsString("nightglow_traffic_day", todayKey) == todayKey)
                MmkvManager.decodeSettingsLong("nightglow_traffic_today", 0L) else 0L
        )
    }
    var totalBytes by remember {
        mutableLongStateOf(MmkvManager.decodeSettingsLong("nightglow_traffic_total", 0L))
    }

    LaunchedEffect(todayKey) {
        val storedDay = MmkvManager.decodeSettingsString("nightglow_traffic_day", "")
        if (storedDay != todayKey) {
            todayBytes = 0L
            MmkvManager.encodeSettings("nightglow_traffic_today", 0L)
            MmkvManager.encodeSettings("nightglow_traffic_day", todayKey)
        }
    }

    // The VPN core runs in the isolated :daemon process. Query its counters through
    // the service broadcast channel instead of the UI process's empty controller.
    DisposableEffect(appContext) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.getIntExtra("key", 0) != AppConfig.MSG_NIGHTGLOW_TRAFFIC_RESULT) return
                val totals = intent.getStringExtra("content").orEmpty().split(',', limit = 2)
                if (totals.size == 2) {
                    todayBytes = totals[0].toLongOrNull()?.coerceAtLeast(0L) ?: todayBytes
                    totalBytes = totals[1].toLongOrNull()?.coerceAtLeast(0L) ?: totalBytes
                }
            }
        }
        ContextCompat.registerReceiver(
            appContext,
            receiver,
            IntentFilter(AppConfig.BROADCAST_ACTION_ACTIVITY),
            Utils.receiverFlags()
        )
        onDispose { runCatching { appContext.unregisterReceiver(receiver) } }
    }

    LaunchedEffect(isRunning) {
        while (isRunning) {
            MessageHelper.sendMsg2Service(appContext, AppConfig.MSG_NIGHTGLOW_QUERY_TRAFFIC, "")
            delay(1000)
        }
    }

    Scaffold(
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets,
        topBar = {},
        floatingActionButton = {},
        containerColor = Color.Transparent
    ) { innerPadding ->
        Box(Modifier.fillMaxSize()) {
            Column(
            modifier = Modifier.fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF03051B), Color(0xFF080A2C), Color(0xFF030719))))
                .padding(innerPadding).verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("☰", color = Color.White, fontSize = 28.sp)
                Spacer(Modifier.width(9.dp))
                Text("🧰", fontSize = 32.sp)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("夜光宝盒", color = Color.White, style = MaterialTheme.typography.headlineSmall)
                        Text(" VPN", color = Color(0xFFFFD84D), style = MaterialTheme.typography.headlineSmall)
                    }
                    Text("畅游网络 · 无限精彩", color = Color(0xFFB8C5F5), style = MaterialTheme.typography.labelMedium)
                }
                Text("⚙", color = Color.White, fontSize = 28.sp)
            }
            if (marqueeSettings.enabled) {
                Row(Modifier.fillMaxWidth().background(Color(0xAA11194B), RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0xFF6E54FF), RoundedCornerShape(12.dp)).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("公告", color = Color(0xFF69DFFF), style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.width(8.dp))
                    Text(marqueeSettings.text, color = Color(android.graphics.Color.parseColor(marqueeSettings.color)),
                        fontSize = marqueeSettings.fontSize.sp, maxLines = 1,
                        modifier = Modifier.weight(1f).basicMarquee(iterations = Int.MAX_VALUE,
                            velocity = when (marqueeSettings.speed) { "slow" -> 30.dp; "fast" -> 100.dp; else -> 60.dp }))
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                BandwidthSideCard("↓", "下载带宽", "1000M", Modifier.weight(1f))
                Box(Modifier.weight(3.2f).height(250.dp), contentAlignment = Alignment.Center) {
                    InfinityGlobeGraphic(isRunning, Modifier.fillMaxSize())
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("∞", color = Color.White, fontSize = 76.sp, lineHeight = 78.sp)
                        Text("无限流量", color = Color.White, style = MaterialTheme.typography.headlineMedium)
                        Text("NIGHTGLOW VPN", color = Color(0xFF91D9FF), style = MaterialTheme.typography.labelSmall)
                    }
                }
                BandwidthSideCard("↑", "上传带宽", "1000M", Modifier.weight(1f))
            }
            Spacer(Modifier.height(4.dp))
            Column(Modifier.fillMaxWidth().offset(y = (-32).dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TrafficPanel("▦", "今日已用流量", formatTrafficBytes(todayBytes), Color(0xFF24BFFF), Modifier.weight(1f))
                    TrafficPanel("▤", "总共已用流量", formatTrafficBytes(totalBytes), Color(0xFFB34DFF), Modifier.weight(1f))
                }
                Spacer(Modifier.height(9.dp))
                LicenseTimeCard(licenseSnapshot)
                Spacer(Modifier.height(9.dp))
                Row(Modifier.fillMaxWidth().background(
                    Brush.horizontalGradient(if (isRunning) listOf(Color(0xFF003E49), Color(0xFF062D4B), Color(0xFF003E49))
                        else listOf(Color(0xFF25204D), Color(0xFF171C46), Color(0xFF25204D))), RoundedCornerShape(40.dp))
                    .border(2.dp, if (isRunning) Color(0xFF00F5B3) else Color(0xFF7A59FF), RoundedCornerShape(40.dp))
                    .padding(horizontal = 12.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    Text(if (isRunning) "●" else "○", color = if (isRunning) Color(0xFF00F5A0) else Color(0xFFB79AFF), fontSize = 20.sp)
                    Spacer(Modifier.width(7.dp))
                    Text(if (isRunning) "VPN 已连接" else "VPN 尚未连接", color = if (isRunning) Color(0xFF00F5A0) else Color.White, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.width(12.dp))
                    Box(Modifier.width(1.dp).height(24.dp).background(Color(0x887F8CFF)))
                    Spacer(Modifier.width(12.dp))
                    Text(if (isRunning) formatConnectionDuration(connectionElapsedSeconds) else "00:00:00",
                        color = Color(0xFFE4E6FF), style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(11.dp))
                MainBottomBar(displayText = displayText, isRunning = isRunning, isDarkTheme = true,
                    onAction = onAction, modifier = Modifier.fillMaxWidth(.72f)
                        .background(Brush.verticalGradient(listOf(Color(0xFF9A24FF), Color(0xFF4A00D5))), RoundedCornerShape(40.dp))
                        .border(2.dp, Color(0xFFCE83FF), RoundedCornerShape(40.dp)).padding(vertical = 8.dp))
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth().background(Color(0xDD11113C), RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .border(1.dp, Color(0x665C4DFF), RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .padding(vertical = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                BottomNavItem("◆", "首页", true)
                BottomNavItem("▥", "流量统计", false)
                BottomNavItem("▤", "服务器", false)
                BottomNavItem("🚀", "加速设置", false)
            }
            }
            // Draw the dragon above the opaque screen background; Canvas does not consume taps.
            if (isRunning) {
                GoldenDragonOverlay(Modifier.fillMaxSize())
            }
        }
    }
}


@Composable
private fun BandwidthSideCard(symbol: String, label: String, value: String, modifier: Modifier = Modifier) {
    var simulatedBandwidth by remember { mutableIntStateOf(100) }
    LaunchedEffect(label) {
        while (true) {
            simulatedBandwidth = (100..1000).random()
            delay(850)
        }
    }
    Column(modifier.height(146.dp).background(Color(0xAA10194B), CutCornerShape(16.dp))
        .border(1.5.dp, Brush.verticalGradient(listOf(Color(0xFF25BFFF), Color(0xFF874DFF))), CutCornerShape(16.dp))
        .padding(horizontal = 3.dp, vertical = 9.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center) {
        Text(symbol, color = Color(0xFF48CFFF), fontSize = 28.sp)
        Text(label, color = Color.White, fontSize = 10.sp, maxLines = 1)
        Text("${simulatedBandwidth}M", color = Color(0xFFFFD84D), fontSize = 13.sp, maxLines = 1)
        Text("(企业级带宽)", color = Color(0xFFE2E5FF), fontSize = 9.sp, maxLines = 1)
    }
}
@Composable
private fun TrafficPanel(icon: String, label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Column(modifier.height(88.dp).background(Color(0xBB111744), CutCornerShape(14.dp))
        .border(1.5.dp, Brush.linearGradient(listOf(accent, Color(0xFF654DFF))), CutCornerShape(14.dp))
        .padding(7.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(icon, color = accent, fontSize = 21.sp); Spacer(Modifier.width(5.dp))
            Text(label, color = Color(0xFFE5E8FF), fontSize = 10.sp, maxLines = 1)
        }
        Text(value, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1)
    }
}
@Composable
private fun BottomNavItem(icon: String, label: String, selected: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(icon, color = if (selected) Color(0xFFB65CFF) else Color(0xFF8990D0), fontSize = 24.sp)
        Text(label, color = if (selected) Color(0xFFDCA7FF) else Color(0xFFD0D2F0), fontSize = 12.sp)
    }
}
@Composable
private fun InfinityGlobeGraphic(isRunning: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "nightglow-globe")
    val rotation by transition.animateFloat(0f, 360f,
        infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart), label = "globe-rotation")
    Canvas(modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * .40f
        drawCircle(Brush.radialGradient(listOf(Color(0xFF163F93), Color(0xFF081A52), Color(0xFF03091F)), center, radius),
            radius, center)
        drawCircle(Brush.sweepGradient(listOf(Color(0xFFB74DFF), Color(0xFF247DFF), Color(0xFF00E8FF), Color(0xFFB74DFF)), center),
            radius * 1.12f, center, style = Stroke(width = 5.dp.toPx()))
        drawCircle(Color(0x6654D9FF), radius * .94f, center, style = Stroke(width = 1.5.dp.toPx()))
        rotate(if (isRunning) rotation else 0f, center) {
            repeat(6) { i ->
                drawOval(Color(0x553C9FFF), Offset(center.x-radius*.8f, center.y-radius*(.22f+i*.035f)),
                    androidx.compose.ui.geometry.Size(radius*1.6f, radius*(.4f+i*.07f)), style = Stroke(width=1.dp.toPx()))
            }
            repeat(36) { i ->
                val a=Math.toRadians(i*10.0)
                drawCircle(Color(0xFF62DFFF).copy(alpha=if(i%3==0).7f else .25f), 1.3.dp.toPx(),
                    Offset(center.x+kotlin.math.cos(a).toFloat()*radius*.82f, center.y+kotlin.math.sin(a).toFloat()*radius*.82f))
            }
        }
    }
}

private fun formatConnectionDuration(totalSeconds: Long): String {
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return String.format(java.util.Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
}

@Composable
private fun LicenseTimeCard(snapshot: NightGlowLicenseManager.Snapshot) {
    val expiry = when {
        !snapshot.activated -> "尚未激活"
        snapshot.permanent -> "永久有效"
        snapshot.expiresAt > 0L -> runCatching {
            Instant.ofEpochSecond(snapshot.expiresAt)
                .atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
        }.getOrDefault("--")
        else -> "--"
    }
    val remaining = when {
        !snapshot.activated -> "等待激活"
        snapshot.permanent -> "永久有效"
        snapshot.remainingSeconds <= 0L -> "00:00:00"
        else -> formatLicenseRemaining(snapshot.remainingSeconds)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.linearGradient(listOf(Color(0xFF142B3A), Color(0xFF10202E), Color(0xFF0B1722))),
                CutCornerShape(14.dp)
            )
            .border(
                1.5.dp,
                Brush.linearGradient(listOf(Color(0xFF35E4FF), Color(0xFF4C8FFF), Color(0xFF9B62FF))),
                RoundedCornerShape(22.dp)
            )
            .height(88.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1.12f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("◷", color = Color(0xFF35DFFF), style = MaterialTheme.typography.titleLarge)
                Text("到期时间", color = Color(0xFFEAF3FF), style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                expiry,
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1
            )
        }
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(52.dp)
                .background(Color(0x665D83FF))
        )
        Column(
            modifier = Modifier.weight(.88f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("⌛", color = Color(0xFFB36BFF), style = MaterialTheme.typography.titleLarge)
                Text("剩余时间", color = Color(0xFFEAF3FF), style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(5.dp))
            Text(
                remaining,
                color = Color(0xFF16E6E8),
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1
            )
        }
    }
}

private fun formatLicenseRemaining(totalSeconds: Long): String {
    val days = totalSeconds / 86_400L
    val hours = (totalSeconds % 86_400L) / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    return if (days > 0L) {
        String.format(java.util.Locale.US, "%d天 %02d:%02d:%02d", days, hours, minutes, seconds)
    } else {
        String.format(java.util.Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }
}

@Composable
private fun TrafficMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .background(
                Brush.linearGradient(listOf(Color(0xDD11184A), Color(0xEE090D2B), Color(0xDD171044))),
                RoundedCornerShape(18.dp)
            )
            .height(94.dp)
            .border(1.5.dp, Brush.linearGradient(listOf(Color(0xFF3E79FF), Color(0xFF9A43FF))), RoundedCornerShape(18.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(label, color = Color(0xFFDCE5FF), style = MaterialTheme.typography.bodySmall, maxLines = 1)
        Spacer(Modifier.height(7.dp))
        Text(value, color = Color.White, style = MaterialTheme.typography.titleLarge, maxLines = 1)
    }
}

@Composable
private fun FlowRing(isRunning: Boolean, content: @Composable () -> Unit) {
    val transition = rememberInfiniteTransition(label = "nightglow-ring")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 50, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring-rotation"
    )
    val displayedRotation = if (isRunning) rotation else 0f
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(304.dp)) {
        Canvas(modifier = Modifier.size(304.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f
            // Fine radial index marks give the energy core a machined instrument bezel.
            repeat(48) { index ->
                val angle = Math.toRadians(index * 7.5 - 90.0)
                val outer = radius * .965f
                val inner = radius * if (index % 4 == 0) .875f else .925f
                val start = Offset(center.x + cos(angle).toFloat() * inner, center.y + sin(angle).toFloat() * inner)
                val end = Offset(center.x + cos(angle).toFloat() * outer, center.y + sin(angle).toFloat() * outer)
                drawLine(
                    color = Color(0xFF5DDFFF).copy(alpha = if (index % 4 == 0) .8f else .32f),
                    start = start,
                    end = end,
                    strokeWidth = if (index % 4 == 0) 2.dp.toPx() else 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x5541CFFF), Color(0x22202C75), Color.Transparent),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )
            drawCircle(
                color = Color(0x6653D9FF),
                radius = radius * .88f,
                style = Stroke(width = 1.dp.toPx())
            )
            drawCircle(
                color = Color(0x667A72B8),
                radius = radius * .78f,
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                color = Color(0x6649DFFF),
                radius = radius * .70f,
                style = Stroke(width = 1.dp.toPx())
            )
            val stroke = 6.dp.toPx()
            drawArc(
                brush = Brush.sweepGradient(
                    listOf(Color(0xFF00E5FF), Color(0xFF477CFF), Color(0xFFB36CFF), Color(0xFF00E5FF)),
                    center = center
                ),
                startAngle = displayedRotation,
                sweepAngle = 112f,
                useCenter = false,
                topLeft = Offset(stroke, stroke),
                size = androidx.compose.ui.geometry.Size(size.width - stroke * 2, size.height - stroke * 2),
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = Color(0xFF9A78FF),
                startAngle = displayedRotation + 165f,
                sweepAngle = 76f,
                useCenter = false,
                topLeft = Offset(18.dp.toPx(), 18.dp.toPx()),
                size = androidx.compose.ui.geometry.Size(size.width - 36.dp.toPx(), size.height - 36.dp.toPx()),
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = Color(0xFF48DFFF),
                startAngle = displayedRotation + 265f,
                sweepAngle = 38f,
                useCenter = false,
                topLeft = Offset(27.dp.toPx(), 27.dp.toPx()),
                size = androidx.compose.ui.geometry.Size(size.width - 54.dp.toPx(), size.height - 54.dp.toPx()),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(260.dp)
                .background(
                    Brush.radialGradient(listOf(Color(0xFF193B4A), Color(0xFF102433), Color(0xFF07111B))),
                    CutCornerShape(34.dp)
                )
                .border(2.dp, Brush.linearGradient(listOf(Color(0xFF35E4FF), Color(0xFF526FFF), Color(0xFF9B62FF))), CutCornerShape(34.dp))
        ) {
            content()
        }
    }
}

@Composable
private fun BaguaGraphic(isRunning: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "nightglow-bagua")
    val swingRotation by transition.animateFloat(
        initialValue = -360f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bagua-swing"
    )
    val displayedRotation = if (isRunning) swingRotation else 0f

    Canvas(modifier = modifier.padding(8.dp)) {
        rotate(displayedRotation) {
            val side = size.minDimension
            val cx = size.width / 2f
            val cy = size.height / 2f
            val center = Offset(cx, cy)
            fun point(radius: Float, degrees: Double): Offset {
                val radians = Math.toRadians(degrees)
                return Offset(
                    cx + kotlin.math.cos(radians).toFloat() * radius,
                    cy + kotlin.math.sin(radians).toFloat() * radius
                )
            }

            // Traditional monochrome octagonal Bagua plate.
            val outerRadius = side * .47f
            val octagon = androidx.compose.ui.graphics.Path().apply {
                for (i in 0 until 8) {
                    val p = point(outerRadius, -112.5 + i * 45.0)
                    if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                }
                close()
            }
            drawPath(octagon, color = Color.White)
            drawPath(octagon, color = Color.Black, style = Stroke(width = side * .009f))

            val innerRadius = side * .405f
            val innerOctagon = androidx.compose.ui.graphics.Path().apply {
                for (i in 0 until 8) {
                    val p = point(innerRadius, -112.5 + i * 45.0)
                    if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                }
                close()
            }
            drawPath(innerOctagon, color = Color.Black, style = Stroke(width = side * .008f))

            // Eight trigrams, arranged evenly around the Yin-Yang center.
            val barWidth = side * .155f
            val barHeight = side * .024f
            val barGap = side * .018f
            val trigramRadius = side * .315f
            val brokenPatterns = listOf(
                listOf(false, false, false),
                listOf(true, false, true),
                listOf(false, true, false),
                listOf(true, true, true),
                listOf(false, false, true),
                listOf(true, false, false),
                listOf(false, true, true),
                listOf(true, true, false)
            )
            brokenPatterns.forEachIndexed { index, broken ->
                rotate(index * 45f, pivot = center) {
                    val top = cy - trigramRadius
                    repeat(3) { lineIndex ->
                        val y = top + lineIndex * (barHeight + barGap)
                        if (broken[lineIndex]) {
                            val halfGap = barWidth * .10f
                            val segmentWidth = (barWidth - halfGap) / 2f
                            drawRect(
                                color = Color.Black,
                                topLeft = Offset(cx - barWidth / 2f, y),
                                size = androidx.compose.ui.geometry.Size(segmentWidth, barHeight)
                            )
                            drawRect(
                                color = Color.Black,
                                topLeft = Offset(cx + halfGap / 2f, y),
                                size = androidx.compose.ui.geometry.Size(segmentWidth, barHeight)
                            )
                        } else {
                            drawRect(
                                color = Color.Black,
                                topLeft = Offset(cx - barWidth / 2f, y),
                                size = androidx.compose.ui.geometry.Size(barWidth, barHeight)
                            )
                        }
                    }
                }
            }

            // Yin-Yang symbol in the middle.
            val yinRadius = side * .225f
            drawCircle(color = Color.Black, radius = yinRadius, center = center)
            val whiteSShape = androidx.compose.ui.graphics.Path().apply {
                moveTo(cx, cy - yinRadius)
                cubicTo(cx + yinRadius, cy - yinRadius, cx + yinRadius, cy, cx, cy)
                cubicTo(cx - yinRadius, cy, cx - yinRadius, cy + yinRadius, cx, cy + yinRadius)
                cubicTo(cx + yinRadius, cy + yinRadius, cx + yinRadius, cy, cx, cy)
                close()
            }
            drawPath(whiteSShape, color = Color.White)
            drawCircle(color = Color.Black, radius = yinRadius * .105f, center = Offset(cx + yinRadius * .48f, cy - yinRadius * .5f))
            drawCircle(color = Color.White, radius = yinRadius * .105f, center = Offset(cx - yinRadius * .48f, cy + yinRadius * .5f))
            drawCircle(color = Color.Black, radius = yinRadius, center = center, style = Stroke(width = side * .008f))
        }
    }
}

private fun formatTrafficBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val units = listOf("KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var unit = -1
    while (value >= 1024.0 && unit < units.lastIndex) {
        value /= 1024.0
        unit++
    }
    return String.format(java.util.Locale.US, "%.2f %s", value, units[unit])
}

 
