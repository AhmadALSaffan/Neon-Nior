package com.neonnoir.presentation.common

import android.graphics.Color
import android.view.View
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.snackbar.Snackbar
import com.neonnoir.R
import com.neonnoir.databinding.SheetQuickActionsBinding
import com.neonnoir.domain.usecase.WatchlistChange
import com.neonnoir.util.loadPoster
import kotlinx.coroutines.launch

data class QuickActionTarget(val imdbId: String, val title: String, val poster: String, val meta: String)

// Shows the long-press sheet: save or remove from the watchlist, or open the details
fun Fragment.showQuickActions(
    target: QuickActionTarget,
    isSaved: suspend () -> Boolean,
    onToggle: () -> Unit,
    onOpen: () -> Unit
) {
    val dialog = BottomSheetDialog(requireContext())
    val sheet = SheetQuickActionsBinding.inflate(layoutInflater)
    sheet.ivPoster.loadPoster(target.poster)
    sheet.tvTitle.text = target.title
    sheet.tvMeta.text = target.meta
    viewLifecycleOwner.lifecycleScope.launch {
        val saved = isSaved()
        sheet.tvWatchlist.text = if (saved) "Remove from watchlist" else "Add to watchlist"
        sheet.ivWatchlist.setImageResource(if (saved) R.drawable.ic_bookmark else R.drawable.ic_bookmark_outline)
    }
    sheet.actionWatchlist.setOnClickListener {
        onToggle()
        dialog.dismiss()
    }
    sheet.actionOpen.setOnClickListener {
        dialog.dismiss()
        onOpen()
    }
    dialog.setContentView(sheet.root)
    (sheet.root.parent as? View)?.setBackgroundColor(Color.TRANSPARENT)
    dialog.show()
}

// Builds a snackbar that sits above the floating nav island instead of behind it
fun Fragment.noirSnackbar(root: View, text: String): Snackbar {
    val bar = Snackbar.make(root, text, Snackbar.LENGTH_LONG)
    requireActivity().findViewById<View>(R.id.bottom_nav)?.takeIf { it.isShown }?.let { bar.anchorView = it }
    return bar
}

// Announces a watchlist change with an Undo action
fun Fragment.showWatchlistChange(root: View, change: WatchlistChange, onUndo: () -> Unit) {
    val text = if (change.added) "Added ${change.title} to your watchlist" else "Removed ${change.title} from your watchlist"
    noirSnackbar(root, text)
        .setAction("Undo") { onUndo() }
        .setActionTextColor(ContextCompat.getColor(requireContext(), R.color.primary))
        .show()
}
