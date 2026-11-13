package com.neonnoir.presentation.discover

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import androidx.recyclerview.widget.LinearLayoutManager
import com.neonnoir.R
import com.neonnoir.databinding.FragmentDiscoverBinding
import com.neonnoir.domain.discovery.DiscoveryDemo
import com.neonnoir.domain.discovery.DiscoveryResult
import com.neonnoir.domain.discovery.ExclusionReason
import com.neonnoir.domain.discovery.ExplanationBuilder
import com.neonnoir.domain.discovery.RuntimeFormat
import com.neonnoir.presentation.common.adapters.DiscoveryResultAdapter
import com.neonnoir.util.hide
import com.neonnoir.util.show
import com.neonnoir.util.startShimmer
import com.neonnoir.util.stopShimmer
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class DiscoverFragment : Fragment(R.layout.fragment_discover) {

    private var _binding: FragmentDiscoverBinding? = null
    private val binding get() = _binding!!

    private val viewModel: DiscoverViewModel by viewModels()
    private val args: DiscoverFragmentArgs by navArgs()
    private lateinit var resultsAdapter: DiscoveryResultAdapter

    // Inflates ViewBinding and returns the root view
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentDiscoverBinding.inflate(inflater, container, false)
        return binding.root
    }

    // Sets up the prompt, example requests, result list and state observer
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRecyclerView()
        setupPrompt()
        buildExamples()
        observeViewModel()
        if (savedInstanceState == null && args.query.isNotBlank()) binding.etPrompt.setText(args.query)
    }

    // Configures the ranked result list
    private fun setupRecyclerView() {
        resultsAdapter = DiscoveryResultAdapter { imdbId -> openDetail(imdbId) }
        binding.rvResults.layoutManager = LinearLayoutManager(requireContext())
        binding.rvResults.adapter = resultsAdapter
    }

    // Wires the back button, submit button, keyboard action and retry
    private fun setupPrompt() {
        binding.btnBack.setOnClickListener { findNavController().popBackStack() }
        binding.btnSubmit.setOnClickListener { submit() }
        binding.etPrompt.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                submit()
                true
            } else false
        }
        binding.btnRetry.setOnClickListener { viewModel.retry() }
    }

    // Adds the three demo requests as tappable chips
    private fun buildExamples() {
        binding.llExamples.removeAllViews()
        val inflater = LayoutInflater.from(requireContext())
        DiscoveryDemo.QUERIES.forEach { query ->
            val chip = inflater.inflate(R.layout.item_recent_chip, binding.llExamples, false) as TextView
            chip.text = query
            chip.maxLines = 2
            chip.textDirection = View.TEXT_DIRECTION_FIRST_STRONG
            (chip.layoutParams as LinearLayout.LayoutParams).bottomMargin =
                resources.getDimensionPixelSize(R.dimen.spacing_2)
            chip.setOnClickListener {
                binding.etPrompt.setText(query)
                submit()
            }
            binding.llExamples.addView(chip)
        }
    }

    // Sends the typed request to the ViewModel and hides the keyboard
    private fun submit() {
        viewModel.submit(binding.etPrompt.text?.toString().orEmpty(), force = true)
        hideKeyboard()
    }

    // Renders idle, loading, results, empty and error states
    private fun observeViewModel() {
        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            showOnly(state)
            when (state) {
                is DiscoverUiState.Results -> showResults(state.result)
                is DiscoverUiState.Empty -> showEmpty(state.result)
                is DiscoverUiState.Error -> binding.tvError.text = state.message
                else -> Unit
            }
        }
    }

    // Shows the panel for the current state and hides the others
    private fun showOnly(state: DiscoverUiState) {
        val loading = state is DiscoverUiState.Loading
        if (loading) { binding.pbLoading.show(); binding.pbLoading.startShimmer() }
        else { binding.pbLoading.stopShimmer(); binding.pbLoading.hide() }
        binding.layoutIdle.visibility = if (state is DiscoverUiState.Idle) View.VISIBLE else View.GONE
        binding.layoutResults.visibility = if (state is DiscoverUiState.Results) View.VISIBLE else View.GONE
        binding.layoutEmpty.visibility = if (state is DiscoverUiState.Empty) View.VISIBLE else View.GONE
        binding.layoutError.visibility = if (state is DiscoverUiState.Error) View.VISIBLE else View.GONE
        if (state !is DiscoverUiState.Results && state !is DiscoverUiState.Empty) binding.layoutExcluded.hide()
    }

    // Fills the summary line, result cards and the left-out note
    private fun showResults(result: DiscoveryResult) {
        val parts = mutableListOf("${result.results.size} of ${result.catalogSize} curated titles")
        result.query.runtime?.let { parts += ExplanationBuilder.limitText(it, false) }
        result.query.year?.let { parts += ExplanationBuilder.yearText(it, false) }
        parts += if (result.query.conceptIds.isEmpty()) "sorted by IMDb rating" else "ranked by mood"
        binding.tvSummary.text = parts.joinToString(" · ")
        resultsAdapter.submitList(result.results)
        showExcluded(result)
        binding.scrollContent.scrollTo(0, 0)
    }

    // Explains why nothing came back, separating "no mood match" from "all matches filtered out"
    private fun showEmpty(result: DiscoveryResult) {
        resultsAdapter.submitList(emptyList())
        val query = result.query
        binding.tvEmptyBody.text = when {
            result.excluded.isNotEmpty() ->
                "Movies match that mood, but none pass your limits. They are listed below."
            query.conceptIds.isEmpty() && !query.hasConstraints ->
                "Couldn’t read a mood in that request. Try words like wintry, mystery, neo-noir or melancholic, in Arabic or English."
            else ->
                "Nothing in the ${result.catalogSize} curated titles fits that mood within your limits."
        }
        showExcluded(result)
    }

    // Lists strong matches that hard filters removed, with the metadata that removed them
    private fun showExcluded(result: DiscoveryResult) {
        if (result.excluded.isEmpty()) {
            binding.layoutExcluded.hide()
            return
        }
        binding.tvExcluded.text = result.excluded.joinToString("\n") { ex ->
            val movie = ex.movie
            val why = when (ex.reason) {
                ExclusionReason.RUNTIME_OVER_LIMIT ->
                    "${RuntimeFormat.short(movie.runtimeMinutes ?: 0)}, outside ${ExplanationBuilder.limitText(result.query.runtime!!, false)}"
                ExclusionReason.RUNTIME_UNKNOWN -> "runtime unknown"
                ExclusionReason.YEAR_OUT_OF_RANGE ->
                    "${movie.releaseYear}, outside ${ExplanationBuilder.yearText(result.query.year!!, false)}"
                ExclusionReason.YEAR_UNKNOWN -> "release year unknown"
            }
            "${movie.title} · $why"
        }
        binding.layoutExcluded.show()
    }

    // Opens the existing movie detail screen for a result
    private fun openDetail(imdbId: String) {
        findNavController().navigate(DiscoverFragmentDirections.actionDiscoverToDetail(imdbId))
    }

    // Hides the soft keyboard
    private fun hideKeyboard() {
        val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(binding.etPrompt.windowToken, 0)
        binding.etPrompt.clearFocus()
    }

    // Cleans up ViewBinding reference to prevent memory leaks
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
