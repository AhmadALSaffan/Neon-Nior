package com.neonnoir.presentation.onboarding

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
import androidx.compose.ui.draw.clipToBounds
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
                    PrimaryPill(stringResource(R.string.onboarding_done), { onEvent(OnboardingEvent.Done) }, Modifier.fillMaxWidth())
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
                .clipToBounds()
                .padding(top = 8.dp)
        ) {
            scene()
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Noir.Surface)))
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(titleRes),
            color = Noir.OnSurface,
            fontFamily = Noir.Manrope,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 26.sp,
            lineHeight = 32.sp
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(bodyRes),
            color = Noir.OnSurfaceVariant,
            fontFamily = Noir.Manrope,
            fontWeight = FontWeight.Medium,
            fontSize = 15.sp,
            lineHeight = 22.sp
        )
    }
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
            Image(painterResource(R.drawable.ic_app_logo), contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text("Neon Noir", color = Noir.OnSurface, fontFamily = Noir.Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
        }
        AnimatedVisibility(visible = showSkip, enter = fadeIn(), exit = fadeOut()) {
            Text(
                text = stringResource(R.string.onboarding_skip),
                color = Noir.OnSurfaceVariant,
                fontFamily = Noir.Manrope,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(role = Role.Button, onClick = onSkip)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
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
        PrimaryPill(text = stringResource(R.string.onboarding_next) + "  →", onClick = onNext)
    }
}

// Draws one dot per page, the current one stretched into a crimson pill
@Composable
private fun PageDots(pageCount: Int, currentPage: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(pageCount) { i ->
            val width by animateDpAsState(if (i == currentPage) 24.dp else 8.dp, label = "dot")
            Box(
                Modifier
                    .size(width, 8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (i == currentPage) Noir.Primary else Noir.ContainerHighest)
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
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        GoogleButton(googleInFlight, onGoogle)
        QuietAction(stringResource(R.string.onboarding_create_account), Noir.OnSurface, onCreateAccount)
        QuietAction(stringResource(R.string.onboarding_have_account), Noir.OnSurface, onSignIn)
        QuietAction(stringResource(R.string.onboarding_browse), Noir.OnSurfaceVariant, onBrowse)
    }
}

// Draws the main "Continue with Google" button: white pill, Google mark, spinner while signing in
@Composable
private fun GoogleButton(inFlight: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(Color(0xFFF0EDF1))
            .clickable(enabled = !inFlight, role = Role.Button, onClick = onClick),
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
                fontFamily = Noir.Manrope,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp
            )
        }
    }
}

// Draws a full-width text action, quieter than the primary pill
@Composable
private fun QuietAction(text: String, color: Color, onClick: () -> Unit) {
    Text(
        text = text,
        color = color,
        fontFamily = Noir.Manrope,
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(999.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 9.dp),
        textAlign = TextAlign.Center
    )
}

// Draws the crimson pill used for the main call to action
@Composable
private fun PrimaryPill(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .height(52.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(Noir.Primary)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 26.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Color.White, fontFamily = Noir.Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, letterSpacing = 0.6.sp)
    }
}

// Previews the first page with its animation at the end state
@Preview(showBackground = true, backgroundColor = 0xFF0A0A0A, widthDp = 390, heightDp = 820)
@Composable
private fun OnboardingPreview() {
    NoirTheme { OnboardingScreen(OnboardingUiState(currentPage = 0), onEvent = {}) }
}
