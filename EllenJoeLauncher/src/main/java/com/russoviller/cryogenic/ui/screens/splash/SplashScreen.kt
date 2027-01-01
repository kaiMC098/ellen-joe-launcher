package com.russoviller.cryogenic.ui.screens.splash

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.entryProvider
import com.russoviller.cryogenic.BuildConfig
import com.russoviller.cryogenic.R
import com.russoviller.cryogenic.components.InstallableItem
import com.russoviller.cryogenic.legal.AvailableAgreement
import com.russoviller.cryogenic.ui.base.BaseScreen
import com.russoviller.cryogenic.ui.components.CryoGlassColors
import com.russoviller.cryogenic.ui.screens.NavStateHost
import com.russoviller.cryogenic.ui.screens.NestedNavDisplay
import com.russoviller.cryogenic.ui.screens.game.overshoot
import com.russoviller.cryogenic.ui.screens.game.smooth
import com.russoviller.cryogenic.ui.screens.rememberTransitionSpec
import com.russoviller.cryogenic.viewmodel.SplashBackStackViewModel
import kotlinx.coroutines.flow.StateFlow

@Composable
fun SplashScreen(
    startAllTask: () -> Unit,
    onWelcomeFinished: () -> Unit,
    availableAgreement: StateFlow<AvailableAgreement?>,
    unpackItems: List<InstallableItem>,
    screenViewModel: SplashBackStackViewModel
) {
    val stage = rememberEntrance()
    CompositionLocalProvider(LocalEntrance provides stage) {
        NavStateHost(rootKey = screenViewModel.splashScreen) {
            EntranceStage(stage, Modifier.fillMaxSize())
            NavigationUI(
                modifier = Modifier.fillMaxSize(),
                startAllTask = startAllTask,
                onWelcomeFinished = onWelcomeFinished,
                availableAgreement = availableAgreement,
                unpackItems = unpackItems,
                screenViewModel = screenViewModel
            )
        }
    }
}

@Composable
private fun NavigationUI(
    modifier: Modifier = Modifier,
    startAllTask: () -> Unit,
    onWelcomeFinished: () -> Unit,
    availableAgreement: StateFlow<AvailableAgreement?>,
    unpackItems: List<InstallableItem>,
    screenViewModel: SplashBackStackViewModel
) {
    val backStack = screenViewModel.splashScreen.backStack
    val currentKey = backStack.lastOrNull()
    LaunchedEffect(currentKey) {
        screenViewModel.splashScreen.currentKey = currentKey
    }

    if (backStack.isNotEmpty()) {
        NestedNavDisplay(
            ownerKey = screenViewModel.splashScreen,
            backStack = backStack,
            modifier = modifier,
            onBack = {},
            transitionSpec = rememberTransitionSpec(),
            popTransitionSpec = rememberTransitionSpec(),
            entryProvider = entryProvider {
                entry<SplashOperation.Loading> {
                    LoadingScreen(screenViewModel = screenViewModel)
                }
                entry<SplashOperation.Welcome> {
                    WelcomeScreen(
                        modifier = Modifier.fillMaxSize(),
                        onFinished = onWelcomeFinished,
                        availableAgreement = availableAgreement,
                        screenViewModel = screenViewModel
                    )
                }
                entry<SplashOperation.Unpacking> {
                    UnpackScreen(
                        items = unpackItems,
                        screenViewModel = screenViewModel,
                        onAgreeClick = startAllTask
                    )
                }
            }
        )
    } else {
        Box(modifier)
    }
}

@Composable
private fun LoadingScreen(
    screenViewModel: SplashBackStackViewModel
) {
    BaseScreen(
        screenKey = SplashOperation.Loading,
        currentKey = screenViewModel.splashScreen.currentKey
    ) {
        val stage = LocalEntrance.current
        val t0 = remember { stage.time }
        EntranceFrame {
            val shape = RoundedCornerShape(26.dp)
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(shape)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xD91A1230), Color(0xEC0C0916))
                        )
                    )
                    .border(
                        1.dp,
                        Brush.horizontalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.22f),
                                CryoGlassColors.Ice.copy(alpha = 0.65f),
                                Color.White.copy(alpha = 0.22f)
                            )
                        ),
                        shape
                    )
                    .padding(horizontal = 28.dp, vertical = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                LogoCore(
                    stage,
                    Modifier.size(86.dp),
                    open = { overshoot(stage.time - t0, 0.0f, 0.45f, 1.15f) },
                    charge = { smooth(stage.time - t0, 0.05f, 1.2f) }
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Ellen Joe Launcher",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Black,
                            fontSize = 23.sp,
                            brush = Brush.horizontalGradient(
                                listOf(Color.White, CryoGlassColors.Aurora, CryoGlassColors.Ice)
                            )
                        ),
                        maxLines = 1
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "@ellenjoe023",
                            style = MaterialTheme.typography.labelSmall,
                            color = CryoGlassColors.Aurora.copy(alpha = 0.85f)
                        )
                        Text(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(CryoGlassColors.IceSoft.copy(alpha = 0.35f))
                                .padding(horizontal = 7.dp, vertical = 1.dp),
                            text = "v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    // Slim animated violet shimmer bar
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .width(210.dp)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .drawBehind {
                                val u = ((stage.time * 0.9f) % 1.4f) - 0.4f
                                val barW = size.width * 0.45f
                                val x = u * size.width
                                drawRoundRect(
                                    brush = Brush.horizontalGradient(
                                        listOf(
                                            Color.Transparent,
                                            CryoGlassColors.IceSoft,
                                            CryoGlassColors.Aurora,
                                            Color.Transparent
                                        ),
                                        startX = x,
                                        endX = x + barW
                                    ),
                                    topLeft = Offset(x, 0f),
                                    size = Size(barW, size.height),
                                    cornerRadius = CornerRadius(size.height / 2f)
                                )
                            }
                    )
                    Text(
                        text = stringResource(R.string.ellen_splash_loading),
                        style = MaterialTheme.typography.labelSmall,
                        color = CryoGlassColors.Frost.copy(alpha = 0.72f),
                        maxLines = 1
                    )
                }
            }
        }
    }
}
