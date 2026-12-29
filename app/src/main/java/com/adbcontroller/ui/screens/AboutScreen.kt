package com.adbcontroller.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat
import com.adbcontroller.R
import com.adbcontroller.ui.components.SectionHeader
import kotlinx.coroutines.launch

private const val GITHUB_USER = "imkamaran"
private const val GITHUB_URL = "https://github.com/$GITHUB_USER"
private const val REPO_URL = "$GITHUB_URL/AdbController"

private val features = listOf(
    "Connect over Wi-Fi, wireless pairing or USB OTG",
    "Mirror the screen and control the device",
    "Manage apps, APKs and files",
    "Run shell commands and save favorites",
    "Adjust quick settings and inspect diagnostics",
    "Manage root modules on supported devices"
)

private val libraries = listOf(
    "Kotlin and Coroutines",
    "Jetpack Compose and Material 3",
    "AndroidX Navigation and Lifecycle",
    "libadb-android for wireless pairing",
    "Conscrypt",
    "ZXing for QR codes",
    "Bouncy Castle"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val clipboard = remember(context) { context.getSystemService(ClipboardManager::class.java) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val version = remember(context) {
        @Suppress("DEPRECATION")
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        "Version ${info.versionName.orEmpty()}  ·  Build ${PackageInfoCompat.getLongVersionCode(info)}"
    }

    fun notice(message: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(message)
        }
    }

    fun open(url: String) {
        runCatching { uriHandler.openUri(url) }.onFailure { notice("No browser available to open this link") }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("About", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
                },
                actions = {
                    IconButton(onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "ADB Controller\n$REPO_URL")
                        }
                        runCatching { context.startActivity(Intent.createChooser(send, "Share ADB Controller")) }
                            .onFailure { notice("Unable to open the share menu") }
                    }) { Icon(Icons.Outlined.Share, "Share ADB Controller") }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IdentityCard(version) {
                    clipboard.setPrimaryClip(ClipData.newPlainText("App version", "ADB Controller · $version"))
                    if (Build.VERSION.SDK_INT < 33) notice("Version copied")
                }

                SectionHeader("Project")
                AboutGroup {
                    ProjectLink(Icons.Outlined.Person, "Developer", "@$GITHUB_USER") { open(GITHUB_URL) }
                    RowDivider()
                    ProjectLink(Icons.Outlined.Code, "Source code", "GitHub") { open(REPO_URL) }
                    RowDivider()
                    ProjectLink(Icons.Outlined.Gavel, "License", "GNU GPL v3.0") { open("$REPO_URL/blob/main/LICENSE") }
                }

                SectionHeader("App details")
                AboutGroup {
                    DetailRow(Icons.Outlined.Widgets, "Features") { DetailList(features) }
                    RowDivider()
                    DetailRow(Icons.Outlined.Lock, "Privacy") {
                        Text(
                            "ADB Controller connects directly to your devices. It requires no account and uses no analytics or cloud services. " +
                                "Your private ADB key stays on this phone. Recent devices and starred commands are saved locally. " +
                                "Shell history clears when you disconnect."
                        )
                    }
                    RowDivider()
                    DetailRow(Icons.Outlined.Layers, "Open source libraries") { DetailList(libraries) }
                }

                Text(
                    "© 2026 $GITHUB_USER  ·  Provided without warranty",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 20.dp)
                )
            }
        }
    }
}

@Composable
private fun IdentityCard(version: String, onCopy: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(24.dp), color = colors.surfaceContainer) {
        Column(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ConnectionArtwork()
            Spacer(Modifier.height(10.dp))
            Text("ADB Controller", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(
                "Control another Android device from your phone over Wi-Fi or USB.",
                modifier = Modifier.widthIn(max = 330.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant, textAlign = TextAlign.Center
            )
            TextButton(onClick = onCopy) {
                Text(version, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Outlined.ContentCopy, "Copy version", Modifier.size(15.dp))
            }
        }
    }
}

@Composable
private fun ConnectionArtwork() {
    val color = MaterialTheme.colorScheme.primary
    Box(Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val pitch = 12.dp.toPx()
            val columns = (center.x / pitch).toInt()
            for (x in -columns..columns) {
                val strength = (1f - kotlin.math.abs(x) * pitch / center.x.coerceAtLeast(1f)).coerceIn(0f, 1f)
                for (y in -3..3) {
                    drawCircle(color.copy(alpha = strength * 0.24f), 1.dp.toPx(), center + Offset(x * pitch, y * pitch))
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            DeviceOutline(Icons.Outlined.Terminal)
            repeat(3) { Box(Modifier.size(3.dp).background(color.copy(alpha = 0.65f), CircleShape)) }
            Icon(Icons.Outlined.Wifi, null, Modifier.size(26.dp), tint = color)
            repeat(3) { Box(Modifier.size(3.dp).background(color.copy(alpha = 0.65f), CircleShape)) }
            DeviceOutline(Icons.Outlined.Android)
        }
    }
}

@Composable
private fun DeviceOutline(symbol: ImageVector) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.size(43.dp, 68.dp)
            .background(colors.surfaceContainerHigh, RoundedCornerShape(10.dp))
            .border(2.dp, colors.primary, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(symbol, null, Modifier.size(25.dp), tint = colors.primary)
        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp)
            .size(12.dp, 2.dp).background(colors.primary, CircleShape))
    }
}

@Composable
private fun AboutGroup(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
private fun RowDivider() {
    HorizontalDivider(Modifier.padding(start = 54.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
}

@Composable
private fun AboutRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit
) {
    Row(
        modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(16.dp))
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.width(8.dp))
        trailing()
    }
}

@Composable
private fun ProjectLink(icon: ImageVector, label: String, value: String, onClick: () -> Unit) {
    AboutRow(icon, label, onClick) {
        Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(8.dp))
        Icon(Icons.AutoMirrored.Outlined.OpenInNew, "Open link", Modifier.size(17.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun DetailRow(icon: ImageVector, label: String, content: @Composable () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val visibility = remember { MutableTransitionState(expanded) }
    val requester = remember { BringIntoViewRequester() }
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "Expand details")

    Column(Modifier.bringIntoViewRequester(requester)) {
        AboutRow(icon, label, {
            expanded = !expanded
            visibility.targetState = expanded
        }, Modifier.semantics {
            stateDescription = if (expanded) "Expanded" else "Collapsed"
        }) {
            Icon(Icons.Outlined.ExpandMore, null, Modifier.rotate(rotation), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        AnimatedVisibility(visibleState = visibility) {
            Box(Modifier.fillMaxWidth().padding(start = 54.dp, end = 16.dp, bottom = 16.dp)) {
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant) {
                    ProvideTextStyle(MaterialTheme.typography.bodyMedium, content)
                }
            }
        }
    }
    LaunchedEffect(visibility.isIdle) {
        if (visibility.isIdle && visibility.currentState) requester.bringIntoView()
    }
}

@Composable
private fun DetailList(items: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { item ->
            Row {
                Text("•", color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text(item)
            }
        }
    }
}

@Composable
fun AppLogo(size: androidx.compose.ui.unit.Dp) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier.size(size).background(colors.primary, RoundedCornerShape(size * 0.26f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_launcher_monochrome),
            contentDescription = "ADB Controller logo",
            tint = colors.onPrimary,
            modifier = Modifier.size(size * 0.81f)
        )
    }
}
