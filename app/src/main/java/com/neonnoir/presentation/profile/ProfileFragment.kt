package com.neonnoir.presentation.profile

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.neonnoir.MainActivity
import com.neonnoir.R
import com.neonnoir.databinding.FragmentProfileBinding
import com.neonnoir.domain.model.UserReview
import com.neonnoir.presentation.common.bindBottomNavScroll
import com.neonnoir.presentation.common.adapters.ContinueWatchingAdapter
import com.neonnoir.presentation.common.adapters.UserReviewAdapter
import com.google.firebase.auth.FirebaseAuth
import com.neonnoir.util.hide
import com.neonnoir.util.loadCurrentUserAvatar
import com.neonnoir.util.show
import dagger.hilt.android.AndroidEntryPoint
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@AndroidEntryPoint
class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ProfileViewModel by viewModels()

    private lateinit var continueWatchingAdapter: ContinueWatchingAdapter
    private lateinit var userReviewAdapter: UserReviewAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupUserInfo()
        setupRecyclerView()
        setupUserReviewsRecyclerView()
        setupSectionHeader()
        observeViewModel()
        setupClickListeners()
        binding.nestedScroll.bindBottomNavScroll(requireActivity() as MainActivity)
        binding.root.alpha = 0f
        binding.root.animate().alpha(1f).setDuration(280)
            .setInterpolator(android.view.animation.DecelerateInterpolator()).start()
    }

    // Fills in static user details from Firebase Auth
    private fun setupUserInfo() {
        binding.tvDisplayName.text = viewModel.displayName
        binding.tvEmail.text = viewModel.email

        val created = FirebaseAuth.getInstance().currentUser?.metadata?.creationTimestamp
        binding.tvMemberSince.text = created?.let {
            "Member since " + SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(it))
        } ?: ""
    }

    private fun setupSectionHeader() {
        with(binding.headerContinue) {
            tvSectionTitle.text = "Continue Watching"
            tvViewAll.text = "View All →"
            tvViewAll.show()
        }
    }

    private fun setupRecyclerView() {
        continueWatchingAdapter = ContinueWatchingAdapter { imdbId -> navigateToDetail(imdbId) }
        binding.rvContinue.apply {
            adapter = continueWatchingAdapter
            layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
            setHasFixedSize(true)
        }
    }

    private fun setupUserReviewsRecyclerView() {
        userReviewAdapter = UserReviewAdapter { review -> confirmDelete(review) }
        binding.rvUserReviews.apply {
            adapter = userReviewAdapter
            layoutManager = LinearLayoutManager(requireContext())
            isNestedScrollingEnabled = false
        }
    }

    private fun observeViewModel() {
        viewModel.historyCount.observe(viewLifecycleOwner) { count ->
            binding.tvHistoryCount.text = count.toString()
        }

        viewModel.watchlistCount.observe(viewLifecycleOwner) { count ->
            binding.tvWatchlistCount.text = count.toString()
        }

        viewModel.reviewCount.observe(viewLifecycleOwner) { count ->
            binding.tvReviewsCount.text = count.toString()
        }

        viewModel.userReviews.observe(viewLifecycleOwner) { reviews ->
            userReviewAdapter.submitList(reviews)
            if (reviews.isEmpty()) {
                binding.rvUserReviews.hide()
                binding.tvEmptyReviews.show()
            } else {
                binding.tvEmptyReviews.hide()
                binding.rvUserReviews.show()
            }
        }

        viewModel.history.observe(viewLifecycleOwner) { items ->
            if (items.isEmpty()) {
                binding.rvContinue.hide()
                binding.tvEmptyContinue.show()
            } else {
                binding.tvEmptyContinue.hide()
                binding.rvContinue.show()
                continueWatchingAdapter.submitList(items)
            }
        }

        viewModel.signedOut.observe(viewLifecycleOwner) { signedOut ->
            if (signedOut == true) switchToAuthGraph()
        }
    }

    private fun setupClickListeners() {
        binding.btnBack.setOnClickListener {
            findNavController().popBackStack()
        }

        binding.btnSettings.setOnClickListener {
            findNavController().navigate(R.id.action_profile_to_edit)
        }

        binding.btnEditProfile.setOnClickListener {
            findNavController().navigate(R.id.action_profile_to_edit)
        }

        binding.rowAccount.setOnClickListener {
            findNavController().navigate(R.id.action_profile_to_edit)
        }

        binding.rowPreferences.setOnClickListener {
            // Preferences placeholder
        }

        binding.rowHelp.setOnClickListener {
            // Help placeholder
        }

        binding.rowLogout.setOnClickListener {
            viewModel.signOut()
        }

        binding.headerContinue.tvViewAll.setOnClickListener {
            findNavController().navigate(R.id.nav_library)
        }
    }

    // Switches the NavController graph back to nav_auth after sign-out
    private fun switchToAuthGraph() {
        val navController = findNavController()
        val graph = navController.navInflater.inflate(R.navigation.nav_auth)
        navController.graph = graph
    }

    private fun confirmDelete(review: UserReview) {
        AlertDialog.Builder(requireContext())
            .setTitle("Delete Review")
            .setMessage("Remove your review for \"${review.movieTitle}\"?")
            .setPositiveButton("Delete") { _, _ -> viewModel.deleteReview(review) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun navigateToDetail(imdbId: String) {
        val action = ProfileFragmentDirections.actionProfileToDetail(imdbId)
        findNavController().navigate(action)
    }

    // Refreshes the avatar each time the fragment resumes so edits from
    // EditProfileFragment are reflected without re-creating the fragment
    override fun onResume() {
        super.onResume()
        binding.ivAvatar.loadCurrentUserAvatar()
        // Also refresh the display name in case it was updated
        binding.tvDisplayName.text = viewModel.displayName
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
