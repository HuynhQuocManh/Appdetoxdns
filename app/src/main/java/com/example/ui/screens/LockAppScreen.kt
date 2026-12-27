package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.admin.DevicePrivilegeStatus
import com.example.data.apps.AppCategory
import com.example.data.apps.InstalledAppInfo
import com.example.data.local.LockedAppEntity
import com.example.ui.ZenUiState
import com.example.ui.components.AppIconBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.ZenFormatters
import com.example.ui.components.ZenHeroBanner
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalZenColors
import java.util.Locale

private val LockPresets = listOf(
    15L * 60_000L to "15 phút",
    30L * 60_000L to "30 phút",
    60L * 60_000L to "1 giờ",
    2L * 3_600_000L to "2 giờ",
    4L * 3_600_000L to "4 giờ",
    8L * 3_600_000L to "8 giờ",
    24L * 3_600_000L to "24 giờ",
    3L * 86_400_000L to "3 ngày",
    7L * 86_400_000L to "7 ngày",
    30L * 86_400_000L to "30 ngày"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LockAppScreen(
    uiState: ZenUiState,
    onSearchChange: (String) -> Unit,
    onCategorySelect: (AppCategory) -> Unit,
    onTogglePackage: (String) -> Unit,
    onQuickSelectDistracting: () -> Unit,
    onClearSelection: () -> Unit,
    onConfirmLock: (durationMillis: Long, strictMode: Boolean, hideApps: Boolean) -> Unit,
    onUnlockApp: (LockedAppEntity) -> Unit,
    onExtendLock: (LockedAppEntity, Long) -> Unit,
    onOpenSetupTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val zenColors = LocalZenColors.current
    var showLockSheet by remember { mutableStateOf(false) }

    val lockedMap = remember(uiState.lockedApps) {
        uiState.lockedApps.associateBy { it.packageName }
    }
    val iconMap = remember(uiState.installedApps) {
        uiState.installedApps.associate { it.packageName to it.icon }
    }

    val filteredApps = remember(
        uiState.installedApps,
        uiState.searchQuery,
        uiState.selectedCategory
    ) {
        val q = uiState.searchQuery.trim().lowercase(Locale.getDefault())
        uiState.installedApps.filter { app ->
            val matchCategory = uiState.selectedCategory == AppCategory.ALL || app.category == uiState.selectedCategory
            val matchQuery = q.isEmpty() ||
                app.label.lowercase(Locale.getDefault()).contains(q) ||
                app.packageName.lowercase(Locale.getDefault()).contains(q)
            matchCategory && matchQuery
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("lock_app_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = if (uiState.selectedPackages.isNotEmpty()) 112.dp else 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Greeting & Device Owner badge
            item(key = "header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ZenLock",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Chọn app cần khóa · Bảo vệ tâm trí",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        onClick = onOpenSetupTab,
                        shape = RoundedCornerShape(999.dp),
                        color = when (uiState.privilegeStatus) {
                            DevicePrivilegeStatus.DEVICE_OWNER -> zenColors.safeGreenBg
                            else -> zenColors.cautionAmberBg
                        },
                        modifier = Modifier.testTag("device_owner_status_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (uiState.privilegeStatus == DevicePrivilegeStatus.DEVICE_OWNER) {
                                    Icons.Rounded.VerifiedUser
                                } else {
                                    Icons.Outlined.AdminPanelSettings
                                },
                                contentDescription = "Trạng thái Device Owner",
                                tint = if (uiState.privilegeStatus == DevicePrivilegeStatus.DEVICE_OWNER) {
                                    zenColors.safeGreen
                                } else {
                                    zenColors.cautionAmber
                                },
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = when (uiState.privilegeStatus) {
                                    DevicePrivilegeStatus.DEVICE_OWNER -> "Device Owner"
                                    DevicePrivilegeStatus.DEVICE_ADMIN -> "Device Admin"
                                    DevicePrivilegeStatus.NONE -> "Cài Owner"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (uiState.privilegeStatus == DevicePrivilegeStatus.DEVICE_OWNER) {
                                    zenColors.safeGreen
                                } else {
                                    zenColors.cautionAmber
                                },
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Serene Hero Banner
            item(key = "hero") {
                val streakDays = ZenFormatters.computeStreakDays(
                    uiState.settings.streakStartMillis,
                    uiState.nowMillis
                )
                ZenHeroBanner(
                    imageRes = R.drawable.img_zen_sanctuary_1798406080925,
                    contentDescription = "Không gian thiền tĩnh ZenLock",
                    badgeText = "Không Accessibility · An toàn ngân hàng",
                    badgeIcon = Icons.Rounded.Shield,
                    badgeContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f),
                    badgeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    title = if (uiState.lockedApps.isNotEmpty()) {
                        "Đang khóa ${uiState.lockedApps.size} ứng dụng"
                    } else {
                        "Chuỗi $streakDays ngày tỉnh thức"
                    },
                    subtitle = if (uiState.isVpnRunning || uiState.privateDnsHostActive != null) {
                        "Khiên chặn web 18+ đang bảo vệ • ${uiState.activeRuleCount} quy tắc"
                    } else {
                        "Chạm chọn ứng dụng bên dưới và đặt giờ khóa ngay"
                    },
                    scrimStartColor = MaterialTheme.colorScheme.surface,
                    textColor = MaterialTheme.colorScheme.onSurface,
                    subtextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    height = 152.dp
                )
            }

            // Compact live metrics strip
            item(key = "metrics") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricMiniCard(
                        label = "App đang khóa",
                        value = "${uiState.lockedApps.size}",
                        icon = Icons.Outlined.Lock,
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    MetricMiniCard(
                        label = "Web đã chặn",
                        value = "${uiState.settings.totalWebBlockedCount}",
                        icon = Icons.Outlined.Shield,
                        accent = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f)
                    )
                    MetricMiniCard(
                        label = "Phiên hoàn tất",
                        value = "${uiState.settings.totalSessionsCompleted}",
                        icon = Icons.Outlined.CheckCircle,
                        accent = zenColors.safeGreen,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Active Lock Session Section
            if (uiState.lockedApps.isNotEmpty()) {
                item(key = "active_locks_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Đang tạm khóa (${uiState.lockedApps.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        StatusPill(
                            text = if (uiState.privilegeStatus == DevicePrivilegeStatus.DEVICE_OWNER) {
                                "Khóa cấp hệ thống"
                            } else {
                                "Chế độ hẹn giờ"
                            },
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            icon = Icons.Rounded.Lock
                        )
                    }
                }
                items(uiState.lockedApps, key = { "locked_${it.packageName}" }) { locked ->
                    ActiveLockCard(
                        locked = locked,
                        icon = iconMap[locked.packageName],
                        nowMillis = uiState.nowMillis,
                        cooldownTargetPkg = uiState.settings.emergencyCooldownTargetPkg,
                        cooldownUntilMillis = uiState.settings.emergencyCooldownUntilMillis,
                        onUnlock = { onUnlockApp(locked) },
                        onExtend = { onExtendLock(locked, 3_600_000L) }
                    )
                }
            }

            // Picker Section Header & Quick Select
            item(key = "picker_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Chọn ứng dụng để khóa",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "App ngân hàng tự động được bảo vệ, không bị khóa nhầm",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = onQuickSelectDistracting,
                        modifier = Modifier.testTag("quick_select_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Chọn nhanh")
                    }
                }
            }

            // Search bar
            item(key = "search_bar") {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Tìm ứng dụng (TikTok, Facebook, Chrome...)") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "Tìm kiếm"
                        )
                    },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Xóa tìm kiếm")
                            }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("app_search_input")
                )
            }

            // Category Filter Chips
            item(key = "categories") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppCategory.entries.forEach { category ->
                        val selected = uiState.selectedCategory == category
                        FilterChip(
                            selected = selected,
                            onClick = { onCategorySelect(category) },
                            label = { Text(category.label) },
                            leadingIcon = if (selected) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("category_chip_${category.name.lowercase()}")
                        )
                    }
                }
            }

            // Installed apps list
            if (uiState.isLoadingApps) {
                item(key = "loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(strokeWidth = 3.dp)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Đang tải danh sách ứng dụng...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else if (filteredApps.isEmpty()) {
                item(key = "empty_apps") {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FilterList,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Không có ứng dụng phù hợp",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Hãy thử đổi bộ lọc hoặc xóa từ khóa tìm kiếm",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredApps, key = { it.packageName }) { app ->
                    val isLocked = app.packageName in lockedMap
                    val isSelected = app.packageName in uiState.selectedPackages
                    AppSelectRow(
                        app = app,
                        isLocked = isLocked,
                        isSelected = isSelected,
                        onToggle = {
                            if (!app.isProtectedSystem && !isLocked) {
                                onTogglePackage(app.packageName)
                            }
                        }
                    )
                }
            }
        }

        // Sticky floating action bar when apps are selected
        AnimatedVisibility(
            visible = uiState.selectedPackages.isNotEmpty(),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Đã chọn ${uiState.selectedPackages.size} ứng dụng",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Text(
                            text = "Chạm để cài thời gian khóa",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onClearSelection,
                            modifier = Modifier.testTag("clear_selection_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Bỏ chọn",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        Button(
                            onClick = { showLockSheet = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.primary
                            ),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.testTag("open_lock_duration_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Khóa ngay")
                        }
                    }
                }
            }
        }
    }

    if (showLockSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showLockSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            LockDurationSheetContent(
                selectedCount = uiState.selectedPackages.size,
                isDeviceOwner = uiState.privilegeStatus == DevicePrivilegeStatus.DEVICE_OWNER,
                onCancel = { showLockSheet = false },
                onConfirm = { durationMillis, strictMode, hideApps ->
                    showLockSheet = false
                    onConfirmLock(durationMillis, strictMode, hideApps)
                }
            )
        }
    }
}

@Composable
private fun MetricMiniCard(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ActiveLockCard(
    locked: LockedAppEntity,
    icon: android.graphics.drawable.Drawable?,
    nowMillis: Long,
    cooldownTargetPkg: String?,
    cooldownUntilMillis: Long,
    onUnlock: () -> Unit,
    onExtend: () -> Unit
) {
    val zenColors = LocalZenColors.current
    val remaining = (locked.unlockAtMillis - nowMillis).coerceAtLeast(0L)
    val totalDuration = (locked.unlockAtMillis - locked.lockedAtMillis).coerceAtLeast(1L)
    val progress = ((nowMillis - locked.lockedAtMillis).toFloat() / totalDuration.toFloat()).coerceIn(0f, 1f)
    val isCooldownRunning = cooldownTargetPkg == locked.packageName && cooldownUntilMillis > nowMillis
    val isCooldownReady = cooldownTargetPkg == locked.packageName && cooldownUntilMillis in 1..nowMillis

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_lock_card_${locked.packageName}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppIconBadge(
                    drawable = icon,
                    label = locked.appLabel,
                    size = 44.dp,
                    alpha = 0.55f
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = locked.appLabel,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = ZenFormatters.formatCountdown(remaining),
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (locked.strictMode) {
                            StatusPill(
                                text = "Nghiêm ngặt",
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        if (locked.hideApp) {
                            Icon(
                                imageVector = Icons.Outlined.VisibilityOff,
                                contentDescription = "Đang ẩn app",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isCooldownRunning) {
                        "Đang chờ suy ngẫm: ${ZenFormatters.formatCountdown(cooldownUntilMillis - nowMillis)}"
                    } else {
                        "Mở lúc ${ZenFormatters.formatTime(locked.unlockAtMillis)}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isCooldownRunning) zenColors.cautionAmber else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = onExtend,
                        modifier = Modifier.testTag("extend_lock_${locked.packageName}")
                    ) {
                        Text("+1 giờ")
                    }
                    TextButton(
                        onClick = onUnlock,
                        enabled = !isCooldownRunning,
                        modifier = Modifier.testTag("unlock_app_${locked.packageName}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LockOpen,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            when {
                                isCooldownReady -> "Mở ngay"
                                locked.strictMode -> "Mở sớm"
                                else -> "Mở khóa"
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppSelectRow(
    app: InstalledAppInfo,
    isLocked: Boolean,
    isSelected: Boolean,
    onToggle: () -> Unit
) {
    val zenColors = LocalZenColors.current
    val enabled = !app.isProtectedSystem && !isLocked

    Surface(
        color = when {
            isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.surface
        },
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(enabled = enabled, onClick = onToggle)
            .testTag("app_row_${app.packageName}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AppIconBadge(
                drawable = app.icon,
                label = app.label,
                size = 44.dp,
                alpha = if (isLocked || app.isProtectedSystem) 0.5f else 1f
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Text(
                        text = app.category.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (app.isBankingSafe) {
                        StatusPill(
                            text = "An toàn",
                            containerColor = zenColors.safeGreenBg,
                            contentColor = zenColors.safeGreen,
                            icon = Icons.Outlined.AccountBalance
                        )
                    } else if (app.isProtectedSystem) {
                        StatusPill(
                            text = "Hệ thống",
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (isLocked) {
                        StatusPill(
                            text = "Đang khóa",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            icon = Icons.Rounded.Lock
                        )
                    }
                }
            }

            if (enabled) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Đã chọn",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LockDurationSheetContent(
    selectedCount: Int,
    isDeviceOwner: Boolean,
    onCancel: () -> Unit,
    onConfirm: (durationMillis: Long, strictMode: Boolean, hideApps: Boolean) -> Unit
) {
    var selectedDuration by remember { mutableLongStateOf(60L * 60_000L) }
    var customHoursText by remember { mutableStateOf("") }
    var strictMode by remember { mutableStateOf(true) }
    var hideApps by remember { mutableStateOf(false) }

    val effectiveDuration = customHoursText.toIntOrNull()?.takeIf { it in 1..720 }?.let {
        it * 3_600_000L
    } ?: selectedDuration

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Timer,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Column {
                Text(
                    text = "Cài thời gian khóa ($selectedCount app)",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = if (isDeviceOwner) {
                        "Device Owner sẽ tạm ngưng app ở cấp hệ thống"
                    } else {
                        "Lịch khóa sẽ lưu sẵn và kích hoạt ngay khi bật Device Owner"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LockPresets.forEach { (millis, label) ->
                val active = customHoursText.isBlank() && selectedDuration == millis
                FilterChip(
                    selected = active,
                    onClick = {
                        customHoursText = ""
                        selectedDuration = millis
                    },
                    label = { Text(label) }
                )
            }
        }

        OutlinedTextField(
            value = customHoursText,
            onValueChange = { value ->
                if (value.all { it.isDigit() } && value.length <= 3) {
                    customHoursText = value
                }
            },
            label = { Text("Hoặc nhập số giờ tùy chỉnh (1 - 720)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = "Chế độ nghiêm ngặt",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Yêu cầu chờ 3 phút suy ngẫm nếu muốn mở khóa sớm",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = strictMode,
                onCheckedChange = { strictMode = it },
                modifier = Modifier.testTag("strict_mode_switch")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = "Ẩn hoàn toàn biểu tượng app",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Dùng setApplicationHidden (cần Device Owner)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = hideApps,
                onCheckedChange = { hideApps = it },
                enabled = isDeviceOwner,
                modifier = Modifier.testTag("hide_app_switch")
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.weight(1f)
            ) {
                Text("Hủy")
            }
            Button(
                onClick = { onConfirm(effectiveDuration, strictMode, hideApps) },
                modifier = Modifier
                    .weight(1.4f)
                    .testTag("confirm_lock_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Khóa ${ZenFormatters.formatDurationLabel(effectiveDuration)}")
            }
        }
    }
}
