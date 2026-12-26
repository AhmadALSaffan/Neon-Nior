package com.neonnoir.presentation.onboarding

import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.neonnoir.R

// Lays out the top bar, the three animated pages and the actions for the current page
@Composable
internal fun OnboardingScreen(
    uiState: OnboardingUiState,
    onEvent: (OnboardingEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    val pagerState = rememberPagerState(initialPage = uiState.currentPage) { uiState.pageCount }
    PagerSync(pagerState, uiState.currentPage, onEvent)
    val visiblePage = pagerState.currentPage
    val isLastPage = visiblePage == uiState.pageCount - 1

    Column(
        modifier
            .fillMaxSize()
            .background(Noir.Surface)
            .pageLight(pagerState)
            .safeDrawingPadding()
    ) {
        TopBar(showSkip = !isLastPage, onSkip = { onEvent(OnboardingEvent.Skip) })
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) { page ->
            when (page) {
                0 -> OnboardingPage(R.string.onboarding_1_title, R.string.onboarding_1_body) { MoodScene(active = visiblePage == 0) }
                1 -> OnboardingPage(R.string.onboarding_2_title, R.string.onboarding_2_body) { LimitsScene(active = visiblePage == 1) }
                else -> OnboardingPage(R.string.onboarding_3_title, R.string.onboarding_3_body) { LibraryScene(active = visiblePage == 2) }
            }
        }
        AnimatedContent(
            targetState = isLastPage,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) },
            label = "onboardingActions"
        ) { last ->
            if (last && uiState.replay) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp)) {
                    PrimaryButton(stringResource(R.string.onboarding_done), { onEvent(OnboardingEvent.Done) }, Modifier.fillMaxWidth())
                }
            } else if (last) {
                StartActions(
                    googleInFlight = uiState.googleInFlight,
                    onGoogle = { onEvent(OnboardingEvent.ContinueWithGoogle) },
                    onCreateAccount = { onEvent(OnboardingEvent.CreateAccount) },
                    onSignIn = { onEvent(OnboardingEvent.SignIn) },
                    onBrowse = { onEvent(OnboardingEvent.BrowseAsGuest) }
                )
            } else {
                PagerActions(uiState.pageCount, visiblePage) { onEvent(OnboardingEvent.Next) }
            }
        }
    }
}

// Lights the top of the page, blending from one page's colour to the next as the finger moves
private fun Modifier.pageLight(pagerState: PagerState): Modifier = drawBehind {
    val position = (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(0f, PAGE_LIGHTS.lastIndex.toFloat())
    val from = position.toInt()
    val light = lerp(PAGE_LIGHTS[from], PAGE_LIGHTS[(from + 1).coerceAtMost(PAGE_LIGHTS.lastIndex)], position - from)
    val center = Offset(size.width * 0.5f, size.height * 0.16f)
    val radius = size.width * 1.15f
    drawCircle(
        Brush.radialGradient(0f to light.copy(alpha = 0.62f), 0.5f to light.copy(alpha = 0.24f), 1f to Color.Transparent, center = center, radius = radius),
        radius, center
    )
}

private val PAGE_LIGHTS = listOf(Color(0xFF2F6E86), Color(0xFFA8492A), Color(0xFF2C7A70))

// Keeps the pager and the ViewModel's page in step in both directions
@Composable
private fun PagerSync(pagerState: PagerState, targetPage: Int, onEvent: (OnboardingEvent) -> Unit) {
    val currentOnEvent by rememberUpdatedState(onEvent)
    LaunchedEffect(targetPage) {
        if (pagerState.currentPage != targetPage) pagerState.animateScrollToPage(targetPage)
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { currentOnEvent(OnboardingEvent.PageSettled(it)) }
    }
}

// Shows one page: the app screen moving on top, filling the space, then the title and a short body
@Composable
private fun OnboardingPage(titleRes: Int, bodyRes: Int, scene: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .fadeBottom()
                .padding(top = 8.dp)
        ) {
            scene()
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(titleRes),
            color = Noir.OnSurface,
            fontFamily = Noir.Display,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 46.sp,
            lineHeight = 42.sp
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(bodyRes),
            color = Noir.OnSurfaceVariant,
            fontFamily = Noir.Sans,
            fontSize = 17.sp,
            lineHeight = 24.sp
        )
    }
}

// Fades the scene's lower edge into the page, whatever light is behind it
private fun Modifier.fadeBottom(): Modifier = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(Brush.verticalGradient(listOf(Color.Black, Color.Transparent), startY = size.height - 72.dp.toPx(), endY = size.height), blendMode = BlendMode.DstIn)
    }

// Shows the Neon Noir wordmark and, before the last page, a Skip button
@Composable
private fun TopBar(showSkip: Boolean, onSkip: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(start = 20.dp, end = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.ic_app_logo), contentDescription = null, modifier = Modifier.size(30.dp))
            Spacer(Modifier.width(8.dp))
            Text("Neon Noir", color = Noir.OnSurface, fontFamily = Noir.Sans, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
        }
        AnimatedVisibility(visible = showSkip, enter = fadeIn(), exit = fadeOut()) {
            Text(
                text = stringResource(R.string.onboarding_skip),
                color = Noir.OnSurfaceVariant,
                fontFamily = Noir.Sans,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(role = Role.Button, onClick = onSkip)
                    .padding(horizontal = 14.dp, vertical = 13.dp)
            )
        }
    }
}

// Shows the page dots and the Next button
@Composable
private fun PagerActions(pageCount: Int, currentPage: Int, onNext: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        PageDots(pageCount, currentPage)
        PrimaryButton(text = stringResource(R.string.onboarding_next) , onClick = onNext)
    }
}

// Draws one dot per page, the current one stretched
@Composable
private fun PageDots(pageCount: Int, currentPage: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(pageCount) { i ->
            val width by animateDpAsState(if (i == currentPage) 20.dp else 6.dp, label = "dot")
            Box(
                Modifier
                    .size(width, 6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (i == currentPage) Noir.OnSurface else Noir.GlassStrong)
            )
        }
    }
}

// Offers Google first, then email sign-up, sign-in and browsing as a guest as quieter alternatives
@Composable
private fun StartActions(
    googleInFlight: Boolean,
    onGoogle: () -> Unit,
    onCreateAccount: () -> Unit,
    onSignIn: () -> Unit,
    onBrowse: () -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        GoogleButton(googleInFlight, onGoogle)
        QuietAction(stringResource(R.string.onboarding_create_account), Noir.OnSurface, onCreateAccount)
        QuietAction(stringResource(R.string.onboarding_have_account), Noir.OnSurface, onSignIn)
        QuietAction(stringResource(R.string.onboarding_browse), Noir.OnSurfaceVariant, onBrowse)
    }
}

// Draws the main "Continue with Google" button: white button, Google mark, spinner while signing in
@Composable
private fun GoogleButton(inFlight: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .pressable(enabled = !inFlight, onClick = onClick)
            .background(Noir.OnSurface, RoundedCornerShape(16.dp)),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (inFlight) {
            CircularProgressIndicator(color = Noir.Surface, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
        } else {
            Image(painterResource(R.drawable.ic_google), contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Text(
                stringResource(R.string.onboarding_continue_google),
                color = Noir.Surface,
                fontFamily = Noir.Sans,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        }
    }
}

// Draws a full-width text action, quieter than the main button
@Composable
private fun QuietAction(text: String, color: Color, onClick: () -> Unit) {
    Text(
        text = text,
        color = color,
        fontFamily = Noir.Sans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 13.dp),
        textAlign = TextAlign.Center
    )
}

// Draws the lit button used for the main call to action
@Composable
private fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .height(56.dp)
            .pressable(onClick = onClick)
            .background(Noir.Primary, RoundedCornerShape(16.dp))
            .padding(horizontal = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Noir.OnPrimary, fontFamily = Noir.Sans, fontWeight = FontWeight.Bold, fontSize = 17.sp)
    }
}

// Shrinks a touch under the finger, like every button in the app
@Composable
private fun Modifier.pressable(enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale = animateFloatAsState(if (pressed) 0.965f else 1f, spring(dampingRatio = 0.8f, stiffness = 900f), label = "press")
    return graphicsLayer { scaleX = scale.value; scaleY = scale.value }
        .clickable(interactionSource = source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
}

// Previews the first page with its animation at the end state
@Preview(showBackground = true, backgroundColor = 0xFF0A1013, widthDp = 390, heightDp = 820)
@Composable
private fun OnboardingPreview() {
    NoirTheme { OnboardingScreen(OnboardingUiState(currentPage = 0), onEvent = {}) }
}
