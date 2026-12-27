package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.GppGood
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.NoAdultContent
import androidx.compose.material.icons.outlined.PublicOff
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.admin.DevicePrivilegeStatus
import com.example.data.preferences.DnsProvider
import com.example.ui.ZenUiState
import com.example.ui.components.StatusPill
import com.example.ui.components.ZenHeroBanner
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalZenColors

@Composable
fun WebShieldScreen(
    uiState: ZenUiState,
    onToggleVpnShield: (Boolean) -> Unit,
    onSelectDnsProvider: (DnsProvider) -> Unit,
    onApplyPrivateDns: () -> Unit,
    onApplyChromePolicies: () -> Unit,
    onToggleCategory: (adult: Boolean?, gambling: Boolean?, malware: Boolean?, social: Boolean?) -> Unit,
    onAddCustomDomain: (String) -> Unit,
    onToggleCustomDomain: (String, Boolean) -> Unit,
    onRemoveCustomDomain: (String) -> Unit,
    onTestDomain: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val zenColors = LocalZenColors.current
    val isOwner = uiState.privilegeStatus == DevicePrivilegeStatus.DEVICE_OWNER
    var newDomainText by remember { mutableStateOf("") }
    var testDomainText by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("web_shield_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "header") {
            Column {
                Text(
                    text = "Chặn Web 18+",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Lọc DNS nội bộ & chính sách Device Owner — không ảnh hưởng app ngân hàng",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item(key = "hero") {
            val shieldOn = uiState.isVpnRunning || uiState.privateDnsHostActive != null
            ZenHeroBanner(
                imageRes = R.drawable.img_web_shield_1798406080623,
                contentDescription = "Khiên bảo vệ tinh thần khỏi nội dung độc hại",
                badgeText = if (shieldOn) "Khiên đang bảo vệ" else "Chưa bật khiên DNS",
                badgeIcon = Icons.Rounded.Shield,
                badgeContainerColor = if (shieldOn) zenColors.safeGreenBg else zenColors.cautionAmberBg,
                badgeContentColor = if (shieldOn) zenColors.safeGreen else zenColors.cautionAmber,
                title = "${uiState.activeRuleCount} quy tắc chặn",
                subtitle = if (uiState.isVpnRunning) {
                    "Split-tunnel DNS đang chạy • Chỉ lọc truy vấn DNS, 100% app ngân hàng an toàn"
                } else {
                    "Bật công tắc bên dưới để chặn triệt để trang người lớn, cờ bạc, lừa đảo"
                },
                scrimStartColor = MaterialTheme.colorScheme.surface,
                textColor = MaterialTheme.colorScheme.onSurface,
                subtextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                height = 158.dp
            )
        }

        // Master Local DNS Shield switch
        item(key = "master_vpn") {
            Surface(
                color = if (uiState.isVpnRunning) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.surface
                },
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(
                    1.dp,
                    if (uiState.isVpnRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Khiên lọc DNS cục bộ (VPN)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Hoạt động trên mọi trình duyệt • Không đọc dữ liệu HTTPS • Không dùng AccessibilityService",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = uiState.isVpnRunning,
                        onCheckedChange = onToggleVpnShield,
                        modifier = Modifier.testTag("master_vpn_switch")
                    )
                }
            }
        }

        // Device Owner System-Wide Enforcement
        item(key = "device_owner_enforcement") {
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
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.VerifiedUser,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Chặn triệt để cấp Device Owner",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        StatusPill(
                            text = if (isOwner) "Sẵn sàng" else "Cần Owner",
                            containerColor = if (isOwner) zenColors.safeGreenBg else zenColors.cautionAmberBg,
                            contentColor = if (isOwner) zenColors.safeGreen else zenColors.cautionAmber
                        )
                    }
                    Text(
                        text = if (uiState.privateDnsHostActive != null) {
                            "Private DNS hiện tại: ${uiState.privateDnsHostActive}"
                        } else {
                            "Ép Private DNS toàn hệ thống và tắt chế độ Ẩn danh Chrome để không thể vượt rào."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onApplyPrivateDns,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("apply_private_dns_button")
                        ) {
                            Text("Ép Private DNS", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onApplyChromePolicies,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("apply_chrome_policy_button")
                        ) {
                            Text("Khóa ẩn danh", maxLines = 1)
                        }
                    }
                }
            }
        }

        // Category Switches
        item(key = "categories_card") {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Danh mục lọc nội dung",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    CategorySwitchRow(
                        icon = Icons.Outlined.NoAdultContent,
                        title = "Nội dung người lớn (18+)",
                        subtitle = "Chặn web khiêu dâm, tên miền .xxx/.adult và từ khóa 18+",
                        checked = uiState.settings.blockAdult,
                        testTag = "toggle_block_adult",
                        onChange = { onToggleCategory(it, null, null, null) }
                    )
                    CategorySwitchRow(
                        icon = Icons.Outlined.Block,
                        title = "Cờ bạc & cá cược",
                        subtitle = "Chặn nhà cái, casino trực tuyến, cá độ",
                        checked = uiState.settings.blockGambling,
                        testTag = "toggle_block_gambling",
                        onChange = { onToggleCategory(null, it, null, null) }
                    )
                    CategorySwitchRow(
                        icon = Icons.Outlined.Security,
                        title = "Trang lừa đảo & mã độc",
                        subtitle = "Ngăn chặn tên miền phishing đánh cắp tài khoản",
                        checked = uiState.settings.blockMalware,
                        testTag = "toggle_block_malware",
                        onChange = { onToggleCategory(null, null, it, null) }
                    )
                    CategorySwitchRow(
                        icon = Icons.Outlined.Groups,
                        title = "Mạng xã hội gây nghiện",
                        subtitle = "Tùy chọn chặn TikTok, Facebook, Instagram, Reddit",
                        checked = uiState.settings.blockSocial,
                        testTag = "toggle_block_social",
                        onChange = { onToggleCategory(null, null, null, it) }
                    )
                }
            }
        }

        // Family-Safe DNS Provider Selection
        item(key = "dns_providers") {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Dns,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Máy chủ Family DNS",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    DnsProvider.entries.forEach { provider ->
                        val selected = uiState.settings.dnsProvider == provider
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectDnsProvider(provider) }
                                .padding(vertical = 8.dp)
                                .testTag("dns_provider_${provider.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = { onSelectDnsProvider(provider) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = provider.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${provider.primaryIp} • ${provider.privateDnsHost}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = provider.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Interactive Domain Tester
        item(key = "domain_tester") {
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
                    Text(
                        text = "Kiểm tra nhanh tên miền",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = testDomainText,
                            onValueChange = { testDomainText = it },
                            placeholder = { Text("vd: vietcombank.com.vn") },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("domain_test_input")
                        )
                        Button(
                            onClick = { onTestDomain(testDomainText) },
                            modifier = Modifier.testTag("domain_test_button")
                        ) {
                            Text("Thử")
                        }
                    }
                    uiState.domainCheckResult?.takeIf { it.normalizedDomain.isNotBlank() }?.let { res ->
                        Surface(
                            color = if (res.isBlocked) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                zenColors.safeGreenBg
                            },
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (res.isBlocked) Icons.Outlined.PublicOff else Icons.Outlined.GppGood,
                                    contentDescription = null,
                                    tint = if (res.isBlocked) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        zenColors.safeGreen
                                    }
                                )
                                Column {
                                    Text(
                                        text = "${res.normalizedDomain} • ${if (res.isBlocked) "ĐÃ CHẶN" else "AN TOÀN"}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (res.isBlocked) {
                                            MaterialTheme.colorScheme.onTertiaryContainer
                                        } else {
                                            zenColors.safeGreen
                                        }
                                    )
                                    Text(
                                        text = res.reason,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (res.isBlocked) {
                                            MaterialTheme.colorScheme.onTertiaryContainer
                                        } else {
                                            zenColors.safeGreen
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Custom Blocklist Manager
        item(key = "custom_blocklist_header") {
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
                    Text(
                        text = "Danh sách chặn tùy chỉnh (${uiState.customDomains.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newDomainText,
                            onValueChange = { newDomainText = it },
                            placeholder = { Text("Thêm tên miền cần chặn...") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("custom_domain_input")
                        )
                        Button(
                            onClick = {
                                if (newDomainText.isNotBlank()) {
                                    onAddCustomDomain(newDomainText)
                                    newDomainText = ""
                                }
                            },
                            modifier = Modifier.testTag("add_custom_domain_button")
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Thêm")
                        }
                    }
                    if (uiState.customDomains.isEmpty()) {
                        Text(
                            text = "Bạn có thể thêm bất kỳ trang web gây xao nhãng nào muốn chặn thêm ngoài bộ lọc 18+ có sẵn.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        items(uiState.customDomains, key = { "custom_${it.domain}" }) { item ->
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = if (item.isEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = item.domain,
                        style = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMono),
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Switch(
                        checked = item.isEnabled,
                        onCheckedChange = { onToggleCustomDomain(item.domain, it) }
                    )
                    IconButton(onClick = { onRemoveCustomDomain(item.domain) }) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Xóa ${item.domain}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategorySwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
