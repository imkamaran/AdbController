package com.adbcontroller.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.adbcontroller.viewmodel.DeviceViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShellScreen(viewModel: DeviceViewModel, onBack: () -> Unit) {
    val output by viewModel.shellOutput.collectAsState()
    val rootShell by viewModel.rootShell.collectAsState()
    val rootStatus by viewModel.rootStatus.collectAsState()
    val history by viewModel.history.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    var command by remember { mutableStateOf("") }
    var showCommands by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()
    val mono = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
    val colors = MaterialTheme.colorScheme

    fun submit() {
        if (command.isBlank()) return
        viewModel.executeShellCommand(command)
        command = ""
    }

    LaunchedEffect(output, scroll.maxValue) { scroll.scrollTo(scroll.maxValue) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (rootShell) "Root shell" else "Shell") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                actions = {
                    if (rootStatus.granted) {
                        FilterChip(
                            selected = rootShell, onClick = { viewModel.setRootShell(!rootShell) },
                            label = { Text("Root") }
                        )
                    }
                    IconButton(onClick = { showCommands = true }) {
                        Icon(Icons.Outlined.History, "Command history and favorites")
                    }
                    IconButton(onClick = viewModel::clearShellOutput) { Icon(Icons.Outlined.ClearAll, "Clear output") }
                }
            )
        },
        bottomBar = {
            Surface(color = colors.surfaceContainerLow) {
                Column(Modifier.navigationBarsPadding().imePadding().padding(bottom = 8.dp)) {
                    LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("ls -la", "pwd", "whoami", "df -h", "top -n 1")) { quick ->
                            SuggestionChip(
                                onClick = { viewModel.executeShellCommand(quick) },
                                label = { Text(quick, style = mono) }
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = command, onValueChange = { command = it },
                            modifier = Modifier.weight(1f), singleLine = true,
                            prefix = { Text(if (rootShell) "# " else "$ ", color = if (rootShell) colors.error else colors.primary) },
                            placeholder = { Text("Enter command", style = mono) },
                            textStyle = mono,
                            trailingIcon = {
                                if (command.isNotBlank()) {
                                    val saved = command in favorites
                                    IconButton(onClick = { viewModel.toggleFavorite(command) }) {
                                        Icon(if (saved) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                                            if (saved) "Remove favorite" else "Save favorite")
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { submit() })
                        )
                        IconButton(onClick = { submit() }, enabled = command.isNotBlank()) {
                            Icon(Icons.AutoMirrored.Filled.Send, "Execute")
                        }
                    }
                }
            }
        }
    ) { padding ->
        SelectionContainer {
            Text(
                output.ifEmpty { "Shell ready. Type a command below." },
                Modifier.padding(padding).fillMaxSize().verticalScroll(scroll).padding(16.dp),
                style = mono, color = colors.onSurface
            )
        }
    }

    if (showCommands) {
        ModalBottomSheet(onDismissRequest = { showCommands = false }) {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 480.dp).navigationBarsPadding()) {
                item {
                    Text("Commands", Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.titleLarge)
                    Text("Tap to edit before running. Starred commands are saved on this phone.",
                        Modifier.padding(16.dp), style = MaterialTheme.typography.bodySmall)
                }
                listOf("Favorites" to favorites.toList(), "This session" to history).forEach { (title, commands) ->
                    item {
                        Row(Modifier.padding(horizontal = 16.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = colors.primary)
                            if (title == "This session" && commands.isNotEmpty()) {
                                TextButton(onClick = viewModel::clearHistory) { Text("Clear history") }
                            }
                        }
                    }
                    if (commands.isEmpty()) item {
                        Text(if (title == "Favorites") "No saved commands" else "No recent commands",
                            Modifier.padding(horizontal = 16.dp, vertical = 8.dp), color = colors.onSurfaceVariant)
                    }
                    items(commands) { entry ->
                        val saved = entry in favorites
                        ListItem(
                            modifier = Modifier.clickable { command = entry; showCommands = false },
                            headlineContent = { Text(entry, style = mono, maxLines = 3, overflow = TextOverflow.Ellipsis) },
                            trailingContent = {
                                IconButton(onClick = { viewModel.toggleFavorite(entry) }) {
                                    Icon(if (saved) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                                        if (saved) "Remove favorite" else "Save favorite",
                                        tint = if (saved) colors.primary else colors.onSurfaceVariant)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
