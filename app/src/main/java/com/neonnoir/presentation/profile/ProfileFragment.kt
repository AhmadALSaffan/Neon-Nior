package com.neonnoir.presentation.profile

import com.neonnoir.presentation.common.motion.countTo
import com.neonnoir.presentation.common.motion.prepareTransitions
import com.neonnoir.presentation.common.motion.leaveForChild
import com.neonnoir.presentation.common.motion.enterAsTab
import com.neonnoir.presentation.common.fitSheet
import com.neonnoir.presentation.common.fitSystemBars
import com.neonnoir.databinding.ItemMoodBarBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavDeepLinkRequest
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.neonnoir.BuildConfig
import com.neonnoir.Data.auth.AccountRepository
import com.neonnoir.Data.auth.GoogleSignIn
import com.neonnoir.MainActivity
import com.neonnoir.R
import com.neonnoir.databinding.FragmentProfileBinding
import com.neonnoir.databinding.ItemSettingsRowBinding
import com.neonnoir.databinding.SheetAboutBinding
import com.neonnoir.domain.model.UserReview
import com.neonnoir.domain.profile.TasteProfile
import com.neonnoir.presentation.common.MoodIcons
import com.neonnoir.presentation.common.adapters.UserReviewAdapter
import com.neonnoir.presentation.common.bindBottomNavScroll
import com.neonnoir.presentation.common.confirmIdentity
import com.neonnoir.presentation.common.noirChip
import com.neonnoir.presentation.common.noirSnackbar
import com.neonnoir.presentation.common.promptSecondFactor
import com.neonnoir.util.loadCurrentUserAvatar
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ProfileViewModel by viewModels()

    @Inject lateinit var account: AccountRepository
    @Inject lateinit var googleSignIn: GoogleSignIn

    private lateinit var reviewAdapter: UserReviewAdapter
    private var shownTaste: TasteProfile? = null

    // Profile is a tab, so it fades through to its neighbours
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enterAsTab()
    }

    // Inflates ViewBinding and returns the root view
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    // Sets up rows, lists and observers
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.nestedScroll.fitSystemBars(top = true)
        binding.content.fitSystemBars(dock = true)
        shownTaste = null
        setupRows()
        setupReviews()
        setupGuestCard()
        observe()
        binding.tvVersion.text = "Neon Noir ${BuildConfig.VERSION_NAME}"
        binding.nestedScroll.bindBottomNavScroll(requireActivity() as MainActivity)
        prepareTransitions(view)
    }

    // Reloads the user each time the page shows, so edits, sign-ins and 2FA changes appear
    override fun onResume() {
        super.onResume()
        viewModel.refreshUser()
        binding.ivAvatar.loadCurrentUserAvatar()
    }

    // Fills every settings row with its icon, text and action
    private fun setupRows() {
        row(binding.rowAccount, R.drawable.ic_person, "Account", "Name, photo and password") {
            open(R.id.action_profile_to_edit)
        }
        row(binding.rowTwoFactor, R.drawable.ic_shield, "Two-step verification", "A code from an authenticator app at sign-in") {
            open(R.id.action_profile_to_two_factor)
        }
        row(binding.rowOnboarding, R.drawable.ic_replay, "Replay the tour", "See the intro pages again") {
            open(R.id.action_profile_to_onboarding, bundleOf("replay" to true))
        }
        row(binding.rowClear, R.drawable.ic_history, "Clear history & searches", "Recently viewed films and recent searches") {
            confirm("Clear history?", "Recently viewed films and recent searches are removed from this phone. Your watchlist stays.", "Clear") {
                viewModel.clearHistoryAndSearches()
            }
        }
        row(binding.rowAbout, R.drawable.ic_info, "About & credits", "How mood search works, data and licences") { showAbout() }
        row(binding.rowSignOut, R.drawable.ic_logout, "Sign out", null) {
            confirm("Sign out?", "Your watchlist and history stay on this phone.", "Sign out") { viewModel.signOut() }
        }
        row(binding.rowDelete, R.drawable.ic_trash, "Delete account", "Removes your account, reviews and profile for good", danger = true) {
            confirmDeleteAccount()
        }
    }

    // Opens a deeper screen, sliding forward
    private fun open(destination: Int, args: Bundle? = null) {
        leaveForChild()
        findNavController().navigate(destination, args)
    }

    // Binds one settings row
    private fun row(
        row: ItemSettingsRowBinding,
        @DrawableRes icon: Int,
        title: String,
        subtitle: String?,
        danger: Boolean = false,
        onClick: () -> Unit
    ) {
        row.ivIcon.setImageResource(icon)
        row.tvTitle.text = title
        row.tvSubtitle.text = subtitle
        row.tvSubtitle.isVisible = subtitle != null
        if (danger) {
            val red = ContextCompat.getColor(requireContext(), R.color.error)
            row.ivIcon.setColorFilter(red)
            row.tvTitle.setTextColor(red)
            row.ivChevron.isVisible = false
        }
        row.rowRoot.setOnClickListener { onClick() }
    }

    // Shows the user's reviews with a delete action on each
    private fun setupReviews() {
        reviewAdapter = UserReviewAdapter { review -> confirmDeleteReview(review) }
        binding.rvUserReviews.apply {
            adapter = reviewAdapter
            layoutManager = LinearLayoutManager(requireContext())
            isNestedScrollingEnabled = false
        }
    }

    // Guest card: Google first, email as the alternative
    private fun setupGuestCard() {
        binding.btnGuestGoogle.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                viewModel.signInWithGoogle(googleSignIn.requestIdToken(requireActivity()))
            }
        }
        binding.btnGuestEmail.setOnClickListener {
            leaveForChild()
            findNavController().navigate(NavDeepLinkRequest.Builder.fromUri("neonnoir://auth/sign-in".toUri()).build())
        }
    }

    // Connects every LiveData and one-off event to the views
    private fun observe() {
        viewModel.user.observe(viewLifecycleOwner) { user -> renderUser(user) }
        viewModel.busy.observe(viewLifecycleOwner) { busy ->
            binding.btnGuestGoogle.isEnabled = !busy
            binding.tvGuestGoogle.text = if (busy) "Signing in…" else "Continue with Google"
        }
        viewModel.stats.observe(viewLifecycleOwner) { stats ->
            binding.tvSavedCount.countTo(stats.saved.toFloat()) { it.toInt().toString() }
            binding.tvViewedCount.countTo(stats.viewed.toFloat()) { it.toInt().toString() }
            binding.tvHours.text = hours(stats.toWatchMinutes)
        }
        viewModel.reviewCount.observe(viewLifecycleOwner) { count -> binding.tvReviewsCount.countTo(count.toFloat()) { it.toInt().toString() } }
        viewModel.taste.observe(viewLifecycleOwner) { renderTaste(it) }
        viewModel.userReviews.observe(viewLifecycleOwner) { reviews ->
            reviewAdapter.submitList(reviews)
            binding.rvUserReviews.isVisible = reviews.isNotEmpty()
            binding.tvEmptyReviews.isVisible = reviews.isEmpty()
            binding.tvReviewsHeader.text = if (reviews.isEmpty()) "My reviews" else "My reviews · ${reviews.size}"
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect { event ->
                    when (event) {
                        is ProfileEvent.Message -> noirSnackbar(binding.root, event.text).show()
                        is ProfileEvent.SecondFactor -> promptSecondFactor(account, event.challenge) { viewModel.refreshUser() }
                        ProfileEvent.AccountDeleted -> noirSnackbar(binding.root, "Your account was deleted.").show()
                    }
                }
            }
        }
    }

    // Switches between the signed-in header and the guest sign-in card
    private fun renderUser(user: ProfileUser?) {
        val signedIn = user != null
        binding.layoutUser.isVisible = signedIn
        binding.layoutGuest.isVisible = !signedIn
        binding.statReviews.isVisible = signedIn
        binding.sectionReviews.isVisible = signedIn
        binding.rowAccount.root.isVisible = signedIn
        binding.rowTwoFactor.root.isVisible = signedIn
        binding.rowSignOut.root.isVisible = signedIn
        binding.layoutDanger.isVisible = signedIn
        if (user == null) return
        binding.tvDisplayName.text = user.name
        binding.tvEmail.text = user.email
        binding.tvMemberSince.text = user.createdAt?.let {
            "Member since " + SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(it))
        }.orEmpty()
        binding.btnEditProfile.setOnClickListener { open(R.id.action_profile_to_edit) }
        binding.ivAvatar.loadCurrentUserAvatar()
        binding.rowTwoFactor.tvStatus.isVisible = true
        binding.rowTwoFactor.tvStatus.text = if (user.twoFactorOn) "On" else "Off"
        binding.rowTwoFactor.tvStatus.setTextColor(
            ContextCompat.getColor(requireContext(), if (user.twoFactorOn) R.color.success else R.color.on_surface_variant)
        )
    }

    // Draws the mood bars and favourite-genre chips, or the empty hint
    private fun renderTaste(taste: TasteProfile) {
        if (taste == shownTaste) return
        shownTaste = taste
        binding.layoutTaste.isVisible = !taste.isEmpty && taste.moods.isNotEmpty()
        binding.tvTasteEmpty.isVisible = !binding.layoutTaste.isVisible
        binding.tvTasteSub.text = if (taste.isEmpty) "Builds from the films you save and open"
        else "From ${taste.basedOn} film${if (taste.basedOn == 1) "" else "s"} you saved or opened"
        binding.llMoods.removeAllViews()
        taste.moods.forEachIndexed { i, mood -> addMoodBar(i, mood.conceptId, mood.label, mood.fraction) }
        binding.chipGenres.removeAllViews()
        taste.genres.forEach { genre ->
            binding.chipGenres.addView(requireContext().noirChip(genre, null, checked = false) {}.apply { isClickable = false })
        }
        binding.chipGenres.isVisible = taste.genres.isNotEmpty()
    }

    // Adds one mood row: icon, label and a bar in that mood's light
    private fun addMoodBar(index: Int, conceptId: String, label: String, fraction: Float) {
        val row = ItemMoodBarBinding.inflate(layoutInflater, binding.llMoods, true)
        val known = MoodIcons.colorOf(conceptId)
        val light = ContextCompat.getColor(requireContext(), if (known == R.color.primary) MOOD_LIGHTS[index % MOOD_LIGHTS.size] else known)
        row.ivMood.setImageResource(MoodIcons.forMood(conceptId))
        row.ivMood.setColorFilter(light)
        row.tvMood.text = label.replaceFirstChar { it.uppercase() }
        row.meter.barColor = light
        row.meter.contentDescription = "${(fraction * 100).toInt()}%"
        row.meter.setFraction(fraction.coerceAtLeast(0.04f), delay = 120 + index * 70L)
    }

    // Formats watchlist runtime as "12h" or "45m"
    private fun hours(minutes: Int): String = when {
        minutes <= 0 -> "–"
        minutes < 60 -> "${minutes}m"
        else -> "${(minutes + 30) / 60}h"
    }

    // Shows the About & credits sheet
    private fun showAbout() {
        val dialog = BottomSheetDialog(requireContext())
        val sheet = SheetAboutBinding.inflate(layoutInflater)
        sheet.tvVersion.text = "Version ${BuildConfig.VERSION_NAME}"
        dialog.setContentView(sheet.root)
        dialog.fitSheet(sheet.root)
        dialog.show()
    }

    // Asks before deleting a review
    private fun confirmDeleteReview(review: UserReview) {
        confirm("Delete review?", "Remove your review for \"${review.movieTitle}\"?", "Delete") { viewModel.deleteReview(review) }
    }

    // Warns, confirms identity (password or Google, then 2FA code), then deletes the account
    private fun confirmDeleteAccount() {
        confirm(
            "Delete your account?",
            "This permanently removes your Neon Noir account, your reviews and your profile. It can't be undone. Your watchlist and history on this phone stay.",
            "Delete account"
        ) {
            confirmIdentity(account, googleSignIn, "Deleting your account needs a recent sign-in.") { viewModel.deleteAccount() }
        }
    }

    // Shows a simple two-button confirmation dialog
    private fun confirm(title: String, message: String, action: String, onConfirm: () -> Unit) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton(action) { _, _ -> onConfirm() }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // Cleans up ViewBinding reference to prevent memory leaks
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private companion object {
        val MOOD_LIGHTS = listOf(R.color.mood_wintry, R.color.mood_slowburn, R.color.mood_neon, R.color.mood_dread, R.color.mood_mind)
    }
}
