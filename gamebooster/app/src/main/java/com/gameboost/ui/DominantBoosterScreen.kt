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
import androidx.compose.foundation.text.selection.SelectionContainer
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
import androidx.compose.material3.SnackbarDuration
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
import com.gameboost.closeapps.ProcessLimitOptions
import com.gameboost.data.AppEntry
import com.gameboost.data.AppIcons
import com.gameboost.data.GameProfile
import com.gameboost.data.GameProfiles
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

private enum class QuickPanel { FOCUS, DND, DNS, BG, GAMES, CONNECT }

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
        "Heat warning: network focus drops other apps' packets inside a local VPN. Blocked apps " +
            "and push services retry nonstop and wake the modem, which can make the phone HOTTER " +
            "and drain more battery. It is off by default in MLBB mode — only turn it on when you " +
            "really need background apps cut off from the internet. When ON, a local VPN starts " +
            "with the boost. The game and allowed apps stay outside " +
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
        "Auto background process limit",
        "How the automatic mode works (no root, no Shizuku, no auto-clicking):\n\n" +
            "• When you tap Boost & Play: the app temporarily turns Developer options ON and sets " +
                "Android's own Background process limit to your chosen value (default At most 1 " +
                "process). Android immediately trims idle cached apps and keeps only that many " +
                "cached background processes while you play. Your game, active calls and running " +
                "foreground services are NOT cached, so this cap does not kill them.\n\n" +
            "• When you Stop boost, press Back out of Dominant Booster or swipe it from recents: " +
                "your previous Background process limit is restored first, then Developer options " +
                "is closed (OFF by default — or restored to how it was if you turn off 'Close " +
                "Developer options after game'). The limit itself lives in Android memory and also " +
                "resets to Standard on reboot.\n\n" +
            "• Auto-close when you leave the game: if you allow 'Usage access' (no ADB needed) " +
                "and leave the boosted game for 90 seconds with the screen on, boost stops by " +
                "itself, restores your old limit and closes Developer options. Works for every " +
                "game preset, not only Mobile Legends.\n\n" +
            "• Trade-off to know: while a strict limit (Max 1 or None) is active, idle chat or " +
                "voice apps are trimmed as cached apps, so their notifications can be delayed until " +
                "after the match. Android itself does the trimming — there is no kill-and-restart " +
                "churn loop from us.\n\n" +
            "• One-time ADB grant: Android only lets an app do this automatically after you grant " +
                "SET_PROCESS_LIMIT (and WRITE_SECURE_SETTINGS to switch the Developer options menu) " +
                "once with USB debugging on a PC. Without the grant, use the manual buttons or set " +
                "Battery > Restricted on heavy apps once (zero heat, survives reboot).",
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
        "The ready check reads real free-RAM figures, clears only this app's own cache and checks " +
            "Do Not Disturb access. On Android 13 and older it also asks the system to stop your " +
            "close-list apps (once every 5 minutes for automatic runs, so killed apps do not " +
            "restart in a loop that heats the phone). On Android 14+ normal apps cannot silently " +
            "stop other apps, so Dominant Booster focuses on Android's Background process limit " +
            "during boost (Auto background limit) plus Battery > Restricted and stopping recently " +
            "active apps from App info. Android manages RAM itself — no app can multiply RAM. The " +
            "numbers shown are real MemoryInfo values.",
    ),
    MLBB(
        "Mobile Legends & game profiles",
        "One tap on a game preset selects that game if it is installed, turns on Do Not Disturb, " +
            "turns ON auto background process limit during boost (temporarily Developer options ON " +
            "and your chosen Background process limit, restored on exit) and prefers Cloudflare " +
            "Private DNS (applied only when the one-time ADB grant is present). Built-in presets: " +
            "Mobile Legends, Wild Rift, PUBG Mobile / BGMI, Free Fire, Call of Duty: Mobile, " +
            "Honor of Kings, Arena of Valor, Roblox and Genshin Impact. Open 'More games' to see " +
            "every preset plus any other installed game on this phone. Automatic process limit " +
            "switching needs the one-time ADB grant (SET_PROCESS_LIMIT and WRITE_SECURE_SETTINGS). " +
            "Network focus is intentionally left OFF for these heat-safe presets and 'Block Google " +
            "push' is turned off: the local VPN drops other apps' packets, so they retry nonstop and " +
            "heat the modem and CPU. Tapping the button again turns the preset off and resets network " +
            "focus, DND, auto process limit and DNS preferences. Closing the app also turns the preset " +
            "off. It does not change in-game graphics or your account. Fan-made tool: not affiliated " +
            "with any game publisher, no special server route, priority matchmaking or guaranteed " +
            "ping. For heat: do not charge while hot, remove a thick case, keep Battery Saver off " +
            "while gaming, and use a graphics/FPS level the phone can hold steady.",
    ),
    CONNECT(
        "Connect other apps & standalone use",
        "After the one-time ADB grant, everything runs on this phone with no PC, no Shizuku and " +
            "no root. Ways other apps can connect: (1) Quick Settings tile — add Dominant Booster " +
            "from the notification shade's edit menu, then tap it to boost or stop from anywhere. " +
            "(2) Tasker, MacroDroid, Automate or custom launchers can send the broadcast actions " +
            "com.gameboost.action.EXTERNAL_START, EXTERNAL_STOP or EXTERNAL_TOGGLE with optional " +
            "extras 'package' or 'profile' (mlbb, wildrift, pubg, freefire, codm, hok, aov, roblox, " +
            "genshin) to package com.gameboost. (3) Deep links: dominantbooster://boost?profile=pubg " +
            "(or ?package=...) and dominantbooster://stop. (4) OEM Game Space / Game Mode apps are " +
            "detected and can be opened alongside boost and are never stopped. Turn off 'Allow " +
            "other apps to control boost' to block broadcasts and deep links. On Android 12+ " +
            "background starts may need battery Unrestricted; otherwise a tap-to-start notification " +
            "appears. The app never accepts shell commands, only those fixed boost actions.",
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
        snackbar.showSnackbar(msg, duration = SnackbarDuration.Long)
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
        // Compact dashboard. Scrollable as a safety net so the primary Boost
        // button is never clipped on shorter screens.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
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

            AutoProcessLimitBar(
                vm = vm,
                onDetails = { quickPanel = QuickPanel.BG },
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = { quickPanel = QuickPanel.BG },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Background limits", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { quickPanel = QuickPanel.GAMES },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("More games", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { quickPanel = QuickPanel.CONNECT },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Connect apps", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Text(
                "Runs on this phone — no PC needed after the one-time ADB grant. " +
                    "Chips open a setting · the gear opens every tool.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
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

                    QuickPanel.BG -> Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        ProcessLimitCard(
                            vm = vm,
                            onHelp = { helpTopic = HelpTopic.PROCESSES },
                        )
                        BackgroundProcessesCard(
                            vm = vm,
                            onHelp = { helpTopic = HelpTopic.PROCESSES },
                            onPickCloseList = {
                                quickPanel = null
                                picker = Picker.CLOSE
                            },
                        )
                    }

                    QuickPanel.GAMES -> GamesProfilesCard(
                        vm = vm,
                        onHelp = { helpTopic = HelpTopic.MLBB },
                        onApplied = { quickPanel = null },
                        onBrowseAll = {
                            quickPanel = null
                            picker = Picker.ALL
                        },
                    )

                    QuickPanel.CONNECT -> ConnectAppsCard(
                        vm = vm,
                        onHelp = { helpTopic = HelpTopic.CONNECT },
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

                GamesProfilesCard(
                    vm = vm,
                    onHelp = { helpTopic = HelpTopic.MLBB },
                    onApplied = { showSettings = false },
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

                ProcessLimitCard(
                    vm = vm,
                    onHelp = { helpTopic = HelpTopic.PROCESSES },
                )

                ConnectAppsCard(
                    vm = vm,
                    onHelp = { helpTopic = HelpTopic.CONNECT },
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
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { StatusChip("Network focus", state.networkFocus && state.vpnEstablished) }
                    item { StatusChip("DND", state.dndActive) }
                    item {
                        StatusChip(
                            label = state.processLimitLabel ?: "Bg limit",
                            active = state.processLimitActive,
                        )
                    }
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
private fun AutoProcessLimitBar(
    vm: MainViewModel,
    onDetails: () -> Unit,
) {
    val session by vm.session.collectAsStateWithLifecycle()
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Auto-stop background apps",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        when {
                            session.processLimitActive ->
                                "Active: ${session.processLimitLabel} · restores on stop"
                            !vm.limitControlGranted -> "Needs one-time ADB grant · tap Set"
                            !vm.autoProcessLimit -> "Off — background limit unchanged"
                            else ->
                                "In game: ${ProcessLimitOptions.shortLabel(vm.processLimitValue)} " +
                                    "· Dev options auto"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (session.processLimitActive) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(onClick = onDetails, modifier = Modifier.height(34.dp)) {
                    Text("Set", style = MaterialTheme.typography.labelLarge)
                }
                Switch(checked = vm.autoProcessLimit, onCheckedChange = vm::updateAutoProcessLimit)
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ProcessLimitOptions.CHOICES) { value ->
                    FilterChip(
                        selected = vm.processLimitValue == value,
                        onClick = { vm.updateProcessLimitValue(value) },
                        label = {
                            Text(
                                ProcessLimitOptions.shortLabel(value),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        },
                        modifier = Modifier.height(30.dp),
                    )
                }
            }
        }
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
                    !PrepController.canKillBackground() ->
                        if (vm.autoProcessLimit) "auto limit" else "manual"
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
            "Android manages RAM itself and cached apps cost almost no CPU. This clears only our " +
                "own cache and checks DND access. Stopping other apps is only automatic on Android " +
                "13 and older (close list); on Android 14+ use Background apps & battery limits so " +
                "you never trigger a heat-making kill-and-restart loop.",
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
            title = "Aggressive RAM clear (Android 13 and older only)",
            subtitle = "On Android 13 and older, also asks Android to stop other user apps before a " +
                "boost (never just from opening the app). Can cause restart churn and pause chats or " +
                "downloads. Blocked on Android 14+ — use Battery > Restricted there instead.",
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
private fun ProcessLimitCard(
    vm: MainViewModel,
    onHelp: () -> Unit,
) {
    val session by vm.session.collectAsStateWithLifecycle()

    SectionCard("Stop background processes (auto limit)", onHelp = onHelp) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Metric(
                label = "Limit now",
                value = vm.currentProcessLimit?.let(ProcessLimitOptions::shortLabel) ?: "?",
                modifier = Modifier.weight(1f),
            )
            Metric(
                label = "Dev options",
                value = if (vm.developerOptionsEnabled) "ON now" else "off now",
                modifier = Modifier.weight(1f),
            )
            Metric(
                label = "In game",
                value = if (vm.autoProcessLimit) {
                    ProcessLimitOptions.shortLabel(vm.processLimitValue)
                } else {
                    "unchanged"
                },
                modifier = Modifier.weight(1f),
            )
        }

        ToggleRow(
            title = "Auto background process limit while boosting",
            subtitle = "Boost temporarily turns Developer options ON and sets Background process " +
                "limit to your choice. Stop or exit restores your previous limit and closes " +
                "Developer options.",
            checked = vm.autoProcessLimit,
            onCheckedChange = vm::updateAutoProcessLimit,
        )
        ToggleRow(
            title = "Close Developer options after game",
            subtitle = "ON (your setting): Developer options is switched OFF when boost ends, even " +
                "if it was ON before. Turn OFF only if you want Developer options left ON.",
            checked = vm.closeDevOptionsAfter,
            onCheckedChange = vm::updateCloseDevOptionsAfter,
        )
        ToggleRow(
            title = "Auto-close 90s after leaving the game",
            subtitle = "Uses Android 'Usage access' (no ADB) to see the game left the screen. After " +
                "90 seconds outside the game with the screen on, boost stops and restores your old " +
                "limit and Developer options automatically.",
            checked = vm.autoCloseOutOfGame,
            onCheckedChange = vm::updateAutoCloseOutOfGame,
        )
        if (vm.autoCloseOutOfGame && !vm.usageAccessGranted) {
            Text(
                "Usage access is not allowed yet, so auto-close cannot see when you leave the game. " +
                    "Manual Stop and swiping the app away still restore everything.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
            OutlinedButton(onClick = vm::openUsageAccess) { Text("Allow Usage access") }
        }

        Text(
            "Background process limit during game:",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ProcessLimitOptions.CHOICES) { value ->
                FilterChip(
                    selected = vm.processLimitValue == value,
                    onClick = { vm.updateProcessLimitValue(value) },
                    label = { Text(ProcessLimitOptions.shortLabel(value)) },
                )
            }
        }
        Text(
            ProcessLimitOptions.choiceNote(vm.processLimitValue),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "This is Android's own Background process limit (same switch as in Developer options), " +
                "not force-stopping apps. It caps idle cached apps so Android frees RAM and does " +
                "not keep whole background stacks alive while your game runs. Foreground apps, the " +
                "game itself and running foreground services are not cached. Turning Developer options " +
                "off does not reset the limit by itself, so this app explicitly puts your old " +
                "limit back first, then closes Developer options (or restores its previous state " +
                "if you turned off 'Close Developer options after game'). USB debugging is a " +
                "separate switch and is never touched by us.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (session.active) {
            Text(
                when {
                    session.processLimitActive ->
                        "Session active: ${session.processLimitLabel} is on" +
                            (if (session.developerOptionsSessionOn) " and Developer options is ON" else "") +
                            ". Everything restores when you stop or leave."
                    vm.autoProcessLimit ->
                        "Session active, but the automatic limit did not apply — see notice below."
                    else -> "Session active with auto limit OFF."
                },
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = if (session.processLimitActive) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                },
            )
        }

        HorizontalDivider()
        when {
            vm.limitControlGranted && vm.secureSettingsGranted -> {
                Text(
                    "Automatic control granted: SET_PROCESS_LIMIT (background limit) and " +
                        "WRITE_SECURE_SETTINGS (temporary Developer options) are both allowed. " +
                        "No Shizuku, no root.",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            else -> {
                Text(
                    "One-time setup needed for automatic switching",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    buildString {
                        if (!vm.limitControlGranted) {
                            append(
                                "SET_PROCESS_LIMIT is not granted yet: without it Android blocks " +
                                    "this app from changing Background process limit. ",
                            )
                        }
                        if (!vm.secureSettingsGranted) {
                            append(
                                "WRITE_SECURE_SETTINGS is not granted yet: without it the app " +
                                    "cannot turn Developer options ON at start and OFF after.",
                            )
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                Text(
                    "Grant once from a PC over USB (no root, no Shizuku). It stays granted after " +
                        "reboot until you uninstall the app:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    SelectionContainer {
                        Text(
                            vm.processLimitAdbCommand,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
                OutlinedButton(
                    onClick = vm::copyProcessLimitAdbCommand,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Copy ADB grant command") }
                Text(
                    "How: 1) On the phone open Settings > About phone and tap Build number 7 times " +
                        "to unlock Developer options. 2) In Developer options turn on USB " +
                        "debugging and connect to your PC (allow USB debugging prompt). 3) Paste " +
                        "the command into PowerShell / Terminal on the PC and press Enter once. " +
                        "4) Reopen Dominant Booster — both badges above turn granted.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = vm::openDeveloperOptions,
                modifier = Modifier.weight(1f),
            ) { Text("Open Developer options") }
            OutlinedButton(
                onClick = { vm.refreshDeveloper() },
                modifier = Modifier.weight(1f),
            ) { Text("Refresh status") }
        }
        Text(
            "Without ADB you can still open Developer options > Background process limit and " +
                "pick 'At most 1 process' by hand before playing — it also resets to Standard " +
                "when you reboot the phone.",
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
    var showRestrictGuide by remember { mutableStateOf(false) }

    SectionCard("Background apps (no heat / no drain)", onHelp = onHelp) {
        Text(
            "No Shizuku, no root, no auto-clicking. Killing sleeping cached apps makes them " +
                "restart and heats the phone — stopping only active apps, or restricting their " +
                "battery once, actually saves power.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        HorizontalDivider()
        Text(
            "1. Stop drain permanently: Battery > Restricted",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            "Android blocks restricted apps' background jobs and alarms without killing and " +
                "restarting them. No heat, no battery drain, stays set after reboot. Do not restrict " +
                "dialer/SMS or chat apps you need instant calls from.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { showRestrictGuide = true }) { Text("How on my phone") }
            OutlinedButton(onClick = vm::openBatteryOptimizationList) { Text("Battery list") }
        }

        HorizontalDivider()
        Text(
            "2. Stop only apps active recently",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        if (!vm.usageAccessGranted) {
            Text(
                "Usage access is off. Allow it once and this card shows user apps actually used " +
                    "in the last 30 minutes, so you force-stop only apps that were really running — " +
                    "never sleeping cached apps.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = vm::openUsageAccess) { Text("Allow Usage access") }
        } else {
            Text(
                "Active in the last 30 min: ${vm.activeBackgroundApps.size} user app(s). Tap App info " +
                    "and Force stop once before playing, or tap Battery to restrict them.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (vm.activeBackgroundApps.isNotEmpty()) {
                OutlinedButton(onClick = vm::addActiveAppsToCloseList) {
                    Text("Add active apps to close list")
                }
                vm.activeBackgroundApps.take(8).forEach { entry ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "${entry.label} · used ${vm.lastUsedLabel(entry.packageName)}",
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = { vm.openAppInfo(entry.packageName) }) {
                                Text("App info (Force stop)")
                            }
                            TextButton(onClick = { vm.openBatteryLimit(entry.packageName) }) {
                                Text("Battery")
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider()
        Text(
            "Your close list (${vm.closePackages.size})",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onPickCloseList) { Text("Choose apps") }
            OutlinedButton(onClick = vm::addSuggestedHeavyApps) { Text("Add heavy apps") }
        }
        if (vm.closePackages.isEmpty()) {
            Text(
                "Nothing on your close list yet. 'Add heavy apps' suggests social/video/shopping " +
                    "apps (never messengers, dialer, SMS, launcher, keyboard, clock or your game).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            vm.closePackages.sortedBy { vm.appLabel(it) }.forEach { pkg ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            vm.appLabel(pkg),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val usedLabel = vm.lastUsedLabel(pkg)
                        if (usedLabel.isNotBlank()) {
                            Text(
                                "Last used $usedLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    TextButton(onClick = { vm.openAppInfo(pkg) }) { Text("App info") }
                    TextButton(onClick = { vm.openBatteryLimit(pkg) }) { Text("Battery") }
                }
            }
            Text(
                "In App info tap Force stop (stops it until you open it again). Tap Battery and set " +
                    "Restricted so it stays quiet in background even when you use it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (Build.VERSION.SDK_INT < 34) {
            OutlinedButton(
                onClick = vm::killBackgroundSelected,
                enabled = vm.closePackages.isNotEmpty(),
            ) {
                Text("Stop close list (Android 13 and older)")
            }
        }

        HorizontalDivider()
        Text(
            "Android Background process limit right now: " +
                (vm.currentProcessLimit?.let(ProcessLimitOptions::label) ?: "unreadable") +
                " · Developer options: ${if (vm.developerOptionsEnabled) "ON" else "off"}. " +
                (if (vm.autoProcessLimit) {
                    "Auto mode is ON: boost sets ${ProcessLimitOptions.label(vm.processLimitValue)} " +
                        "temporarily and restores this afterwards (settings in the card above)."
                } else {
                    "Auto mode is off — you can change it manually below."
                }),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = vm::openDeveloperOptions) { Text("Developer options") }
            OutlinedButton(onClick = vm::openAppSettings) { Text("All app settings") }
        }

        HorizontalDivider()
        Text(
            "Booster's own battery setting: ${if (vm.batteryExempt) "exempt" else "not exempt"}. " +
                "Keep THIS app exempt (unrestricted) only so its session survives while you play; " +
                "this is separate from restricting other apps above.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(onClick = vm::requestBatteryExemption) {
            Text(if (vm.batteryExempt) "Booster battery settings" else "Exempt booster (for session)")
        }
    }

    if (showRestrictGuide) {
        AlertDialog(
            onDismissRequest = { showRestrictGuide = false },
            title = { Text("Battery > Restricted on your brand") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "Easiest way on any brand: in this card tap Battery next to an app, then look " +
                            "for Restricted. If that opens App info instead, tap Battery (or Battery usage).",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        "• Pixel / Motorola / Nokia / stock Android: App info > Battery > choose " +
                            "Restricted.\n" +
                            "• Infinix / Tecno / itel (XOS / HiOS): App info > Battery usage (or Power " +
                                "usage) > Battery optimization / Background activity > set to Restrict " +
                                "(or Restrict background activity). Also in Phone Master > Battery check " +
                                "that the app is not whitelisted as 'Don't optimize'.\n" +
                            "• Samsung Galaxy: App info > Battery > Restricted. Or Settings > Battery > " +
                                "Background usage limits > Sleeping / Deep sleeping apps and add it.\n" +
                            "• Xiaomi / Redmi / POCO: App info > Battery saver > turn off 'No restrictions' " +
                                "and pick Restrict background activity (or Battery saver > Background " +
                                "activity > Restrict).\n" +
                            "• OPPO / Realme / OnePlus: App info > Battery usage > Battery optimization " +
                                "(or App battery management) > choose Optimize / Restrict background activity.\n" +
                            "• vivo / iQOO: App info > Battery > Background power consumption / High " +
                                "background power consumption > Restrict, or i Manager > Battery.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        "Labels vary slightly by Android version, but the key choice is Restricted / " +
                            "Restrict background activity (never Unrestricted). Apps restricted this way " +
                            "stay quiet until you open them — Android does not kill and restart them, so " +
                            "it causes no heat and no battery drain.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showRestrictGuide = false }) { Text("Got it") }
            },
        )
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
private fun GamesProfilesCard(
    vm: MainViewModel,
    onHelp: () -> Unit,
    onApplied: () -> Unit,
    onBrowseAll: () -> Unit,
) {
    SectionCard("More games — one-tap presets", onHelp = onHelp) {
        Text(
            "Pick any game: it selects the game, turns on DND, sets the temporary background " +
                "process limit while boosting and restores everything when boost stops or you " +
                "leave the game.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        GameProfiles.all.forEach { profile: GameProfile ->
            val installed = vm.installedGameForProfile(profile)
            val active = vm.activeProfileId == profile.id
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (installed != null) {
                    AppIcon(installed, 40.dp)
                } else {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surface),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            profile.shortName.take(2),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        profile.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        when {
                            active -> "Preset ON · tap Turn off to reset"
                            installed != null -> "Installed · ${installed.label}"
                            else -> "Not installed on this phone"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (active) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (installed != null) {
                    if (active) {
                        OutlinedButton(onClick = { vm.toggleGameProfile(profile.id) }) { Text("Turn off") }
                    } else {
                        Button(onClick = {
                            if (vm.applyGameProfile(profile.id)) onApplied()
                        }) { Text("Apply") }
                    }
                }
            }
        }

        HorizontalDivider()
        Text(
            "Any other game installed on this phone",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        val otherGames = vm.games.filter { GameProfiles.forPackage(it.packageName) == null }
        when {
            otherGames.isNotEmpty() -> {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(otherGames, key = { it.packageName }) { app ->
                        GameTile(
                            app = app,
                            selected = vm.selectedGame?.packageName == app.packageName,
                            onClick = {
                                vm.selectGameByPackage(app.packageName)
                                onApplied()
                            },
                        )
                    }
                }
                Text(
                    "Tap an installed game to select it for boost. The temporary process limit and " +
                        "DND toggle you set still apply; network focus stays as you set it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            else -> Text(
                if (vm.appsLoaded) {
                    "No other games detected. Use 'Browse all installed apps' to pick any app."
                } else {
                    "Scanning installed games…"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OutlinedButton(onClick = onBrowseAll) { Text("Browse all installed apps") }

        HorizontalDivider()
        Text(
            "OEM Game Space / Game Mode",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        val oem = vm.oemGameModeApp
        if (oem != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AppIcon(oem, 40.dp)
                Column(Modifier.weight(1f)) {
                    Text(oem.label, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Installed and protected from close lists and process limits.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(onClick = vm::openOemGameMode) { Text("Open") }
            }
            Text(
                "You can run ${oem.label}'s own performance mode alongside Dominant Booster. It is " +
                    "kept out of close lists and protected from the background limit so the OEM " +
                    "boost stays active during your match.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                "No OEM Game Space / Game Mode app detected. Dominant Booster works on its own " +
                    "without one.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ConnectAppsCard(
    vm: MainViewModel,
    onHelp: () -> Unit,
) {
    val context = LocalContext.current
    val profileIds = GameProfiles.all.joinToString(", ") { it.id }
    SectionCard("Connect apps & standalone control", onHelp = onHelp) {
        ToggleRow(
            title = "Allow other apps to control boost",
            subtitle = "Tasker, MacroDroid, Automate, game launchers and scripts can start or stop " +
                "boost with the fixed actions below. No shell commands are accepted.",
            checked = vm.allowExternalApps,
            onCheckedChange = vm::updateAllowExternalApps,
        )
        Text(
            "Standalone: after the one-time ADB grant, the app switches the limit, closes Developer " +
                "options and restores everything on the phone itself — no PC, no Shizuku, no internet.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        HorizontalDivider()
        Text(
            "1. Quick Settings tile",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            "Open the notification shade, tap the edit (pencil) button, and drag 'Dominant Booster' " +
                "into your tiles. One tap boosts the last chosen game (or MLBB) and the next tap " +
                "stops and restores. If Android blocks a background start, it opens the app instead.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        HorizontalDivider()
        Text(
            "2. Tasker / MacroDroid / Automate / launchers",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            "Send an explicit broadcast to package com.gameboost. Optional text extras: 'package' " +
                "(for example com.mobile.legends) or 'profile' (one of: $profileIds).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        CopySnippet("Start (or restart) boost", vm.externalStartAction, vm)
        CopySnippet("Toggle boost on / off", vm.externalToggleAction, vm)
        CopySnippet("Stop boost & restore limit", vm.externalStopAction, vm)
        CopySnippet("Profile ids", profileIds, vm)

        HorizontalDivider()
        Text(
            "3. Deep links (shortcuts, browser, automation)",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        CopySnippet("Boost a game profile", "dominantbooster://boost?profile=pubg", vm)
        CopySnippet(
            "Boost a package",
            "dominantbooster://boost?package=com.mobile.legends",
            vm,
        )
        CopySnippet("Stop & restore", "dominantbooster://stop", vm)

        HorizontalDivider()
        Text(
            "4. Test from your PC once (optional)",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        CopySnippet(
            "ADB start example",
            "adb shell am broadcast -a ${vm.externalStartAction} --es profile pubg -p ${context.packageName}",
            vm,
        )
        CopySnippet(
            "ADB stop example",
            "adb shell am broadcast -a ${vm.externalStopAction} -p ${context.packageName}",
            vm,
        )

        HorizontalDivider()
        Text(
            "Reliable background starts",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        if (vm.batteryExempt) {
            Text(
                "Battery: Unrestricted ✓ — external triggers can start boost in the background.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
        } else {
            Text(
                "Android 12+ blocks foreground-service starts from the background unless Dominant " +
                    "Booster is Unrestricted. Without it, an external trigger shows a 'Tap to start " +
                    "boost' notification instead.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = vm::requestBatteryExemption) {
                Text("Allow battery unrestricted")
            }
        }
        Text(
            "If DND is ON, grant Do Not Disturb access once so triggers do not have to stop for " +
                "consent. Turning 'Allow other apps to control boost' OFF blocks broadcasts and " +
                "deep links; the Quick Settings tile and this app keep working.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CopySnippet(label: String, value: String, vm: MainViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                SelectionContainer {
                    Text(
                        value,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(8.dp),
                    )
                }
            }
            TextButton(onClick = {
                vm.copyExternalSnippet(label, value, "Copied: $value")
            }) { Text("Copy") }
        }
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
