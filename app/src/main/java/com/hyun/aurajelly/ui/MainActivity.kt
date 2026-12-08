package com.hyun.aurajelly.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.hyun.aurajelly.AuraJellyApp
import com.hyun.aurajelly.data.ActiveMode
import com.hyun.aurajelly.data.DisplayMode
import com.hyun.aurajelly.data.JellyConfig
import com.hyun.aurajelly.data.JellyRuntimeController
import com.hyun.aurajelly.overlay.JellyAccessibilityOverlayService
import com.hyun.aurajelly.overlay.JellyOverlayService
import com.hyun.aurajelly.sim.JellyPaletteId
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    private val hasOverlayPermission = mutableStateOf(false)

    private val notifPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            // Proceed regardless; overlay service still works if user declines notification
            launchPreferredMode((application as AuraJellyApp).configRepository.config.value.preferredMode)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        refreshPermissions()

        val repo = (application as AuraJellyApp).configRepository

        setContent {
            val config by repo.config.collectAsState()
            val activeMode by JellyRuntimeController.activeMode.collectAsState()
            val isPaused by JellyRuntimeController.isPaused.collectAsState()
            val overlayGranted by hasOverlayPermission
            val a11yConnected by JellyAccessibilityOverlayService.isConnected.collectAsState()
            val a11yEnabled by JellyAccessibilityOverlayService.overlayEnabled.collectAsState()
            val a11yError by JellyAccessibilityOverlayService.lastError.collectAsState()

            AuraJellyTheme {
                ControlScreen(
                    config = config,
                    activeMode = activeMode,
                    isPaused = isPaused,
                    overlayGranted = overlayGranted,
                    a11yConnected = a11yConnected,
                    a11yEnabled = a11yEnabled,
                    a11yError = a11yError,
                    onOpenAccessibilitySettings = {
                        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    },
                    onToggleA11yOverlay = {
                        JellyAccessibilityOverlayService.setOverlayEnabled(!a11yEnabled)
                    },
                    onGrantOverlay = { openOverlaySettings() },
                    onStartOrStop = {
                        if (activeMode == ActiveMode.NONE) {
                            startWithPermissions(config.preferredMode)
                        } else {
                            stopEverything()
                        }
                    },
                    onTogglePause = {
                        if (activeMode == ActiveMode.OVERLAY) {
                            val intent = Intent(this, JellyOverlayService::class.java)
                                .setAction(JellyOverlayService.ACTION_TOGGLE_PAUSE)
                            startService(intent)
                        }
                    },
                    onSelectMode = { mode ->
                        repo.update { it.copy(preferredMode = mode) }
                        if (activeMode != ActiveMode.NONE) {
                            startWithPermissions(mode)
                        }
                    },
                    onSelectPalette = { palette ->
                        repo.update { it.copy(palette = palette) }
                    },
                    onGlowChange = { glow ->
                        repo.update { it.copy(glow = glow) }
                    },
                    onCountChange = { count ->
                        repo.update { it.copy(count = count) }
                    },
                    onSpeedChange = { speed ->
                        repo.update { it.copy(speed = speed) }
                    },
                    onSizeChange = { size ->
                        repo.update { it.copy(size = size) }
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPermissions()
    }

    private fun refreshPermissions() {
        hasOverlayPermission.value = Settings.canDrawOverlays(this)
    }

    private fun openOverlaySettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        startActivity(intent)
    }

    private fun startWithPermissions(mode: DisplayMode) {
        if (mode == DisplayMode.OVERLAY) {
            if (!Settings.canDrawOverlays(this)) {
                openOverlaySettings()
                return
            }
            val notifGranted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!notifGranted) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        launchPreferredMode(mode)
    }

    private fun launchPreferredMode(mode: DisplayMode) {
        val actions = JellyRuntimeController.beginMode(mode)
        if (actions.stopOverlay) {
            JellyOverlayService.stop(this)
        }
        when (mode) {
            DisplayMode.OVERLAY -> JellyOverlayService.start(this)
            DisplayMode.PANEL -> PanelModeActivity.launch(this)
        }
    }

    private fun stopEverything() {
        val actions = JellyRuntimeController.stopAll()
        if (actions.stopOverlay) {
            JellyOverlayService.stop(this)
        }
    }
}

@Composable
private fun AuraJellyTheme(content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = Color(0xFF9BE6FF),
        onPrimary = Color(0xFF06131D),
        secondary = Color(0xFFE578C2),
        background = Color(0xFF070A12),
        surface = Color(0xFF101624),
        onBackground = Color(0xFFE6EDF7),
        onSurface = Color(0xFFE6EDF7),
        surfaceVariant = Color(0xFF1A2234),
        onSurfaceVariant = Color(0xFF97A6BF)
    )
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
private fun ControlScreen(
    config: JellyConfig,
    activeMode: ActiveMode,
    isPaused: Boolean,
    overlayGranted: Boolean,
    a11yConnected: Boolean,
    a11yEnabled: Boolean,
    a11yError: String?,
    onOpenAccessibilitySettings: () -> Unit,
    onToggleA11yOverlay: () -> Unit,
    onGrantOverlay: () -> Unit,
    onStartOrStop: () -> Unit,
    onTogglePause: () -> Unit,
    onSelectMode: (DisplayMode) -> Unit,
    onSelectPalette: (JellyPaletteId) -> Unit,
    onGlowChange: (Float) -> Unit,
    onCountChange: (Int) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onSizeChange: (Float) -> Unit
) {
    val isRunning = activeMode != ActiveMode.NONE
    val statusText = when {
        activeMode == ActiveMode.OVERLAY && isPaused -> "Paused · Overlay"
        activeMode == ActiveMode.OVERLAY -> "Floating · Top-Most Overlay"
        activeMode == ActiveMode.PANEL -> "Floating · Panel Mode"
        else -> "Idle"
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "AuraJelly",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Ambient Jellyfish for XREAL Aura",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (isRunning) Color(0x339BE6FF) else Color(0x2297A6BF)
                        )
                        .border(
                            1.dp,
                            if (isRunning) Color(0x889BE6FF) else Color(0x4497A6BF),
                            RoundedCornerShape(999.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = statusText,
                        fontSize = 12.sp,
                        color = if (isRunning) Color(0xFFBDF0FF) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Accessibility Overlay Card (Borderless Top-Most Experiment)
            SectionCard(title = "Top-Most Overlay (Accessibility)") {
                if (!a11yConnected) {
                    Text(
                        text = "Enable \"AuraJelly Ambient Overlay\" in Accessibility Settings to test a borderless top-most overlay over other apps.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onOpenAccessibilitySettings,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF9BE6FF),
                            contentColor = Color(0xFF06131D)
                        )
                    ) {
                        Text("Open Accessibility Settings", fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onToggleA11yOverlay,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (a11yEnabled) Color(0xFF332032) else Color(0xFF9BE6FF),
                                contentColor = if (a11yEnabled) Color(0xFFF8B4E0) else Color(0xFF06131D)
                            )
                        ) {
                            Text(
                                text = if (a11yEnabled) "Hide Overlay" else "Show Overlay",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenAccessibilitySettings,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Settings")
                        }
                    }
                    if (a11yError != null) {
                        Text(
                            text = "Overlay error: $a11yError",
                            fontSize = 12.sp,
                            color = Color(0xFFFF8A8A)
                        )
                    }
                }
            }

            // Permission Banner (Overlay Mode only)
            if (config.preferredMode == DisplayMode.OVERLAY && !overlayGranted) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF1A1E2E))
                        .border(1.dp, Color(0x66E578C2), RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Overlay Permission Needed",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFFF5B2DF)
                    )
                    Text(
                        text = "Allow \"Display over other apps\" so the jellyfish floats on the top-most layer while you work.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(onClick = onGrantOverlay) {
                        Text("Open Overlay Permission Settings")
                    }
                }
            }

            // Primary Start / Stop + Pause controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onStartOrStop,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRunning) Color(0xFF332032) else Color(0xFF9BE6FF),
                        contentColor = if (isRunning) Color(0xFFF8B4E0) else Color(0xFF06131D)
                    )
                ) {
                    Text(
                        text = if (isRunning) "Stop Floating" else "Start Floating",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    )
                }

                if (activeMode == ActiveMode.OVERLAY) {
                    OutlinedButton(
                        onClick = onTogglePause,
                        modifier = Modifier.height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(if (isPaused) "Resume" else "Pause")
                    }
                }
            }

            // Mode Selector
            SectionCard(title = "Display Layer Mode") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DisplayMode.entries.forEach { mode ->
                        val selected = config.preferredMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) Color(0x339BE6FF) else Color(0xFF0B0F1A))
                                .border(
                                    1.dp,
                                    if (selected) Color(0xFF9BE6FF) else Color(0xFF232C42),
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { onSelectMode(mode) }
                                .padding(vertical = 10.dp, horizontal = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.label,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) Color(0xFFD6F7FF) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Palette Selector
            SectionCard(title = "Bioluminescence Palette") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    JellyPaletteId.entries.forEach { pal ->
                        val selected = config.palette == pal
                        val brush = when (pal) {
                            JellyPaletteId.ORCHID -> Brush.linearGradient(
                                listOf(Color(0xFFCCF5FF), Color(0xFFAE9EF7), Color(0xFFEB5CBD))
                            )
                            JellyPaletteId.CYAN -> Brush.linearGradient(
                                listOf(Color(0xFF94F5FF), Color(0xFF24CCFA), Color(0xFF0F7AEB))
                            )
                            JellyPaletteId.CRYSTAL -> Brush.linearGradient(
                                listOf(Color(0xFFF2F7FF), Color(0xFFCCDBFA), Color(0xFF9EB3EB))
                            )
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) Color(0x289BE6FF) else Color(0xFF0B0F1A))
                                .border(
                                    1.dp,
                                    if (selected) Color(0xFF9BE6FF) else Color(0xFF232C42),
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { onSelectPalette(pal) }
                                .padding(vertical = 10.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(brush)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = pal.label,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Sliders Card
            SectionCard(title = "Ambient Tuning") {
                LabeledSlider(
                    label = "Glow Brightness",
                    valueText = "${(config.glow * 100f).roundToInt()}%",
                    value = config.glow,
                    valueRange = 0.15f..1.0f,
                    onValueChange = onGlowChange
                )
                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Jellyfish Count",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 2, 3).forEach { c ->
                            val selected = config.count == c
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) Color(0xFF9BE6FF) else Color(0xFF0B0F1A))
                                    .border(
                                        1.dp,
                                        if (selected) Color(0xFF9BE6FF) else Color(0xFF232C42),
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable { onCountChange(c) }
                                    .padding(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "$c",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) Color(0xFF06131D) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))

                LabeledSlider(
                    label = "Drift Speed",
                    valueText = String.format("%.1f×", config.speed),
                    value = config.speed,
                    valueRange = 0.5f..1.6f,
                    onValueChange = onSpeedChange
                )
                Spacer(modifier = Modifier.height(6.dp))

                LabeledSlider(
                    label = "Jellyfish Size",
                    valueText = String.format("%.1f×", config.size),
                    value = config.size,
                    valueRange = 0.6f..1.4f,
                    onValueChange = onSizeChange
                )
            }

            Text(
                text = "Tip for XREAL Aura: Tap Start Floating in XR Panel mode, then resize the jellyfish window wide so the system frame sits outside your central view. Tap the jellyfish panel anytime to reveal Controls / Close.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 17.sp
            )
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, Color(0xFF1E273B), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        content()
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
            Text(text = valueText, fontSize = 13.sp, color = Color(0xFF9BE6FF))
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = Color(0xFF9BE6FF),
                activeTrackColor = Color(0xFF9BE6FF),
                inactiveTrackColor = Color(0xFF232C42)
            )
        )
    }
}
