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

package com.oriondev.moneywallet.ui.fragment.multipanel;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.view.Menu;
import android.view.MenuItem;
import androidx.annotation.MenuRes;
import androidx.annotation.NonNull;
import androidx.appcompat.widget.Toolbar;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.localbroadcastmanager.content.LocalBroadcastManager;
import androidx.viewpager.widget.PagerAdapter;

import com.oriondev.moneywallet.R;
import com.oriondev.moneywallet.broadcast.LocalAction;
import com.oriondev.moneywallet.broadcast.Message;
import com.oriondev.moneywallet.storage.preference.PreferenceManager;
import com.oriondev.moneywallet.ui.activity.NewEditBudgetActivity;
import com.oriondev.moneywallet.ui.activity.NewEditItemActivity;
import com.oriondev.moneywallet.ui.adapter.pager.BudgetViewPagerAdapter;
import com.oriondev.moneywallet.ui.fragment.base.MultiPanelViewPagerItemFragment;
import com.oriondev.moneywallet.ui.fragment.base.SecondaryPanelFragment;
import com.oriondev.moneywallet.ui.fragment.primary.BudgetListFragment;
import com.oriondev.moneywallet.ui.fragment.secondary.BudgetItemFragment;
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog;

/**
 * Created by andrea on 02/03/18.
 */
public class BudgetMultiPanelViewPagerFragment extends MultiPanelViewPagerItemFragment {

    private static final String SECONDARY_FRAGMENT_TAG = "BudgetMultiPanelViewPagerFragment::Tag::SecondaryPanelFragment";

    private Menu mMenu;

    @NonNull
    @Override
    protected PagerAdapter onCreatePagerAdapter(FragmentManager fragmentManager) {
        return new BudgetViewPagerAdapter(fragmentManager, getActivity());
    }

    @Override
    protected int getTitleRes() {
        return R.string.menu_budget;
    }

    @Override
    protected boolean showsCurrentWallet() {
        return true;
    }

    @MenuRes
    @Override
    protected int onInflateMenu() {
        return R.menu.menu_budget_multipanel_fragment;
    }

    @Override
    protected void setupPrimaryToolbar(Toolbar toolbar) {
        super.setupPrimaryToolbar(toolbar);
        mMenu = toolbar.getMenu();
        mMenu.findItem(R.id.action_show_previous_periods).setChecked(PreferenceManager.isBudgetPreviousPeriodsEnabled());
    }

    @Override
    public void onPageSelected(int position) {
        mMenu.findItem(R.id.action_sort_items).setVisible(position == 0);
        mMenu.findItem(R.id.action_show_previous_periods).setVisible(position == 0);
    }

    @Override
    public boolean onMenuItemClick(MenuItem item) {
        if (item.getItemId() == R.id.action_sort_items) {
            showSorts();
        } else if (item.getItemId() == R.id.action_show_previous_periods) {
            boolean enabled = !item.isChecked();
            item.setChecked(enabled);
            PreferenceManager.setBudgetPreviousPeriodsEnabled(enabled);
            reloadBudgetLists();
        }
        return false;
    }

    private void showSorts() {
        String[] names = new String[] {
                getString(R.string.budget_sort_most_used),
                getString(R.string.budget_sort_end_date)
        };
        ThemedDialog.buildMaterialDialog(requireContext())
                .setTitle(R.string.dialog_budget_sort_title)
                .setSingleChoiceItems(names, PreferenceManager.isBudgetSortEndDateEnabled() ? 1 : 0, (dialog, which) -> {
                    dialog.dismiss();
                    PreferenceManager.setBudgetSortEndDateEnabled(which == 1);
                    reloadBudgetLists();
                })
                .show();
    }

    private void reloadBudgetLists() {
        for (Fragment fragment : getChildFragmentManager().getFragments()) {
            if (fragment instanceof BudgetListFragment) {
                ((BudgetListFragment) fragment).reloadList();
            }
        }
    }

    @Override
    protected void onFloatingActionButtonClick() {
        Intent intent = new Intent(getActivity(), NewEditBudgetActivity.class);
        intent.putExtra(NewEditItemActivity.MODE, NewEditItemActivity.Mode.NEW_ITEM);
        startActivity(intent);
    }

    @Override
    protected SecondaryPanelFragment onCreateSecondaryPanel() {
        return new BudgetItemFragment();
    }

    @Override
    protected String getSecondaryFragmentTag() {
        return SECONDARY_FRAGMENT_TAG;
    }

    @Override
    public void onAttach(Context context) {
        super.onAttach(context);
        IntentFilter filter = new IntentFilter(LocalAction.ACTION_ITEM_CLICK);
        LocalBroadcastManager.getInstance(context).registerReceiver(mItemClickReceiver, filter);
    }

    @Override
    public void onDetach() {
        super.onDetach();
        Activity activity = getActivity();
        if (activity != null) {
            LocalBroadcastManager.getInstance(activity).unregisterReceiver(mItemClickReceiver);
        }
    }

    private BroadcastReceiver mItemClickReceiver = new BroadcastReceiver() {

        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent != null && intent.getIntExtra(Message.ITEM_TYPE, 0) == Message.TYPE_BUDGET) {
                showItemId(intent.getLongExtra(Message.ITEM_ID, 0L));
                showSecondaryPanel();
            }
        }

    };
}