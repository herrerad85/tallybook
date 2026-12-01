package com.oriondev.moneywallet.ui.adapter.recycler

import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.StateListDrawable
import android.view.ContextThemeWrapper
import android.widget.FrameLayout

import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.wrapper.TransactionHeaderCursor
import com.oriondev.moneywallet.ui.view.theme.ThemeEngine

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

import java.util.Date

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue

@RunWith(RobolectricTestRunner::class)
class TransactionBackgroundTest {

    private fun transactionHolder(): RecyclerView.ViewHolder {
        val adapter = TransactionCursorAdapter(RecordsNothing(), true)
        val parent = FrameLayout(ContextThemeWrapper(
                ApplicationProvider.getApplicationContext(), R.style.MoneyWalletAppTheme))
        return adapter.onCreateViewHolder(parent, TransactionHeaderCursor.TYPE_ITEM)
    }

    @Test
    fun theBackgroundOfARowLaysTheSelectionUnderTheRipple() {
        val background = transactionHolder().itemView.background
        assertSame(LayerDrawable::class.java, background.javaClass)
        val layers = background as LayerDrawable
        assertEquals(2, layers.numberOfLayers)
        assertTrue(layers.getDrawable(0) is StateListDrawable)
        assertTrue(layers.getDrawable(1) is RippleDrawable)
    }

    @Test
    fun theRippleOfARowRedrawsThroughTheLayers() {
        val holder = transactionHolder()
        val layers = holder.itemView.background as LayerDrawable
        val ripple = layers.getDrawable(1)
        assertNotNull(ripple.callback)
        assertSame(layers, ripple.callback)
        assertSame(holder.itemView, layers.callback)
    }

    @Test
    fun anActivatedRowShowsTheRippleColorUnderTheRipple() {
        val holder = transactionHolder()
        val selected = (holder.itemView.background as LayerDrawable).getDrawable(0)
        holder.itemView.isActivated = true
        val current = selected.current
        assertTrue(current is ColorDrawable)
        assertEquals(ThemeEngine.getTheme().colorRipple, (current as ColorDrawable).color)
        holder.itemView.isActivated = false
        assertNull(selected.current)
    }

    private class RecordsNothing : TransactionCursorAdapter.ActionListener {

        override fun onHeaderClick(startDate: Date, endDate: Date) {
        }

        override fun onTransactionClick(id: Long) {
        }

        override fun onSelectionChanged(count: Int) {
        }
    }
}
