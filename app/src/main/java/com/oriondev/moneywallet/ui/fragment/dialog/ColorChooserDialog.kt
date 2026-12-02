/*
 * Copyright (c) 2018.
 *
 * This file is part of MoneyWallet.
 *
 * MoneyWallet is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * MoneyWallet is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with MoneyWallet.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.oriondev.moneywallet.ui.fragment.dialog

import android.app.Dialog
import android.content.Context
import android.content.DialogInterface
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.GridView

import androidx.annotation.ColorInt
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.ui.view.ColorSwatchView
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog

import java.util.Locale

/**
 * The app's color chooser, replacing the one material-dialogs provided. The palette is the same
 * one, in ColorPalette; the two levels and the drill in are the same behavior. What it drops is
 * the alpha channel, the RGB sliders and the Custom/Presets toggle, and in their place the hex
 * field is on both levels and is the only way to reach a color the palette does not carry.
 */
class ColorChooserDialog : DialogFragment() {

    companion object {

        private const val ARG_TITLE = "ColorChooserDialog::Arguments::Title"
        private const val ARG_ACCENT_PALETTE = "ColorChooserDialog::Arguments::AccentPalette"
        private const val ARG_PRESELECT_COLOR = "ColorChooserDialog::Arguments::PreselectColor"

        private const val SS_IN_SHADE_LEVEL = "ColorChooserDialog::SavedState::InShadeLevel"
        private const val SS_HUE_INDEX = "ColorChooserDialog::SavedState::HueIndex"
        private const val SS_SHADE_INDEX = "ColorChooserDialog::SavedState::ShadeIndex"
        private const val SS_SELECTED_COLOR = "ColorChooserDialog::SavedState::SelectedColor"
        private const val SS_PREVIEWING = "ColorChooserDialog::SavedState::Previewing"

        private const val HEX_DIGITS = 6

        @JvmStatic
        fun newInstance(@StringRes title: Int, accentPalette: Boolean, @ColorInt preselectColor: Int): ColorChooserDialog {
            val dialog = ColorChooserDialog()
            val arguments = Bundle()
            arguments.putInt(ARG_TITLE, title)
            arguments.putBoolean(ARG_ACCENT_PALETTE, accentPalette)
            arguments.putInt(ARG_PRESELECT_COLOR, preselectColor)
            dialog.arguments = arguments
            return dialog
        }
    }

    private var mCallback: Callback? = null

    private var mHues: IntArray? = null
    private var mShades: Array<IntArray>? = null

    private var mInShadeLevel: Boolean = false
    private var mPreviewing: Boolean = false
    private var mWritingHex: Boolean = false
    private var mHueIndex: Int = 0
    private var mShadeIndex: Int = 0
    private var mSelectedColor: Int = 0

    private var mGridView: GridView? = null
    private var mHexEditText: EditText? = null
    private var mPreviewView: ColorSwatchView? = null

    override fun onAttach(context: Context) {
        super.onAttach(context)
        val parent: Fragment? = parentFragment
        if (parent !is Callback) {
            throw IllegalStateException("ColorChooserDialog must be shown from a parent fragment implementing Callback")
        }
        mCallback = parent
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val arguments: Bundle? = arguments
        val accentPalette = arguments != null && arguments.getBoolean(ARG_ACCENT_PALETTE)
        mHues = if (accentPalette) ColorPalette.ACCENT_COLORS else ColorPalette.PRIMARY_COLORS
        mShades = if (accentPalette) ColorPalette.ACCENT_COLORS_SUB else ColorPalette.PRIMARY_COLORS_SUB
        if (savedInstanceState != null) {
            mInShadeLevel = savedInstanceState.getBoolean(SS_IN_SHADE_LEVEL)
            mHueIndex = savedInstanceState.getInt(SS_HUE_INDEX)
            mShadeIndex = savedInstanceState.getInt(SS_SHADE_INDEX)
            mSelectedColor = savedInstanceState.getInt(SS_SELECTED_COLOR)
            mPreviewing = savedInstanceState.getBoolean(SS_PREVIEWING)
        } else {
            mSelectedColor = 0xFF000000.toInt() or (if (arguments != null) arguments.getInt(ARG_PRESELECT_COLOR) else Color.BLACK)
            findPreselect(mSelectedColor)
        }
        val dialog: AlertDialog = ThemedDialog.buildMaterialDialog(requireActivity())
                .setTitle(if (arguments != null) arguments.getInt(ARG_TITLE) else R.string.dialog_color_picker_title)
                .setPositiveButton(android.R.string.ok, object : DialogInterface.OnClickListener {

                    override fun onClick(unused: DialogInterface?, which: Int) {
                        mCallback!!.onColorSelection(this@ColorChooserDialog, mSelectedColor)
                        dismiss()
                    }

                })
                .setNegativeButton(android.R.string.cancel, null)
                .create()
        // The dialog's own context carries the light or dark dialog theme the factory picked, so
        // the layout's theme attributes have to resolve against it and not against the activity.
        // This is the same clone DialogFragment makes for a dialog it inflates a content view for,
        // and it has to be made by hand here because getLayoutInflater() hands back the plain
        // activity inflater while onCreateDialog is still running.
        val view: View = layoutInflater.cloneInContext(dialog.context)
                .inflate(R.layout.dialog_color_chooser, null)
        mGridView = view.findViewById(R.id.color_chooser_grid_view)
        mHexEditText = view.findViewById(R.id.color_chooser_hex_edit_text)
        mPreviewView = view.findViewById(R.id.color_chooser_preview_view)
        mGridView!!.adapter = SwatchAdapter()
        mHexEditText!!.filters = arrayOf<InputFilter>(InputFilter.LengthFilter(HEX_DIGITS))
        ThemedDialog.tintInput(mHexEditText!!)
        mHexEditText!!.addTextChangedListener(object : TextWatcher {

            override fun beforeTextChanged(text: CharSequence?, start: Int, count: Int, after: Int) {}

            override fun onTextChanged(text: CharSequence?, start: Int, before: Int, count: Int) {
                onHexTyped(text!!.toString())
            }

            override fun afterTextChanged(text: Editable?) {}

        })
        writeHex(mSelectedColor)
        mPreviewView!!.setColor(mSelectedColor)
        dialog.setView(view)
        return dialog
    }

    override fun onStart() {
        super.onStart()
        val dialog: AlertDialog? = dialog as AlertDialog?
        if (dialog == null) {
            return
        }
        // Negative is Back on the shade level, and back has to leave the dialog up, so the click
        // that comes with the button is replaced. The button only exists once the dialog has been
        // shown. Tapping outside and the back button still cancel.
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(object : View.OnClickListener {

            override fun onClick(v: View) {
                if (mInShadeLevel) {
                    mInShadeLevel = false
                    findPreselect(mSelectedColor)
                    invalidate()
                } else {
                    dialog.cancel()
                }
            }

        })
        invalidateNegativeButton()
        if (mPreviewing) {
            // The screens behind are new ones that know nothing about a preview the old ones
            // were showing, and the field cannot put it back on its own, because its watcher is what
            // restores it, and it ignores a value that is not six digits of a real color.
            previewSelection()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(SS_IN_SHADE_LEVEL, mInShadeLevel)
        outState.putInt(SS_HUE_INDEX, mHueIndex)
        outState.putInt(SS_SHADE_INDEX, mShadeIndex)
        outState.putInt(SS_SELECTED_COLOR, mSelectedColor)
        outState.putBoolean(SS_PREVIEWING, mPreviewing)
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        if (mCallback != null) {
            mCallback!!.onColorChooserDismissed(this)
        }
    }

    /**
     * Points the two indices at the preselect if the palette carries it, as a hue or as one of a
     * hue's shades, and clears them if it does not. Either way the dialog opens on the hue level,
     * which is what the material-dialogs one did; the shade index only decides where drilling in
     * lands.
     */
    private fun findPreselect(@ColorInt color: Int) {
        for (hue in 0 until mHues!!.size) {
            if (mHues!![hue] == color) {
                mHueIndex = hue
                mShadeIndex = findShade(hue, color)
                return
            }
            val shade = findShade(hue, color)
            if (shade >= 0) {
                mHueIndex = hue
                mShadeIndex = shade
                return
            }
        }
        mHueIndex = -1
        mShadeIndex = -1
    }

    private fun findShade(hue: Int, @ColorInt color: Int): Int {
        for (shade in 0 until mShades!![hue].size) {
            if (mShades!![hue][shade] == color) {
                return shade
            }
        }
        return -1
    }

    private fun onHexTyped(text: String) {
        if (mWritingHex || text.length != HEX_DIGITS) {
            return
        }
        try {
            mSelectedColor = Color.parseColor("#" + text)
        } catch (e: IllegalArgumentException) {
            return
        }
        previewSelection()
        if (mInShadeLevel) {
            mShadeIndex = if (mHueIndex >= 0) findShade(mHueIndex, mSelectedColor) else -1
        } else {
            findPreselect(mSelectedColor)
        }
        (mGridView!!.adapter as BaseAdapter).notifyDataSetChanged()
    }

    /**
     * The field's own watcher is what makes a typed color take effect, and it cannot tell a
     * keystroke from this, so a write of a color the dialog already knows about is held off it.
     */
    private fun writeHex(@ColorInt color: Int) {
        mWritingHex = true
        mHexEditText!!.setText(String.format(Locale.US, "%06X", 0xFFFFFF and color))
        mWritingHex = false
    }

    private fun onSwatchClicked(position: Int) {
        if (mInShadeLevel) {
            mShadeIndex = position
            mSelectedColor = mShades!![mHueIndex][position]
        } else {
            // The ring on the hue level marks the family of the selected color, which may be one of
            // that family's shades, so tapping the ringed hue drills in and keeps the color.
            if (mHueIndex != position) {
                mSelectedColor = mHues!![position]
                mShadeIndex = findShade(position, mSelectedColor)
            }
            mHueIndex = position
            mInShadeLevel = true
        }
        writeHex(mSelectedColor)
        previewSelection()
        invalidate()
    }

    /**
     * The dim goes while a preview is up, because the surface being previewed is behind this
     * dialog and the dim is over it, and it comes back when the engine turns a preview down.
     * Walking back to the color that is stored is one of those, and it has to look like the
     * chooser did when it opened on that same color.
     */
    private fun previewSelection() {
        mPreviewView!!.setColor(mSelectedColor)
        mPreviewing = mCallback!!.onColorPreview(this, mSelectedColor)
        val dialog: Dialog? = dialog
        val window: Window? = if (dialog != null) dialog.window else null
        if (window == null) {
            return
        }
        if (mPreviewing) {
            window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        } else {
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        }
    }

    private fun invalidate() {
        (mGridView!!.adapter as BaseAdapter).notifyDataSetChanged()
        invalidateNegativeButton()
    }

    private fun invalidateNegativeButton() {
        val dialog: AlertDialog? = dialog as AlertDialog?
        if (dialog != null) {
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setText(if (mInShadeLevel) R.string.action_back else android.R.string.cancel)
        }
    }

    interface Callback {

        fun onColorSelection(dialog: ColorChooserDialog?, @ColorInt color: Int)

        fun onColorChooserDismissed(dialog: ColorChooserDialog?)

        /**
         * The color under the cursor, before OK and possibly never chosen. Returning true says
         * something outside this dialog is now showing it, which is what the dim behind the dialog
         * is dropped for.
         */
        fun onColorPreview(dialog: ColorChooserDialog?, @ColorInt color: Int): Boolean {
            return false
        }
    }

    private inner class SwatchAdapter : BaseAdapter() {

        override fun getCount(): Int {
            return if (mInShadeLevel) mShades!![mHueIndex].size else mHues!!.size
        }

        override fun getItem(position: Int): Any {
            return colorAt(position)
        }

        override fun getItemId(position: Int): Long {
            return position.toLong()
        }

        @ColorInt
        private fun colorAt(position: Int): Int {
            return if (mInShadeLevel) mShades!![mHueIndex][position] else mHues!![position]
        }

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            var convertView: View? = convertView
            if (convertView == null) {
                val size = resources.getDimensionPixelSize(R.dimen.color_chooser_swatch_size)
                convertView = ColorSwatchView(parent!!.context)
                convertView.layoutParams = AbsListView.LayoutParams(size, size)
            }
            val swatch = convertView as ColorSwatchView
            swatch.setColor(colorAt(position))
            swatch.setSwatchSelected(position == (if (mInShadeLevel) mShadeIndex else mHueIndex))
            swatch.setOnClickListener(object : View.OnClickListener {

                override fun onClick(v: View) {
                    onSwatchClicked(position)
                }

            })
            return convertView
        }
    }
}
