package com.neonnoir.presentation.profile

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.appcompat.app.AlertDialog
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
import androidx.navigation.navOptions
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

    // Inflates ViewBinding and returns the root view
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    // Sets up rows, lists and observers, then fades the page in
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRows()
        setupReviews()
        setupGuestCard()
        observe()
        binding.tvVersion.text = "Neon Noir ${BuildConfig.VERSION_NAME}"
        binding.nestedScroll.bindBottomNavScroll(requireActivity() as MainActivity)
        binding.root.alpha = 0f
        binding.root.animate().alpha(1f).setDuration(280).setInterpolator(DecelerateInterpolator()).start()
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
            findNavController().navigate(R.id.action_profile_to_edit)
        }
        row(binding.rowTwoFactor, R.drawable.ic_shield, "Two-step verification", "A code from an authenticator app at sign-in") {
            findNavController().navigate(R.id.action_profile_to_two_factor)
        }
        row(binding.rowOnboarding, R.drawable.ic_replay, "Replay the tour", "See the intro pages again") {
            findNavController().navigate(R.id.action_profile_to_onboarding, bundleOf("replay" to true))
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
            findNavController().navigate(
                NavDeepLinkRequest.Builder.fromUri("neonnoir://auth/sign-in".toUri()).build(),
                navOptions {
                    anim {
                        enter = R.anim.slide_in_right
                        exit = R.anim.fade_out
                        popEnter = R.anim.fade_in
                        popExit = R.anim.slide_out_right
                    }
                }
            )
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
            binding.tvSavedCount.text = stats.saved.toString()
            binding.tvViewedCount.text = stats.viewed.toString()
            binding.tvHours.text = hours(stats.toWatchMinutes)
        }
        viewModel.reviewCount.observe(viewLifecycleOwner) { binding.tvReviewsCount.text = it.toString() }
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
        binding.btnEditProfile.setOnClickListener { findNavController().navigate(R.id.action_profile_to_edit) }
        binding.ivAvatar.loadCurrentUserAvatar()
        binding.rowTwoFactor.tvStatus.isVisible = true
        binding.rowTwoFactor.tvStatus.text = if (user.twoFactorOn) "ON" else "OFF"
        binding.rowTwoFactor.tvStatus.setTextColor(
            ContextCompat.getColor(requireContext(), if (user.twoFactorOn) R.color.success else R.color.on_surface_variant)
        )
    }

    // Draws the mood bars and favourite-genre chips, or the empty hint
    private fun renderTaste(taste: TasteProfile) {
        binding.layoutTaste.isVisible = !taste.isEmpty && taste.moods.isNotEmpty()
        binding.tvTasteEmpty.isVisible = !binding.layoutTaste.isVisible
        binding.tvTasteSub.text = if (taste.isEmpty) "Builds from the films you save and open"
        else "From ${taste.basedOn} film${if (taste.basedOn == 1) "" else "s"} you saved or opened"
        binding.llMoods.removeAllViews()
        taste.moods.forEach { mood -> binding.llMoods.addView(moodBar(mood.conceptId, mood.label, mood.fraction)) }
        binding.chipGenres.removeAllViews()
        taste.genres.forEach { genre ->
            binding.chipGenres.addView(requireContext().noirChip(genre, null, checked = false) {}.apply { isClickable = false })
        }
        binding.chipGenres.isVisible = taste.genres.isNotEmpty()
    }

    // One mood row: icon, label, share and a thin progress bar
    private fun moodBar(conceptId: String, label: String, fraction: Float): View {
        val ctx = requireContext()
        val dp = resources.displayMetrics.density
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, (6 * dp).toInt(), 0, (6 * dp).toInt())
        }
        val name = TextView(ctx).apply {
            text = label.replaceFirstChar { it.uppercase() }
            setTextAppearance(R.style.TextAppearance_NeonNoir_BodyMedium)
            setTextColor(ContextCompat.getColor(ctx, R.color.on_surface))
            val icon = ContextCompat.getDrawable(ctx, MoodIcons.forMood(conceptId))?.mutate()?.apply {
                setTint(ContextCompat.getColor(ctx, R.color.primary))
                setBounds(0, 0, (16 * dp).toInt(), (16 * dp).toInt())
            }
            setCompoundDrawablesRelative(icon, null, null, null)
            compoundDrawablePadding = (8 * dp).toInt()
        }
        val share = TextView(ctx).apply {
            text = "${(fraction * 100).toInt()}%"
            setTextAppearance(R.style.TextAppearance_NeonNoir_LabelSmall)
            setTextColor(ContextCompat.getColor(ctx, R.color.on_surface_variant))
        }
        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(name, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(share)
        }
        val bar = ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = (fraction * 100).toInt().coerceAtLeast(4)
            progressTintList = ContextCompat.getColorStateList(ctx, R.color.primary)
            progressBackgroundTintList = ContextCompat.getColorStateList(ctx, R.color.surface_container_highest)
        }
        row.addView(header)
        row.addView(bar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (4 * dp).toInt()).apply {
            topMargin = (6 * dp).toInt()
        })
        return row
    }

    // Formats watchlist runtime as "12h" or "45m"
    private fun hours(minutes: Int): String = when {
        minutes <= 0 -> "—"
        minutes < 60 -> "${minutes}m"
        else -> "${(minutes + 30) / 60}h"
    }

    // Shows the About & credits sheet
    private fun showAbout() {
        val dialog = BottomSheetDialog(requireContext())
        val sheet = SheetAboutBinding.inflate(layoutInflater)
        sheet.tvVersion.text = "Version ${BuildConfig.VERSION_NAME}"
        dialog.setContentView(sheet.root)
        (sheet.root.parent as? View)?.setBackgroundColor(Color.TRANSPARENT)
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
        AlertDialog.Builder(requireContext())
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
}
