package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.ProtectionLogEntity
import com.example.ui.ZenUiState
import com.example.ui.components.ZenFormatters
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalZenColors
import kotlinx.coroutines.delay

@Composable
fun WellnessScreen(
    uiState: ZenUiState,
    onResetStreak: () -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val zenColors = LocalZenColors.current
    val streakDays = ZenFormatters.computeStreakDays(
        uiState.settings.streakStartMillis,
        uiState.nowMillis
    )
    val streakHours = ((uiState.nowMillis - uiState.settings.streakStartMillis).coerceAtLeast(0L) / 3_600_000L) % 24
    val goalDays = when {
        streakDays < 7 -> 7
        streakDays < 30 -> 30
        streakDays < 90 -> 90
        else -> 365
    }
    val progress = (streakDays.toFloat() / goalDays.toFloat()).coerceIn(0.06f, 1f)

    var breathingActive by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("wellness_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "header") {
            Column {
                Text(
                    text = "Sức khỏe tinh thần",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Mỗi lần dừng lại trước cám dỗ là một lần tâm trí mạnh hơn",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Serene Streak Ring Card
        item(key = "streak_ring") {
            val primaryColor = MaterialTheme.colorScheme.primary
            val trackColor = MaterialTheme.colorScheme.surfaceVariant
            val glowColor = MaterialTheme.colorScheme.primaryContainer

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier.size(188.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeWidth = 14.dp.toPx()
                            drawCircle(color = glowColor.copy(alpha = 0.25f), radius = size.minDimension * 0.48f)
                            drawCircle(
                                color = trackColor,
                                radius = (size.minDimension - strokeWidth) / 2f,
                                style = Stroke(width = strokeWidth)
                            )
                            drawArc(
                                color = primaryColor,
                                startAngle = -90f,
                                sweepAngle = progress * 360f,
                                useCenter = false,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$streakDays",
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "ngày tỉnh thức",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "+$streakHours giờ • mục tiêu $goalDays ngày",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SummaryStat(
                            value = "${uiState.settings.totalWebBlockedCount}",
                            label = "Truy vấn đã chặn",
                            modifier = Modifier.weight(1f)
                        )
                        SummaryStat(
                            value = "${uiState.settings.totalSessionsCompleted}",
                            label = "Phiên cai nghiện",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    TextButton(
                        onClick = { showResetDialog = true },
                        modifier = Modifier.testTag("reset_streak_button")
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Bắt đầu lại chuỗi")
                    }
                }
            }
        }

        // Urge Surfing 4-4-6 Breathing Card
        item(key = "breathing_card") {
            BreathingUrgeCard(
                active = breathingActive,
                onToggle = { breathingActive = !breathingActive }
            )
        }

        // Daily Mental Health Guidance
        item(key = "guidance") {
            Surface(
                color = zenColors.safeGreenBg.copy(alpha = 0.65f),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Spa,
                        contentDescription = null,
                        tint = zenColors.safeGreen,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text(
                            text = "Quy tắc 5 phút khi thấy bồn chồn",
                            style = MaterialTheme.typography.titleMedium,
                            color = zenColors.safeGreen
                        )
                        Text(
                            text = "Cảm giác thèm lướt điện thoại hoặc xem nội dung không lành mạnh thường chỉ kéo dài 3–5 phút. Hãy hít thở sâu, uống một cốc nước hoặc đứng dậy đi bộ ngắn.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Protection Log Header
        item(key = "log_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Nhật ký bảo vệ (${uiState.recentLogs.size})",
                    style = MaterialTheme.typography.titleMedium
                )
                if (uiState.recentLogs.isNotEmpty()) {
                    TextButton(onClick = onClearLogs) {
                        Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Xóa")
                    }
                }
            }
        }

        if (uiState.recentLogs.isEmpty()) {
            item(key = "log_empty") {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SelfImprovement,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Chưa có sự kiện nào",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Các lần khóa ứng dụng và chặn web sẽ hiển thị tại đây.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(uiState.recentLogs, key = { it.id }) { log ->
                LogRow(log)
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Bắt đầu lại chuỗi ngày?") },
            text = {
                Text("Đừng tự trách mình nếu có lúc sơ suất. Hãy nhấn xác nhận để bắt đầu một hành trình tỉnh thức mới từ hôm nay.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetDialog = false
                        onResetStreak()
                    }
                ) {
                    Text("Bắt đầu lại")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Giữ nguyên")
                }
            }
        )
    }
}

@Composable
private fun SummaryStat(value: String, label: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BreathingUrgeCard(
    active: Boolean,
    onToggle: () -> Unit
) {
    var phaseSecond by remember(active) { mutableIntStateOf(0) }
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        while (true) {
            delay(1_000L)
            phaseSecond = (phaseSecond + 1) % 14 // 4s inhale + 4s hold + 6s exhale
        }
    }

    val phaseText = when {
        !active -> "Bài tập thở cắt cơn 4-4-6"
        phaseSecond < 4 -> "Hít vào chậm rãi (${4 - phaseSecond}s)"
        phaseSecond < 8 -> "Giữ hơi nhẹ nhàng (${8 - phaseSecond}s)"
        else -> "Thở ra thả lỏng (${14 - phaseSecond}s)"
    }

    val infinite = rememberInfiniteTransition(label = "breath")
    val pulse by infinite.animateFloat(
        initialValue = 0.55f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val scale = if (active) pulse else 0.6f
    val circleColor = MaterialTheme.colorScheme.primary

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier.size(72.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(color = circleColor.copy(alpha = 0.14f), radius = size.minDimension * 0.48f)
                    drawCircle(color = circleColor.copy(alpha = 0.35f), radius = size.minDimension * 0.46f * scale)
                    drawCircle(color = circleColor, radius = size.minDimension * 0.24f * scale)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = phaseText,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = if (active) {
                        "Tập trung vào nhịp thở cho tới khi cơn thôi thúc lắng xuống"
                    } else {
                        "Thực hiện 1 phút khi bạn thấy muốn mở khóa app sớm"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                if (active) {
                    OutlinedButton(onClick = onToggle, modifier = Modifier.testTag("toggle_breath_button")) {
                        Text("Dừng")
                    }
                } else {
                    Button(onClick = onToggle, modifier = Modifier.testTag("toggle_breath_button")) {
                        Text("Bắt đầu thở")
                    }
                }
            }
        }
    }
}

@Composable
private fun LogRow(log: ProtectionLogEntity) {
    val icon = when (log.eventType) {
        "APP_LOCKED" -> Icons.Outlined.Lock
        "APP_UNLOCKED" -> Icons.Outlined.LockOpen
        "WEB_BLOCKED" -> Icons.Outlined.Shield
        "POLICY_APPLIED" -> Icons.Outlined.VerifiedUser
        else -> Icons.Outlined.Spa
    }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(text = log.title, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = log.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = ZenFormatters.formatTime(log.timestampMillis),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
