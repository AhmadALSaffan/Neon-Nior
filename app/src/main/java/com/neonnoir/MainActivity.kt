package com.neonnoir

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnLayout
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.navigation.NavController
import androidx.navigation.NavOptions
import androidx.navigation.fragment.NavHostFragment
import com.neonnoir.databinding.ActivityMainBinding
import com.google.firebase.auth.FirebaseAuth
import com.neonnoir.Data.onboarding.OnboardingRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var navController: NavController

    @Inject lateinit var onboarding: OnboardingRepository
    @Inject lateinit var account: com.neonnoir.Data.auth.AccountRepository

    // The four top-level tabs, in order
    private data class Tab(val destId: Int, val iconRes: Int, val label: String)
    private val tabs = listOf(
        Tab(R.id.nav_home,    R.drawable.ic_home,   "Home"),
        Tab(R.id.nav_search,  R.drawable.ic_search, "Search"),
        Tab(R.id.nav_library, R.drawable.ic_film,   "Library"),
        Tab(R.id.nav_profile, R.drawable.ic_person, "Profile")
    )
    private val tabIcons  = mutableListOf<ImageView>()
    private val tabLabels = mutableListOf<TextView>()

    // Tracks whether the floating nav island is currently revealed
    private var navShown = true
    private var currentTabIndex = 0
    private var indicatorReady = false

    // Drag state for the swipeable pill
    private var dragStartX = 0f
    private var dragging = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setupNavigation()
        account.dropUnfinishedSignIn()
        if (savedInstanceState == null) startWithOnboardingIfFirstRun()
        setupTabs()

        val islandMargin = dp(16)
        ViewCompat.setOnApplyWindowInsetsListener(binding.navHostFragment) { view, windowInsets ->
            val systemBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            val navHeight  = binding.bottomNav.measuredHeight
                .takeIf { it > 0 }
                ?: resources.getDimensionPixelSize(R.dimen.bottom_nav_height)

            view.updatePadding(top = systemBars.top, bottom = navHeight + systemBars.bottom + islandMargin)
            binding.bottomNav.updateLayoutParams<ViewGroup.MarginLayoutParams> {
                bottomMargin = systemBars.bottom + islandMargin
            }
            windowInsets
        }
    }

    // Opens the first-run onboarding instead of Home for a signed-out user who has not seen it yet
    private fun startWithOnboardingIfFirstRun() {
        if (FirebaseAuth.getInstance().currentUser != null || onboarding.isDone()) return
        val graph = navController.navInflater.inflate(R.navigation.nav_main)
        graph.setStartDestination(R.id.nav_onboarding)
        navController.setGraph(graph, null)
    }

    private fun setupNavigation() {
        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        navController = navHostFragment.navController

        navController.addOnDestinationChangedListener { _, destination, _ ->
            val index = tabs.indexOfFirst { it.destId == destination.id }
            binding.bottomNav.isVisible = index >= 0
            if (index >= 0) {
                currentTabIndex = index
                applyTabTint(index)
                positionIndicator(index, animate = true)
                revealNavInstant()
            }
        }
    }

    // Builds the tab views and wires tap + drag → navigation
    @SuppressLint("ClickableViewAccessibility")
    private fun setupTabs() {
        tabs.forEachIndexed { _, tab ->
            val item = layoutInflater.inflate(R.layout.item_nav_tab, binding.navItems, false)
            item.updateLayoutParams<LinearLayout.LayoutParams> {
                width = 0
                weight = 1f
            }
            val icon  = item.findViewById<ImageView>(R.id.iv_icon)
            val label = item.findViewById<TextView>(R.id.tv_label)
            icon.setImageResource(tab.iconRes)
            icon.contentDescription = tab.label
            label.text = tab.label
            tabIcons.add(icon)
            tabLabels.add(label)
            binding.navItems.addView(item)
        }
        applyTabTint(0)

        // Tap to switch, or hold-and-drag to slide the pill across the tabs
        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        binding.navItems.setOnTouchListener { v, event ->
            val cell = binding.navItems.width / tabs.size.toFloat()
            if (cell <= 0f) return@setOnTouchListener false
            val inset = dp(6).toFloat()
            val pillWidth = cell - inset * 2
            val minX = inset
            val maxX = (tabs.size - 1) * cell + inset
            val indexAt = { x: Float -> (x / cell).toInt().coerceIn(0, tabs.size - 1) }

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dragStartX = event.x
                    dragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!dragging && abs(event.x - dragStartX) > touchSlop) dragging = true
                    if (dragging) {
                        binding.navIndicator.animate().cancel()
                        binding.navIndicator.translationX = (event.x - pillWidth / 2f).coerceIn(minX, maxX)
                        applyTabTint(indexAt(event.x))
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val target = indexAt(event.x)
                    applyTabTint(target)
                    positionIndicator(target, animate = true)
                    navigateToTab(target)
                    if (!dragging) v.performClick()
                    dragging = false
                    true
                }
                else -> false
            }
        }

        binding.navItems.doOnLayout {
            indicatorReady = true
            positionIndicator(currentTabIndex, animate = false)
        }
    }

    // Navigates to a top-level tab from anywhere. Pops back to the graph start and
    // launches single-top so the bottom nav stays responsive even after deep links
    // or action-based navigation (e.g. tapping a genre to open Search).
    private fun navigateToTab(index: Int) {
        val destId = tabs[index].destId
        if (navController.currentDestination?.id == destId) return
        val options = NavOptions.Builder()
            .setLaunchSingleTop(true)
            .setPopUpTo(navController.graph.startDestinationId, inclusive = false)
            .build()
        runCatching { navController.navigate(destId, null, options) }
    }

    // Tints the selected tab crimson and the rest grey
    private fun applyTabTint(selected: Int) {
        val active   = ContextCompat.getColor(this, R.color.primary)
        val inactive = ContextCompat.getColor(this, R.color.tertiary)
        tabIcons.forEachIndexed { i, icon -> icon.setColorFilter(if (i == selected) active else inactive) }
        tabLabels.forEachIndexed { i, label -> label.setTextColor(if (i == selected) active else inactive) }
    }

    // Slides / sizes the active pill under the selected tab
    private fun positionIndicator(index: Int, animate: Boolean) {
        val cell = binding.navItems.width / tabs.size.toFloat()
        if (cell <= 0f) return
        val inset = dp(6)
        binding.navIndicator.updateLayoutParams { width = (cell - inset * 2).toInt() }
        val targetX = index * cell + inset
        if (animate && indicatorReady) {
            binding.navIndicator.animate()
                .translationX(targetX)
                .setDuration(280)
                .setInterpolator(DecelerateInterpolator(1.6f))
                .start()
        } else {
            binding.navIndicator.translationX = targetX
        }
    }

    // Slides the island down out of view (scrolling content down)
    fun hideBottomNav() {
        if (!navShown) return
        navShown = false
        val lp = binding.bottomNav.layoutParams as ViewGroup.MarginLayoutParams
        val distance = (binding.bottomNav.height + lp.bottomMargin).toFloat()
        binding.bottomNav.animate()
            .translationY(distance).alpha(0f)
            .setDuration(260).setInterpolator(AccelerateDecelerateInterpolator()).start()
    }

    // Slides the island back into view (scrolling up / at top)
    fun showBottomNav() {
        if (navShown) return
        navShown = true
        binding.bottomNav.animate()
            .translationY(0f).alpha(1f)
            .setDuration(260).setInterpolator(AccelerateDecelerateInterpolator()).start()
    }

    private fun revealNavInstant() {
        navShown = true
        binding.bottomNav.animate().cancel()
        binding.bottomNav.translationY = 0f
        binding.bottomNav.alpha = 1f
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
