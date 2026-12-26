package com.neonnoir.presentation.onboarding

import androidx.compose.runtime.getValue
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
    SceneMovie(R.drawable.onb_poster_thing, "The Thing", "1982 · 1h 49m", 109, "يطابق طلبك: غموض + شتوي. وسومه: غموض، شتوي، عزلة."),
    SceneMovie(R.drawable.onb_poster_windriver, "Wind River", "2017 · 1h 47m", 107, "يطابق طلبك: غموض + شتوي. وسومه: غموض، شتوي، تحقيق."),
    SceneMovie(R.drawable.onb_poster_orient, "Murder on the Orient Express", "2017 · 1h 54m", 114, "يطابق طلبك: غموض + شتوي. وسومه: غموض، شتوي، تحقيق.")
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

// Writes scene text in the app's reading face
@Composable
private fun SceneText(
    text: String,
    size: Int,
    weight: FontWeight = FontWeight.Medium,
    color: Color = Noir.OnSurface,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
    display: Boolean = false
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontFamily = if (display) Noir.Display else Noir.Sans,
        fontWeight = weight,
        fontSize = size.sp,
        lineHeight = (size * if (display) 0.95f else 1.35f).sp,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis
    )
}

// Draws a card the way the app does: frosted glass with a hairline edge
@Composable
private fun AppCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Noir.Glass)
            .border(1.dp, Noir.Stroke, RoundedCornerShape(20.dp))
    ) { content() }
}

// Draws a screen header like the app's: a title with a small grey subtitle
@Composable
private fun ScreenHeader(title: String, subtitle: String) {
    Column {
        SceneText(title, 34, FontWeight.ExtraBold, display = true)
        SceneText(subtitle, 14, FontWeight.Normal, Noir.OnSurfaceVariant)
    }
}

// Page 1: the Discover screen, the Arabic user story typing itself and ranked cards landing
@Composable
internal fun MoodScene(active: Boolean) {
    val t = rememberTimeline(active, durationMs = 6400)
    val typeStart = 350f
    val perChar = 52f
    val typed = t.value { typedCount(MOOD_QUERY, it, typeStart, perChar) }
    val typingDone = t.past(typeStart + MOOD_QUERY.length * perChar)
    val caret = t.value { caretOn(it) }
    val pressed = t.past(2900f)
    val press = pop(pressed)

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.onboarding_scene_label), "Describe a feeling, in Arabic or English")
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Noir.Container)
                .border(1.5.dp, if (typingDone) Noir.Stroke else Noir.Primary, RoundedCornerShape(16.dp))
                .padding(start = 18.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Row(
                    Modifier
                        .weight(1f)
                        .padding(start = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SceneText(MOOD_QUERY.take(typed), 16, FontWeight.Medium, modifier = Modifier.weight(1f, fill = false))
                    Box(
                        Modifier
                            .padding(horizontal = 2.dp)
                            .size(2.dp, 20.dp)
                            .background(if (!typingDone || caret) Noir.Primary else Color.Transparent)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .graphicsLayer { val s = 1f + 0.12f * (press.value - 1f) + if (pressed) 0f else 0.12f; scaleX = s; scaleY = s }
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (pressed) Noir.Primary else Noir.ContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_search),
                    contentDescription = null,
                    tint = if (pressed) Noir.OnPrimary else Noir.OnSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        SceneText(
            "6 of 49 curated titles · " + stringResource(R.string.onboarding_scene_summary), 14, FontWeight.Normal, Noir.OnSurfaceVariant,
            Modifier.rise(appear(t.past(3050f)))
        )
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MOOD_RESULTS.forEachIndexed { i, movie ->
                ResultCard(rank = i + 1, movie = movie, modifier = Modifier.rise(appear(t.past(3150f + i * 260f))))
            }
        }
    }
}

// One result card, laid out like item_discovery_result: poster, rank and badge, title, meta, reason
@Composable
private fun ResultCard(rank: Int, movie: SceneMovie, modifier: Modifier) {
    AppCard(modifier) {
        Row(Modifier.padding(12.dp)) {
            Poster(movie.poster, 66.dp, 99.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SceneText("$rank", 24, FontWeight.Bold, Noir.OnSurfaceVariant, display = true)
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Noir.PrimarySoft)
                            .padding(horizontal = 9.dp, vertical = 2.dp)
                    ) { SceneText("تطابق قوي", 12, FontWeight.Medium, Noir.Primary) }
                }
                Spacer(Modifier.height(4.dp))
                SceneText(movie.title, 17, FontWeight.SemiBold)
                SceneText(movie.meta, 13, FontWeight.Medium, Noir.OnSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    SceneText(movie.reason, 13, FontWeight.Normal, Noir.OnSurface, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

// Page 2: the runtime filter switches on and over-limit titles move under "Left out by your limits"
@Composable
internal fun LimitsScene(active: Boolean) {
    val t = rememberTimeline(active, durationMs = 5400)
    val chipOn by appear(t.past(900f))
    val reorder by appear(t.past(2300f))
    val rowHeight = 84.dp
    val labelGap = 44.dp
    val kept = LIMIT_ROWS.indices.filter { LIMIT_ROWS[it].minutes < LIMIT_MINUTES }
    val cut = LIMIT_ROWS.indices.filter { LIMIT_ROWS[it].minutes >= LIMIT_MINUTES }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Strong matches", "Wintry mysteries from the catalog")
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(lerpColor(Noir.ContainerHighest, Noir.OnSurface, chipOn))
                .padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(painterResource(R.drawable.ic_clock), contentDescription = null, tint = lerpColor(Noir.OnSurface, Noir.Surface, chipOn), modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            SceneText("Under 2h", 15, FontWeight.SemiBold, lerpColor(Noir.OnSurface, Noir.Surface, chipOn))
        }
        Spacer(Modifier.height(16.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(rowHeight * LIMIT_ROWS.size + labelGap)
        ) {
            SceneText(
                stringResource(R.string.onboarding_scene_left_out), 15, FontWeight.SemiBold, Noir.OnSurface,
                Modifier
                    .offset(y = rowHeight * kept.size + 12.dp)
                    .graphicsLayer { alpha = reorder.coerceIn(0f, 1f) }
            )
            LIMIT_ROWS.forEachIndexed { i, movie ->
                val over = movie.minutes >= LIMIT_MINUTES
                val dim by appear(t.past(1300f + i * 90f) && over)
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
            SceneText(movie.title, 15, FontWeight.SemiBold)
            SceneText(movie.meta, 13, FontWeight.Medium, Noir.OnSurfaceVariant)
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
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Noir.ContainerHighest)
            )
            Box(
                Modifier
                    .width(maxWidth * (movie.minutes / SCALE_MINUTES))
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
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

// Page 3: the film page saves the film, then the library shows it in the watchlist
@Composable
internal fun LibraryScene(active: Boolean) {
    val t = rememberTimeline(active, durationMs = 5600)
    val added = t.past(1500f)
    val bounce = pop(added)
    val toLibrary = appear(t.past(3100f))
    val row = appear(t.past(3350f))

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = 1f - toLibrary.value.coerceIn(0f, 1f); translationX = -72f * toLibrary.value }
        ) {
            Poster(R.drawable.onb_poster_windriver, 148.dp, 222.dp, 14.dp)
            Spacer(Modifier.height(16.dp))
            SceneText("Wind River", 46, FontWeight.ExtraBold, display = true)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SceneText("2017  ·  1h 47m  ·  Crime", 15, FontWeight.SemiBold)
                Spacer(Modifier.width(14.dp))
                RatingText("7.7", 15)
            }
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (added) Noir.GlassStrong else Noir.Primary),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(if (added) R.drawable.ic_bookmark else R.drawable.ic_bookmark_outline),
                    contentDescription = null,
                    tint = if (added) Noir.Primary else Noir.OnPrimary,
                    modifier = Modifier
                        .size(22.dp)
                        .graphicsLayer { val s = if (added) 0.5f + 0.5f * bounce.value else 1f; scaleX = s; scaleY = s }
                )
                Spacer(Modifier.width(10.dp))
                SceneText(if (added) "In your watchlist" else "Add to watchlist", 17, FontWeight.Bold, if (added) Noir.OnSurface else Noir.OnPrimary)
            }
        }

        Column(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = toLibrary.value.coerceIn(0f, 1f); translationX = 72f * (1f - toLibrary.value) }
        ) {
            SceneText("Library", 34, FontWeight.ExtraBold, display = true)
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Noir.Container)
                    .padding(4.dp)
            ) {
                listOf("Watchlist · 1" to true, "Recently viewed" to false).forEach { (label, on) ->
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (on) Noir.OnSurface else Color.Transparent),
                        contentAlignment = Alignment.Center
                    ) { SceneText(label, 15, FontWeight.SemiBold, if (on) Noir.Surface else Noir.OnSurfaceVariant) }
                }
            }
            Spacer(Modifier.height(20.dp))
            AppCard(Modifier.rise(row)) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Poster(R.drawable.onb_poster_windriver, 64.dp, 96.dp)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        SceneText("Wind River", 17, FontWeight.SemiBold)
                        SceneText("2017 · Crime · 1h 47m", 14, FontWeight.Normal, Noir.OnSurfaceVariant)
                    }
                    RatingText("7.7", 15)
                }
            }
        }
    }
}

// Shows a star icon followed by a rating, instead of a text star glyph
@Composable
private fun RatingText(text: String, size: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(R.drawable.ic_star_small), contentDescription = null, tint = Noir.Primary, modifier = Modifier.size((size + 2).dp))
        Spacer(Modifier.width(4.dp))
        SceneText(text, size, FontWeight.SemiBold)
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
