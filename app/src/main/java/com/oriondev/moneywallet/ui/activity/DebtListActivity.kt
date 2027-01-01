/*
 * Copyright (c) 2026.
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

import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.ui.activity.base.MultiPanelActivity
import com.oriondev.moneywallet.ui.fragment.base.MultiPanelFragment
import com.oriondev.moneywallet.ui.fragment.multipanel.DebtMultiPanelViewPagerFragment

class DebtListActivity : MultiPanelActivity() {

    companion object {

        private const val MULTI_PANEL_FRAGMENT_TAG = "DebtListActivity::Tag::MultiPanelFragment"

        const val PERSON_ID = "DebtListActivity::Arguments::PersonId"
        const val DEBT_TYPE = "DebtListActivity::Arguments::DebtType"
    }

    override fun onCreateMultiPanelFragment(): MultiPanelFragment {
        return DebtMultiPanelViewPagerFragment.newInstance(
                intent.getLongExtra(PERSON_ID, 0L),
                intent.getSerializableExtra(DEBT_TYPE) as Contract.DebtType?
        )
    }

    override fun getMultiPanelFragmentTag(): String {
        return MULTI_PANEL_FRAGMENT_TAG
    }
}
