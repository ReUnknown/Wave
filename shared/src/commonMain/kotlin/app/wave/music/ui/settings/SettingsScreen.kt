package app.wave.music.ui.settings

import androidx.compose.material.icons.rounded.Science
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.rounded.Close
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wave.music.data.Settings
import app.wave.music.data.Updater
import app.wave.music.data.WaveSettings
import app.wave.music.playback.AudioQuality
import app.wave.music.ui.components.WaveMotion
import app.wave.music.ui.components.pressable
import kotlinx.coroutines.launch

/**
 * Wave's settings, as a few short cards: each setting has an icon, a name and one plain line
 * saying what it does. Shown at the bottom of the account panel on phones and tablets (swipe it
 * up), and in a dialog on computers.
 */
@Composable
fun SettingsContent() {
    val scope = rememberCoroutineScope()
    val settings by WaveSettings.state.collectAsState()
    val update by Updater.state.collectAsState()
    val c = MaterialTheme.colorScheme
    val platform = app.wave.music.platform.WavePlatform.current
    fun change(block: (Settings) -> Settings) {
        scope.launch { WaveSettings.update(block) }
    }
    Column {
    // Phones: Wave 2.0 once it's out (or, until then, the beta).
    if (!platform.isComputer) Wave2Banner()
    // Computers: say plainly that this app has stopped getting updates, and where to go.
    if (app.wave.music.ui.components.DesktopSunset.applies) {
        Column(
            Modifier
                .padding(top = 12.dp)
                .fillMaxWidth()
                .background(c.primaryContainer, RoundedCornerShape(28.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(app.wave.music.ui.components.DesktopSunset.title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = c.onPrimaryContainer)
            Text(app.wave.music.ui.components.DesktopSunset.message, fontSize = 14.sp, lineHeight = 19.sp, color = c.onPrimaryContainer.copy(alpha = 0.85f))
            app.wave.music.ui.components.GetWaveMiniButton()
        }
    }
    Eyebrow("Looks")
    Group {
        Toggle(Icons.Rounded.Palette, "Match song colors", "Wave takes on the colors of what's playing", settings.matchSongColors) { on ->
            change { it.copy(matchSongColors = on) }
        }
        Divider()
        Toggle(Icons.Rounded.GraphicEq, "Move with the music", "Shapes pulse and waves flow with the beat", settings.moveWithMusic) { on ->
            change { it.copy(moveWithMusic = on) }
        }
        // Computers with the mini player: WaveMini.
        if (app.wave.music.ui.components.LocalDesktop.current && platform.hasMiniPlayer) {
            Divider()
            Toggle(Icons.Rounded.PictureInPictureAlt, "WaveMini", "A tiny player that floats on top, with Up next, lyrics and search built in", settings.waveMini) { on ->
                change { it.copy(waveMini = on) }
            }
        }
        // The computer app: how big everything is drawn (also ⌘/Ctrl + and −).
        if (platform.scalesInterface) {
            Divider()
            Choice(
                icon = Icons.Rounded.ZoomIn,
                title = "Interface size",
                description = "How big Wave is in its window (⌘/Ctrl + and − work too)",
                options = listOf(0.8f to "80%", 0.9f to "90%", 1f to "100%", 1.1f to "110%", 1.25f to "125%"),
                selected = listOf(0.8f, 0.9f, 1f, 1.1f, 1.25f).minBy { kotlin.math.abs(it - settings.uiScale) },
            ) { scale -> change { it.copy(uiScale = scale) } }
        }
    }

    Eyebrow("Sound")
    Group {
        Choice(
            icon = Icons.Rounded.HighQuality,
            title = "Audio quality",
            description = when (settings.audioQuality) {
                AudioQuality.HIGH -> "The best Wave can get"
                AudioQuality.AUTO -> "Best on Wi-Fi, lighter on mobile data"
                AudioQuality.LOW -> "Uses the least data"
            },
            options = listOf(AudioQuality.LOW to "Low", AudioQuality.AUTO to "Auto", AudioQuality.HIGH to "High"),
            selected = settings.audioQuality,
        ) { q -> change { it.copy(audioQuality = q) } }
        Divider()
        Toggle(Icons.Rounded.VolumeUp, "Even volume", "Loud songs are turned down so everything sounds the same", settings.evenVolume) { on ->
            change { it.copy(evenVolume = on) }
        }
        Divider()
        Choice(
            icon = Icons.Rounded.SwapHoriz,
            title = "Crossfade",
            description = if (settings.crossfadeSeconds == 0) "Songs play one after another" else "Songs blend into each other over ${settings.crossfadeSeconds} seconds",
            options = listOf(0 to "Off", 3 to "3s", 6 to "6s", 9 to "9s", 12 to "12s"),
            selected = settings.crossfadeSeconds,
        ) { s -> change { it.copy(crossfadeSeconds = s) } }
    }

    Eyebrow("Playback")
    Group {
        Toggle(Icons.Rounded.PlayCircle, "Keep the music going", "When a playlist ends, carry on with similar songs", settings.autoplay) { on ->
            change { it.copy(autoplay = on) }
        }
        Divider()
        Toggle(Icons.Rounded.FastForward, "Skip silence", "Trims the quiet gaps in songs", settings.skipSilence) { on ->
            change { it.copy(skipSilence = on) }
        }
        // Phones and tablets only: on computers there's no battery to save this way.
        if (!platform.isComputer) {
            Divider()
            Toggle(Icons.Rounded.BatterySaver, "Save battery while playing", "The phone's audio chip plays the music when Wave isn't on screen (off with Skip silence)", settings.lowPowerPlayback) { on ->
                change { it.copy(lowPowerPlayback = on) }
            }
        }
    }

    // Googlebook, ChromeOS or a keyboard case: show what the keys do.
    if (platform.isComputer || platform.hasKeyboard) {
        Eyebrow("Keyboard")
        Group {
            listOf(
                "Play or pause" to "Space",
                "Next / previous song" to "Ctrl  →  /  ←",
                "Search" to "Ctrl  F   or   /",
                "Like the song" to "Ctrl  L",
                "Back" to "Esc",
            ).forEachIndexed { i, (action, keys) ->
                if (i > 0) Divider()
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(action, Modifier.weight(1f), fontSize = 15.sp, color = c.onSurface)
                    Text(
                        keys,
                        Modifier
                            .background(c.surfaceContainerHighest, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = c.onSurfaceVariant,
                    )
                }
            }
        }
    }

    Eyebrow("About")
    Group {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconTile(Icons.Rounded.SystemUpdate)
            Column(Modifier.weight(1f)) {
                Text("Wave ${platform.appVersion}", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.onSurface)
                Text(
                    when (val u = update) {
                        Updater.State.Idle -> "Tap Check to look for a new version"
                        Updater.State.Checking -> "Checking…"
                        Updater.State.UpToDate -> "You're up to date"
                        Updater.State.Failed -> "Couldn't check right now"
                        is Updater.State.Available -> "Wave ${u.release.version} is ready to download"
                        is Updater.State.Downloading -> "Downloading Wave ${u.release.version}…"
                        is Updater.State.Ready -> "Wave ${u.release.version} is ready to install"
                    },
                    fontSize = 13.sp,
                    color = c.onSurfaceVariant,
                )
            }
            val (label, action) = when (val u = update) {
                is Updater.State.Available -> "Update" to { scope.launch { Updater.download(u.release) }; Unit }
                is Updater.State.Ready -> "Install" to { Updater.install(u.file) }
                is Updater.State.Downloading, Updater.State.Checking -> null to null
                else -> "Check" to { scope.launch { Updater.check(force = true) }; Unit }
            }
            if (label != null && action != null) {
                Box(
                    Modifier
                        .height(40.dp)
                        .pressable(RoundedCornerShape(20.dp), c.primary, pressedScale = 0.92f, onClick = action)
                        .padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(label, color = c.onPrimary, fontWeight = FontWeight.SemiBold) }
            }
        }
        (update as? Updater.State.Downloading)?.let { u ->
            LinearProgressIndicator(
                progress = { u.progress },
                modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 14.dp),
            )
        }
        Divider()
        Toggle(Icons.Rounded.Autorenew, "Update automatically", "Wave looks for a new version once a day", settings.checkUpdates) { on ->
            change { it.copy(checkUpdates = on) }
        }
        Divider()
        // The beta channel: Wave 2.0 betas come in as updates too.
        Toggle(Icons.Rounded.Science, "Beta updates", "Get Wave 2.0 betas as updates. Early, with rough edges; going back means reinstalling", settings.betaUpdates) { on ->
            change { it.copy(betaUpdates = on) }
            scope.launch { Updater.check(force = true) }
        }
    }
    }
}

@Composable
internal fun Eyebrow(text: String) {
    Text(
        text.uppercase(),
        Modifier.padding(start = 8.dp, top = 24.dp, bottom = 8.dp),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun Group(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(28.dp))
            .padding(horizontal = 12.dp),
        content = content,
    )
}

@Composable
private fun Divider() {
    // Starts under the text, not under the icon.
    Box(Modifier.fillMaxWidth().padding(start = 62.dp).height(1.dp).background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)))
}

/** The little rounded square an icon sits in at the start of a row. */
@Composable
private fun IconTile(icon: ImageVector) {
    Box(
        Modifier.size(40.dp).background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer) }
}

@Composable
private fun Toggle(icon: ImageVector, title: String, description: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { onChange(!checked) }
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        IconTile(icon)
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            Text(description, fontSize = 13.sp, lineHeight = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** A connected segmented choice: the picked one fills in and rounds out. */
@Composable
private fun <T> Choice(icon: ImageVector, title: String, description: String, options: List<Pair<T, String>>, selected: T, onPick: (T) -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.padding(horizontal = 8.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconTile(icon)
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.onSurface)
                Text(description, fontSize = 13.sp, lineHeight = 17.sp, color = c.onSurfaceVariant)
            }
        }
        Row(Modifier.padding(top = 12.dp).fillMaxWidth().height(44.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            options.forEachIndexed { i, (value, label) ->
                val on = value == selected
                val outer by animateDpAsState(if (on) 22.dp else 8.dp, WaveMotion.bouncy(), label = "segment")
                val start = if (i == 0) 22.dp else outer.coerceAtMost(if (on) 22.dp else 8.dp)
                val end = if (i == options.lastIndex) 22.dp else outer.coerceAtMost(if (on) 22.dp else 8.dp)
                val fill by animateColorAsState(if (on) c.primary else c.surfaceContainerHighest, tween(160), label = "segmentFill")
                val ink by animateColorAsState(if (on) c.onPrimary else c.onSurface, tween(160), label = "segmentInk")
                Box(
                    Modifier
                        .weight(1f)
                        .height(44.dp)
                        .pressable(RoundedCornerShape(start, end, end, start), fill, pressedScale = 0.94f) { onPick(value) },
                    contentAlignment = Alignment.Center,
                ) { Text(label, color = ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
            }
        }
    }
}


/** On computers: settings in a centered dialog instead of a panel sliding up from the bottom. */
@Composable
fun SettingsDialog(onDismiss: () -> Unit) {
    val c = MaterialTheme.colorScheme
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        androidx.compose.material3.Surface(
            shape = RoundedCornerShape(28.dp),
            color = c.surfaceContainer,
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth(0.9f)
                .fillMaxHeight(0.86f),
        ) {
            Column {
                Row(Modifier.fillMaxWidth().padding(start = 28.dp, end = 12.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Settings", Modifier.weight(1f), fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = c.onSurface)
                    androidx.compose.material3.IconButton(onClick = onDismiss) {
                        Icon(androidx.compose.material.icons.Icons.Rounded.Close, "Close settings", tint = c.onSurfaceVariant)
                    }
                }
                Column(
                    Modifier
                        .verticalScroll(androidx.compose.foundation.rememberScrollState())
                        .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
                ) { SettingsContent() }
            }
        }
    }
}


/** What's new in Wave 2.0, in a few lines (for the launch card and pop-up). */
private val wave2Highlights = listOf(
    "A new look: frosted glass, a new home, player and lyrics",
    "Music videos, live radio and downloads",
    "Light mode, accessibility, and five languages",
    "Your account, likes and settings come along",
)

/** The button that gets a release: download, then install, with progress in between. */
@Composable
private fun GetButton(release: Updater.Release, idle: String, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val update by Updater.state.collectAsState()
    val state = update
    val (label, action) = when {
        state is Updater.State.Downloading && state.release.version == release.version -> "Downloading ${(state.progress * 100).toInt()}%" to null
        state is Updater.State.Ready && state.release.version == release.version -> "Install Wave ${release.version}" to { Updater.install(state.file) }
        else -> idle to { scope.launch { Updater.download(release) }; Unit }
    }
    Box(
        modifier
            .height(48.dp)
            .background(if (action != null) c.primary else c.primary.copy(alpha = 0.5f), androidx.compose.foundation.shape.CircleShape)
            .then(if (action != null) Modifier.clickable { action() } else Modifier)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = c.onPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
}

/**
 * The card at the top of Settings: once Wave 2.0 is out, its launch card; until then, the beta's.
 */
@Composable
private fun Wave2Banner() {
    var stable by remember { mutableStateOf<Updater.Release?>(null) }
    var checked by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { stable = Updater.findWave2(); checked = true }
    val release = stable
    if (release == null) {
        if (checked) PrismaBetaBanner()
        return
    }
    val c = MaterialTheme.colorScheme
    Column(
        Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(c.primaryContainer, c.tertiaryContainer)), RoundedCornerShape(28.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            app.wave.music.ui.components.WaveMark(c.onPrimaryContainer, size = 34.dp)
            Column {
                Text("IT'S HERE", fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = c.onPrimaryContainer.copy(alpha = 0.7f))
                Text("Wave 2.0", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = c.onPrimaryContainer)
            }
        }
        wave2Highlights.forEach { Text("•  $it", fontSize = 14.sp, lineHeight = 19.sp, color = c.onPrimaryContainer.copy(alpha = 0.85f)) }
        GetButton(release, "Get Wave 2.0")
    }
}

/** Once, when Wave 2.0 comes out: what it is, and a button that installs it over this Wave. */
@Composable
fun Wave2Dialog(release: Updater.Release, onDismiss: () -> Unit) {
    val c = MaterialTheme.colorScheme
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        icon = { app.wave.music.ui.components.WaveMark(c.primary, size = 40.dp) },
        title = { Text("Wave 2.0 is here", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                wave2Highlights.forEach { Text("•  $it", fontSize = 15.sp, lineHeight = 20.sp) }
                Text("It installs over this Wave. You can keep using 1.x if you'd rather.", Modifier.padding(top = 6.dp), fontSize = 13.sp, color = c.onSurfaceVariant)
            }
        },
        confirmButton = { GetButton(release, "Get Wave 2.0") },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Not now") } },
    )
}

/**
 * Wave Prisma, the 2.0 beta: what it is, and one button that downloads it and installs it over
 * this Wave (it keeps your account and settings). Only shown when a beta is out.
 */
@Composable
private fun PrismaBetaBanner() {
    val c = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val update by Updater.state.collectAsState()
    var beta by remember { mutableStateOf<Updater.Release?>(null) }
    LaunchedEffect(Unit) { beta = Updater.findBeta() }
    val found = beta ?: return
    Column(
        Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .background(
                androidx.compose.ui.graphics.Brush.linearGradient(listOf(c.primaryContainer, c.tertiaryContainer)),
                RoundedCornerShape(28.dp),
            )
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            app.wave.music.ui.components.WaveMark(c.onPrimaryContainer, size = 34.dp)
            Column {
                Text("BETA", fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = c.onPrimaryContainer.copy(alpha = 0.7f))
                Text("Try Wave Prisma", fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = c.onPrimaryContainer)
            }
        }
        Text(
            "Wave 2.0, early: a new home and bottom bar, frosted glass, a new player and lyrics, light mode, and lots to customize, Legacy look included. It installs over this Wave and keeps your account and settings. Going back to 1.x means reinstalling.",
            fontSize = 14.sp, lineHeight = 19.sp, color = c.onPrimaryContainer.copy(alpha = 0.85f),
        )
        val state = update
        val (label, action) = when {
            state is Updater.State.Downloading && state.release.version == found.version -> "Downloading ${(state.progress * 100).toInt()}%" to null
            state is Updater.State.Ready && state.release.version == found.version -> "Install Wave ${found.version}" to { Updater.install(state.file) }
            else -> "Get the beta" to { scope.launch { Updater.download(found) }; Unit }
        }
        Box(
            Modifier
                .height(46.dp)
                .background(if (action != null) c.primary else c.primary.copy(alpha = 0.5f), androidx.compose.foundation.shape.CircleShape)
                .then(if (action != null) Modifier.clickable { action() } else Modifier)
                .padding(horizontal = 22.dp),
            contentAlignment = Alignment.Center,
        ) { Text(label, color = c.onPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
    }
}
