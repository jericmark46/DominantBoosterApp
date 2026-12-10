package com.gameboost.ui

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gameboost.MainViewModel
import com.gameboost.data.AppEntry
import com.gameboost.data.AppIcons
import com.gameboost.net.DnsMode
import com.gameboost.net.PingProtocol
import com.gameboost.net.PingResult
import com.gameboost.net.PrivateDnsController
import com.gameboost.prep.PrepController
import com.gameboost.session.SessionManager
import com.gameboost.thermal.HeatReader
import com.gameboost.thermal.HeatReading
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class Picker { GAME, ALL, CLOSE, ALLOW }

private enum class QuickPanel { FOCUS, DND, DNS }

private data class PingPreset(val label: String, val host: String, val port: Int? = null)

private val PING_PRESETS = listOf(
    PingPreset("Cloudflare 1.1.1.1", "1.1.1.1"),
    PingPreset("Google 8.8.8.8", "8.8.8.8"),
    PingPreset("Quad9 9.9.9.9", "9.9.9.9"),
    PingPreset("Cloudflare DNS over TLS (853)", "1.1.1.1", 853),
    PingPreset("Google DNS over TLS (853)", "8.8.8.8", 853),
)

private enum class HelpTopic(val title: String, val body: String) {
    GAMES(
        "Detected games",
        "Dominant Booster lists launchable apps that Android marks as games, plus known " +
            "game publishers. The scan stays on the phone; no game data is read. If a game is " +
            "missing, use Browse all apps.",
    ),
    NETWORK(
        "How network focus works",
        "When ON, a local VPN starts with the boost. The game and allowed apps stay outside " +
            "the tunnel; every other app's IPv4/IPv6 traffic is dropped, so their own internet " +
            "stops. Flipping the switch alone does not start it; it starts with Boost & Play. " +
            "A foreground service keeps it running in the background while you play, even " +
            "after you switch to the game or lock the screen. Stopping the boost, exiting " +
            "the booster or removing it from recents closes the tunnel. Android shows an " +
            "ongoing notification with Stop boost. Only one VPN can be active. Push " +
            "notifications delivered through Google Play services can still appear even when " +
            "the app's own internet is dropped. Strict mode also blocks Google Play services; " +
            "it stops Google push but can break game Google sign-in, Play Games and purchases. " +
            "If Android force-stops the app, the VPN disconnects; open the app and boost again.",
    ),
    PROCESSES(
        "Background processes",
        "Android 14+ does not let one app force-stop another without root or Shizuku. " +
            "Dominant Booster does not use Shizuku. You can use the guided App info -> Force stop " +
            "flow, the legacy kill on Android 13 and older, and Developer options -> Background " +
            "process limit (choose At most 1 process or No background processes). Developer " +
            "options is a system setting: it keeps working when this app is closed and usually " +
            "resets after a reboot. Android does not give apps a way to change that limit.",
    ),
    DNS(
        "Private DNS",
        "Private DNS uses DNS-over-TLS for the whole phone. Pick Automatic, Off (bypass), or a " +
            "provider from the list. Android only allows changing it with the one-time ADB grant " +
            "WRITE_SECURE_SETTINGS (Developer options / USB debugging) or by opening the system " +
            "screen. Apply temporarily overrides the device-wide setting only while this app " +
            "is open or a boost session is running; closing the app (Back or swipe away) restores " +
            "the previous Automatic, Off or hostname setting. Apply when boost starts does the " +
            "same for the session and restores when the session stops. If Android force-stops the " +
            "app, use Restore or the system screen. Cloudflare WARP is a separate VPN app, not a " +
            "Private DNS hostname.",
    ),
    DND(
        "Do Not Disturb",
        "Do Not Disturb is applied only when you start a game through the app, and it ends " +
            "with that session. Opening the app alone, or leaving the app with no session, " +
            "never silences the phone; any leftover filter is put back. While the game " +
            "session runs, the foreground service keeps priority-only interruptions even if " +
            "you switch to the game. Stopping the boost, exiting the app or removing it from " +
            "recents restores your previous filter. Grant notification-policy access first; " +
            "without it the boost is blocked and DND is left unchanged.",
    ),
    HEAT(
        "Heat monitor",
        "Battery temperature, thermal status and headroom come from Android sensors and are " +
            "read every 30 seconds during a session. The app only gives advice: lower graphics " +
            "and FPS, reduce brightness, stop charging, remove the case. Network focus can also " +
            "add heat: blocked apps keep retrying connections and waking the radio, so turn it " +
            "off if the phone gets hot. The app cannot cool the CPU or battery, and some phones " +
            "report Unavailable or NaN, shown as a dash.",
    ),
    PING(
        "Ping test",
        "TCP measures a real TCP handshake; ICMP uses the best-effort system call, and many " +
            "networks block it. Automatic port tries 443, 80, 53, 853, 22 and 8080 and uses the " +
            "first one that answers. Manual port lets you test a game server. This measures your " +
            "own connection only. It does not reroute traffic or promise a lower ping.",
    ),
    PREP(
        "Ready check and memory",
        "On opening the app and before every boost, the ready check reads real free-RAM figures, " +
            "clears only this app's cache and, on Android 13 and older, asks the system to stop " +
            "the apps on your close list. Automatic runs share a 5-minute cooldown because " +
            "repeatedly stopping apps makes Android restart them, which costs CPU, battery and " +
            "heat; the Run ready check button always runs the full check. Android 14+ ignores " +
            "app-requested kills; use App info > Force stop or Developer options > Background " +
            "process limit. Aggressive mode adds every launchable user app except the game, " +
            "allowed apps and protected system pieces, but it only runs before a boost or from " +
            "this card, never just from opening the app, and it can stop alarms, chats or " +
            "downloads until they restart. It also verifies Do Not Disturb access and blocks " +
            "the boost if DND is on but not granted. No normal app can free another app's RAM " +
            "or multiply memory; Android manages that itself. The numbers shown are the real " +
            "MemoryInfo values.",
    ),
    MLBB(
        "Mobile Legends profile",
        "One tap selects the Mobile Legends installed on this phone, turns on network focus and " +
            "Do Not Disturb, and prefers Cloudflare Private DNS (applied only when the one-time " +
            "ADB grant is present). Tapping the same button again turns the mode off: it resets " +
            "network focus, DND and the DNS preference. Closing the app also turns the mode off. " +
            "It does not change in-game graphics or your account. This is a fan-made local " +
            "tool: it is not affiliated with Moonton, has no special server route, no priority " +
            "matchmaking and no official connection, and cannot guarantee a lower ping. MLBB's " +
            "own network indicator is the source of truth. In-game tips: use stable Wi-Fi 5 GHz " +
            "or mobile data, pick a graphics/FPS level the phone can hold, do not charge while " +
            "the phone is hot, and remove a thick case. Close unneeded apps with App info > " +
            "Force stop or the Developer options limit.",
    ),
    REPORT(
        "Run reports and Drive upload",
        "Dominant Booster keeps a local log of settings, session events, ping results and errors. " +
            "Upload sends the report to the Google Apps Script bridge you deploy once; the script " +
            "stores the file in the Dominant Booster App Drive folder. A public Drive link is " +
            "read-only, so the script is the necessary write bridge. Share opens the Android share " +
            "sheet, and Save writes through the system file picker. Auto-upload sends one report " +
            "when a session ends. Reports include the device model, Android version, package " +
            "names and the local log; they never contain passwords or message contents.",
    ),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DominantBoosterScreen(
    vm: MainViewModel,
    onBoost: () -> Unit,
    onStop: () -> Unit,
) {
    val session by vm.session.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var showVpnWarning by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var quickPanel by remember { mutableStateOf<QuickPanel?>(null) }
    var picker by remember { mutableStateOf<Picker?>(null) }
    var helpTopic by remember { mutableStateOf<HelpTopic?>(null) }

    LaunchedEffect(vm.message) {
        val msg = vm.message ?: return@LaunchedEffect
        snackbar.showSnackbar(msg)
        vm.message = null
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Dominant Booster", fontWeight = FontWeight.Bold)
                        Text(
                            "Local game booster · no root · no ads",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
                actions = {
                    IconButton(onClick = { showSettings = true }) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = "All settings and tools",
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        // Deliberately not scrollable: the home screen is a compact dashboard.
        // Detailed cards live in the settings sheet behind the top-right gear
        // and in the chip dialogs on the dominant profile card.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SessionCard(
                state = session,
                gameLabel = session.gamePackage?.let(vm::appLabel),
                onStop = onStop,
            )

            MobileLegendsCard(
                vm = vm,
                onToggle = vm::toggleMobileLegendsProfile,
                onGame = {
                    picker = if (vm.games.isEmpty()) Picker.ALL else Picker.GAME
                },
                onFocus = { quickPanel = QuickPanel.FOCUS },
                onDnd = { quickPanel = QuickPanel.DND },
                onDns = { quickPanel = QuickPanel.DNS },
                onInstall = { vm.openPlayStore("com.mobile.legends") },
                onHelp = { helpTopic = HelpTopic.MLBB },
            )

            // Primary action, centered right below the MLBB mode button so it is
            // the first thing visible when the app opens.
            Button(
                onClick = {
                    if (vm.networkFocus) showVpnWarning = true else onBoost()
                },
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .height(56.dp)
                    .widthIn(min = 260.dp),
            ) {
                Text("Boost & Play", style = MaterialTheme.typography.titleMedium)
            }

            Spacer(Modifier.weight(1f))
            Text(
                "Chips open one setting · the gear opens every tool",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (showVpnWarning) {
        AlertDialog(
            onDismissRequest = { showVpnWarning = false },
            title = { Text("Network focus uses a local VPN") },
            text = {
                Text(
                    "Android allows one VPN at a time, so any other VPN will disconnect while " +
                        "boosting. Apps inside the tunnel lose their own internet; notifications " +
                        "pushed through Google Play services can still appear unless you turn on " +
                        "strict mode. Calls and messages may also be delayed or missed. Your game " +
                        "and the allowed apps stay outside the tunnel. The VPN runs on this " +
                        "device and sends nothing to a server. It runs in the background while " +
                        "you play; stopping the boost, exiting the booster or removing it from " +
                        "recents closes it.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showVpnWarning = false
                        onBoost()
                    },
                ) { Text("Continue") }
            },
            dismissButton = {
                TextButton(onClick = { showVpnWarning = false }) { Text("Cancel") }
            },
        )
    }

    helpTopic?.let { topic ->
        AlertDialog(
            onDismissRequest = { helpTopic = null },
            title = { Text(topic.title) },
            text = { Text(topic.body) },
            confirmButton = {
                TextButton(onClick = { helpTopic = null }) { Text("Got it") }
            },
        )
    }

    quickPanel?.let { panel ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { quickPanel = null },
            sheetState = sheetState,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
            ) {
                when (panel) {
                    QuickPanel.FOCUS -> NetworkFocusCard(
                        vm = vm,
                        onHelp = { helpTopic = HelpTopic.NETWORK },
                        onPickAllowList = {
                            quickPanel = null
                            picker = Picker.ALLOW
                        },
                    )

                    QuickPanel.DND -> DndCard(
                        vm = vm,
                        onHelp = { helpTopic = HelpTopic.DND },
                    )

                    QuickPanel.DNS -> PrivateDnsCard(
                        vm = vm,
                        onHelp = { helpTopic = HelpTopic.DNS },
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showSettings) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSettings = false },
            sheetState = sheetState,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight(0.94f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    "All settings & tools",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Every dashboard card lives here and keeps the same real behavior.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                DetectedGamesCard(
                    vm = vm,
                    onHelp = { helpTopic = HelpTopic.GAMES },
                    onBrowseGames = {
                        showSettings = false
                        picker = Picker.GAME
                    },
                    onBrowseAll = {
                        showSettings = false
                        picker = Picker.ALL
                    },
                )

                PrepCard(vm = vm, onHelp = { helpTopic = HelpTopic.PREP })

                NetworkFocusCard(
                    vm = vm,
                    onHelp = { helpTopic = HelpTopic.NETWORK },
                    onPickAllowList = {
                        showSettings = false
                        picker = Picker.ALLOW
                    },
                )

                BackgroundProcessesCard(
                    vm = vm,
                    onHelp = { helpTopic = HelpTopic.PROCESSES },
                    onPickCloseList = {
                        showSettings = false
                        picker = Picker.CLOSE
                    },
                )

                PrivateDnsCard(vm = vm, onHelp = { helpTopic = HelpTopic.DNS })

                DndCard(vm = vm, onHelp = { helpTopic = HelpTopic.DND })

                HeatCard(
                    reading = session.heat ?: vm.heat,
                    onHelp = { helpTopic = HelpTopic.HEAT },
                )

                PingCard(
                    vm = vm,
                    duringSession = session.active,
                    onHelp = { helpTopic = HelpTopic.PING },
                )

                ReportCard(vm = vm, onHelp = { helpTopic = HelpTopic.REPORT })

                Text(
                    "Dominant Booster app · everything stays on this phone. No fake RAM, FPS or " +
                        "temperature numbers. Force-stopped apps stay stopped until you open them " +
                        "again.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    when (picker) {
        Picker.GAME -> AppPickerSheet(
            title = "Detected games",
            apps = vm.games,
            selected = setOfNotNull(vm.selectedGame?.packageName),
            multi = false,
            onPick = {
                vm.selectGameByPackage(it)
                picker = null
            },
            onDismiss = { picker = null },
        )

        Picker.ALL -> AppPickerSheet(
            title = "Choose any installed app",
            apps = vm.apps,
            selected = setOfNotNull(vm.selectedGame?.packageName),
            multi = false,
            onPick = {
                vm.selectGameByPackage(it)
                picker = null
            },
            onDismiss = { picker = null },
        )

        Picker.CLOSE -> AppPickerSheet(
            title = "Apps to close",
            apps = vm.stoppableApps,
            selected = vm.closePackages,
            multi = true,
            onPick = vm::toggleClosePackage,
            onDismiss = { picker = null },
        )

        Picker.ALLOW -> AppPickerSheet(
            title = "Apps that bypass network focus",
            apps = vm.allowCandidates,
            selected = vm.allowPackages,
            multi = true,
            onPick = vm::toggleAllowPackage,
            onDismiss = { picker = null },
        )

        null -> Unit
    }
}

@Composable
private fun SessionCard(
    state: SessionManager.State,
    gameLabel: String?,
    onStop: () -> Unit,
) {
    val active = state.active
    val container = if (active) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val content = if (active) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = container),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                if (active) "Boost active" else "Ready to boost",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = content,
            )
            Text(
                if (active) {
                    gameLabel ?: state.gamePackage ?: "Session running"
                } else {
                    "Pick a game from the Game chip, then tap Boost & Play."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = content.copy(alpha = 0.85f),
            )
            if (active) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusChip("Network focus", state.networkFocus && state.vpnEstablished)
                    StatusChip("DND", state.dndActive)
                }
                state.notice?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Button(
                    onClick = onStop,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ),
                ) {
                    Text("Stop boost")
                }
            } else {
                Text(
                    "Settings stay saved. DND and network focus start only with the boost and " +
                        "end when you stop or exit the app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = content.copy(alpha = 0.7f),
                )
            }
        }
    }
}

@Composable
private fun StatusChip(label: String, active: Boolean) {
    val background = if (active) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    }
    val foreground = if (active) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(color = background, shape = RoundedCornerShape(50)) {
        Text(
            "$label ${if (active) "on" else "off"}",
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = foreground,
        )
    }
}

@Composable
private fun SectionCard(
    title: String,
    onHelp: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                if (onHelp != null) {
                    HelpButton(onClick = onHelp)
                }
            }
            content()
        }
    }
}

@Composable
private fun HelpButton(onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
        modifier = Modifier
            .size(28.dp)
            .clickable(onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                "?",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun MobileLegendsCard(
    vm: MainViewModel,
    onToggle: () -> Unit,
    onGame: () -> Unit,
    onFocus: () -> Unit,
    onDnd: () -> Unit,
    onDns: () -> Unit,
    onInstall: () -> Unit,
    onHelp: () -> Unit,
) {
    val gold = Color(0xFFF4C542)
    val navy = Color(0xFF0D1729)
    val blue = Color(0xFF18345F)
    val installed = vm.mlbbInstalled
    val game = vm.mlbbGame
    val selected = game != null && vm.selectedGame?.packageName == game.packageName

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, gold.copy(alpha = 0.55f)),
        colors = CardDefaults.cardColors(containerColor = navy),
    ) {
        Column(
            modifier = Modifier
                .background(Brush.linearGradient(listOf(navy, blue)))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (game != null) {
                    AppIcon(game, 52.dp)
                } else {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(gold.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("ML", color = gold, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "MOBILE LEGENDS · DOMINANT PROFILE",
                        style = MaterialTheme.typography.labelSmall,
                        color = gold,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        when {
                            vm.mlbbMode -> "MLBB mode is ON"
                            installed -> "Ready for MLBB"
                            else -> "MLBB not installed"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                    Text(
                        when {
                            vm.mlbbMode -> "Tap the button to turn the mode off"
                            selected -> "Selected on the dashboard"
                            else -> "One tap sets the phone up"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.72f),
                    )
                }
                HelpButton(onClick = onHelp)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ProfileChip("Game", selected, onClick = onGame)
                ProfileChip("Focus", vm.networkFocus, onClick = onFocus)
                ProfileChip("DND", vm.dndEnabled && vm.dndAccess, onClick = onDnd)
                ProfileChip("DNS", vm.dnsAutoApply, onClick = onDns)
            }

            if (installed) {
                Button(
                    onClick = onToggle,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = gold,
                        contentColor = Color(0xFF191307),
                    ),
                ) {
                    Text(
                        if (vm.mlbbMode) {
                            "MLBB mode ON · tap to turn off"
                        } else {
                            "Activate MLBB mode"
                        },
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onInstall,
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, gold),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = gold),
                ) {
                    Text("Get Mobile Legends on Play Store")
                }
            }

            Text(
                "Fan-made · not affiliated with Moonton · no special server, priority match or " +
                    "guaranteed ping.",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.55f),
            )
        }
    }
}

@Composable
private fun ProfileChip(label: String, on: Boolean, onClick: (() -> Unit)? = null) {
    val background = if (on) Color(0xFFF4C542) else Color.White.copy(alpha = 0.12f)
    val foreground = if (on) Color(0xFF191307) else Color.White.copy(alpha = 0.7f)
    Surface(
        color = background,
        shape = RoundedCornerShape(50),
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
    ) {
        Text(
            "$label ${if (on) "on" else "off"}",
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelSmall,
            color = foreground,
        )
    }
}

@Composable
private fun PrepCard(vm: MainViewModel, onHelp: () -> Unit) {
    SectionCard("Ready check", onHelp = onHelp) {
        val memory = vm.memory
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Metric(
                label = "RAM free",
                value = memory?.let { PrepController.formatBytes(it.availableBytes) } ?: "—",
                modifier = Modifier.weight(1f),
            )
            Metric(
                label = "DND",
                value = when {
                    !vm.dndEnabled -> "off"
                    vm.dndAccess -> "armed"
                    else -> "needs access"
                },
                modifier = Modifier.weight(1f),
            )
            Metric(
                label = "RAM clear",
                value = when {
                    !PrepController.canKillBackground() -> "guided"
                    vm.aggressiveRamClear -> "aggressive"
                    else -> "close list"
                },
                modifier = Modifier.weight(1f),
            )
        }
        Text(
            memory?.let {
                "${it.percentAvailable}% of ${PrepController.formatBytes(it.totalBytes)} " +
                    "available" + if (it.lowMemory) " · Android reports low memory" else ""
            } ?: "Memory information is unavailable on this phone.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "Android manages RAM itself; no app can force other apps out. This clears only our " +
                "cache, asks the system to stop apps on your close list on Android 13 and older, " +
                "and checks DND access before the boost. On Android 14+ Android ignores the kill; " +
                "use App info > Force stop or Developer options.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = vm::runPrep) { Text("Run ready check") }
            if (vm.dndEnabled && !vm.dndAccess) {
                OutlinedButton(onClick = vm::requestDndAccess) { Text("Grant DND access") }
            }
        }
        vm.prep?.summary?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        HorizontalDivider()
        ToggleRow(
            title = "Aggressive RAM clear (Android 13 and older)",
            subtitle = "Also asks Android to stop other user apps, not just your close list. It is " +
                "used before a boost or from this card, never just from opening the app. Alarms, " +
                "chats or downloads may pause until they restart. Android 14+ ignores it.",
            checked = vm.aggressiveRamClear,
            onCheckedChange = vm::updateAggressiveRamClear,
        )
        ToggleRow(
            title = "Tidy when the app opens",
            subtitle = "Clears this app's cache and stops apps on your close list when Android still " +
                "allows it. Automatic runs are limited to once every 5 minutes so stopped apps " +
                "are not restarted in a loop.",
            checked = vm.prepOnOpen,
            onCheckedChange = vm::updatePrepOnOpen,
        )
    }
}

@Composable
private fun ReportCard(vm: MainViewModel, onHelp: () -> Unit) {
    val context = LocalContext.current
    var pendingText by remember { mutableStateOf<String?>(null) }
    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        val text = pendingText
        pendingText = null
        if (uri != null && text != null) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(text.toByteArray(Charsets.UTF_8))
                } ?: error("no output stream")
            }.isSuccess
            vm.onReportSaved(ok)
        }
    }

    SectionCard("Run report & improvements log", onHelp = onHelp) {
        Text(
            "Useful when something breaks or when a setting should be improved. The report has " +
                "the real settings, session events, ping results and the local log. It stays on " +
                "the phone until you upload, share or save it.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = vm.reportNote,
            onValueChange = vm::updateReportNote,
            label = { Text("What happened? (optional)") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = vm.reportWebUrl,
            onValueChange = vm::updateReportWebUrl,
            label = { Text("Apps Script upload URL (/exec)") },
            placeholder = { Text("https://script.google.com/macros/s/.../exec") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            if (vm.reportWebUrl.isBlank()) {
                "One-time setup: deploy tools/drive-upload.gs as a web app, then paste its " +
                    "/exec URL. Without it, use Share or Save file."
            } else {
                "Uploads go to the Dominant Booster App Drive folder."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = vm::uploadReport,
                enabled = !vm.uploadBusy,
                modifier = Modifier.weight(1f),
            ) {
                Text(if (vm.uploadBusy) "Uploading…" else "Upload now")
            }
            OutlinedButton(
                onClick = vm::shareReport,
                modifier = Modifier.weight(1f),
            ) { Text("Share") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    val text = vm.buildReportText()
                    pendingText = text
                    saveLauncher.launch(vm.reportFileName())
                },
                modifier = Modifier.weight(1f),
            ) { Text("Save file") }
            OutlinedButton(
                onClick = vm::openDriveFolder,
                modifier = Modifier.weight(1f),
            ) { Text("Open Drive folder") }
        }

        vm.uploadStatus?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        ToggleRow(
            title = "Upload automatically after each boost",
            subtitle = "Writes one report when a session ends and sends it to the folder if the " +
                "URL above is set.",
            checked = vm.reportAutoUpload,
            onCheckedChange = vm::updateReportAutoUpload,
        )

        Text(
            "Privacy: reports include the device model, Android version, package names and the " +
                "local log. They never include passwords, keystrokes or message contents. A public " +
                "Drive link cannot accept uploads; the Apps Script bridge is what writes into it.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DetectedGamesCard(
    vm: MainViewModel,
    onHelp: () -> Unit,
    onBrowseGames: () -> Unit,
    onBrowseAll: () -> Unit,
) {
    SectionCard("Games found on this phone", onHelp = onHelp) {
        Text(
            if (vm.games.isEmpty()) {
                "No games detected yet. Browse all installed apps and pick your game."
            } else {
                "${vm.games.size} game${if (vm.games.size == 1) "" else "s"} detected on this phone."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (vm.games.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(vm.games, key = { it.packageName }) { app ->
                    GameTile(
                        app = app,
                        selected = vm.selectedGame?.packageName == app.packageName,
                        onClick = { vm.selectGameByPackage(app.packageName) },
                    )
                }
            }
        }

        val game = vm.selectedGame
        if (game != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AppIcon(game)
                Column(Modifier.weight(1f)) {
                    Text(game.label, style = MaterialTheme.typography.titleMedium)
                    Text(
                        game.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        } else {
            Text(
                "Tap a game above to select it.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onBrowseAll) { Text("Browse all apps") }
            if (vm.games.isNotEmpty()) {
                OutlinedButton(onClick = onBrowseGames) { Text("All games") }
            }
        }
    }
}

@Composable
private fun GameTile(app: AppEntry, selected: Boolean, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .width(108.dp)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            },
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AppIcon(app, 44.dp)
            Text(
                app.label,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun NetworkFocusCard(
    vm: MainViewModel,
    onHelp: () -> Unit,
    onPickAllowList: () -> Unit,
) {
    SectionCard("Network focus", onHelp = onHelp) {
        ToggleRow(
            title = "Block other apps from the network",
            subtitle = "A local VPN drops other apps' direct connections while the game and " +
                "allow-listed apps stay online.",
            checked = vm.networkFocus,
            onCheckedChange = vm::updateNetworkFocus,
        )
        ToggleRow(
            title = "Strict: block Google push too",
            subtitle = "Also drops Google Play services, so Messenger/Facebook push from Google " +
                "stops. It can break game Google sign-in, Play Games and purchases, and the " +
                "retries can add heat and battery drain. Applies on the next boost.",
            checked = vm.blockGoogleServices,
            onCheckedChange = vm::updateBlockGoogleServices,
        )
        OutlinedButton(onClick = onPickAllowList) {
            Text("Allowed apps (${vm.allowPackages.size})")
        }
        if (vm.allowPackages.isNotEmpty()) {
            Text(
                vm.allowPackages.joinToString { vm.appLabel(it) },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            "Network focus starts with Boost & Play; this switch only saves the choice until " +
                "then. It runs in the foreground service while the app is in the background " +
                "(for example while you play) or the screen is locked. Only one VPN can be " +
                "active. Blocked apps lose their own internet, but notifications pushed through " +
                "Google Play services can still appear; strict mode blocks those too. The game " +
                "and allow-listed apps stay connected. It is not a battery saver: blocked apps " +
                "may retry connections and wake the radio, which can add heat and battery drain. " +
                "Turn it off if the phone gets hot.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun BackgroundProcessesCard(
    vm: MainViewModel,
    onHelp: () -> Unit,
    onPickCloseList: () -> Unit,
) {
    SectionCard("Background processes", onHelp = onHelp) {
        Text(
            "Developer options: ${if (vm.developerOptionsEnabled) "enabled" else "not enabled"}. " +
                "Shizuku is not required.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = vm::openDeveloperOptions) {
                Text("Developer options")
            }
            OutlinedButton(onClick = vm::openAppSettings) {
                Text("App settings")
            }
        }
        Text(
            "In Developer options open Background process limit and choose At most 1 process " +
                "or No background processes. This is a system-wide setting and usually resets " +
                "after a reboot. Android does not let apps change it for you.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedButton(onClick = onPickCloseList) {
            Text("Apps to close (${vm.closePackages.size})")
        }

        if (vm.closePackages.isNotEmpty()) {
            vm.closePackages.forEach { pkg ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        vm.appLabel(pkg),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    TextButton(onClick = { vm.openAppInfo(pkg) }) {
                        Text("App info")
                    }
                }
            }
        }

        if (Build.VERSION.SDK_INT < 34) {
            OutlinedButton(
                onClick = vm::killBackgroundSelected,
                enabled = vm.closePackages.isNotEmpty(),
            ) {
                Text("Kill background processes (legacy)")
            }
        }

        Text(
            "Guided mode: Android does not let one app force-stop another. Open App info and " +
                "tap Force stop, or use the Developer options limit. Force-stopped apps stay " +
                "stopped until you open them again.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        HorizontalDivider()
        Text(
            "Battery optimization: ${if (vm.batteryExempt) "exempt" else "not exempt"}. " +
                "Exempting the app helps the foreground service survive while a session is in " +
                    "the background.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(onClick = vm::requestBatteryExemption) {
            Text(if (vm.batteryExempt) "Battery optimization settings" else "Keep running in background")
        }
    }
}

@Composable
private fun PrivateDnsCard(
    vm: MainViewModel,
    onHelp: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val provider = vm.selectedDnsProvider
    val supported = vm.dnsState.supported

    SectionCard("Private DNS (device-wide)", onHelp = onHelp) {
        Text(
            "System now: ${vm.dnsState.summary}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (vm.dnsOverrideActive) {
            Text(
                "Temporary override active. Closing the app (Back or swipe away) restores the " +
                    "Private DNS setting that was there before.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        if (!supported) {
            Text(
                "Private DNS needs Android 9 or newer.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
            return@SectionCard
        }

        Box {
            OutlinedButton(
                onClick = { expanded = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    provider.label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                PrivateDnsController.providers.forEach { item ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(item.label)
                                if (item.note.isNotBlank()) {
                                    Text(
                                        item.note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        },
                        onClick = {
                            vm.selectDnsProvider(item.id)
                            expanded = false
                        },
                    )
                }
            }
        }

        if (provider.mode == DnsMode.HOSTNAME) {
            OutlinedTextField(
                value = vm.dnsHostname,
                onValueChange = vm::updateDnsHostname,
                label = { Text("DNS-over-TLS hostname") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = vm::applyDns,
                modifier = Modifier.weight(1f),
            ) { Text("Apply temporarily") }
            OutlinedButton(
                onClick = vm::restoreDns,
                modifier = Modifier.weight(1f),
            ) { Text("Restore") }
        }
        Text(
            "Apply temporarily overrides the device-wide setting only while this app is open " +
                "or a boost session is running. Closing the app puts back your previous " +
                "Automatic, Off or hostname setting.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(
            onClick = vm::openDnsSettings,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Open Android Private DNS screen") }

        if (!vm.secureSettingsGranted) {
            Text(
                "To change it from the app, grant the one-time permission below (Developer " +
                    "options + USB debugging). Without it, Apply copies the hostname and opens " +
                    "the system screen, and the app cannot restore that manual change.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    vm.adbGrantCommand,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(10.dp),
                )
            }
            OutlinedButton(onClick = vm::copyAdbCommand) { Text("Copy ADB command") }
        } else {
            Text(
                "Secure settings control granted. The change applies to the whole phone while " +
                    "it is active; closing the app restores your previous setting.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        ToggleRow(
            title = "Apply when boost starts",
            subtitle = "Uses the selected DNS when a session starts and restores the previous " +
                "setting when you stop.",
            checked = vm.dnsAutoApply,
            onCheckedChange = vm::updateDnsAutoApply,
        )

        Text(
            "Private DNS is DNS-over-TLS. Cloudflare WARP is a separate VPN app and is not a " +
                "Private DNS hostname; use Cloudflare or install WARP on its own. A wrong " +
                "hostname can break DNS for every app until you restore it.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DndCard(
    vm: MainViewModel,
    onHelp: () -> Unit,
) {
    SectionCard("Do Not Disturb", onHelp = onHelp) {
        ToggleRow(
            title = "Silence distractions while boosting",
            subtitle = "Only active while a game started through the app is running. Opening " +
                "or exiting the app without a session leaves DND off, and your previous " +
                "filter is restored when the session stops.",
            checked = vm.dndEnabled,
            onCheckedChange = vm::updateDndEnabled,
        )
        if (vm.dndEnabled && !vm.dndAccess) {
            OutlinedButton(onClick = vm::requestDndAccess) {
                Text("Grant DND access")
            }
        }
    }
}

@Composable
private fun HeatCard(reading: HeatReading?, onHelp: () -> Unit) {
    SectionCard("Heat monitor", onHelp = onHelp) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Metric(
                label = "Battery",
                value = reading?.batteryTempC?.let { String.format(Locale.US, "%.1f °C", it) } ?: "—",
                modifier = Modifier.weight(1f),
            )
            Metric(
                label = "Thermal",
                value = HeatReader.thermalLabel(reading?.thermalStatus),
                modifier = Modifier.weight(1f),
            )
            Metric(
                label = "Headroom",
                value = reading?.headroom?.let { String.format(Locale.US, "%.0f%%", it * 100) } ?: "—",
                modifier = Modifier.weight(1f),
            )
        }
        Text(
            (reading?.let(HeatReader::advice)) ?: "Sensors are read every 30 seconds while a session runs. " +
                "Values depend on the phone and can be unavailable.",
            style = MaterialTheme.typography.bodySmall,
            color = if (reading != null && HeatReader.isHot(reading)) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

@Composable
private fun Metric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(value, style = MaterialTheme.typography.titleMedium)
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PingCard(
    vm: MainViewModel,
    duringSession: Boolean,
    onHelp: () -> Unit,
) {
    var presetExpanded by remember { mutableStateOf(false) }
    var presetLabel by remember { mutableStateOf("Popular targets") }

    SectionCard("Ping test", onHelp = onHelp) {
        Text(
            if (duringSession) "During session" else "Before session",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = vm.pingProtocol == PingProtocol.TCP,
                onClick = { vm.updatePingProtocol(PingProtocol.TCP) },
                label = { Text("TCP") },
            )
            FilterChip(
                selected = vm.pingProtocol == PingProtocol.ICMP,
                onClick = { vm.updatePingProtocol(PingProtocol.ICMP) },
                label = { Text("ICMP (best effort)") },
            )
        }

        Box {
            OutlinedButton(onClick = { presetExpanded = true }) {
                Text(presetLabel)
            }
            DropdownMenu(expanded = presetExpanded, onDismissRequest = { presetExpanded = false }) {
                PING_PRESETS.forEach { preset ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (preset.port == null) preset.label else "${preset.label}",
                            )
                        },
                        onClick = {
                            vm.pingHost = preset.host
                            if (preset.port != null) {
                                vm.updatePingAutoPort(false)
                                vm.pingPort = preset.port.toString()
                            } else {
                                vm.updatePingAutoPort(true)
                            }
                            presetLabel = preset.label
                            presetExpanded = false
                        },
                    )
                }
            }
        }

        OutlinedTextField(
            value = vm.pingHost,
            onValueChange = { vm.pingHost = it },
            label = { Text("Host name or IP") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Automatic port", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Tries 443, 80, 53, 853, 22 then 8080, or choose a port yourself.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = vm.pingAutoPort,
                onCheckedChange = vm::updatePingAutoPort,
            )
        }

        if (!vm.pingAutoPort) {
            OutlinedTextField(
                value = vm.pingPort,
                onValueChange = { vm.pingPort = it.filter(Char::isDigit).take(5) },
                label = { Text("Port") },
                singleLine = true,
                modifier = Modifier.width(140.dp),
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Attempts", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.width(8.dp))
            listOf(5, 10, 20).forEach { attempts ->
                FilterChip(
                    selected = vm.pingAttempts == attempts,
                    onClick = { vm.updatePingAttempts(attempts) },
                    label = { Text(attempts.toString()) },
                    modifier = Modifier.padding(end = 4.dp),
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(onClick = vm::runPing, enabled = !vm.pingBusy) {
                Text(if (vm.pingBusy) "Testing…" else "Test ping")
            }
            if (vm.pingBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = LocalContentColor.current,
                )
            }
        }

        vm.pingResult?.let { result ->
            Text(
                describePing(result),
                style = MaterialTheme.typography.bodySmall,
                color = if (result.error != null) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
        }
        Text(
            "TCP connect time and jitter to a host you enter. Automatic port picks one that " +
                "answers; manual port is for game servers. This measures your own connection; " +
                "it cannot reroute game traffic or promise a lower ping.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun describePing(result: PingResult): String {
    if (result.error != null) return result.error
    val target = if (result.protocol == PingProtocol.TCP) {
        "${result.host}:${result.port}${if (result.autoPort) " (auto)" else ""}"
    } else {
        "${result.host} (ICMP)"
    }
    val resolved = result.resolvedIp
        ?.takeIf { it != result.host }
        ?.let { " · $it" }
        ?: ""
    val avg = result.avgMs?.let { String.format(Locale.US, "%.0f ms", it) } ?: "—"
    val min = result.minMs?.let { String.format(Locale.US, "%.0f", it) } ?: "—"
    val max = result.maxMs?.let { String.format(Locale.US, "%.0f", it) } ?: "—"
    val jitter = result.jitterMs?.let { String.format(Locale.US, "%.1f ms", it) } ?: "—"
    val loss = if (result.sent == 0) {
        0
    } else {
        ((result.sent - result.received) * 100) / result.sent
    }
    return "$target$resolved · avg $avg · min $min · max $max · " +
        "jitter $jitter · loss $loss% (${result.received}/${result.sent})"
}

@Composable
private fun AppIcon(app: AppEntry, size: Dp = 40.dp) {
    val context = LocalContext.current
    // Decode on demand and reuse the LRU cache; no icon work at app startup.
    val icon by produceState(
        initialValue = AppIcons.cached(app.packageName),
        app.packageName,
    ) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                AppIcons.load(context, app.packageName)
            }
        }
    }
    if (icon != null) {
        Image(
            bitmap = icon!!,
            contentDescription = null,
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(8.dp)),
        )
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(app.label.take(1).uppercase(Locale.US), style = MaterialTheme.typography.titleSmall)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppPickerSheet(
    title: String,
    apps: List<AppEntry>,
    selected: Set<String>,
    multi: Boolean,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val filtered = remember(query, apps) {
        if (query.isBlank()) {
            apps
        } else {
            apps.filter {
                it.label.contains(query, ignoreCase = true) ||
                    it.packageName.contains(query, ignoreCase = true)
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxHeight(0.88f)
                .padding(horizontal = 16.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            if (apps.isEmpty()) {
                Text(
                    "Nothing to show here yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                placeholder = { Text("Search apps") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            HorizontalDivider()
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(filtered, key = { it.packageName }) { app ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(app.packageName) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AppIcon(app)
                        Column(Modifier.weight(1f)) {
                            Text(
                                app.label,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                app.packageName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (multi) {
                            Checkbox(
                                checked = app.packageName in selected,
                                onCheckedChange = { onPick(app.packageName) },
                            )
                        } else if (app.packageName in selected) {
                            Icon(Icons.Default.Check, contentDescription = "Selected")
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
