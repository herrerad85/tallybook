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

package com.oriondev.moneywallet.ui.activity

import android.content.Intent
import android.os.Bundle
import android.text.InputFilter
import android.view.ActionMode
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.CurrencyUnit
import com.oriondev.moneywallet.ui.activity.base.SinglePanelActivity
import com.oriondev.moneywallet.ui.view.theme.ITheme
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.utils.EquationSolver
import com.oriondev.moneywallet.utils.SystemBars

/**
 * Created by andre on 23/03/2018.
 */
class CalculatorActivity : SinglePanelActivity(), View.OnClickListener, EquationSolver.Controller {

    companion object {

        const val ACTIVITY_MODE = "CalculatorActivity::Parameters::ActivityMode"
        const val CURRENCY = "CalculatorActivity::Parameters::Currency"
        const val MONEY = "CalculatorActivity::Parameters::Money"
        const val ALLOW_NEGATIVE = "CalculatorActivity::Parameters::AllowNegative"

        private const val SS_CURSOR = "CalculatorActivity::SavedState::Cursor"

        const val MODE_CALCULATOR = 0
        const val MODE_KEYPAD = 1

        private const val OP_000 = "000"
        private const val OP_0 = "0"
        private const val OP_1 = "1"
        private const val OP_2 = "2"
        private const val OP_3 = "3"
        private const val OP_4 = "4"
        private const val OP_5 = "5"
        private const val OP_6 = "6"
        private const val OP_7 = "7"
        private const val OP_8 = "8"
        private const val OP_9 = "9"
        private const val OP_POINT = "."
        private const val OP_CLEAR = "C"
        private const val OP_CANCEL = "B"
        private const val OP_ADDITION = "A"
        private const val OP_SUBTRACTION = "S"
        private const val OP_MULTIPLICATION = "M"
        private const val OP_DIVISION = "D"
        private const val OP_EXECUTE = "E"

        private val NO_TEXT_ACTION_MODE: ActionMode.Callback = object : ActionMode.Callback {

            override fun onCreateActionMode(mode: ActionMode?, menu: Menu?): Boolean {
                return false
            }

            override fun onPrepareActionMode(mode: ActionMode?, menu: Menu?): Boolean {
                return false
            }

            override fun onActionItemClicked(mode: ActionMode?, item: MenuItem?): Boolean {
                return false
            }

            override fun onDestroyActionMode(mode: ActionMode?) {
            }
        }
    }

    private var mDisplayEditText: EditText? = null
    private var mActionButton: Button? = null
    private var mSolver: EquationSolver? = null

    private var mKeypadMode: Boolean = false
    private var mAllowNegative: Boolean = false
    private var mRendering: Boolean = false

    /**
     * The keypad fills the bottom of this screen and carries the primary background, so that is what is
     * behind the navigation bar here, not the list background the base class assumes.
     */
    override fun getColorBehindNavigationBar(theme: ITheme): Int {
        return theme.colorPrimaryBackground
    }

    override fun onCreatePanelView(inflater: LayoutInflater?, parent: ViewGroup?, savedInstanceState: Bundle?) {
        val view = inflater!!.inflate(R.layout.layout_panel_calculator, parent, true)
        // The keypad fills the lower half of the window and nothing here scrolls, so the keys
        // would otherwise sit partly under the navigation bar.
        SystemBars.pad(view.findViewById(R.id.calculator_panel),
                false, resources.getBoolean(R.bool.panel_fills_window), false)
        SystemBars.pad(view.findViewById(R.id.keypad_container), false, false, true)
        mDisplayEditText = view.findViewById(R.id.display_text_view)
        // The keypad is the only writer of the field, and the filter refuses every other change.
        // The field's own state restore would go through that filter and come back empty, so the
        // render from the solver is the only source of the text and the cursor is carried here.
        mDisplayEditText!!.showSoftInputOnFocus = false
        mDisplayEditText!!.filters = arrayOf<InputFilter>(InputFilter { source, start, end, dest, dstart, dend ->
                if (mRendering) null else dest.subSequence(dstart, dend)})
        mDisplayEditText!!.isSaveEnabled = false
        // The popup's cut and paste could not reach the field, so the popup goes.
        mDisplayEditText!!.customSelectionActionModeCallback = NO_TEXT_ACTION_MODE
        mDisplayEditText!!.customInsertionActionModeCallback = NO_TEXT_ACTION_MODE
        mDisplayEditText!!.requestFocus()
        mActionButton = view.findViewById(R.id.keyboard_action_button)
        registerListener(view.findViewById(R.id.keyboard_000_button), OP_000)
        registerListener(view.findViewById(R.id.keyboard_0_button), OP_0)
        registerListener(view.findViewById(R.id.keyboard_1_button), OP_1)
        registerListener(view.findViewById(R.id.keyboard_2_button), OP_2)
        registerListener(view.findViewById(R.id.keyboard_3_button), OP_3)
        registerListener(view.findViewById(R.id.keyboard_4_button), OP_4)
        registerListener(view.findViewById(R.id.keyboard_5_button), OP_5)
        registerListener(view.findViewById(R.id.keyboard_6_button), OP_6)
        registerListener(view.findViewById(R.id.keyboard_7_button), OP_7)
        registerListener(view.findViewById(R.id.keyboard_8_button), OP_8)
        registerListener(view.findViewById(R.id.keyboard_9_button), OP_9)
        registerListener(view.findViewById(R.id.keyboard_clear_button), OP_CLEAR)
        registerListener(view.findViewById(R.id.keyboard_cancel_button), OP_CANCEL)
        registerListener(view.findViewById(R.id.keyboard_point_button), OP_POINT)
        registerListener(view.findViewById(R.id.keyboard_division_button), OP_DIVISION)
        registerListener(view.findViewById(R.id.keyboard_multiplication_button), OP_MULTIPLICATION)
        registerListener(view.findViewById(R.id.keyboard_addition_button), OP_ADDITION)
        registerListener(view.findViewById(R.id.keyboard_subtraction_button), OP_SUBTRACTION)
        registerListener(view.findViewById(R.id.keyboard_action_button), OP_EXECUTE)
        mSolver = EquationSolver(savedInstanceState, this)
        if (savedInstanceState != null) {
            setCursor(savedInstanceState.getInt(SS_CURSOR, mDisplayEditText!!.length()))
        }
    }

    override fun onViewCreated(savedInstanceState: Bundle?) {
        val intent = intent
        mKeypadMode = intent.getIntExtra(ACTIVITY_MODE, MODE_CALCULATOR) == MODE_KEYPAD
        mAllowNegative = intent.getBooleanExtra(ALLOW_NEGATIVE, false)
        if (savedInstanceState == null) {
            val currency: CurrencyUnit? = intent.getParcelableExtra(CURRENCY)
            val money = intent.getLongExtra(MONEY, 0L)
            mSolver!!.setValue(currency, money)
        }
        updateActionButton()
    }

    private fun registerListener(button: View?, operation: String) {
        button!!.tag = operation
        button.setOnClickListener(this)
    }

    override fun getActivityTitleRes(): Int {
        return R.string.title_activity_calculator
    }

    override fun isFloatingActionButtonEnabled(): Boolean {
        return false
    }

    override fun onClick(button: View) {
        val operation = button.tag as String
        when (operation) {
            OP_CLEAR -> mSolver!!.clear()
            OP_CANCEL -> setCursor(mSolver!!.backspace(mDisplayEditText!!.selectionStart))
            OP_EXECUTE -> execute()
            OP_ADDITION -> mSolver!!.appendOperation(EquationSolver.Operation.ADDITION)
            OP_SUBTRACTION -> mSolver!!.appendOperation(EquationSolver.Operation.SUBTRACTION)
            OP_MULTIPLICATION -> mSolver!!.appendOperation(EquationSolver.Operation.MULTIPLICATION)
            OP_DIVISION -> mSolver!!.appendOperation(EquationSolver.Operation.DIVISION)
            OP_POINT -> setCursor(mSolver!!.insertPoint(mDisplayEditText!!.selectionStart))
            else -> setCursor(mSolver!!.insertNumber(operation, mDisplayEditText!!.selectionStart))
        }
    }

    /**
     * The three editing keys render from inside the solver call, and that render puts the cursor
     * at the end of the display, so this is what moves it back to where the edit landed.
     */
    private fun setCursor(cursor: Int) {
        mDisplayEditText!!.setSelection(Math.min(Math.max(cursor, 0), mDisplayEditText!!.length()))
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        mSolver!!.onSaveInstanceState(outState)
        outState.putInt(SS_CURSOR, mDisplayEditText!!.selectionStart)
    }

    private fun execute() {
        if (mSolver!!.isPendingOperation()) {
            if (!mSolver!!.execute(true)) {
                // TODO: show error!
            }
        } else if (mKeypadMode) {
            val money = mSolver!!.getResult()
            // The screen that opened the keypad says whether a negative belongs in the field it is
            // filling. Where it does not, an amount below zero is not handed back, and is left on
            // the display so it can be corrected.
            if (money < 0 && !mAllowNegative) {
                ThemedDialog.buildMaterialDialog(this)
                        .setTitle(R.string.title_error)
                        .setMessage(R.string.message_error_negative_amount)
                        .setPositiveButton(android.R.string.ok, null)
                        .show()
                return
            }
            val intent = Intent()
            intent.putExtra(MONEY, money)
            setResult(RESULT_OK, intent)
            finish()
        }
    }

    override fun onUpdateDisplay(text: String) {
        mRendering = true
        mDisplayEditText!!.setText(text)
        mRendering = false
        mDisplayEditText!!.setSelection(text.length)
        updateActionButton()
    }

    /**
     * The action key doubles as the equals key of the calculator and as the submit key of the
     * amount keypad. Showing "=" for the common case of just typing an amount is unclear, so in
     * keypad mode with no pending equation we show a confirm affordance instead, while still
     * keeping "=" whenever there is a pending operation to compute.
     */
    private fun updateActionButton() {
        if (mActionButton == null || mSolver == null) {
            return
        }
        val confirm = mKeypadMode && !mSolver!!.isPendingOperation()
        if (confirm) {
            mActionButton!!.setText(R.string.keyboard_confirm)
            mActionButton!!.contentDescription = getString(R.string.description_calculator_confirm)
        } else {
            mActionButton!!.setText(R.string.keyboard_equal)
            mActionButton!!.contentDescription = getString(R.string.description_calculator_equals)
        }
    }
}
