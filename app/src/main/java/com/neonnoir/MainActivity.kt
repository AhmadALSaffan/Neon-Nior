package com.neonnoir

import android.graphics.Color
import android.os.Bundle
import android.view.ViewGroup
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import androidx.navigation.NavController
import androidx.navigation.NavOptions
import androidx.navigation.fragment.NavHostFragment
import com.google.firebase.auth.FirebaseAuth
import com.neonnoir.Data.onboarding.OnboardingRepository
import com.neonnoir.databinding.ActivityMainBinding
import com.neonnoir.presentation.common.motion.leaveForTab
import com.neonnoir.presentation.common.views.NavDock
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var navHost: NavHostFragment
    private val navController: NavController get() = navHost.navController

    @Inject lateinit var onboarding: OnboardingRepository
    @Inject lateinit var account: com.neonnoir.Data.auth.AccountRepository

    // The four top-level destinations, in dock order
    private val tabs = listOf(R.id.nav_home, R.id.nav_search, R.id.nav_library, R.id.nav_profile)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setupDock()
        account.dropUnfinishedSignIn()
        if (savedInstanceState == null) startWithOnboardingIfFirstRun()
    }

    // Opens the first-run onboarding instead of Home for a signed-out user who has not seen it yet
    private fun startWithOnboardingIfFirstRun() {
        if (FirebaseAuth.getInstance().currentUser != null || onboarding.isDone()) return
        val graph = navController.navInflater.inflate(R.navigation.nav_main)
        graph.setStartDestination(R.id.nav_onboarding)
        navController.setGraph(graph, null)
    }

    // Fills the dock, keeps it in step with the current screen and lifts it above the gesture bar
    private fun setupDock() {
        navHost = supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        binding.bottomNav.setTabs(
            listOf(
                NavDock.Tab(R.drawable.ic_home, "Home"),
                NavDock.Tab(R.drawable.ic_search, "Search"),
                NavDock.Tab(R.drawable.ic_film, "Library"),
                NavDock.Tab(R.drawable.ic_person, "Profile")
            )
        )
        binding.bottomNav.onSelect = { navigateToTab(it) }
        navController.addOnDestinationChangedListener { _, destination, _ ->
            val index = tabs.indexOf(destination.id)
            binding.bottomNav.present(index >= 0)
            if (index >= 0) binding.bottomNav.select(index)
        }
        val gap = resources.getDimensionPixelSize(R.dimen.spacing_3)
        ViewCompat.setOnApplyWindowInsetsListener(binding.bottomNav) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            listOf(view, binding.dockPlace).forEach {
                it.updateLayoutParams<ViewGroup.MarginLayoutParams> { bottomMargin = bars.bottom + gap }
            }
            insets
        }
    }

    // Navigates to a top-level tab from anywhere. Pops back to the graph start and
    // launches single-top so the dock stays responsive even after deep links
    // or action-based navigation (e.g. tapping a genre to open Search).
    private fun navigateToTab(index: Int) {
        val destId = tabs[index]
        if (navController.currentDestination?.id == destId) return
        navHost.childFragmentManager.primaryNavigationFragment?.leaveForTab()
        val options = NavOptions.Builder()
            .setLaunchSingleTop(true)
            .setPopUpTo(navController.graph.startDestinationId, inclusive = false)
            .build()
        runCatching { navController.navigate(destId, null, options) }
            .onFailure { binding.bottomNav.select(tabs.indexOf(navController.currentDestination?.id).coerceAtLeast(0)) }
    }

    // Slides the dock out of view (scrolling content down)
    fun hideBottomNav() = binding.bottomNav.reveal(false)

    // Slides the dock back into view (scrolling up / at top)
    fun showBottomNav() = binding.bottomNav.reveal(true)
}
