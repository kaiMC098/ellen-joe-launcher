package com.russoviller.cryogenic.ui.screens.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.russoviller.cryogenic.BuildConfig
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.legal.AvailableAgreement
import com.russoviller.cryogenic.ui.base.BaseScreen
import com.russoviller.cryogenic.ui.components.CryoGlassColors
import com.russoviller.cryogenic.viewmodel.SplashBackStackViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private const val STEPS = 3

/**
 * Brand-new Ellen Joe Launcher Obsidian-Violet Liquid Glass onboarding carousel.
 * Replaces Cryogenic's orbital ring tunnel & -273.15 °C cryo thermometer descent.
 */
@Composable
fun WelcomeScreen(
    onFinished: () -> Unit,
    availableAgreement: StateFlow<AvailableAgreement?>,
    screenViewModel: SplashBackStackViewModel,
    modifier: Modifier = Modifier
) {
    BaseScreen(
        screenKey = SplashOperation.Welcome,
        currentKey = screenViewModel.splashScreen.currentKey
    ) { isVisible ->
        val agreement by availableAgreement.collectAsStateWithLifecycle()
        var agreementRequired by remember(agreement) { mutableStateOf(agreement != null) }
        var agreementChecked by remember(agreement) { mutableStateOf(false) }

        WelcomeExperience(
            modifier = modifier,
            isVisible = isVisible,
            canStart = !agreementRequired || agreementChecked,
            hasTerms = agreementRequired,
            onFinished = onFinished
        ) { termsModifier ->
            WelcomeTerms(
                availableAgreement = availableAgreement,
                agreementChecked = agreementChecked,
                onAgreementCheckedChange = { agreementChecked = it },
                onAgreementRequiredChange = { agreementRequired = it },
                modifier = termsModifier
            )
        }
    }
}

@Composable
internal fun WelcomeExperience(
    isVisible: Boolean,
    canStart: Boolean,
    hasTerms: Boolean,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    startAt: Float = 0f,
    startPage: Int = 0,
    terms: @Composable (Modifier) -> Unit
) {
    val scope = rememberCoroutineScope()
    val stage = LocalEntrance.current
    val pager = rememberPagerState(initialPage = startPage) { STEPS }
    val enter = remember { Animatable(0f) }
    var started by remember { mutableStateOf(false) }

    LaunchedEffect(isVisible) {
        if (isVisible) enter.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
    }

    val start: () -> Unit = {
        if (canStart && !started) {
            started = true
            scope.launch {
                enter.animateTo(0f, tween(280, easing = FastOutSlowInEasing))
                onFinished()
            }
        }
    }
    val goTo: (Int) -> Unit = { p ->
        scope.launch {
            pager.animateScrollToPage(p.coerceIn(0, STEPS - 1), animationSpec = tween(360, easing = FastOutSlowInEasing))
        }
    }

    EntranceFrame(modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = enter.value
                    translationY = (1f - enter.value) * 14.dp.toPx()
                }
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .border(1.dp, CryoGlassColors.Aurora.copy(alpha = 0.6f), CircleShape)
                ) {
                    Image(
                        painter = painterResource(R.drawable.img_cryo_brand),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Text(
                    text = "ellen-joe-launcher",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )
                Text(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(CryoGlassColors.IceSoft.copy(alpha = 0.30f))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                    text = "v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    fontWeight = FontWeight.Bold,
                    color = CryoGlassColors.Aurora
                )
                Spacer(Modifier.weight(1f))
                if (pager.currentPage < STEPS - 1) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(1.dp, CryoGlassColors.Ice.copy(alpha = 0.32f), CircleShape)
                            .clickable { goTo(STEPS - 1) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.welcome_screen_skip_intro),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_right_rounded),
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = CryoGlassColors.Aurora
                        )
                    }
                }
            }

            // Pager content
            HorizontalPager(
                state = pager,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 10.dp),
                beyondViewportPageCount = 1
            ) { page ->
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    when (page) {
                        0 -> WelcomeHeroSlide()
                        1 -> WelcomeFeaturesSlide()
                        else -> WelcomeReadySlide(hasTerms, terms)
                    }
                }
            }

            // Bottom navigation bar with sleek pill dots
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    repeat(STEPS) { idx ->
                        val active = idx == pager.currentPage
                        val w by animateDpAsState(if (active) 28.dp else 8.dp, tween(220), label = "dot")
                        Box(
                            modifier = Modifier
                                .width(w)
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) Brush.horizontalGradient(listOf(CryoGlassColors.IceSoft, CryoGlassColors.Aurora))
                                    else Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.24f)))
                                )
                                .clickable { goTo(idx) }
                        )
                    }
                    Text(
                        modifier = Modifier.padding(start = 6.dp),
                        text = "${pager.currentPage + 1} / $STEPS",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = CryoGlassColors.Frost.copy(alpha = 0.72f)
                    )
                }
                Spacer(Modifier.weight(1f))
                if (pager.currentPage > 0) {
                    EntranceButton(
                        state = stage,
                        text = stringResource(R.string.welcome_screen_back),
                        icon = R.drawable.ic_arrow_left_rounded,
                        primary = false,
                        enabled = !started,
                        onClick = { goTo(pager.currentPage - 1) },
                        modifier = Modifier.height(42.dp),
                        iconFirst = true
                    )
                }
                val isLast = pager.currentPage >= STEPS - 1
                EntranceButton(
                    state = stage,
                    text = stringResource(if (isLast) R.string.welcome_screen_start else R.string.welcome_screen_next),
                    icon = if (isLast) R.drawable.ic_bolt else R.drawable.ic_arrow_right_rounded,
                    primary = true,
                    enabled = !isLast || canStart,
                    onClick = { if (isLast) start() else goTo(pager.currentPage + 1) },
                    modifier = Modifier.height(42.dp).widthIn(min = 148.dp)
                )
            }
        }
    }
}

@Composable
private fun WelcomeGlassCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xD41B1331), Color(0xEA0C0915))))
            .border(
                1.dp,
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.24f),
                        CryoGlassColors.Ice.copy(alpha = 0.55f),
                        CryoGlassColors.Aurora.copy(alpha = 0.25f)
                    )
                ),
                shape
            )
    ) {
        content()
    }
}

@Composable
private fun WelcomeHeroSlide() {
    WelcomeGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.92f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(0.42f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.dp, CryoGlassColors.Aurora.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            ) {
                Image(
                    painter = painterResource(R.drawable.img_cryo_portrait),
                    contentDescription = "Ellen Joe",
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Column(
                modifier = Modifier.weight(0.58f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(CryoGlassColors.IceSoft.copy(alpha = 0.30f))
                        .border(1.dp, CryoGlassColors.Aurora.copy(alpha = 0.40f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                    text = stringResource(R.string.welcome_screen_kicker).uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                    fontWeight = FontWeight.Black,
                    color = CryoGlassColors.Aurora
                )
                Text(
                    text = "Ellen Joe Launcher",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Black,
                        fontSize = 30.sp,
                        brush = Brush.horizontalGradient(listOf(Color.White, CryoGlassColors.Aurora, CryoGlassColors.Ice))
                    )
                )
                Text(
                    text = stringResource(R.string.welcome_screen_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CryoGlassColors.Frost.copy(alpha = 0.85f)
                )
                Row(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WelcomeTag("Liquid Glass")
                    WelcomeTag("AI 3D")
                    WelcomeTag("Smart G1GC")
                }
            }
        }
    }
}

@Composable
private fun WelcomeTag(text: String) {
    Text(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(1.dp, CryoGlassColors.Ice.copy(alpha = 0.40f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = Color.White,
        maxLines = 1
    )
}

@Composable
private fun WelcomeFeaturesSlide() {
    Column(
        modifier = Modifier.fillMaxWidth().fillMaxHeight(0.92f),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.welcome_screen_features_title),
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.Black,
                brush = Brush.horizontalGradient(listOf(Color.White, CryoGlassColors.Aurora))
            )
        )
        Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            WelcomeFeatureTile(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                iconRes = R.drawable.ic_bolt,
                title = stringResource(R.string.welcome_screen_feature_light),
                desc = stringResource(R.string.welcome_screen_feature_light_desc)
            )
            WelcomeFeatureTile(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                iconRes = R.drawable.ic_format_paint_outlined,
                title = stringResource(R.string.welcome_screen_feature_modern),
                desc = stringResource(R.string.welcome_screen_feature_modern_desc)
            )
            WelcomeFeatureTile(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                iconRes = R.drawable.ic_cryo_gamepad,
                title = stringResource(R.string.welcome_screen_feature_android),
                desc = stringResource(R.string.welcome_screen_feature_android_desc)
            )
        }
    }
}

@Composable
private fun WelcomeFeatureTile(
    iconRes: Int,
    title: String,
    desc: String,
    modifier: Modifier = Modifier
) {
    WelcomeGlassCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.linearGradient(listOf(CryoGlassColors.IceSoft, CryoGlassColors.Ice))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    modifier = Modifier.size(28.dp),
                    tint = Color.White
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Black,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = desc,
                style = MaterialTheme.typography.bodySmall,
                color = CryoGlassColors.Frost.copy(alpha = 0.78f),
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WelcomeReadySlide(
    hasTerms: Boolean,
    terms: @Composable (Modifier) -> Unit
) {
    val stage = LocalEntrance.current
    WelcomeGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.92f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            LogoCore(
                state = stage,
                modifier = Modifier.size(if (hasTerms) 136.dp else 164.dp),
                charge = { 1f },
                tint = { 1f }
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.welcome_screen_ready_title),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Black,
                        brush = Brush.horizontalGradient(listOf(Color.White, CryoGlassColors.Aurora))
                    )
                )
                Text(
                    text = stringResource(
                        if (hasTerms) R.string.welcome_screen_ready_terms
                        else R.string.welcome_screen_ready_desc
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CryoGlassColors.Frost.copy(alpha = 0.85f)
                )
                terms(Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
internal fun WelcomeTerms(
    availableAgreement: StateFlow<AvailableAgreement?>,
    agreementChecked: Boolean,
    onAgreementCheckedChange: (Boolean) -> Unit,
    onAgreementRequiredChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val agreement by availableAgreement.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var documents by remember(agreement) { mutableStateOf<List<AvailableAgreement.DocumentFile.Data>>(emptyList()) }
    var selectedDocument by remember(agreement) { mutableStateOf<AvailableAgreement.DocumentFile.Data?>(null) }

    LaunchedEffect(agreement) {
        val region = if (Locale.getDefault().country.equals("CN", ignoreCase = true)) "zh" else "global"
        val selected = agreement?.files?.firstOrNull {
            it.effectiveRegion.equals(region, ignoreCase = true)
        } ?: agreement?.files?.firstOrNull {
            it.effectiveRegion.equals("global", ignoreCase = true)
        }
        val available = withContext(Dispatchers.IO) {
            selected?.dataList.orEmpty().filter {
                it.title.isNotBlank() && it.path.isNotBlank() && runCatching {
                    context.assets.open(it.path).close()
                }.isSuccess
            }
        }
        documents = available
        onAgreementRequiredChange(available.isNotEmpty())
        if (available.isEmpty()) onAgreementCheckedChange(false)
    }

    if (documents.isNotEmpty()) {
        Column(
            modifier = modifier
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.06f))
                .border(1.dp, CryoGlassColors.Ice.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.welcome_screen_agreement_title),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = CryoGlassColors.Aurora
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 96.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                documents.forEach { document ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .clickable { selectedDocument = document }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_article_outlined),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = CryoGlassColors.Aurora
                        )
                        Text(
                            text = document.title,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_right_rounded),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = Color.White.copy(alpha = 0.6f)
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .toggleable(
                        value = agreementChecked,
                        role = Role.Checkbox,
                        onValueChange = onAgreementCheckedChange
                    )
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(
                            if (agreementChecked) CryoGlassColors.Ice else Color.Transparent
                        )
                        .border(1.5.dp, CryoGlassColors.Aurora, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (agreementChecked) {
                        Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = Color.White
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.welcome_screen_agreement_confirmation),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 2
                )
            }
        }
    }

    selectedDocument?.let { doc ->
        AgreementDocumentDialog(document = doc, onDismissRequest = { selectedDocument = null })
    }
}
