package app.wave.music.ui.library
import app.wave.music.ui.components.DropletFill
import androidx.compose.ui.graphics.Color

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wave.music.data.Downloads
import app.wave.music.platform.PrismaLook
import app.wave.music.platform.prismaDisplayFont
import app.wave.music.platform.prismaTextFont
import app.wave.music.platform.topBarPadding
import app.wave.music.playback.NowPlaying
import app.wave.music.playback.PlayRequest
import app.wave.music.playback.PlaybackContext
import app.wave.music.ui.components.ArtSize
import app.wave.music.ui.menu.LocalItemMenu
import app.wave.music.ui.components.LocalMiniPlayerSpace
import app.wave.music.ui.components.atSize
import app.wave.music.ui.components.blocksTouchesBelow
import app.wave.music.ui.components.pressable
import app.wave.music.ui.detail.PageActions
import app.wave.music.ui.i18n.Icon
import app.wave.music.ui.i18n.Text
import app.wave.music.ui.menu.MenuTarget
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun display(size: TextUnit, weight: FontWeight = FontWeight.Bold) = TextStyle(fontFamily = prismaDisplayFont, fontSize = size, fontWeight = weight)
private fun body(size: TextUnit, weight: FontWeight = FontWeight.Normal) = TextStyle(fontFamily = prismaTextFont, fontSize = size, fontWeight = weight)

private fun sizeText(bytes: Long): String = when {
    bytes >= 1024L * 1024 * 1024 -> "%.1f GB".format(bytes / (1024.0 * 1024 * 1024))
    else -> "${bytes / (1024 * 1024)} MB"
}

/** Songs saved on this phone (they play with no connection), and the ones on their way. */
@Composable
fun DownloadsScreen(actions: PageActions) {
    val c = MaterialTheme.colorScheme
    val songs by Downloads.songs.collectAsState()
    val progress by Downloads.progress.collectAsState()
    var bytes by remember { mutableLongStateOf(0L) }
    LaunchedEffect(songs.size) { bytes = withContext(Dispatchers.IO) { Downloads.bytes() } }
    val context = PlaybackContext("downloads", "Downloads", songs.firstOrNull()?.artworkUrl, null, isCollection = true)
    fun play(index: Int, shuffle: Boolean) {
        if (songs.isNotEmpty()) actions.play(PlayRequest(songs, index, context, shuffle))
    }
    Box(Modifier.fillMaxSize().blocksTouchesBelow().background(c.background), contentAlignment = Alignment.TopCenter) {
        app.wave.music.ui.home.PageBackdrop()
        LazyColumn(Modifier.widthIn(max = 840.dp).fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp + LocalMiniPlayerSpace.current)) {
            item(key = "head") {
                Column(Modifier.topBarPadding().padding(horizontal = 16.dp)) {
                    Box(
                        Modifier.size(48.dp).pressable(CircleShape, c.onBackground.copy(alpha = 0.08f), pressedScale = 0.88f, onClick = actions.back),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = c.onBackground) }
                    Text("Downloads", Modifier.padding(top = 14.dp, start = 4.dp), color = c.onBackground, style = display(34.sp).copy(letterSpacing = (-0.6).sp))
                    Text(
                        if (songs.isEmpty()) "Songs you download play with no connection." else if (songs.size == 1) "1 song · {0}".replace("{0}", sizeText(bytes)) else "{0} songs · {1}".replace("{0}", songs.size.toString()).replace("{1}", sizeText(bytes)),
                        Modifier.padding(start = 4.dp, top = 2.dp, bottom = 16.dp),
                        color = c.onBackground.copy(alpha = 0.65f), style = body(15.sp),
                    )
                    if (songs.isNotEmpty()) Row(Modifier.fillMaxWidth().height(52.dp).padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Pill(Icons.Rounded.PlayArrow, "Play all", c.primary, c.onPrimary, Modifier.weight(1f)) { play(0, false) }
                        Pill(Icons.Rounded.Shuffle, "Shuffle", c.onBackground.copy(alpha = 0.1f), c.onBackground, Modifier.weight(1f)) { play(0, true) }
                    }
                }
            }
            val waiting = progress.keys.toList()
            if (waiting.isNotEmpty()) {
                item(key = "dl-h") { Heading("Downloading") }
                items(waiting, key = { "dl-$it" }) { id ->
                    val p = progress[id] ?: 0f
                    val song = Downloads.queuedSong(id)
                    val fill by animateFloatAsState(p, label = "dl")
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(Modifier.size(48.dp).clip(RoundedCornerShape(PrismaLook.corner(12.dp))).background(c.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                            if (song?.artworkUrl != null) AsyncImage(song.artworkUrl.atSize(ArtSize.THUMB), null, Modifier.fillMaxSize().alpha(0.55f), contentScale = ContentScale.Crop)
                            Icon(Icons.Rounded.DownloadForOffline, null, tint = if (song?.artworkUrl != null) androidx.compose.ui.graphics.Color.White else c.primary)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(song?.title ?: "Waiting…", color = c.onBackground, style = body(15.sp, FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(c.onBackground.copy(alpha = 0.12f))) {
                                    Box(Modifier.fillMaxHeight().fillMaxWidth(fill.coerceIn(0f, 1f)).clip(CircleShape).background(c.primary))
                                }
                                Text(
                                    if (p > 0f) "{0}%".replace("{0}", (p * 100).toInt().toString()) else "Waiting…",
                                    Modifier.padding(start = 10.dp), color = c.onBackground.copy(alpha = 0.6f), style = body(12.sp),
                                )
                            }
                        }
                        Box(Modifier.size(40.dp).clip(CircleShape).clickable { Downloads.remove(id) }, contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Close, "Cancel", tint = c.onBackground.copy(alpha = 0.6f), modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
            if (songs.isEmpty() && waiting.isEmpty()) item(key = "empty") {
                Column(Modifier.fillMaxWidth().padding(top = 48.dp, start = 32.dp, end = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.DownloadForOffline, null, tint = c.primary, modifier = Modifier.size(56.dp))
                    Text("Nothing downloaded yet", Modifier.padding(top = 12.dp), color = c.onBackground, style = display(19.sp, FontWeight.SemiBold))
                    Text("Tap ⋮ on a song, album or playlist and choose Download.", Modifier.padding(top = 4.dp), color = c.onBackground.copy(alpha = 0.65f), style = body(14.sp).copy(textAlign = androidx.compose.ui.text.style.TextAlign.Center))
                }
            }
            if (songs.isNotEmpty()) item(key = "songs-h") { Heading("On this phone") }
            items(songs, key = { "s-" + it.videoId }) { song ->
                SongRow(song, onClick = { play(songs.indexOf(song), false) })
            }
        }
    }
}

@Composable
private fun Heading(text: String) {
    Text(text, Modifier.padding(start = 20.dp, top = 18.dp, bottom = 6.dp), color = MaterialTheme.colorScheme.onBackground, style = display(20.sp))
}

@Composable
private fun SongRow(song: NowPlaying, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val menu = LocalItemMenu.current
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        AsyncImage(song.artworkUrl?.atSize(ArtSize.THUMB), null, Modifier.size(48.dp).clip(RoundedCornerShape(PrismaLook.corner(12.dp))).background(c.surfaceContainerHigh), contentScale = ContentScale.Crop)
        Column(Modifier.weight(1f)) {
            Text(song.title, color = c.onBackground, style = body(15.sp, FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song.artist, color = c.onBackground.copy(alpha = 0.6f), style = body(13.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        val dots = PrismaLook.droplets
        val openMenu = { menu.open(MenuTarget.Song(song.videoId, song.title, song.artist, song.artworkUrl, album = song.album)) }
        Box(
            Modifier.size(40.dp).then(if (dots) Modifier.padding(2.dp).pressable(CircleShape, Color.Transparent, pressedScale = 0.86f, onClick = openMenu) else Modifier.clip(CircleShape).clickable(onClick = openMenu)),
            contentAlignment = Alignment.Center,
        ) {
            if (dots) DropletFill(CircleShape, c.onBackground.copy(alpha = 0.07f), c.primary)
            Icon(Icons.Rounded.MoreVert, "More options", tint = c.onBackground.copy(alpha = 0.6f), modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun Pill(icon: ImageVector, label: String, fill: androidx.compose.ui.graphics.Color, ink: androidx.compose.ui.graphics.Color, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.fillMaxHeight().pressable(RoundedCornerShape(PrismaLook.corner(24.dp)), fill, pressedScale = 0.95f, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = ink, modifier = Modifier.size(20.dp))
        Text("  $label", color = ink, style = body(15.sp, FontWeight.SemiBold))
    }
}
