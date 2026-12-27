package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.AppBlocking
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhonelinkLock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.VpnLock
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.admin.DevicePrivilegeStatus
import com.example.data.preferences.ThemeMode
import com.example.ui.ZenUiState
import com.example.ui.components.StatusPill
import com.example.ui.components.ZenFormatters
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalZenColors

@Composable
fun SystemSetupScreen(
    uiState: ZenUiState,
    onRefreshStatus: () -> Unit,
    onToggleAntiBypass: (
        uninstall: Boolean?,
        privateDns: Boolean?,
        vpnConfig: Boolean?,
        safeBoot: Boolean?,
        chromePolicy: Boolean?,
        installApps: Boolean?
    ) -> Unit,
    onPinAlwaysOnVpn: (Boolean) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSaveAndApplyUpdate: (url: String, note: String, onOpenUrl: ((String) -> Unit)?) -> Unit,
    onClearDeviceOwner: () -> Unit,
    onCopiedMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val zenColors = LocalZenColors.current
    val isOwner = uiState.privilegeStatus == DevicePrivilegeStatus.DEVICE_OWNER
    var showRemoveOwnerDialog by remember { mutableStateOf(false) }
    var updateUrlInput by remember(uiState.settings.updateUrl) {
        mutableStateOf(uiState.settings.updateUrl)
    }
    var updateNoteInput by remember(uiState.settings.updateNote) {
        mutableStateOf(uiState.settings.updateNote)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("system_setup_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "header") {
            Column {
                Text(
                    text = "Device Owner & Hệ thống",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Khóa cấp hệ thống an toàn, tương thích app ngân hàng",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Device Owner Status Card
        item(key = "status_card") {
            Surface(
                color = if (isOwner) zenColors.safeGreenBg else MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(
                    1.dp,
                    if (isOwner) zenColors.safeGreen.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (isOwner) Icons.Rounded.VerifiedUser else Icons.Outlined.AdminPanelSettings,
                                contentDescription = null,
                                tint = if (isOwner) zenColors.safeGreen else zenColors.cautionAmber,
                                modifier = Modifier.size(28.dp)
                            )
                            Column {
                                Text(
                                    text = when (uiState.privilegeStatus) {
                                        DevicePrivilegeStatus.DEVICE_OWNER -> "Device Owner đã kích hoạt"
                                        DevicePrivilegeStatus.DEVICE_ADMIN -> "Mới ở mức Device Admin"
                                        DevicePrivilegeStatus.NONE -> "Chưa kích hoạt Device Owner"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isOwner) {
                                        "Đã mở khóa toàn bộ chức năng chặn cứng"
                                    } else {
                                        "Chạy 1 lệnh ADB bên dưới để bật khóa cứng"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = onRefreshStatus,
                        modifier = Modifier.testTag("refresh_owner_status_button")
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Kiểm tra lại trạng thái")
                    }
                }
            }
        }

        // Why NOT AccessibilityService — Banking App Safe Card
        item(key = "banking_safe") {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AccountBalance,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Không dùng AccessibilityService",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Text(
                            text = "ZenLock hoàn toàn không khai báo BIND_ACCESSIBILITY_SERVICE. Nhờ vậy các app ngân hàng (Vietcombank, Techcombank, MB Bank, BIDV, MoMo, ZaloPay...) hoạt động bình thường, không bị cảnh báo bảo mật.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        // ADB Provisioning Instructions
        item(key = "adb_guide") {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Kích hoạt Device Owner (ADB)",
                            style = MaterialTheme.typography.titleMedium
                        )
                        StatusPill(
                            text = "1 lần duy nhất",
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "1. Tạm gỡ các tài khoản Google/Samsung trong Cài đặt → Tài khoản (sau khi bật có thể đăng nhập lại bình thường).\n2. Bật Gỡ lỗi USB trên điện thoại và kết nối máy tính (hoặc dùng Shizuku / ADB).\n3. Sao chép và chạy lệnh sau:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = uiState.adbCommand,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    Button(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("ZenLock ADB", uiState.adbCommand))
                            onCopiedMessage("Đã sao chép lệnh ADB vào bộ nhớ tạm!")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("copy_adb_button")
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Sao chép lệnh ADB")
                    }
                }
            }
        }

        // Anti-bypass Device Owner Policies
        item(key = "anti_bypass") {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Chống vượt rào (Anti-Bypass)",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = if (isOwner) {
                            "Các tùy chọn dưới đây áp dụng trực tiếp bằng DevicePolicyManager."
                        } else {
                            "Kích hoạt Device Owner để bật các chính sách chống vượt rào này."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    AntiBypassRow(
                        icon = Icons.Outlined.DeleteForever,
                        title = "Chặn gỡ cài đặt ZenLock",
                        subtitle = "Ngăn xóa app khi đang trong phiên cai nghiện",
                        checked = uiState.settings.antiBypassUninstall,
                        enabled = isOwner,
                        onChange = { onToggleAntiBypass(it, null, null, null, null, null) }
                    )
                    AntiBypassRow(
                        icon = Icons.Outlined.Dns,
                        title = "Khóa đổi Private DNS",
                        subtitle = "DISALLOW_CONFIG_PRIVATE_DNS",
                        checked = uiState.settings.antiBypassPrivateDns,
                        enabled = isOwner,
                        onChange = { onToggleAntiBypass(null, it, null, null, null, null) }
                    )
                    AntiBypassRow(
                        icon = Icons.Outlined.VpnLock,
                        title = "Khóa chỉnh sửa VPN",
                        subtitle = "DISALLOW_CONFIG_VPN",
                        checked = uiState.settings.antiBypassVpnConfig,
                        enabled = isOwner,
                        onChange = { onToggleAntiBypass(null, null, it, null, null, null) }
                    )
                    AntiBypassRow(
                        icon = Icons.Outlined.Security,
                        title = "Khóa ẩn danh & SafeSearch Chrome",
                        subtitle = "Áp dụng Managed Policies cho Chrome",
                        checked = uiState.settings.antiBypassChromePolicy,
                        enabled = isOwner,
                        onChange = { onToggleAntiBypass(null, null, null, null, it, null) }
                    )
                    AntiBypassRow(
                        icon = Icons.Outlined.RestartAlt,
                        title = "Chặn khởi động Safe Boot",
                        subtitle = "DISALLOW_SAFE_BOOT",
                        checked = uiState.settings.antiBypassSafeBoot,
                        enabled = isOwner,
                        onChange = { onToggleAntiBypass(null, null, null, it, null, null) }
                    )
                    AntiBypassRow(
                        icon = Icons.Outlined.AppBlocking,
                        title = "Chặn cài ứng dụng mới",
                        subtitle = "DISALLOW_INSTALL_APPS (tránh tải trình duyệt khác)",
                        checked = uiState.settings.antiBypassInstallApps,
                        enabled = isOwner,
                        onChange = { onToggleAntiBypass(null, null, null, null, null, it) }
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onPinAlwaysOnVpn(true) },
                            enabled = isOwner,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.PhonelinkLock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Ghim VPN", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onPinAlwaysOnVpn(false) },
                            enabled = isOwner,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Bỏ ghim VPN", maxLines = 1)
                        }
                    }
                }
            }
        }

        // Update & Policy Sync Section (Google Play Creator Program compliant — uses Intent.ACTION_VIEW, no REQUEST_INSTALL_PACKAGES)
        item(key = "app_update") {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SystemUpdate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Cập nhật ứng dụng",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        StatusPill(
                            text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Text(
                        text = if (uiState.settings.lastUpdateSyncMillis > 0L) {
                            "Đồng bộ gần nhất: ${ZenFormatters.formatTime(uiState.settings.lastUpdateSyncMillis)}"
                        } else {
                            "Chỉnh sửa cấu hình hoặc dán link bản mới, rồi bấm Cập nhật để áp dụng ngay."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = updateUrlInput,
                        onValueChange = { updateUrlInput = it },
                        label = { Text("Đường dẫn tải bản mới / Google Play (https://...)") },
                        placeholder = { Text("https://example.com/ZenLock.apk") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("update_url_input")
                    )
                    OutlinedTextField(
                        value = updateNoteInput,
                        onValueChange = { updateNoteInput = it },
                        label = { Text("Ghi chú phiên bản / thay đổi") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("update_note_input")
                    )
                    Text(
                        text = "Lưu ý: Mở liên kết tải bằng trình duyệt ngoài (không dùng REQUEST_INSTALL_PACKAGES). File APK đóng gói sẵn nằm tại thư mục APK/ trong dự án.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onSaveAndApplyUpdate(updateUrlInput, updateNoteInput, null)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("apply_update_button")
                        ) {
                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Cập nhật")
                        }
                        OutlinedButton(
                            onClick = {
                                onSaveAndApplyUpdate(updateUrlInput, updateNoteInput) { url ->
                                    runCatching {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                        context.startActivity(intent)
                                    }.onFailure {
                                        onCopiedMessage("Không tìm thấy trình duyệt để mở liên kết này.")
                                    }
                                }
                            },
                            enabled = updateUrlInput.isNotBlank(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_update_url_button")
                        ) {
                            Icon(Icons.Outlined.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Tải bản mới")
                        }
                    }
                }
            }
        }

        // Appearance Theme Picker
        item(key = "theme") {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Giao diện", style = MaterialTheme.typography.titleMedium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = uiState.settings.themeMode == mode,
                                onClick = { onSelectTheme(mode) },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                }
            }
        }

        // Safe Device Owner removal
        if (isOwner) {
            item(key = "remove_owner") {
                OutlinedButton(
                    onClick = { showRemoveOwnerDialog = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.tertiary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("remove_owner_button")
                ) {
                    Text("Gỡ quyền Device Owner an toàn & mở lại toàn bộ app")
                }
            }
        }
    }

    if (showRemoveOwnerDialog) {
        AlertDialog(
            onDismissRequest = { showRemoveOwnerDialog = false },
            title = { Text("Gỡ quyền Device Owner?") },
            text = {
                Text("ZenLock sẽ tự động mở lại tất cả ứng dụng đang khóa, gỡ mọi giới hạn chống vượt rào và trả lại toàn quyền kiểm soát cho bạn.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRemoveOwnerDialog = false
                        onClearDeviceOwner()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary)
                ) {
                    Text("Xác nhận gỡ")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveOwnerDialog = false }) {
                    Text("Hủy")
                }
            }
        )
    }
}

@Composable
private fun AntiBypassRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked && enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onChange
        )
    }
}
