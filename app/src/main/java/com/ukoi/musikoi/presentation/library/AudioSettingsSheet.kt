package com.ukoi.musikoi.presentation.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ukoi.musikoi.core.theme.MusiKoiTheme
import com.ukoi.musikoi.core.theme.MusiKoiTypography
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioSettingsSheet(
    isCrossfadeEnabled: Boolean,
    crossfadeDurationSec: Int,
    isAutomixEnabled: Boolean,
    onToggleCrossfade: () -> Unit,
    onCrossfadeDurationChange: (Int) -> Unit,
    onToggleAutomix: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MusiKoiTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .background(colors.hairline, RoundedCornerShape(2.dp))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(18.dp)
                        .background(colors.accent, RoundedCornerShape(2.dp))
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Crossfade & Automix",
                    style = MusiKoiTypography.titleCompact.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = colors.textPrimary
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            SettingsSwitchRow(
                title = "Equal-Power Crossfade",
                subtitle = "Smooth cos/sin transition prevents mid-fade volume dips",
                checked = isCrossfadeEnabled,
                onCheckedChange = { onToggleCrossfade() }
            )

            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.canvas, RoundedCornerShape(10.dp))
                    .border(BorderStroke(1.dp, colors.hairline), RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Crossfade Duration",
                        style = MusiKoiTypography.titleCompact,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "${crossfadeDurationSec}s",
                        style = MusiKoiTypography.timestampMono.copy(fontSize = 12.sp),
                        color = if (isCrossfadeEnabled) colors.accent else colors.textInactive,
                        modifier = Modifier
                            .background(
                                color = if (isCrossfadeEnabled) colors.accentSubtle else colors.elevatedSurface,
                                shape = RoundedCornerShape(5.dp)
                            )
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                Slider(
                    value = crossfadeDurationSec.toFloat(),
                    onValueChange = { onCrossfadeDurationChange(it.roundToInt()) },
                    valueRange = 1f..12f,
                    steps = 10,
                    enabled = isCrossfadeEnabled,
                    colors = SliderDefaults.colors(
                        thumbColor = colors.accentGlow,
                        activeTrackColor = colors.accent,
                        inactiveTrackColor = colors.hairline,
                        disabledThumbColor = colors.textInactive,
                        disabledActiveTrackColor = colors.textInactive,
                        disabledInactiveTrackColor = colors.hairline
                    )
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            SettingsSwitchRow(
                title = "Automix Silence Trim",
                subtitle = "Triggers next deck early when tail RMS drops below -45 dBFS",
                checked = isAutomixEnabled,
                onCheckedChange = { onToggleAutomix() }
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = MusiKoiTheme.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.canvas, RoundedCornerShape(10.dp))
            .border(BorderStroke(1.dp, colors.hairline), RoundedCornerShape(10.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MusiKoiTypography.titleCompact,
                color = colors.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MusiKoiTypography.subtitleCompact,
                color = colors.textInactive
            )
        }

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.textPrimary,
                checkedTrackColor = colors.accent,
                checkedBorderColor = colors.accent,
                uncheckedThumbColor = colors.textSecondary,
                uncheckedTrackColor = colors.elevatedSurface,
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}
