package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import com.v2ray.ang.AppConfig
import com.v2ray.ang.helper.MessageHelper
import com.v2ray.ang.util.Utils
import com.v2ray.ang.handler.MmkvManager
import kotlinx.coroutines.delay
import java.time.LocalDate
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.dto.entities.ProfileItem
import com.v2ray.ang.ui.mobile.compose.LocalDarkTheme
import com.v2ray.ang.ui.mobile.compose.QRCodeDialog
import com.v2ray.ang.ui.mobile.compose.SubscriptionUpdateDialog
import com.v2ray.ang.ui.mobile.main.MainAction
import com.v2ray.ang.vm.MainViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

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
    val displayText = mainViewModel.formatStatus(uiState.status)
    val selectedGuid = uiState.selectedGuid
    val doubleColumnDisplay = uiState.doubleColumnDisplay
    val confirmRemove = uiState.confirmRemove
    val shareQRCodeBitmap = uiState.shareQRCodeBitmap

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
                val payload = intent.getStringExtra("content").orEmpty()
                val delta = payload.split(';').sumOf { entry ->
                    val parts = entry.split(',', limit = 3)
                    if (parts.size == 3) parts[2].toLongOrNull()?.coerceAtLeast(0L) ?: 0L else 0L
                }
                if (delta > 0L) {
                    todayBytes += delta
                    totalBytes += delta
                    MmkvManager.encodeSettings("nightglow_traffic_today", todayBytes)
                    MmkvManager.encodeSettings("nightglow_traffic_total", totalBytes)
                    MmkvManager.encodeSettings("nightglow_traffic_day", LocalDate.now().toString())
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
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 18.dp)
            ) {
                Text(
                    text = "夜光宝盒VPN",
                    color = Color(0xFFFFD978),
                    style = MaterialTheme.typography.headlineMedium
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text("NIGHT GLOW • SECURE CONNECTION", color = Color(0xFF9BA7D8), style = MaterialTheme.typography.labelSmall)
                Spacer(modifier = Modifier.height(16.dp))
                Text("无限流量", color = Color(0xFFFFE7A0), style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(18.dp))
                FlowRing(isRunning = isRunning) {
                    MainBottomBar(
                        displayText = displayText,
                        isRunning = isRunning,
                        isDarkTheme = true,
                        onAction = onAction,
                        modifier = Modifier.width(170.dp)
                    )
                }
                Spacer(modifier = Modifier.height(22.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TrafficMetric("下载带宽", "1000M（最高）", Modifier.weight(1f))
                    TrafficMetric("上传带宽", "1000M（最高）", Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TrafficMetric("今日用流量", formatTrafficBytes(todayBytes), Modifier.weight(1f))
                    TrafficMetric("累计用流量", formatTrafficBytes(totalBytes), Modifier.weight(1f))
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

@Composable
private fun TrafficMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .background(Brush.linearGradient(listOf(Color(0xFF25294D), Color(0xFF151A35))), RoundedCornerShape(18.dp))
            .border(1.dp, Color(0xFFB9974B).copy(alpha = .55f), RoundedCornerShape(18.dp))
            .padding(horizontal = 8.dp, vertical = 14.dp)
    ) {
        Text(label, color = Color(0xFFB8C0E2), style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(7.dp))
        Text(value, color = Color(0xFFFFD76A), style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun FlowRing(isRunning: Boolean, content: @Composable () -> Unit) {
    val transition = rememberInfiniteTransition(label = "nightglow-ring")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isRunning) 2600 else 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring-rotation"
    )
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(244.dp)) {
        Canvas(modifier = Modifier.size(244.dp)) {
            val stroke = 5.dp.toPx()
            drawCircle(
                color = Color(0xFF4A3A19),
                radius = size.minDimension / 2 - stroke,
                style = Stroke(width = 2.dp.toPx())
            )
            drawArc(
                color = Color(0xFFFFD76A),
                startAngle = rotation,
                sweepAngle = 112f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = Color(0xFF9A7025),
                startAngle = rotation + 180f,
                sweepAngle = 72f,
                useCenter = false,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        content()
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
