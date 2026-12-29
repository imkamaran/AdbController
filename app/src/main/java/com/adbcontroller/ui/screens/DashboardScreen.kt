package com.adbcontroller.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.outlined.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.adbcontroller.ui.components.AccentColors
import com.adbcontroller.ui.components.ConfirmDialog
import com.adbcontroller.ui.components.FunctionButton
import com.adbcontroller.ui.components.SectionHeader
import com.adbcontroller.viewmodel.DeviceInfo
import com.adbcontroller.viewmodel.DeviceViewModel

private data class DashboardAction(
    val id: String,
    val icon: ImageVector,
    val label: String,
    val destructive: Boolean = false,
    val onClick: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: DeviceViewModel,
    onNavigate: (String) -> Unit,
    onDisconnect: () -> Unit
) {
    val deviceInfo by viewModel.deviceInfo.collectAsState()
    val address by viewModel.connectedAddress.collectAsState()
    var showRebootDialog by remember { mutableStateOf(false) }
    var showDisconnectConfirm by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }

    val apkPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.installApk(it) }
    }

    val control = listOf(
        DashboardAction("remote", Icons.Outlined.TouchApp, "Remote Control") { onNavigate("remote") },
        DashboardAction("shell", Icons.Outlined.Terminal, "Shell") { onNavigate("shell") },
        DashboardAction("quick_settings", Icons.Outlined.Tune, "Quick Settings") { onNavigate("quick_settings") },
        DashboardAction("screenshot", Icons.Outlined.Screenshot, "Screenshot") { onNavigate("screenshot") }
    )
    val manage = listOf(
        DashboardAction("packages", Icons.Outlined.Apps, "Apps") { onNavigate("packages") },
        DashboardAction("install", Icons.Outlined.InstallMobile, "Install APK") {
            apkPicker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream"))
        },
        DashboardAction("files", Icons.Outlined.Folder, "Files") { onNavigate("files") },
        DashboardAction("processes", Icons.Outlined.Memory, "Processes") { onNavigate("processes") }
    )
    val diagnostics = listOf(
        DashboardAction("device_info", Icons.Outlined.Info, "Device Info") { onNavigate("device_info") },
        DashboardAction("logcat", Icons.Outlined.BugReport, "Logcat") { onNavigate("logcat") },
        DashboardAction("battery", Icons.Outlined.BatteryChargingFull, "Battery") { onNavigate("battery") },
        DashboardAction("network", Icons.Outlined.NetworkCheck, "Network") { onNavigate("network") },
        DashboardAction("properties", Icons.AutoMirrored.Outlined.ListAlt, "Properties") { onNavigate("properties") }
    )
    val root = listOf(
        DashboardAction("root", Icons.Outlined.AdminPanelSettings, "Root & Modules") { onNavigate("root") },
        DashboardAction("performance", Icons.Outlined.Speed, "Performance") { onNavigate("performance") },
        DashboardAction("diagnostics", Icons.Outlined.MonitorHeart, "Diagnostics") { onNavigate("diagnostics") },
        DashboardAction("kernel_log", Icons.Outlined.DeveloperBoard, "Kernel Log") { onNavigate("kernel_log") }
    )
    val power = listOf(
        DashboardAction("reboot", Icons.Outlined.RestartAlt, "Reboot", destructive = true) { showRebootDialog = true },
        DashboardAction("wifi_adb", Icons.Outlined.Wifi, "WiFi ADB") { onNavigate("wifi_adb") }
    )

    val pinned by viewModel.pinned.collectAsState()
    var editPins by remember { mutableStateOf(false) }
    val sections = listOf(
        "Control" to control, "Manage" to manage, "Diagnostics" to diagnostics,
        "Root" to root, "Power & connection" to power
    )
    val tools = sections.flatMap { it.second }
    if (editPins) {
        AlertDialog(
            onDismissRequest = { editPins = false },
            title = { Text("Pin tools") },
            text = {
                LazyColumn {
                    items(tools, key = { it.id }) { tool ->
                        val checked = tool.id in pinned
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .toggleable(checked, role = Role.Checkbox) { viewModel.togglePin(tool.id) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(tool.icon, null)
                            Text(tool.label, Modifier.weight(1f).padding(horizontal = 12.dp))
                            Checkbox(checked, onCheckedChange = null)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { editPins = false }) { Text("Done") } }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Dashboard", fontWeight = FontWeight.SemiBold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(AccentColors.Green)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Connected · $address",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { editPins = true }) {
                        Icon(Icons.Outlined.PushPin, "Pin tools")
                    }
                    IconButton(onClick = { showDisconnectConfirm = true }) {
                        Icon(
                            Icons.Default.LinkOff,
                            contentDescription = "Disconnect",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Refresh device info") },
                                leadingIcon = { Icon(Icons.Default.Refresh, null) },
                                onClick = { menuOpen = false; viewModel.refreshDeviceInfo() }
                            )
                            DropdownMenuItem(
                                text = { Text("Settings") },
                                leadingIcon = { Icon(Icons.Default.Settings, null) },
                                onClick = { menuOpen = false; onNavigate("settings") }
                            )
                            DropdownMenuItem(
                                text = { Text("About") },
                                leadingIcon = { Icon(Icons.Default.Info, null) },
                                onClick = { menuOpen = false; onNavigate("about") }
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 148.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                DeviceHeroCard(deviceInfo, onClick = { onNavigate("device_info") })
            }
            section("Pinned", tools.filter { it.id in pinned }, true, viewModel::togglePin)
            sections.forEach { (title, actions) ->
                section(title, actions.filterNot { it.id in pinned }, false, viewModel::togglePin)
            }
        }
    }

    if (showRebootDialog) {
        RebootDialog(
            onSelect = { mode ->
                showRebootDialog = false
                viewModel.reboot(mode)
            },
            onDismiss = { showRebootDialog = false }
        )
    }

    if (showDisconnectConfirm) {
        ConfirmDialog(
            title = "Disconnect?",
            message = "End the ADB session with ${deviceInfo.model.ifBlank { address }}.",
            confirmLabel = "Disconnect",
            destructive = true,
            onConfirm = onDisconnect,
            onDismiss = { showDisconnectConfirm = false }
        )
    }
}

private fun LazyGridScope.section(
    title: String, actions: List<DashboardAction>, pinned: Boolean, onPin: (String) -> Unit
) {
    if (actions.isEmpty()) return
    item(span = { GridItemSpan(maxLineSpan) }) { SectionHeader(title) }
    actions.forEach { action ->
        item(key = action.id) {
            FunctionButton(
                action.icon, action.label, action.onClick, pinned,
                onPin = { onPin(action.id) }, destructive = action.destructive
            )
        }
    }
}

@Composable
private fun DeviceHeroCard(info: DeviceInfo, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val manufacturer = info.manufacturer.replaceFirstChar { it.uppercase() }
    val name = if (info.model.startsWith(manufacturer, true)) info.model else "$manufacturer ${info.model}"
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainer)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.PhoneAndroid, null, tint = scheme.primary)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(
                        name.ifBlank { "Reading device info…" }, style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    if (info.androidVersion.isNotBlank()) {
                        Text(
                            "Android ${info.androidVersion} · API ${info.sdkVersion} · ${info.cpuArch}",
                            style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant
                        )
                    }
                }
                Icon(Icons.Default.ChevronRight, "Device details", tint = scheme.onSurfaceVariant)
            }
            if (info.model.isBlank()) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    val battery = info.batteryLevel.toIntOrNull() ?: -1
                    Meter("Battery", battery, if (battery in 0..15) scheme.error else scheme.primary)
                    Meter("RAM", info.ramUsedPercent, scheme.primary)
                    Meter("Storage", info.storageUsedPercent, scheme.primary)
                }
            }
        }
    }
}

@Composable
private fun RowScope.Meter(label: String, percent: Int, color: Color) {
    Column(Modifier.weight(1f)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(if (percent in 0..100) "$percent%" else "—", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(5.dp))
        LinearProgressIndicator(
            progress = { percent.coerceIn(0, 100) / 100f },
            modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
            color = color, trackColor = color.copy(alpha = 0.14f), drawStopIndicator = {}
        )
    }
}

@Composable
private fun RebootDialog(onSelect: (String) -> Unit, onDismiss: () -> Unit) {
    val options = listOf(
        Triple("", "Reboot", Icons.Default.RestartAlt),
        Triple("recovery", "Recovery mode", Icons.Default.Healing),
        Triple("bootloader", "Bootloader / fastboot", Icons.Default.DeveloperBoard),
        Triple("poweroff", "Power off", Icons.Default.PowerSettingsNew)
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.RestartAlt, contentDescription = null) },
        title = { Text("Reboot device") },
        text = {
            Column {
                options.forEach { (mode, label, icon) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(mode) }
                            .padding(horizontal = 8.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = if (mode == "poweroff") MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(16.dp))
                        Text(label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
