package com.russoviller.cryogenic.ui.screens.content.home

import android.app.ActivityManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.game.cpu.CpuAffinityMode
import com.russoviller.cryogenic.setting.AllSettings
import com.russoviller.cryogenic.ui.components.CryoButton
import com.russoviller.cryogenic.ui.components.CryoGlassColors
import com.russoviller.cryogenic.ui.components.CryoSlider
import com.russoviller.cryogenic.ui.components.CryoTonalButton
import com.russoviller.cryogenic.ui.components.DefaultSwitch
import com.russoviller.cryogenic.ui.components.cryoBackground
import com.russoviller.cryogenic.ui.components.cryoGlass
import com.russoviller.cryogenic.ui.components.cryoGradient
import com.russoviller.cryogenic.ui.components.rememberDialogMaxHeight
import com.russoviller.cryogenic.utils.CryoToast

/**
 * Unified FPS, RAM, GPU/JVM & Liquid Glass customization dialog launched from Home ("Tối ưu FPS").
 */
@Composable
fun GameOptimizeDialog(
    onOpenThemeStudio: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val totalRamMb = remember(context) {
        runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            (info.totalMem / (1024L * 1024L)).toInt().coerceAtLeast(1024)
        }.getOrDefault(4096)
    }
    val smartGc = AllSettings.ellenSmartGc.state
    val mesaBoost = AllSettings.ellenMesaBoost.state
    val glThread = AllSettings.ellenMesaGlThread.state
    val maxRefresh = AllSettings.requestMaxRefreshRate.state
    val perfMode = AllSettings.ellenPerfMode.state
    val liquidGlass = AllSettings.cryoInterface2.state
    val dockCompact = AllSettings.ellenDockCompact.state
    val dockCollapsed = AllSettings.ellenDockCollapsed.state
    val affinity = AllSettings.cpuAffinityMode.state
    var resRatio by remember { mutableFloatStateOf(AllSettings.resolutionRatio.state.toFloat()) }
    val recommendedDone = stringResource(R.string.ellen_opt_applied)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .padding(14.dp)
                .widthIn(max = 580.dp)
                .fillMaxWidth(0.92f)
                .heightIn(max = rememberDialogMaxHeight())
                .cryoGlass(shape = RoundedCornerShape(24.dp), cornerRadius = 24.dp, window = true)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .cryoBackground(cryoGradient()),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        modifier = Modifier.size(22.dp),
                        painter = painterResource(R.drawable.ic_bolt),
                        contentDescription = null,
                        tint = Color.White
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.ellen_opt_title),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Black,
                            brush = Brush.horizontalGradient(listOf(Color.White, CryoGlassColors.Aurora))
                        )
                    )
                    Text(
                        text = stringResource(R.string.ellen_opt_subtitle, (totalRamMb / 1024f).let { "%.1f".format(it) }),
                        style = MaterialTheme.typography.labelSmall,
                        color = CryoGlassColors.Frost.copy(alpha = 0.78f)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(1.dp, CryoGlassColors.Ice.copy(alpha = 0.4f), CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        modifier = Modifier.size(18.dp),
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.generic_close),
                        tint = Color.White
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OptSectionTitle(stringResource(R.string.ellen_opt_section_game))
                OptSwitchRow(
                    title = stringResource(R.string.ellen_smart_gc_title),
                    summary = stringResource(R.string.ellen_smart_gc_summary),
                    checked = smartGc,
                    onChange = { AllSettings.ellenSmartGc.save(it) }
                )
                OptSwitchRow(
                    title = stringResource(R.string.ellen_mesa_boost_title),
                    summary = stringResource(R.string.ellen_mesa_boost_summary),
                    checked = mesaBoost,
                    onChange = { AllSettings.ellenMesaBoost.save(it) }
                )
                OptSwitchRow(
                    title = stringResource(R.string.ellen_mesa_glthread_title),
                    summary = stringResource(R.string.ellen_mesa_glthread_summary),
                    checked = glThread,
                    onChange = { AllSettings.ellenMesaGlThread.save(it) }
                )
                OptSwitchRow(
                    title = stringResource(R.string.ellen_max_refresh_title),
                    summary = stringResource(R.string.ellen_max_refresh_summary),
                    checked = maxRefresh,
                    onChange = { AllSettings.requestMaxRefreshRate.save(it) }
                )

                // CPU Affinity pill selector
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .border(1.dp, CryoGlassColors.Ice.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.ellen_cpu_affinity_title),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            CpuAffinityMode.OFF to R.string.ellen_cpu_off,
                            CpuAffinityMode.PERFORMANCE to R.string.ellen_cpu_perf,
                            CpuAffinityMode.MAX to R.string.ellen_cpu_max
                        ).forEach { (mode, labelRes) ->
                            val sel = affinity == mode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (sel) Brush.horizontalGradient(listOf(CryoGlassColors.IceSoft, CryoGlassColors.Ice))
                                        else Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.06f)))
                                    )
                                    .border(1.dp, CryoGlassColors.Aurora.copy(alpha = if (sel) 0.8f else 0.18f), RoundedCornerShape(10.dp))
                                    .clickable { AllSettings.cpuAffinityMode.save(mode) }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(labelRes),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (sel) FontWeight.Black else FontWeight.SemiBold,
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Resolution ratio quick slider
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .border(1.dp, CryoGlassColors.Ice.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            modifier = Modifier.weight(1f),
                            text = stringResource(R.string.ellen_resolution_ratio_title),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "${resRatio.toInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Black,
                            color = CryoGlassColors.Aurora
                        )
                    }
                    CryoSlider(
                        modifier = Modifier.fillMaxWidth(),
                        value = resRatio,
                        onValueChange = { resRatio = it },
                        valueRange = 50f..125f,
                        onValueChangeFinished = { AllSettings.resolutionRatio.save(resRatio.toInt()) }
                    )
                }

                OptSectionTitle(stringResource(R.string.ellen_opt_section_ui))
                OptSwitchRow(
                    title = stringResource(R.string.ellen_perf_mode_title),
                    summary = stringResource(R.string.ellen_perf_mode_summary),
                    checked = perfMode,
                    onChange = { AllSettings.ellenPerfMode.save(it) }
                )
                OptSwitchRow(
                    title = stringResource(R.string.cryo_ui2_setting_title),
                    summary = stringResource(R.string.cryo_ui2_setting_summary),
                    checked = liquidGlass,
                    onChange = { AllSettings.cryoInterface2.save(it) }
                )
                OptSwitchRow(
                    title = stringResource(R.string.ellen_dock_compact_title),
                    summary = stringResource(R.string.ellen_dock_compact_summary),
                    checked = dockCompact,
                    onChange = { AllSettings.ellenDockCompact.save(it) }
                )
                OptSwitchRow(
                    title = stringResource(R.string.ellen_dock_collapsed_title),
                    summary = stringResource(R.string.ellen_dock_collapsed_summary),
                    checked = dockCollapsed,
                    onChange = { AllSettings.ellenDockCollapsed.save(it) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CryoTonalButton(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onDismiss()
                        onOpenThemeStudio()
                    }
                ) {
                    Text(text = stringResource(R.string.cryo_theme_studio_title), maxLines = 1)
                }
                CryoButton(
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val recRes = if (totalRamMb <= 4500) 75 else if (totalRamMb <= 6500) 85 else 95
                        val recRam = ((totalRamMb * 0.45f).toInt() / 256 * 256).coerceIn(1024, 4096)
                        AllSettings.ellenSmartGc.save(true)
                        AllSettings.ellenMesaBoost.save(true)
                        AllSettings.requestMaxRefreshRate.save(true)
                        AllSettings.cpuAffinityMode.save(CpuAffinityMode.PERFORMANCE)
                        AllSettings.resolutionRatio.save(recRes)
                        resRatio = recRes.toFloat()
                        if (AllSettings.ramAllocation.getValue() == null) {
                            AllSettings.ramAllocation.save(recRam)
                        }
                        CryoToast.makeText(context, recommendedDone, android.widget.Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text(text = stringResource(R.string.ellen_opt_auto_btn), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun OptSectionTitle(text: String) {
    Text(
        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Black,
        color = CryoGlassColors.Aurora
    )
}

@Composable
private fun OptSwitchRow(
    title: String,
    summary: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, CryoGlassColors.Ice.copy(alpha = if (checked) 0.42f else 0.16f), RoundedCornerShape(14.dp))
            .clickable { onChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1
            )
            Text(
                text = summary,
                style = MaterialTheme.typography.labelSmall,
                color = CryoGlassColors.Frost.copy(alpha = 0.72f),
                maxLines = 2
            )
        }
        DefaultSwitch(checked = checked, onCheckedChange = onChange)
    }
}
