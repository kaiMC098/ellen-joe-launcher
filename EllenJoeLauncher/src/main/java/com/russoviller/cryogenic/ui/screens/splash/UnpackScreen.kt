package com.russoviller.cryogenic.ui.screens.splash

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.components.InstallableItem
import com.russoviller.cryogenic.components.jre.Jre
import com.russoviller.cryogenic.ui.base.BaseScreen
import com.russoviller.cryogenic.ui.components.CryoGlassColors
import com.russoviller.cryogenic.viewmodel.SplashBackStackViewModel
import kotlin.math.abs
import kotlin.math.exp

private fun weightOf(item: InstallableItem) = when {
    javaOf(item) != null -> 10f
    item.name.startsWith("LWJGL") -> 3f
    else -> 0.4f
}

private fun javaOf(item: InstallableItem): Jre? = Jre.entries.firstOrNull { it.jreName == item.name }

private fun minecraftOf(jre: Jre) = when (jre) {
    Jre.JRE_8 -> "MC ≤ 1.16"
    Jre.JRE_17 -> "MC 1.17+"
    Jre.JRE_21 -> "MC 1.20.5+"
    Jre.JRE_25 -> "MC 26.1+"
}

@Stable
internal class SetupState(private val items: List<InstallableItem>) {
    val level = List(items.size) { mutableFloatStateOf(0f) }
    var total by mutableFloatStateOf(0f)
    var time by mutableFloatStateOf(0f)
    private var first = true

    private fun goal(i: Int): Float {
        val it = items[i]
        return when (it.state.value) {
            InstallableItem.State.FINISHED, InstallableItem.State.NOT_EXISTS -> 1f
            InstallableItem.State.RUNNING -> it.task.progress.value.coerceIn(0f, 1f)
            else -> 0f
        }
    }

    fun step(dt: Float) {
        time += dt
        var sum = 0f
        var all = 0f
        for (i in items.indices) {
            val g = goal(i)
            val v = level[i]
            val now = v.floatValue
            val next = if (first) g else now + (g - now) * (1f - exp(-dt * (if (g < now) 12f else if (g >= 1f) 10f else 6f)))
            val shown = if (abs(g - next) < 0.0015f) g else next
            if (shown != now) v.floatValue = shown
            val w = weightOf(items[i])
            sum += shown * w
            all += w
        }
        total = if (all <= 0f) 1f else (sum / all).coerceIn(0f, 1f)
        first = false
    }
}

@Composable
fun UnpackScreen(
    items: List<InstallableItem>,
    screenViewModel: SplashBackStackViewModel,
    onAgreeClick: () -> Unit = {}
) {
    BaseScreen(
        screenKey = SplashOperation.Unpacking,
        currentKey = screenViewModel.splashScreen.currentKey
    ) { SetupExperience(items, onAgreeClick) }
}

/**
 * Brand-new Ellen Joe Launcher Obsidian-Violet Liquid Glass Setup Dashboard.
 * Horizontal bento layout with top progress header, 2×2 Java cards, and bottom component chips
 * (completely replaces Cryogenic's liquid-sphere reactor & 4 vertical liquid tanks!).
 */
@Composable
internal fun SetupExperience(items: List<InstallableItem>, onInstall: () -> Unit) {
    val stage = LocalEntrance.current
    val setup = remember(items) { SetupState(items) }
    LaunchedEffect(setup) {
        var last = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                val dt = ((now - last) / 1e9f).coerceIn(0f, 0.05f)
                last = now
                setup.step(dt)
            }
        }
    }

    val states = items.map { it.state.collectAsStateWithLifecycle().value }
    var asked by remember { mutableStateOf(false) }
    val relevant = states.filter { it != InstallableItem.State.NOT_EXISTS }
    val done = relevant.count { it == InstallableItem.State.FINISHED }
    val ready = relevant.isNotEmpty() && done == relevant.size
    val totalPct by remember(setup, ready) {
        derivedStateOf { if (ready) 100 else (setup.total * 100f).toInt().coerceIn(0, 100) }
    }
    val javaIndices = remember(items) {
        items.indices.filter { javaOf(items[it]) != null }.sortedBy { javaOf(items[it])!!.majorVersion }
    }
    val partIndices = remember(items) { items.indices.filter { javaOf(items[it]) == null } }
    val activeItem = items.indices.firstOrNull { states[it] == InstallableItem.State.RUNNING }

    EntranceFrame {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top header card with overall progress bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xD91A1230), Color(0xEA0D0A18))))
                    .border(1.dp, CryoGlassColors.Ice.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, CryoGlassColors.Aurora.copy(alpha = 0.7f), CircleShape)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.img_cryo_brand),
                            contentDescription = "Ellen Joe",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Ellen Joe Launcher · ${stringResource(R.string.cryo_unpack_subtitle)}",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Black,
                                brush = Brush.horizontalGradient(listOf(Color.White, CryoGlassColors.Aurora))
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                ready -> stringResource(R.string.cryo_unpack_state_done)
                                asked && activeItem != null -> items[activeItem].summary ?: items[activeItem].name
                                asked -> stringResource(R.string.splash_screen_installing).substringBefore('\n')
                                else -> stringResource(R.string.splash_screen_unpack_desc)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = CryoGlassColors.Frost.copy(alpha = 0.76f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .padding(horizontal = 9.dp, vertical = 3.dp),
                            text = "$done / ${relevant.size}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = CryoGlassColors.Frost
                        )
                        Text(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (ready) DoneGreen.copy(alpha = 0.25f)
                                    else CryoGlassColors.IceSoft.copy(alpha = 0.40f)
                                )
                                .border(
                                    1.dp,
                                    if (ready) DoneGreen else CryoGlassColors.Aurora.copy(alpha = 0.65f),
                                    CircleShape
                                )
                                .padding(horizontal = 10.dp, vertical = 3.dp),
                            text = "$totalPct%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Black,
                            color = if (ready) DoneGreen else Color.White
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(setup.total.coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    if (ready) listOf(Color(0xFF22C55E), DoneGreen)
                                    else listOf(CryoGlassColors.IceSoft, CryoGlassColors.Ice, CryoGlassColors.Aurora)
                                )
                            )
                    )
                }
            }

            // Center 2×2 horizontal Java Runtime bento grid
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                javaIndices.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { idx ->
                            JavaRuntimeCard(
                                setup = setup,
                                index = idx,
                                jre = javaOf(items[idx])!!,
                                state = states[idx],
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }

            // Bottom strip: component chips + Install button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xCC120D22))
                    .border(1.dp, CryoGlassColors.Ice.copy(alpha = 0.30f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    partIndices.forEach { idx ->
                        ComponentChip(
                            name = items[idx].name,
                            state = states[idx]
                        )
                    }
                }

                if (!asked) {
                    EntranceButton(
                        state = stage,
                        text = stringResource(R.string.splash_screen_agree),
                        icon = R.drawable.ic_download_2_filled,
                        primary = true,
                        enabled = true,
                        onClick = {
                            asked = true
                            onInstall()
                        },
                        modifier = Modifier
                            .height(42.dp)
                            .widthIn(min = 160.dp),
                        iconFirst = true
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .height(42.dp)
                            .widthIn(min = 160.dp)
                            .clip(CircleShape)
                            .background(
                                if (ready) DoneGreen.copy(alpha = 0.22f)
                                else CryoGlassColors.IceSoft.copy(alpha = 0.28f)
                            )
                            .border(
                                1.dp,
                                if (ready) DoneGreen else CryoGlassColors.Aurora.copy(alpha = 0.65f),
                                CircleShape
                            )
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                    ) {
                        if (ready) {
                            Icon(
                                painter = painterResource(R.drawable.ic_check),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = DoneGreen
                            )
                        }
                        Text(
                            text = if (ready) stringResource(R.string.cryo_unpack_state_done)
                            else activeItem?.let { items[it].name } ?: stringResource(R.string.cryo_unpack_state_running),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Black,
                            color = if (ready) DoneGreen else Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun toneOf(state: InstallableItem.State): Pair<Color, String> = when (state) {
    InstallableItem.State.NOT_STARTED -> CryoGlassColors.Aurora to stringResource(R.string.cryo_unpack_state_new)
    InstallableItem.State.PENDING -> UpdateAmber to stringResource(R.string.cryo_unpack_state_update)
    InstallableItem.State.RUNNING -> CryoGlassColors.Ice to stringResource(R.string.cryo_unpack_state_running)
    InstallableItem.State.FINISHED -> DoneGreen to stringResource(R.string.cryo_unpack_state_done)
    InstallableItem.State.NOT_EXISTS -> Color.White.copy(alpha = 0.4f) to stringResource(R.string.cryo_unpack_state_missing)
}

@Composable
private fun JavaRuntimeCard(
    setup: SetupState,
    index: Int,
    jre: Jre,
    state: InstallableItem.State,
    modifier: Modifier = Modifier
) {
    val (tone, label) = toneOf(state)
    val level = setup.level[index]
    val pct by remember(level, state) {
        derivedStateOf {
            if (state == InstallableItem.State.FINISHED) 100
            else (level.floatValue * 100f).toInt().coerceIn(0, 100)
        }
    }
    val shape = RoundedCornerShape(18.dp)
    val borderColor = if (state == InstallableItem.State.FINISHED) DoneGreen.copy(alpha = 0.65f)
    else if (state == InstallableItem.State.RUNNING) CryoGlassColors.Ice.copy(alpha = 0.85f)
    else CryoGlassColors.Ice.copy(alpha = 0.25f)

    Column(
        modifier = modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xD219122D), Color(0xE60D0917))))
            .border(1.dp, borderColor, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(
                        Brush.linearGradient(
                            if (state == InstallableItem.State.FINISHED) listOf(Color(0xFF16A34A), DoneGreen)
                            else listOf(CryoGlassColors.IceSoft, CryoGlassColors.Ice)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${jre.majorVersion}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Java ${jre.majorVersion}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    maxLines = 1
                )
                Text(
                    text = minecraftOf(jre),
                    style = MaterialTheme.typography.labelSmall,
                    color = CryoGlassColors.Frost.copy(alpha = 0.72f),
                    maxLines = 1
                )
            }
            Text(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(tone.copy(alpha = 0.18f))
                    .border(1.dp, tone.copy(alpha = 0.50f), CircleShape)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                fontWeight = FontWeight.Bold,
                color = tone,
                maxLines = 1
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    modifier = Modifier.weight(1f),
                    text = if (state == InstallableItem.State.FINISHED) stringResource(R.string.cryo_unpack_state_done)
                    else if (state == InstallableItem.State.RUNNING) stringResource(R.string.cryo_unpack_state_running)
                    else jre.jreName,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = CryoGlassColors.Frost.copy(alpha = 0.65f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$pct%",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black,
                    color = if (state == InstallableItem.State.FINISHED) DoneGreen else Color.White
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(if (state == InstallableItem.State.FINISHED) 1f else level.floatValue.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                if (state == InstallableItem.State.FINISHED) listOf(Color(0xFF22C55E), DoneGreen)
                                else listOf(CryoGlassColors.IceSoft, CryoGlassColors.Ice, CryoGlassColors.Aurora)
                            )
                        )
                )
            }
        }
    }
}

@Composable
private fun ComponentChip(
    name: String,
    state: InstallableItem.State
) {
    val (tone, _) = toneOf(state)
    val done = state == InstallableItem.State.FINISHED
    val doneAlpha by animateFloatAsState(if (done) 1f else 0f, tween(320), label = "chipDone")
    Row(
        modifier = Modifier
            .height(30.dp)
            .clip(CircleShape)
            .background(
                if (done) DoneGreen.copy(alpha = 0.16f + 0.04f * doneAlpha)
                else Color.White.copy(alpha = 0.06f)
            )
            .border(1.dp, tone.copy(alpha = if (done) 0.7f else 0.35f), CircleShape)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (done) {
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = null,
                modifier = Modifier.size(13.dp),
                tint = DoneGreen
            )
        } else {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(tone)
            )
        }
        Text(
            text = name,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            fontWeight = FontWeight.SemiBold,
            color = if (done) DoneGreen else Color.White,
            maxLines = 1,
            softWrap = false
        )
    }
}
