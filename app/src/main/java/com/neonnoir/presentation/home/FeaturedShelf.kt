package com.neonnoir.presentation.home

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.doOnLayout
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.PagerSnapHelper
import androidx.recyclerview.widget.RecyclerView
import com.neonnoir.R
import com.neonnoir.databinding.FragmentHomeBinding
import com.neonnoir.domain.model.Movie
import com.neonnoir.presentation.common.adapters.HeroPagerAdapter
import com.neonnoir.presentation.common.ambient.PosterLight
import com.neonnoir.presentation.common.motion.Motion
import kotlin.math.abs
import kotlin.math.floor

// The featured shelf at the top of Home. Everything follows the finger: posters scale past the
// centre, the title fades between films, and the page's light blends from one poster to the next.
class FeaturedShelf(
    private val b: FragmentHomeBinding,
    private val onOpen: (Movie, View?) -> Unit,
    private val onSave: (Movie) -> Unit
) {

    private val adapter = HeroPagerAdapter { movie, poster -> onOpen(movie, poster) }
    private val layout = LinearLayoutManager(b.root.context, LinearLayoutManager.HORIZONTAL, false)
    private val unlit = ContextCompat.getColor(b.root.context, R.color.logo_shadow)
    private val lights = mutableMapOf<String, Int>()
    private var saved: Set<String> = emptySet()
    private var shownIndex = -1
    private var touched = false

    private val advance = object : Runnable {
        // Moves to the next film every few seconds while the shelf is in view and untouched
        override fun run() {
            if (!touched && adapter.itemCount > 1 && b.nestedScroll.scrollY < b.rvHero.height / 2) step()
            b.rvHero.postDelayed(this, INTERVAL_MS)
        }
    }

    init { setup() }

    @SuppressLint("ClickableViewAccessibility")
    private fun setup() {
        b.rvHero.layoutManager = layout
        b.rvHero.adapter = adapter
        b.rvHero.setHasFixedSize(true)
        PagerSnapHelper().attachToRecyclerView(b.rvHero)
        b.rvHero.doOnLayout { rv ->
            val card = rv.resources.getDimensionPixelSize(R.dimen.hero_poster_width) + (12 * rv.resources.displayMetrics.density).toInt()
            val side = ((rv.width - card) / 2).coerceAtLeast(0)
            rv.updatePadding(left = side, right = side)
            rv.post { follow() }
        }
        b.rvHero.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) = follow()
        })
        b.rvHero.addOnChildAttachStateChangeListener(object : RecyclerView.OnChildAttachStateChangeListener {
            override fun onChildViewAttachedToWindow(view: View) { b.rvHero.post { follow() } }
            override fun onChildViewDetachedFromWindow(view: View) = Unit
        })
        b.rvHero.setOnTouchListener { _, event ->
            touched = event.actionMasked != MotionEvent.ACTION_UP && event.actionMasked != MotionEvent.ACTION_CANCEL
            false
        }
        b.heroInfo.setOnClickListener { current()?.let { onOpen(it, posterView()) } }
        b.btnHeroWatchNow.setOnClickListener { current()?.let { onOpen(it, posterView()) } }
        b.btnHeroWatchlist.setOnClickListener { current()?.let(onSave) }
    }

    // Shows these films
    fun submit(films: List<Movie>) {
        adapter.submitList(films) {
            // Runtime and genre can arrive after the poster, so the text is written again
            if (shownIndex in films.indices) show(shownIndex)
            b.rvHero.post { follow() }
        }
        b.heroIndicator.count = films.size
        films.forEach { film ->
            PosterLight.find(b.root.context, film.poster) { color ->
                lights[film.imdbId] = color
                follow(relight = true)
            }
        }
    }

    // Keeps the bookmark button in step with the watchlist
    fun setSaved(ids: Set<String>) {
        saved = ids
        paintSaved()
    }

    fun start() {
        b.rvHero.removeCallbacks(advance)
        if (Motion.on) b.rvHero.postDelayed(advance, INTERVAL_MS)
    }

    fun stop() { b.rvHero.removeCallbacks(advance) }

    private fun current(): Movie? = adapter.filmAt(shownIndex)

    private fun posterView(): View? = layout.findViewByPosition(shownIndex)

    // Glides to the next film, or back to the first from the last
    private fun step() {
        val card = b.rvHero.getChildAt(0)?.let { it.width + (12 * it.resources.displayMetrics.density).toInt() } ?: return
        val last = shownIndex >= adapter.itemCount - 1
        val distance = if (last) -card * (adapter.itemCount - 1) else card
        b.rvHero.smoothScrollBy(distance, 0, Motion.EaseInOut, if (last) 900 else 720)
    }

    // Updates posters, title, dots and light for the current scroll position
    private fun follow(relight: Boolean = false) {
        if (b.rvHero.childCount == 0 || adapter.itemCount == 0) return
        val center = b.rvHero.width / 2f
        var position = 0f
        var nearest = Float.MAX_VALUE
        for (i in 0 until b.rvHero.childCount) {
            val card = b.rvHero.getChildAt(i)
            val span = card.width + 12 * card.resources.displayMetrics.density
            val offset = ((card.left + card.right) / 2f - center) / span
            val away = abs(offset).coerceAtMost(1f)
            card.scaleX = 1f - 0.12f * away
            card.scaleY = 1f - 0.12f * away
            card.alpha = 1f - 0.5f * away
            card.pivotX = card.width * (0.5f - 0.5f * offset.coerceIn(-1f, 1f))
            if (abs(offset) < nearest) {
                nearest = abs(offset)
                position = b.rvHero.getChildAdapterPosition(card) - offset
            }
        }
        val index = Math.round(position).coerceIn(0, adapter.itemCount - 1)
        if (index != shownIndex) show(index)
        val drift = position - index
        b.heroInfo.alpha = (1f - 2.2f * abs(drift)).coerceIn(0f, 1f)
        b.heroInfo.translationX = -drift * 48 * b.root.resources.displayMetrics.density
        b.heroIndicator.position = position.coerceIn(0f, (adapter.itemCount - 1).toFloat())

        val from = floor(position).toInt().coerceIn(0, adapter.itemCount - 1)
        val to = (from + 1).coerceAtMost(adapter.itemCount - 1)
        val light = ColorUtils.blendARGB(lightOf(from), lightOf(to), (position - from).coerceIn(0f, 1f))
        if (relight) b.ambient.lightTo(light) else if (drift != 0f || b.rvHero.scrollState != RecyclerView.SCROLL_STATE_IDLE) b.ambient.light = light
        else if (b.ambient.light != light) b.ambient.lightTo(light)
    }

    private fun lightOf(index: Int): Int = adapter.filmAt(index)?.let { lights[it.imdbId] } ?: unlit

    // Writes the film's title and facts under its poster
    private fun show(index: Int) {
        shownIndex = index
        val film = adapter.filmAt(index) ?: return
        b.tvHeroTitle.text = film.title
        b.tvHeroMeta.text = listOf(film.genres.firstOrNull().orEmpty(), film.runtime, film.year)
            .filter { it.isNotBlank() && it != "N/A" }.joinToString("  ·  ")
        paintSaved()
    }

    private fun paintSaved() {
        val on = current()?.imdbId in saved
        b.btnHeroWatchlist.setImageResource(if (on) R.drawable.ic_bookmark else R.drawable.ic_bookmark_outline)
        b.btnHeroWatchlist.setColorFilter(ContextCompat.getColor(b.root.context, if (on) R.color.primary else R.color.on_surface))
        b.btnHeroWatchlist.contentDescription = if (on) "Remove from watchlist" else "Add to watchlist"
    }

    private companion object {
        const val INTERVAL_MS = 6000L
    }
}
