package app.wave.music.ui

import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import app.wave.music.data.SessionRepository
import app.wave.music.data.WaveSettings
import app.wave.music.data.signOutAndForget
import app.wave.music.playback.PlayerConnection
import app.wave.music.ui.components.LocalDesktop
import app.wave.music.ui.home.HomeScreen
import app.wave.music.ui.login.LoginScreen
import app.wave.music.ui.theme.WaveTheme
import app.wave.music.ui.welcome.WelcomeScreen
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collectLatest

/**
 * Wave, on any screen: restores your session, then shows sign-in, the welcome page or home.
 * [computer] switches on the computer patterns (dropdowns, shortcuts, no swipes);
 * [onPlayingChanged] lets the platform keep the screen awake while music plays;
 * [preview] (development builds) browses as a guest without signing in.
 */
@Composable
fun WaveApp(
    computer: Boolean,
    preview: Boolean = false,
    onPlayingChanged: (Boolean) -> Unit = {},
    /** The window's background (ARGB) and whether it's dark, for a title bar that matches (Windows). */
    onWindowColor: (argb: Int, dark: Boolean) -> Unit = { _, _ -> },
) {
    CompositionLocalProvider(LocalDesktop provides computer) {
        WaveTheme {
          // Text and icons default to the theme's color (black on a dark window otherwise).
          // Customize: the look's switches (read while drawing), text size and haptics, for everything.
          val look by WaveSettings.state.collectAsState()
          val phoneSaving by app.wave.music.platform.WavePlatform.current.powerSave.collectAsState()
          val onMobileData by app.wave.music.platform.WavePlatform.current.metered.collectAsState()
          app.wave.music.ui.components.DataSaver.on = look.saveData && onMobileData
          val saving = phoneSaving && look.saverLook
          val reduce = look.reduceMotion || app.wave.music.platform.WavePlatform.current.systemReduceMotion
          // Settings › Language (or the phone's).
          remember(look.language) { app.wave.music.i18n.L10n.apply(look.language) }
          app.wave.music.platform.PrismaLook.apply {
              legacy = look.legacyUi
              this.saving = saving
              reduceMotion = reduce
              highContrast = look.highContrast
              autoContrast = look.autoContrast
              calm = look.calmMotion || saving || reduce
              // High contrast: solid surfaces instead of see-through glass.
              blur = if (saving || look.highContrast) 0 else look.blurLevel
              corners = look.cornerStyle
              droplets = look.droplets && blur > 0
              dense = look.denseHome
          }
          // Droplets UI: the glass moves with the music. Each beat makes it glow and sends a ring
          // through the bottom bar. Off with reduced motion or the battery saver.
          val beatOn = app.wave.music.platform.PrismaLook.droplets && !app.wave.music.platform.PrismaLook.calm
          androidx.compose.runtime.LaunchedEffect(beatOn) {
              if (app.wave.music.platform.PrismaLook.previewMotion) return@LaunchedEffect
              app.wave.music.platform.PrismaLook.pulse = 0f
              app.wave.music.platform.PrismaLook.beatRing = 1f
              if (!beatOn) return@LaunchedEffect
              val glow = androidx.compose.animation.core.Animatable(0f)
              val ring = androidx.compose.animation.core.Animatable(1f)
              kotlinx.coroutines.coroutineScope {
                  launch { androidx.compose.runtime.snapshotFlow { glow.value }.collect { app.wave.music.platform.PrismaLook.pulse = it } }
                  launch { androidx.compose.runtime.snapshotFlow { ring.value }.collect { app.wave.music.platform.PrismaLook.beatRing = it } }
                  // The edges breathe with how loud it is, so they're always moving a little...
                  launch {
                      // Paused, the level stops arriving: let it settle back to still.
                      app.wave.music.playback.BeatBus.level.collectLatest { lv ->
                          kotlinx.coroutines.coroutineScope {
                              launch { glow.animateTo((lv * 0.32f).coerceIn(0f, 0.35f), androidx.compose.animation.core.spring(dampingRatio = 0.9f, stiffness = 60f)) }
                              kotlinx.coroutines.delay(900)
                              glow.animateTo(0f, androidx.compose.animation.core.tween(1200))
                          }
                      }
                  }
                  // ...and each beat sends a faint ring through the bar.
                  var last = app.wave.music.playback.BeatBus.beat.value
                  app.wave.music.playback.BeatBus.beat.collect { t ->
                      if (t == last) return@collect
                      last = t
                      launch { ring.snapTo(0f); ring.animateTo(1f, androidx.compose.animation.core.tween(1100, easing = androidx.compose.animation.core.LinearOutSlowInEasing)) }
                  }
              }
          }
          val baseDensity = androidx.compose.ui.platform.LocalDensity.current
          val baseHaptics = androidx.compose.ui.platform.LocalHapticFeedback.current
          val haptics = remember(baseHaptics, look.haptics) { app.wave.music.ui.components.FilteredHaptics(baseHaptics, look.haptics) }
          CompositionLocalProvider(
              androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(baseDensity.density, (if (look.followSystemText) baseDensity.fontScale else 1f) * look.textScale),
              androidx.compose.ui.platform.LocalHapticFeedback provides haptics,
          ) {
          CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides androidx.compose.material3.MaterialTheme.colorScheme.onBackground) {
            val background = androidx.compose.material3.MaterialTheme.colorScheme.background
            LaunchedEffect(background) {
                onWindowColor(background.toArgb(), background.luminance() < 0.5f)
            }
            val scope = rememberCoroutineScope()
            val session by SessionRepository.session.collectAsState()
            val restored by SessionRepository.restored.collectAsState()
            var signingIn by rememberSaveable { mutableStateOf(false) }

            val playing by remember { PlayerConnection.state.map { it.isPlaying }.distinctUntilChanged() }.collectAsState(false)
            // A video playing keeps the screen on too (while Wave is open).
            val videoPlaying = app.wave.music.playback.Video.engine?.state?.collectAsState()?.value?.playing == true
            DisposableEffect(playing || videoPlaying) {
                onPlayingChanged(playing || videoPlaying)
                onDispose { onPlayingChanged(false) }
            }

            // A guest tapped "Sign in with Google" somewhere in Wave.
            val askedToSignIn by SessionRepository.signInRequested.collectAsState()
            LaunchedEffect(askedToSignIn) {
                if (askedToSignIn) {
                    signingIn = true
                    SessionRepository.signInHandled()
                }
            }

            LaunchedEffect(Unit) {
                WaveSettings.load()
                if (!SessionRepository.restored.value) SessionRepository.restore()
                if (preview) SessionRepository.startPreview()
            }

            val settingsReady by WaveSettings.ready.collectAsState()

            val setupDone by remember { WaveSettings.state.map { it.setupDone }.distinctUntilChanged() }.collectAsState(true)
            if (signingIn) {
                LoginScreen(onDone = { signingIn = false }, onCancel = { signingIn = false })
            } else if (restored && settingsReady && !setupDone && !preview) {
                // First run (or after Erase info): set Wave up, signing in along the way.
                app.wave.music.ui.welcome.SetupScreen(
                    session = session,
                    onSignIn = { signingIn = true },
                    onGuest = { scope.launch { SessionRepository.startGuest() } },
                )
            } else if (restored && settingsReady) {
                val current = session
                if (current == null) {
                    WelcomeScreen(onSignIn = { signingIn = true }, onGuest = { scope.launch { SessionRepository.startGuest() } })
                } else {
                    // A guest's "sign out" is signing in.
                    HomeScreen(session = current, onSignOut = { if (current.guest) signingIn = true else scope.launch { signOutAndForget() } })
                }
            }
            // Each time Wave starts: open on the wave of color, which rolls away (drawn over everything).
            if (!app.wave.music.ui.home.Opening.done && !preview && restored && settingsReady) {
                app.wave.music.ui.home.OpeningWave { app.wave.music.ui.home.Opening.done = true }
            }
          }
          }
        }
    }
}
