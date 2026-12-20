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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.runtime.mutableLongStateOf
import com.v2ray.ang.license.NightGlowLicenseManager
import com.v2ray.ang.AppConfig
import com.v2ray.ang.helper.MessageHelper
import com.v2ray.ang.util.Utils
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.SpeedtestManager
import kotlinx.coroutines.delay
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
    var showNetworkSpeedTest by remember { mutableStateOf(false) }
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
    if (showNetworkSpeedTest) {
        NetworkSpeedTestDialog(onDismiss = { showNetworkSpeedTest = false })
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF171A3A), Color(0xFF0C1028), Color(0xFF040713))))
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val stars = listOf(
                    Offset(size.width * .08f, size.height * .12f),
                    Offset(size.width * .84f, size.height * .10f),
                    Offset(size.width * .72f, size.height * .27f),
                    Offset(size.width * .16f, size.height * .36f),
                    Offset(size.width * .91f, size.height * .49f),
                    Offset(size.width * .09f, size.height * .68f),
                    Offset(size.width * .79f, size.height * .81f),
                    Offset(size.width * .34f, size.height * .91f)
                )
                stars.forEachIndexed { index, point ->
                    drawCircle(
                        color = Color(0xFFFFE7A0).copy(alpha = if (index % 2 == 0) .65f else .3f),
                        radius = if (index % 3 == 0) 2.2.dp.toPx() else 1.2.dp.toPx(),
                        center = point
                    )
                }
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text("◇", color = Color(0xFF13D9FF), style = MaterialTheme.typography.headlineLarge)
                    Spacer(Modifier.width(10.dp))
                    Column(horizontalAlignment = Alignment.Start) {
                        Text("夜光宝盒 VPN", color = Color.White, style = MaterialTheme.typography.headlineMedium)
                        Text("极速 · 稳定 · 安全", color = Color(0xFF9BCBFF), style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (marqueeSettings.enabled) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF111A3D), Color(0xFF211747), Color(0xFF101B3B))
                                ),
                                RoundedCornerShape(16.dp)
                            )
                            .border(
                                1.5.dp,
                                Brush.linearGradient(
                                    listOf(Color(0xFF00DFFF), Color(0xFF7865FF), Color(0xFFC34BFF))
                                ),
                                RoundedCornerShape(16.dp)
                            )
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("公告", color = Color(0xFF8DEBFF), style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = marqueeSettings.text,
                            color = Color(android.graphics.Color.parseColor(marqueeSettings.color)),
                            fontSize = marqueeSettings.fontSize.sp,
                            maxLines = 1,
                            modifier = Modifier
                                .weight(1f)
                                .basicMarquee(
                                    iterations = Int.MAX_VALUE,
                                    velocity = when (marqueeSettings.speed) {
                                        "slow" -> 30.dp
                                        "fast" -> 100.dp
                                        else -> 60.dp
                                    }
                                )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(22.dp))
                FlowRing(isRunning = isRunning) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(18.dp)
                    ) {
                        Text("♛", color = Color(0xFFFFD76A), style = MaterialTheme.typography.headlineMedium)
                        Text("∞", color = Color(0xFF16DFFF), style = MaterialTheme.typography.displayLarge)
                        Text(
                            "不限速～无限流量",
                            color = Color(0xFFFFE7A0),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            if (isRunning) "已连接" else "尚未连接",
                            color = if (isRunning) Color(0xFF29E889) else Color(0xFFB9C9E8),
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Spacer(Modifier.height(8.dp))
                        MainBottomBar(
                            displayText = displayText,
                            isRunning = isRunning,
                            isDarkTheme = true,
                            onAction = onAction,
                            modifier = Modifier.width(220.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "连接时长",
                    color = Color(0xFFB9D9FF),
                    style = MaterialTheme.typography.labelLarge
                )
                Text(
                    if (isRunning) formatConnectionDuration(connectionElapsedSeconds) else "00:00:00",
                    color = Color(0xFF16E6E8),
                    style = MaterialTheme.typography.headlineMedium
                )
                Spacer(modifier = Modifier.height(12.dp))
                LicenseTimeCard(licenseSnapshot)
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TrafficMetric("下载带宽", "1000M（最高）", Modifier.weight(1f))
                    TrafficMetric("上传带宽", "1000M（最高）", Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TrafficMetric("今日用流量", formatTrafficBytes(todayBytes), Modifier.weight(1f))
                    TrafficMetric("累计用流量", formatTrafficBytes(totalBytes), Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(12.dp))
                androidx.compose.material3.Button(
                    onClick = { showNetworkSpeedTest = true },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp)
                ) {
                    Text("网络测速", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (isRunning) "VPN 已连接" else "点击圆形按钮连接",
                    color = Color(0xFFB7A77A),
                    style = MaterialTheme.typography.bodyMedium
                )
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
                Brush.linearGradient(listOf(Color(0xFF071B43), Color(0xFF171044), Color(0xFF101A3B))),
                RoundedCornerShape(22.dp)
            )
            .border(
                1.5.dp,
                Brush.linearGradient(listOf(Color(0xFF00DFFF), Color(0xFF5C62FF), Color(0xFFC34BFF))),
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
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .background(Brush.linearGradient(listOf(Color(0xFF062B59), Color(0xFF17104A), Color(0xFF100D31))), RoundedCornerShape(18.dp))
            .height(88.dp)
            .border(1.5.dp, Brush.linearGradient(listOf(Color(0xFF00D9FF), Color(0xFF8B35FF))), RoundedCornerShape(18.dp))
            .padding(horizontal = 8.dp, vertical = 10.dp)
    ) {
        Text(label, color = Color(0xFFB8C0E2), style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(7.dp))
        Text(value, color = Color(0xFF35DFFF), style = MaterialTheme.typography.titleMedium)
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
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x553A5BFF), Color(0x22202C75), Color.Transparent),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )
            drawCircle(
                color = Color(0x553A8BFF),
                radius = radius * .88f,
                style = Stroke(width = 1.dp.toPx())
            )
            drawCircle(
                color = Color(0x665A3DAB),
                radius = radius * .78f,
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                color = Color(0x66FFD76A),
                radius = radius * .70f,
                style = Stroke(width = 1.dp.toPx())
            )
            val stroke = 6.dp.toPx()
            drawArc(
                brush = Brush.sweepGradient(
                    listOf(Color(0xFF00E5FF), Color(0xFF7865FF), Color(0xFFFFD76A), Color(0xFF00E5FF)),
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
                color = Color(0xFFFFD76A),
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
                .size(238.dp)
                .background(
                    Brush.radialGradient(listOf(Color(0xFF202B62), Color(0xFF101735), Color(0xFF080D20))),
                    RoundedCornerShape(120.dp)
                )
                .border(1.dp, Color(0x6655DFFF), RoundedCornerShape(120.dp))
        ) {
            content()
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

 
@Composable
private fun NetworkSpeedTestDialog(onDismiss: () -> Unit) {
    var isTesting by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<SpeedtestManager.NetworkSpeedTestResult?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = { if (!isTesting) onDismiss() },
        title = { Text("网络测速") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("使用 Cloudflare 测速节点测试当前网络。")
                if (isTesting) {
                    androidx.compose.material3.CircularProgressIndicator()
                    Text("正在测速，请稍候…")
                }
                result?.let {
                    Text("延迟：${it.latencyMs} ms")
                    Text("下载速度：${String.format(java.util.Locale.US, "%.2f", it.downloadMbps)} Mbps")
                    Text("上传速度：${String.format(java.util.Locale.US, "%.2f", it.uploadMbps)} Mbps")
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isTesting,
                onClick = {
                    isTesting = true
                    result = null
                    error = null
                    scope.launch {
                        try {
                            result = withContext(Dispatchers.IO) {
                                SpeedtestManager.runNetworkSpeedTest()
                            }
                        } catch (e: Exception) {
                            error = "测速失败：${e.message ?: "网络连接异常"}"
                        } finally {
                            isTesting = false
                        }
                    }
                }
            ) { Text(if (result == null) "开始测速" else "重新测速") }
        },
        dismissButton = {
            TextButton(enabled = !isTesting, onClick = onDismiss) { Text("关闭") }
        }
    )
}
