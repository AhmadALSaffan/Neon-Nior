package com.neonnoir.presentation.common

import android.graphics.Canvas
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import com.neonnoir.presentation.common.adapters.LibraryRowAdapter

// Lets the user swipe a library row left to remove it; only the card slides, revealing the crimson strip behind
fun RecyclerView.attachSwipeToRemove(onRemove: (position: Int) -> Unit) {
    val callback = object : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT) {

        // Rows are not reordered by dragging
        override fun onMove(rv: RecyclerView, vh: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder) = false

        // Removes the row once it has been swiped away
        override fun onSwiped(vh: RecyclerView.ViewHolder, direction: Int) {
            val position = vh.bindingAdapterPosition
            if (position != RecyclerView.NO_POSITION) onRemove(position)
        }

        // Moves only the card, so the "Remove" strip stays in place underneath
        override fun onChildDraw(c: Canvas, rv: RecyclerView, vh: RecyclerView.ViewHolder, dX: Float, dY: Float, state: Int, active: Boolean) {
            val holder = vh as? LibraryRowAdapter.ViewHolder ?: return super.onChildDraw(c, rv, vh, dX, dY, state, active)
            holder.swipeBackground.alpha = (kotlin.math.abs(dX) / (rv.width * 0.15f)).coerceIn(0f, 1f)
            getDefaultUIUtil().onDraw(c, rv, holder.foreground, dX, dY, state, active)
        }

        // Puts the card back when a swipe is cancelled
        override fun clearView(rv: RecyclerView, vh: RecyclerView.ViewHolder) {
            val holder = vh as? LibraryRowAdapter.ViewHolder ?: return super.clearView(rv, vh)
            holder.swipeBackground.alpha = 0f
            getDefaultUIUtil().clearView(holder.foreground)
        }

        // Requires a deliberate swipe (half the width) before removing
        override fun getSwipeThreshold(vh: RecyclerView.ViewHolder) = 0.5f
    }
    ItemTouchHelper(callback).attachToRecyclerView(this)
}
