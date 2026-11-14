package com.neonnoir.presentation.onboarding

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.neonnoir.R

/*
 * The onboarding scenes are the app's own screens moving: the Discover screen, its runtime filter,
 * and the detail screen into the library. They sit on the app's background at the app's real sizes,
 * and replay the product videos in motion/clips (01, 02 and 04). Every title, runtime and reason
 * comes from the bundled catalog snapshot and the app's real output for the user story.
 */

private const val MOOD_QUERY = "بدي فيلم غموض بأجواء شتوية وأقل من ساعتين"

private data class SceneMovie(
    @DrawableRes val poster: Int,
    val title: String,
    val meta: String,
    val minutes: Int,
    val reason: String = ""
)

private val MOOD_RESULTS = listOf(
    SceneMovie(R.drawable.onb_poster_thing, "The Thing", "1982 · 1h 49m · tt0084787", 109, "يطابق طلبك: غموض + شتوي. وسومه: غموض، شتوي، عزلة."),
    SceneMovie(R.drawable.onb_poster_windriver, "Wind River", "2017 · 1h 47m · tt5362988", 107, "يطابق طلبك: غموض + شتوي. وسومه: غموض، شتوي، تحقيق."),
    SceneMovie(R.drawable.onb_poster_orient, "Murder on the Orient Express", "2017 · 1h 54m · tt3402236", 114, "يطابق طلبك: غموض + شتوي. وسومه: غموض، شتوي، تحقيق.")
)

private val LIMIT_ROWS = listOf(
    SceneMovie(R.drawable.onb_poster_thing, "The Thing", "1982 · 1h 49m", 109),
    SceneMovie(R.drawable.onb_poster_hateful8, "The Hateful Eight", "2015 · 2h 48m", 168),
    SceneMovie(R.drawable.onb_poster_windriver, "Wind River", "2017 · 1h 47m", 107),
    SceneMovie(R.drawable.onb_poster_prisoners, "Prisoners", "2013 · 2h 33m", 153)
)

private const val LIMIT_MINUTES = 120
private const val SCALE_MINUTES = 180f

// Shows a poster from the bundled snapshot, cropped like the app's poster cards
@Composable
private fun Poster(@DrawableRes res: Int, width: Dp, height: Dp, corner: Dp = 10.dp) {
    Image(
        painter = painterResource(res),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(width, height)
            .clip(RoundedCornerShape(corner))
    )
}

// Writes scene text in the app's Manrope face
@Composable
private fun SceneText(
    text: String,
    size: Int,
    weight: FontWeight = FontWeight.Medium,
    color: Color = Noir.OnSurface,
    modifier: Modifier = Modifier,
    letterSpacing: Float = 0f,
    maxLines: Int = 1
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontFamily = Noir.Manrope,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = (size * 1.4f).sp,
        letterSpacing = letterSpacing.sp,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis
    )
}

// Draws a card the way the app does: dark container, hairline edge, 12dp corners
@Composable
private fun AppCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Noir.Container)
            .border(1.dp, Noir.Stroke, RoundedCornerShape(12.dp))
    ) { content() }
}

// Draws a screen header like the app's: a title with a small grey subtitle
@Composable
private fun ScreenHeader(title: String, subtitle: String) {
    Column {
        SceneText(title, 26, FontWeight.ExtraBold)
        SceneText(subtitle, 13, FontWeight.Medium, Noir.OnSurfaceVariant)
    }
}

// Page 1: the Discover screen, the Arabic user story typing itself and ranked cards landing
@Composable
internal fun MoodScene(active: Boolean) {
    val t = rememberTimeline(active, durationMs = 6400)
    val typeStart = 350f
    val perChar = 52f
    val typed = typedCount(MOOD_QUERY, t, typeStart, perChar)
    val typingDone = t >= typeStart + MOOD_QUERY.length * perChar
    val pressed = t >= 2900f

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.onboarding_scene_label), "Arabic or English · curated catalog")
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Noir.Container)
                .border(1.dp, Noir.Stroke, RoundedCornerShape(999.dp))
                .padding(start = 18.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Row(
                    Modifier
                        .weight(1f)
                        .padding(start = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SceneText(MOOD_QUERY.take(typed), 15, FontWeight.SemiBold, modifier = Modifier.weight(1f, fill = false))
                    Box(
                        Modifier
                            .padding(horizontal = 2.dp)
                            .size(2.dp, 20.dp)
                            .background(if (!typingDone || caretOn(t)) Noir.Primary else Color.Transparent)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (pressed) Noir.Primary else Noir.ContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_search),
                    contentDescription = null,
                    tint = if (pressed) Color.White else Noir.Primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        SceneText(
            "6 of 49 curated titles · " + stringResource(R.string.onboarding_scene_summary), 13, FontWeight.SemiBold, Noir.Primary,
            Modifier.rise(appear(t >= 3050f))
        )
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MOOD_RESULTS.forEachIndexed { i, movie ->
                ResultCard(rank = i + 1, movie = movie, modifier = Modifier.rise(appear(t >= 3150f + i * 260f)))
            }
        }
    }
}

// One result card, laid out like item_discovery_result: poster, rank and badge, title, meta, reason
@Composable
private fun ResultCard(rank: Int, movie: SceneMovie, modifier: Modifier) {
    AppCard(modifier) {
        Row(Modifier.padding(12.dp)) {
            Poster(movie.poster, 62.dp, 93.dp, 8.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SceneText("#$rank", 12, FontWeight.ExtraBold, Noir.Primary)
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Noir.ContainerHighest)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) { SceneText("تطابق قوي", 11, FontWeight.Bold) }
                }
                Spacer(Modifier.height(4.dp))
                SceneText(movie.title, 17, FontWeight.ExtraBold)
                SceneText(movie.meta, 12, FontWeight.Medium, Noir.OnSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    SceneText(movie.reason, 12, FontWeight.Medium, Noir.OnSurface, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

// Page 2: the runtime filter switches on and over-limit titles move under "Left out by your limits"
@Composable
internal fun LimitsScene(active: Boolean) {
    val t = rememberTimeline(active, durationMs = 5400)
    val chipOn = appear(t >= 900f)
    val reorder = appear(t >= 2300f)
    val rowHeight = 84.dp
    val labelGap = 44.dp
    val kept = LIMIT_ROWS.indices.filter { LIMIT_ROWS[it].minutes < LIMIT_MINUTES }
    val cut = LIMIT_ROWS.indices.filter { LIMIT_ROWS[it].minutes >= LIMIT_MINUTES }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Strong matches", "for the user story above")
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(lerpColor(Noir.ContainerHighest, Noir.Primary, chipOn))
                .padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(painterResource(R.drawable.ic_tune), contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            SceneText("runtime < 120 min", 14, FontWeight.Bold, Color.White)
        }
        Spacer(Modifier.height(16.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(rowHeight * LIMIT_ROWS.size + labelGap)
        ) {
            SceneText(
                stringResource(R.string.onboarding_scene_left_out), 12, FontWeight.ExtraBold, Noir.Primary,
                Modifier
                    .offset(y = rowHeight * kept.size + 12.dp)
                    .graphicsLayer { alpha = reorder.coerceIn(0f, 1f) },
                letterSpacing = 1.6f
            )
            LIMIT_ROWS.forEachIndexed { i, movie ->
                val over = movie.minutes >= LIMIT_MINUTES
                val dim = appear(t >= 1300f + i * 90f && over)
                val finalY = if (over) rowHeight * (kept.size + cut.indexOf(i)) + labelGap else rowHeight * kept.indexOf(i)
                LimitRow(
                    movie = movie,
                    barColor = when {
                        over && dim > 0.5f -> Noir.Primary
                        chipOn > 0.5f -> Noir.OnSurface
                        else -> Noir.OnSurfaceVariant
                    },
                    showLimit = chipOn,
                    modifier = Modifier
                        .offset(y = lerp(rowHeight * i, finalY, reorder))
                        .graphicsLayer { alpha = 1f - 0.5f * dim }
                )
            }
        }
    }
}

// One row of the limits scene: poster, title, runtime and a bar against the 120-minute line
@Composable
private fun LimitRow(movie: SceneMovie, barColor: Color, showLimit: Float, modifier: Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(76.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Poster(movie.poster, 48.dp, 72.dp, 8.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.width(132.dp)) {
            SceneText(movie.title, 15, FontWeight.ExtraBold)
            SceneText(movie.meta, 12, FontWeight.Medium, Noir.OnSurfaceVariant)
        }
        BoxWithConstraints(
            Modifier
                .weight(1f)
                .height(28.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Noir.ContainerHighest)
            )
            Box(
                Modifier
                    .width(maxWidth * (movie.minutes / SCALE_MINUTES))
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(barColor)
            )
            Box(
                Modifier
                    .offset(x = maxWidth * (LIMIT_MINUTES / SCALE_MINUTES))
                    .width(2.dp)
                    .fillMaxHeight()
                    .graphicsLayer { alpha = 0.2f + 0.8f * showLimit.coerceIn(0f, 1f) }
                    .background(Noir.OnSurface)
            )
        }
    }
}

// Page 3: the detail screen saves the film, then the library shows it in the watchlist
@Composable
internal fun LibraryScene(active: Boolean) {
    val t = rememberTimeline(active, durationMs = 5600)
    val added = t >= 1500f
    val bounce = pop(added)
    val toast = appear(t >= 1750f)
    val toLibrary = appear(t >= 3100f)
    val row = appear(t >= 3450f)

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 1f - toLibrary.coerceIn(0f, 1f); translationX = -60f * toLibrary },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Poster(R.drawable.onb_poster_windriver, 124.dp, 186.dp, 14.dp)
            Spacer(Modifier.height(12.dp))
            Row {
                SceneText("CRIME", 12, FontWeight.ExtraBold, Noir.Primary, letterSpacing = 1.6f)
                SceneText("  •  1H 47M  •  2017  •  R", 12, FontWeight.Bold, Noir.OnSurfaceVariant, letterSpacing = 1.6f)
            }
            Spacer(Modifier.height(4.dp))
            SceneText("WIND RIVER", 26, FontWeight.ExtraBold)
            RatingText("7.7 /10 · IMDb", 14)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(46.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Noir.Primary),
                    contentAlignment = Alignment.Center
                ) { SceneText("PLAY", 14, FontWeight.ExtraBold, Color.White, letterSpacing = 1.2f) }
                Row(
                    Modifier
                        .weight(1f)
                        .height(46.dp)
                        .graphicsLayer { val s = 1f + 0.1f * (bounce - 1f).coerceAtLeast(0f) * 6f; scaleX = s; scaleY = s }
                        .clip(RoundedCornerShape(999.dp))
                        .background(Noir.ContainerHigh),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(if (added) R.drawable.ic_bookmark else R.drawable.ic_bookmark_outline),
                        contentDescription = null,
                        tint = if (added) Noir.Primary else Noir.OnSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    SceneText(if (added) "ADDED" else "MY LIST", 13, FontWeight.ExtraBold, if (added) Noir.Primary else Noir.OnSurfaceVariant, letterSpacing = 1.2f)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier
                    .rise(toast)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Noir.ContainerHighest)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = Noir.Success, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(10.dp))
                SceneText(stringResource(R.string.onboarding_scene_added), 14, FontWeight.SemiBold)
            }
        }

        Column(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = toLibrary.coerceIn(0f, 1f); translationX = 60f * (1f - toLibrary) }
        ) {
            ScreenHeader("My Library", "Saved on this phone")
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("All" to false, "Watchlist" to true, "Downloads" to false).forEach { (label, on) ->
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (on) Noir.Primary else Noir.ContainerHighest)
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) { SceneText(label, 13, FontWeight.Bold, if (on) Color.White else Noir.OnSurfaceVariant) }
                }
            }
            Spacer(Modifier.height(18.dp))
            SceneText(stringResource(R.string.onboarding_scene_watchlist), 12, FontWeight.ExtraBold, Noir.Primary, letterSpacing = 1.6f)
            Spacer(Modifier.height(10.dp))
            AppCard(Modifier.rise(row)) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Poster(R.drawable.onb_poster_windriver, 62.dp, 93.dp, 8.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        SceneText("Wind River", 17, FontWeight.ExtraBold)
                        SceneText("2017 · Crime, Drama, Mystery", 12, FontWeight.Medium, Noir.OnSurfaceVariant)
                        RatingText("7.7", 12)
                    }
                    Icon(
                        painter = painterResource(R.drawable.ic_bookmark),
                        contentDescription = null,
                        tint = Noir.Primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

// Shows a crimson star icon followed by a rating, instead of a text star glyph
@Composable
private fun RatingText(text: String, size: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(R.drawable.ic_star_small), contentDescription = null, tint = Noir.Primary, modifier = Modifier.size((size + 2).dp))
        Spacer(Modifier.width(4.dp))
        SceneText(text, size, FontWeight.Bold, Noir.OnSurfaceVariant)
    }
}

// Blends two colours by a 0..1 fraction
private fun lerpColor(from: Color, to: Color, fraction: Float): Color {
    val f = fraction.coerceIn(0f, 1f)
    return Color(
        red = from.red + (to.red - from.red) * f,
        green = from.green + (to.green - from.green) * f,
        blue = from.blue + (to.blue - from.blue) * f,
        alpha = from.alpha + (to.alpha - from.alpha) * f
    )
}
