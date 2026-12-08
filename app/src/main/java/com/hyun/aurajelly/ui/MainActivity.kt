package com.hyun.aurajelly.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hyun.aurajelly.AuraJellyApp
import com.hyun.aurajelly.data.JellyConfig
import com.hyun.aurajelly.data.JellyRuntimeController
import com.hyun.aurajelly.sim.JellyPaletteId
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val repo = (application as AuraJellyApp).configRepository

        setContent {
            val config by repo.config.collectAsState()
            val isRunning by JellyRuntimeController.isRunning.collectAsState()

            AuraJellyTheme {
                ControlScreen(
                    config = config,
                    isRunning = isRunning,
                    onStartOrStop = {
                        if (isRunning) {
                            JellyRuntimeController.requestStop()
                        } else {
                            PanelModeActivity.launch(this)
                            finish()
                        }
                    },
                    onHideControls = {
                        finish()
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
    isRunning: Boolean,
    onStartOrStop: () -> Unit,
    onHideControls: () -> Unit,
    onSelectPalette: (JellyPaletteId) -> Unit,
    onGlowChange: (Float) -> Unit,
    onCountChange: (Int) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onSizeChange: (Float) -> Unit
) {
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
                        .background(if (isRunning) Color(0x339BE6FF) else Color(0x2297A6BF))
                        .border(
                            1.dp,
                            if (isRunning) Color(0x889BE6FF) else Color(0x4497A6BF),
                            RoundedCornerShape(999.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (isRunning) "Floating" else "Idle",
                        fontSize = 12.sp,
                        color = if (isRunning) Color(0xFFBDF0FF) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Primary Start / Stop + Hide Controls buttons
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

                if (isRunning) {
                    OutlinedButton(
                        onClick = onHideControls,
                        modifier = Modifier.height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Done")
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

            // Ambient Tuning Sliders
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
                text = "Tip: Resize the jellyfish window wide so the Home Space frame sits outside your central view. Tap the jellyfish panel anytime to reveal Controls / Close.",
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
