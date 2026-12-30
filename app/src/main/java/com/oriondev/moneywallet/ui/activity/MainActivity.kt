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

import android.content.BroadcastReceiver
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.database.Cursor
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Bundle
import android.text.TextUtils
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.fragment.app.Fragment
import androidx.loader.app.LoaderManager
import androidx.loader.content.CursorLoader
import androidx.loader.content.Loader
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.recyclerview.widget.RecyclerView
import androidx.appcompat.widget.Toolbar
import android.view.Gravity
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.ImageView
import android.widget.Space
import android.widget.TextView

import com.google.android.material.navigation.NavigationView
import com.google.android.material.shape.MaterialShapeDrawable
import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.broadcast.LocalAction
import com.oriondev.moneywallet.model.ColorIcon
import com.oriondev.moneywallet.model.MainCurrencyTotal
import com.oriondev.moneywallet.model.Money
import com.oriondev.moneywallet.model.WalletAccount
import com.oriondev.moneywallet.service.BackupHandlerIntentService
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.storage.preference.BackendManager
import com.oriondev.moneywallet.storage.preference.PreferenceManager
import com.oriondev.moneywallet.ui.activity.base.BaseActivity
import com.oriondev.moneywallet.ui.fragment.base.NavigableFragment
import com.oriondev.moneywallet.ui.fragment.multipanel.BudgetMultiPanelViewPagerFragment
import com.oriondev.moneywallet.ui.fragment.multipanel.CategoryMultiPanelViewPagerFragment
import com.oriondev.moneywallet.ui.fragment.multipanel.DebtMultiPanelViewPagerFragment
import com.oriondev.moneywallet.ui.fragment.multipanel.EventMultiPanelViewPagerFragment
import com.oriondev.moneywallet.ui.fragment.multipanel.ModelMultiPanelViewPagerFragment
import com.oriondev.moneywallet.ui.fragment.multipanel.PersonMultiPanelFragment
import com.oriondev.moneywallet.ui.fragment.multipanel.PlaceMultiPanelFragment
import com.oriondev.moneywallet.ui.fragment.multipanel.RecurrenceMultiPanelViewPagerFragment
import com.oriondev.moneywallet.ui.fragment.multipanel.SavingMultiPanelViewPagerFragment
import com.oriondev.moneywallet.ui.fragment.multipanel.SettingMultiPanelFragment
import com.oriondev.moneywallet.ui.fragment.multipanel.TransactionMultiPanelViewPagerFragment
import com.oriondev.moneywallet.ui.fragment.singlepanel.OverviewSinglePanelFragment
import com.oriondev.moneywallet.ui.view.theme.ITheme
import com.oriondev.moneywallet.ui.view.theme.ThemeEngine
import com.oriondev.moneywallet.ui.view.theme.ThemedDialog
import com.oriondev.moneywallet.ui.view.theme.ThemedRecyclerView
import com.oriondev.moneywallet.utils.CurrencyManager
import com.oriondev.moneywallet.utils.IconLoader
import com.oriondev.moneywallet.utils.MoneyFormatter
import com.oriondev.moneywallet.utils.SystemBars

import java.util.ArrayList
import java.util.Comparator
import java.util.Locale
import java.util.TreeMap

class MainActivity : BaseActivity(), DrawerController, NavigationView.OnNavigationItemSelectedListener, LoaderManager.LoaderCallbacks<Cursor> {

    companion object {

        private const val SAVED_SELECTION = "MainActivity::current_selection"

        private const val LOADER_WALLETS = 1

        // The drawer menu holds the sections in the first three groups and the wallet list in the
        // last one; the header arrow swaps which of the two is visible.
        private const val GROUP_SECTIONS = 1
        private const val GROUP_TOOLS = 2
        private const val GROUP_SETTINGS = 3
        private const val GROUP_WALLETS = 4

        // The hidden drawer entries are stored in preferences by these values, so never renumber
        // or reuse one.
        const val ID_SECTION_TRANSACTIONS = 0
        const val ID_SECTION_CATEGORIES = 1
        const val ID_SECTION_OVERVIEW = 2
        internal const val ID_SECTION_DEBTS = 3
        const val ID_SECTION_BUDGETS = 4
        internal const val ID_SECTION_SAVINGS = 5
        internal const val ID_SECTION_EVENTS = 6
        internal const val ID_SECTION_RECURRENCES = 7
        internal const val ID_SECTION_MODELS = 8
        internal const val ID_SECTION_PLACES = 9
        internal const val ID_SECTION_PEOPLE = 10
        const val ID_SECTION_CALCULATOR = 11
        internal const val ID_SECTION_CONVERTER = 12
        internal const val ID_SECTION_RECENTLY_DELETED = 13
        const val ID_SECTION_SETTING = 15
        const val ID_SECTION_ABOUT = 17

        // The entries the user can hide, in drawer order. Transactions is left out because it is the
        // start screen and where back lands, and Settings because it is the way to show them again.
        @JvmField
        val HIDEABLE_ENTRY_IDS = intArrayOf(
                ID_SECTION_CATEGORIES, ID_SECTION_OVERVIEW, ID_SECTION_DEBTS, ID_SECTION_BUDGETS,
                ID_SECTION_SAVINGS, ID_SECTION_EVENTS, ID_SECTION_RECURRENCES, ID_SECTION_MODELS,
                ID_SECTION_PLACES, ID_SECTION_PEOPLE, ID_SECTION_CALCULATOR, ID_SECTION_CONVERTER,
                ID_SECTION_RECENTLY_DELETED, ID_SECTION_ABOUT
        )
        @JvmField
        val HIDEABLE_ENTRY_NAMES = intArrayOf(
                R.string.menu_category, R.string.menu_overview, R.string.menu_debt, R.string.menu_budget,
                R.string.menu_saving, R.string.menu_event, R.string.menu_recurrences, R.string.menu_models,
                R.string.menu_place, R.string.menu_people, R.string.menu_calculator, R.string.menu_converter,
                R.string.menu_recently_deleted, R.string.menu_about
        )

        const val ID_ACTION_NEW_WALLET = 18
        const val ID_ACTION_MANAGE_WALLET = 19
        // Every account group header takes this plus its position in the drawn order.
        const val ID_GROUP_FIRST = 20
        // Every wallet entry takes this plus the wallet's own id, so a row bound before a reload
        // still names its wallet.
        const val ID_WALLET_FIRST = 100

        // Alphabetical, ignoring case, and never merging two names that differ only by case: the
        // TreeMap would drop one of them and draw its wallets under the other's heading.
        internal val GROUP_NAME_ORDER: Comparator<String> = Comparator { first, second ->
            val result = first.compareTo(second, ignoreCase = true)
            if (result != 0) result else first.compareTo(second)
        }

        private fun checkedStates(checkedColor: Int, color: Int): ColorStateList {
            return ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()), intArrayOf(checkedColor, color))
        }

        private fun walletItemId(wallet: WalletAccount): Int {
            return ID_WALLET_FIRST + wallet.getId().toInt()
        }
    }

    private val mMoneyFormatter: MoneyFormatter = MoneyFormatter.getInstance()
    private val mWalletListFormatter: MoneyFormatter = MoneyFormatter.getInstance()
    private val mWallets: MutableList<WalletAccount> = ArrayList()

    private lateinit var mDrawerLayout: DrawerLayout
    private lateinit var mNavigationView: NavigationView
    private var mDrawerToggle: ActionBarDrawerToggle? = null
    private lateinit var mHeaderView: View

    private lateinit var mWalletIconView: ImageView
    private lateinit var mFirstWalletView: ImageView
    private lateinit var mSecondWalletView: ImageView
    private lateinit var mWalletNameView: TextView
    private lateinit var mWalletMoneyView: TextView
    private lateinit var mWalletMissingRateView: TextView
    private lateinit var mWalletListArrowView: ImageView

    private var mCurrentWallet: WalletAccount? = null
    private var mMissingRates: List<String?>? = null
    private var mWalletListShown = false

    private var mCurrentSelection = 0
    private var mCurrentFragment: Fragment? = null

    private var mCursor: Cursor? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mWalletListFormatter.setDivider("\n")
        initializeUi()
        loadUi(savedInstanceState)
        registerReceiver()
        if (savedInstanceState == null && BackendManager.hasUnseenAutoBackupFailure()) {
            showAutoBackupFailureDialog()
        }
    }

    /**
     * The failure is only marked seen when the user answers, so a dialog lost to a rotation is
     * shown again at the next launch.
     */
    private fun showAutoBackupFailureDialog() {
        ThemedDialog.buildMaterialDialog(this)
                .setTitle(R.string.title_warning)
                .setMessage(R.string.message_auto_backup_disabled_at_launch)
                .setPositiveButton(R.string.action_open, object : DialogInterface.OnClickListener {

                    override fun onClick(dialog: DialogInterface?, which: Int) {
                        BackendManager.markAutoBackupFailuresSeen()
                        val intent = Intent(this@MainActivity, BackupListActivity::class.java)
                        intent.putExtra(BackupListActivity.BACKUP_MODE, BackupListActivity.FULL)
                        startActivity(intent)
                    }

                })
                .setNegativeButton(android.R.string.cancel, object : DialogInterface.OnClickListener {

                    override fun onClick(dialog: DialogInterface?, which: Int) {
                        BackendManager.markAutoBackupFailuresSeen()
                    }

                })
                .setOnCancelListener(object : DialogInterface.OnCancelListener {

                    override fun onCancel(dialog: DialogInterface?) {
                        BackendManager.markAutoBackupFailuresSeen()
                    }

                })
                .show()
    }

    /**
     * Initialize all the ui elements of the activity.
     */
    private fun initializeUi() {
        setContentView(R.layout.activity_main)
        initializeNavigationDrawer()
    }

    /**
     * This method must be called during the initialization of the activity in order to
     * setup the account header and the navigation drawer.
     */
    private fun initializeNavigationDrawer() {
        mDrawerLayout = findViewById(R.id.drawer_layout)
        // Here and not beside the toggle in setToolbar, which every section calls, so a listener
        // added there would be added again on each one and never taken off.
        mDrawerLayout.addDrawerListener(object : DrawerLayout.SimpleDrawerListener() {

            override fun onDrawerOpened(drawerView: View) {
                onThemeSystemBarIcons(ThemeEngine.getTheme())
            }

            override fun onDrawerClosed(drawerView: View) {
                onThemeSystemBarIcons(ThemeEngine.getTheme())
            }

        })
        mNavigationView = findViewById(R.id.navigation_view)
        SystemBars.padDrawerStart(mDrawerLayout, mNavigationView)
        for (i in 0 until mNavigationView.childCount) {
            val child = mNavigationView.getChildAt(i)
            if (child is RecyclerView) {
                child.clipToPadding = true
            }
        }
        mNavigationView.setNavigationItemSelectedListener(this)
        // the section icons are tinted one by one below, so the wallet icons keep their colors
        mNavigationView.itemIconTintList = null
        val menu = mNavigationView.menu
        // A hidden entry is never added, since showWalletList makes every entry of a group
        // visible again.
        val hidden: Set<String> = PreferenceManager.getHiddenDrawerEntries()
        addEntry(menu, GROUP_SECTIONS, ID_SECTION_TRANSACTIONS, R.drawable.ic_shopping_cart_24dp, R.string.menu_transaction)
        addEntryUnlessHidden(menu, hidden, GROUP_SECTIONS, ID_SECTION_CATEGORIES, R.drawable.ic_table_large_24dp, R.string.menu_category)
        addEntryUnlessHidden(menu, hidden, GROUP_SECTIONS, ID_SECTION_OVERVIEW, R.drawable.ic_equalizer_24dp, R.string.menu_overview)
        addEntryUnlessHidden(menu, hidden, GROUP_SECTIONS, ID_SECTION_DEBTS, R.drawable.ic_debt_24dp, R.string.menu_debt)
        addEntryUnlessHidden(menu, hidden, GROUP_SECTIONS, ID_SECTION_BUDGETS, R.drawable.ic_budget_24dp, R.string.menu_budget)
        addEntryUnlessHidden(menu, hidden, GROUP_SECTIONS, ID_SECTION_SAVINGS, R.drawable.ic_saving_24dp, R.string.menu_saving)
        addEntryUnlessHidden(menu, hidden, GROUP_SECTIONS, ID_SECTION_EVENTS, R.drawable.ic_assistant_photo_24dp, R.string.menu_event)
        addEntryUnlessHidden(menu, hidden, GROUP_SECTIONS, ID_SECTION_RECURRENCES, R.drawable.ic_restore_24dp, R.string.menu_recurrences)
        addEntryUnlessHidden(menu, hidden, GROUP_SECTIONS, ID_SECTION_MODELS, R.drawable.ic_bookmark_black_24dp, R.string.menu_models)
        addEntryUnlessHidden(menu, hidden, GROUP_SECTIONS, ID_SECTION_PLACES, R.drawable.ic_place_24dp, R.string.menu_place)
        addEntryUnlessHidden(menu, hidden, GROUP_SECTIONS, ID_SECTION_PEOPLE, R.drawable.ic_people_black_24dp, R.string.menu_people)
        menu.setGroupCheckable(GROUP_SECTIONS, true, false)
        addEntryUnlessHidden(menu, hidden, GROUP_TOOLS, ID_SECTION_CALCULATOR, R.drawable.ic_calculator_24dp, R.string.menu_calculator)
        addEntryUnlessHidden(menu, hidden, GROUP_TOOLS, ID_SECTION_CONVERTER, R.drawable.ic_converter_24dp, R.string.menu_converter)
        addEntry(menu, GROUP_SETTINGS, ID_SECTION_SETTING, R.drawable.ic_settings_24dp, R.string.menu_setting).setCheckable(true)
        addEntryUnlessHidden(menu, hidden, GROUP_SETTINGS, ID_SECTION_RECENTLY_DELETED, R.drawable.ic_delete_black_24dp, R.string.menu_recently_deleted)
        addEntryUnlessHidden(menu, hidden, GROUP_SETTINGS, ID_SECTION_ABOUT, R.drawable.ic_info_outline_24dp, R.string.menu_about)
        mHeaderView = mNavigationView.getHeaderView(0)
        // Top only, to match the menu below it. The navigation view pads its own list from the
        // top and bottom and leaves the sides to its inset scrims, so a header that also took
        // the sides would sit inset from the rows under it.
        SystemBars.pad(mHeaderView, true, false, false)
        mHeaderView.setOnClickListener { view -> showWalletList(!mWalletListShown) }
        mWalletIconView = mHeaderView.findViewById(R.id.wallet_icon_image_view)
        mFirstWalletView = mHeaderView.findViewById(R.id.first_wallet_image_view)
        mSecondWalletView = mHeaderView.findViewById(R.id.second_wallet_image_view)
        mWalletNameView = mHeaderView.findViewById(R.id.wallet_name_text_view)
        mWalletMoneyView = mHeaderView.findViewById(R.id.wallet_money_text_view)
        mWalletMissingRateView = mHeaderView.findViewById(R.id.wallet_missing_rate_text_view)
        mWalletListArrowView = mHeaderView.findViewById(R.id.wallet_list_arrow_image_view)
        val quickSwitch = View.OnClickListener { view -> switchWallet(view.getTag(view.id) as WalletAccount?) }
        mFirstWalletView.setOnClickListener(quickSwitch)
        mSecondWalletView.setOnClickListener(quickSwitch)
    }

    /**
     * Add one entry to the navigation drawer, with its icon tinted from the current theme.
     * @param menu the drawer menu.
     * @param group of the entry, the drawer draws a divider where the group changes.
     * @param identifier integer id of the entry.
     * @param icon drawable resource of the icon of the entry.
     * @param name string resource of the name of the entry.
     * @return the created entry.
     */
    private fun addEntry(menu: Menu, group: Int, identifier: Int, @DrawableRes icon: Int, @StringRes name: Int): MenuItem {
        val item = menu.add(group, identifier, Menu.NONE, name).setIcon(icon).setActionView(Space(this))
        tintEntry(item, ThemeEngine.getTheme())
        return item
    }

    private fun addEntryUnlessHidden(menu: Menu, hidden: Set<String>, group: Int, identifier: Int, @DrawableRes icon: Int, @StringRes name: Int) {
        if (!hidden.contains(identifier.toString())) {
            addEntry(menu, group, identifier, icon, name)
        }
    }

    private fun tintEntry(item: MenuItem, theme: ITheme) {
        val icon = DrawableCompat.wrap(item.icon!!).mutate()
        DrawableCompat.setTintList(icon, checkedStates(theme.drawerSelectedIconColor, theme.drawerIconColor))
        item.setIcon(icon)
    }

    private fun loadUi(savedInstanceState: Bundle?) {
        var selection = ID_SECTION_TRANSACTIONS
        if (savedInstanceState != null) {
            selection = savedInstanceState.getInt(SAVED_SELECTION, ID_SECTION_TRANSACTIONS)
        }
        // TODO maybe we can let the user to specify a preference for the first section to load
        selectSection(selection)
        supportLoaderManager.restartLoader(LOADER_WALLETS, null, this)
    }

    private fun registerReceiver() {
        val filter = IntentFilter(LocalAction.ACTION_BACKUP_SERVICE_FINISHED)
        filter.addAction(LocalAction.ACTION_MAIN_CURRENCY_CHANGED)
        filter.addAction(LocalAction.ACTION_EXCHANGE_RATES_UPDATED)
        LocalBroadcastManager.getInstance(this).registerReceiver(mBroadcastReceiver, filter)
    }

    /**
     * Store all the instance information in order to restore them if the activity is recreated.
     * The only information to store here is the current section loaded. The fragment will manage
     * the lifecycle internally, no need to save his state here.
     * @param savedState of the current instance of the activity.
     */
    override fun onSaveInstanceState(savedState: Bundle) {
        super.onSaveInstanceState(savedState)
        savedState.putInt(SAVED_SELECTION, mCurrentSelection)
    }

    /**
     * Override this method to check when the back button is pressed if the drawer is open.
     * If open it will be closed.
     */
    override fun onBackPressed() {
        if (mDrawerLayout.isDrawerOpen(GravityCompat.START)) {
            closeDrawer()
        } else if (mCurrentFragment is NavigableFragment) {
            if (!(mCurrentFragment as NavigableFragment).navigateBack() && !selectTransactionsSection()) {
                super.onBackPressed()
            }
        } else if (!selectTransactionsSection()) {
            super.onBackPressed()
        }
    }

    /**
     * Move back to the transactions section the way a drawer tap does, so the highlighted
     * drawer entry and the fragment on screen cannot drift apart.
     * @return true when the section change has been queued, false when transactions is
     * already showing, in which case the caller should fall back to the default behavior.
     * The fragment transaction is committed, not run, so the previous section is still on
     * screen when this returns.
     */
    private fun selectTransactionsSection(): Boolean {
        if (mCurrentSelection == ID_SECTION_TRANSACTIONS) {
            return false
        }
        selectSection(ID_SECTION_TRANSACTIONS)
        return true
    }

    /**
     * Highlight a section in the drawer and load its fragment.
     * @param identifier of the section.
     */
    private fun selectSection(identifier: Int) {
        mCurrentSelection = identifier
        mNavigationView.setCheckedItem(identifier)
        loadSection(identifier)
    }

    private fun closeDrawer() {
        mDrawerLayout.closeDrawer(GravityCompat.START)
    }

    override fun onDestroy() {
        super.onDestroy()
        LocalBroadcastManager.getInstance(this).unregisterReceiver(mBroadcastReceiver)
    }

    /**
     * Set toolbar for this activity. Every section brings its own toolbar, so the toggle that
     * draws the drawer icon on it and opens the drawer from it is rebuilt on each one.
     * @param toolbar to set as main toolbar.
     */
    override fun setToolbar(toolbar: Toolbar?) {
        if (mDrawerToggle != null) {
            mDrawerLayout.removeDrawerListener(mDrawerToggle!!)
        }
        mDrawerToggle = ActionBarDrawerToggle(this, mDrawerLayout, toolbar,
                R.string.description_navigation_drawer_open, R.string.description_navigation_drawer_close)
        mDrawerLayout.addDrawerListener(mDrawerToggle!!)
        mDrawerToggle!!.syncState()
    }

    /**
     * Set the lock mode for the activity drawer.
     * @param lockMode to set to the navigation drawer.
     */
    override fun setDrawerLockMode(lockMode: Int) {
        mDrawerLayout.setDrawerLockMode(lockMode)
    }

    /**
     * Callback when a drawer entry is tapped, a section, a tool, or one of the wallet list
     * entries the header shows in their place.
     * @param item tapped.
     * @return true if the entry should be highlighted, which is only right for a section.
     */
    override fun onNavigationItemSelected(item: MenuItem): Boolean {
        val identifier = item.itemId
        if (item.groupId == GROUP_WALLETS) {
            if (identifier == ID_ACTION_NEW_WALLET) {
                startActivity(Intent(this, NewEditWalletActivity::class.java))
            } else if (identifier == ID_ACTION_MANAGE_WALLET) {
                startActivity(Intent(this, WalletListActivity::class.java))
            } else {
                val wallet = findWallet((identifier - ID_WALLET_FIRST).toLong())
                if (wallet != null) {
                    switchWallet(wallet)
                    return false
                }
            }
            showWalletList(false)
            closeDrawer()
            return false
        }
        when (identifier) {
            ID_SECTION_CALCULATOR -> {
                startActivity(Intent(this, CalculatorActivity::class.java))
            }
            ID_SECTION_CONVERTER -> {
                startActivity(Intent(this, CurrencyConverterActivity::class.java))
            }
            ID_SECTION_RECENTLY_DELETED -> {
                startActivity(Intent(this, RecentlyDeletedActivity::class.java))
            }
            ID_SECTION_ABOUT -> {
                startActivity(Intent(this, AboutActivity::class.java))
            }
            else -> {
                selectSection(identifier)
                closeDrawer()
                return true
            }
        }
        closeDrawer()
        return false
    }

    /**
     * Make a wallet the current one: the header shows it, the preference that every screen
     * filters by is written, and the drawer goes back to the sections and closes.
     * @param wallet to switch to.
     */
    private fun switchWallet(wallet: WalletAccount?) {
        mCurrentWallet = wallet
        PreferenceManager.setCurrentWallet(this, wallet!!.getId(), wallet.getName())
        bindHeader()
        buildWalletMenu()
        showWalletList(false)
        closeDrawer()
    }

    /**
     * Swap the sections for the wallet list, or back. The highlighted entry follows: the
     * current wallet while the list is shown, the current section otherwise.
     * @param show true for the wallet list.
     */
    private fun showWalletList(show: Boolean) {
        mWalletListShown = show
        val menu = mNavigationView.menu
        menu.setGroupVisible(GROUP_SECTIONS, !show)
        menu.setGroupVisible(GROUP_TOOLS, !show)
        menu.setGroupVisible(GROUP_SETTINGS, !show)
        menu.setGroupVisible(GROUP_WALLETS, show)
        if (show) {
            if (mCurrentWallet != null) {
                mNavigationView.setCheckedItem(walletItemId(mCurrentWallet!!))
            }
        } else {
            mNavigationView.setCheckedItem(mCurrentSelection)
        }
        mWalletListArrowView.animate().rotation(if (show) 180f else 0f).start()
    }

    /**
     * Load the fragment of the specified section inside the frame of the activity.
     * If the fragment is already in the stack of the fragment manager this method will
     * reuse it without spending time in recreating a new one.
     * @param identifier of the section.
     */
    private fun loadSection(identifier: Int) {
        // The outgoing screen may have left the icons set for a scrolled panel, and nothing
        // else runs on this path.
        resetStatusBarIconsToAppBar()
        val manager = supportFragmentManager
        val tag = getTagById(identifier)
        mCurrentFragment = manager.findFragmentByTag(tag)
        if (mCurrentFragment == null) {
            mCurrentFragment = buildFragmentById(identifier)
        }
        manager.beginTransaction().replace(R.id.fragment_container, mCurrentFragment!!, tag).commit()
    }

    /**
     * Generate a unique string as tag to identify every fragment into the fragment manager.
     * @param identifier of the drawer item.
     * @return a unique tag.
     */
    private fun getTagById(identifier: Int): String {
        return String.format(Locale.ENGLISH, "MainActivity::drawer::%d", identifier)
    }

    /**
     * This method creates a new fragment of the specified section.
     * @param identifier of the section.
     * @return the new created fragment.
     * @throws IllegalArgumentException if the provided id is not a
     * valid section identifier.
     */
    private fun buildFragmentById(identifier: Int): Fragment {
        when (identifier) {
            ID_SECTION_TRANSACTIONS ->
                return TransactionMultiPanelViewPagerFragment()
            ID_SECTION_CATEGORIES ->
                return CategoryMultiPanelViewPagerFragment()
            ID_SECTION_OVERVIEW ->
                return OverviewSinglePanelFragment()
            ID_SECTION_DEBTS ->
                return DebtMultiPanelViewPagerFragment()
            ID_SECTION_BUDGETS ->
                return BudgetMultiPanelViewPagerFragment()
            ID_SECTION_SAVINGS ->
                return SavingMultiPanelViewPagerFragment()
            ID_SECTION_EVENTS ->
                return EventMultiPanelViewPagerFragment()
            ID_SECTION_RECURRENCES ->
                return RecurrenceMultiPanelViewPagerFragment()
            ID_SECTION_MODELS ->
                return ModelMultiPanelViewPagerFragment()
            ID_SECTION_PLACES ->
                return PlaceMultiPanelFragment()
            ID_SECTION_PEOPLE ->
                return PersonMultiPanelFragment()
            ID_SECTION_SETTING ->
                return SettingMultiPanelFragment()
            else ->
                throw IllegalArgumentException("Invalid section id: " + identifier)
        }
    }

    /**
     * Query content resolver to retrieve all wallets from the database.
     * @param id of the loader.
     * @param args bundle of arguments.
     * @return the cursor loader that will retrieve the content from the database.
     */
    override fun onCreateLoader(id: Int, args: Bundle?): Loader<Cursor> {
        val projection = arrayOf(
                Contract.Wallet.ID,
                Contract.Wallet.NAME,
                Contract.Wallet.ICON,
                Contract.Wallet.COUNT_IN_TOTAL,
                Contract.Wallet.CURRENCY,
                Contract.Wallet.START_MONEY,
                Contract.Wallet.TOTAL_MONEY,
                Contract.Wallet.ARCHIVED,
                Contract.Wallet.GROUP
        )
        val uri = DataContentProvider.CONTENT_WALLETS
        val sortOrder = Contract.Wallet.INDEX + " ASC, " + Contract.Wallet.NAME + " COLLATE LOCALIZED ASC"
        return CursorLoader(this, uri, projection, null, null, sortOrder)
    }

    override fun onLoadFinished(loader: Loader<Cursor>, cursor: Cursor?) {
        mCursor = cursor
        mWallets.clear()
        mMissingRates = null
        var total = Money()
        if (cursor != null) {
            val indexWalletId = cursor.getColumnIndex(Contract.Wallet.ID)
            val indexWalletName = cursor.getColumnIndex(Contract.Wallet.NAME)
            val indexWalletIcon = cursor.getColumnIndex(Contract.Wallet.ICON)
            val indexCurrency = cursor.getColumnIndex(Contract.Wallet.CURRENCY)
            val indexWalletInitial = cursor.getColumnIndex(Contract.Wallet.START_MONEY)
            val indexWalletTotal = cursor.getColumnIndex(Contract.Wallet.TOTAL_MONEY)
            val indexWalletArchived = cursor.getColumnIndex(Contract.Wallet.ARCHIVED)
            val indexInTotal = cursor.getColumnIndex(Contract.Wallet.COUNT_IN_TOTAL)
            val indexWalletGroup = cursor.getColumnIndex(Contract.Wallet.GROUP)
            for (i in 0 until cursor.count) {
                cursor.moveToPosition(i)
                val currency: String? = cursor.getString(indexCurrency)
                val money = cursor.getLong(indexWalletInitial) + cursor.getLong(indexWalletTotal)
                if (cursor.getInt(indexWalletArchived) == 0) {
                    mWallets.add(WalletAccount(
                            cursor.getLong(indexWalletId),
                            cursor.getString(indexWalletName),
                            IconLoader.parse(cursor.getString(indexWalletIcon)),
                            Money(currency, money),
                            cursor.getString(indexWalletGroup)
                    ))
                }
                // an archived wallet stays out of the list but still counts toward the total
                if (cursor.getInt(indexInTotal) == 1) {
                    total.addMoney(currency, money)
                }
            }
        }
        if (!mWallets.isEmpty() && total.numberOfCurrencies > 0) {
            val name = getString(R.string.total_wallet_name)
            val mainCurrency = PreferenceManager.getMainCurrency()
            if (CurrencyManager.getCurrency(mainCurrency) != null) {
                val converted = MainCurrencyTotal.of(total, mainCurrency, { from, to ->
                    val rate = CurrencyManager.getExchangeRate(CurrencyManager.getCurrency(from), CurrencyManager.getCurrency(to))
                    if (rate != null) rate.getRate() else null
                }, { iso -> CurrencyManager.getExchangeRateCache().hasUsableRate(iso) }, { iso -> CurrencyManager.getDecimals(CurrencyManager.getCurrency(iso)) })
                if (converted is MainCurrencyTotal.Converted) {
                    total = Money(mainCurrency, converted.minorUnits)
                } else {
                    mMissingRates = (converted as MainCurrencyTotal.MissingRates).currencies
                }
            }
            mWallets.add(WalletAccount(PreferenceManager.TOTAL_WALLET_ID, name, ColorIcon("#000000", name.substring(0, 1)), total))
        }
        val currentWalletId = PreferenceManager.getCurrentWallet()
        mCurrentWallet = findWallet(currentWalletId)
        if (mCurrentWallet == null && !mWallets.isEmpty()) {
            // the header falls back to the first wallet. Only when no wallet has ever been chosen
            // is that choice written as the current one, which also broadcasts the change
            mCurrentWallet = mWallets.get(0)
            if (currentWalletId == PreferenceManager.NO_CURRENT_WALLET) {
                PreferenceManager.setCurrentWallet(this, mCurrentWallet!!.getId(), mCurrentWallet!!.getName())
            }
        }
        buildWalletMenu()
        bindHeader()
    }

    private fun findWallet(id: Long): WalletAccount? {
        for (wallet in mWallets) {
            if (wallet.getId() == id) {
                return wallet
            }
        }
        return null
    }

    /**
     * Rebuild the wallet group of the drawer menu from the wallet list, the account groups first
     * in alphabetical order, each led by a row carrying the group's own subtotal, then the wallets
     * that are in no group, then the two wallet actions. Every row carries its balance at the end.
     *
     * The wallet list keeps the order the loader gave it inside each section, and the Total is the
     * last entry of it and belongs to no group, so a database where nobody has named a group comes
     * out as the menu built before groups existed.
     */
    private fun buildWalletMenu() {
        val theme = ThemeEngine.getTheme()
        val menu = mNavigationView.menu
        menu.removeGroup(GROUP_WALLETS)
        val groups: MutableMap<String, MutableList<WalletAccount>> = TreeMap(GROUP_NAME_ORDER)
        val ungrouped: MutableList<WalletAccount> = ArrayList()
        for (wallet in mWallets) {
            if (TextUtils.isEmpty(wallet.getGroup())) {
                ungrouped.add(wallet)
            } else {
                var members = groups.get(wallet.getGroup()!!)
                if (members == null) {
                    members = ArrayList()
                    groups.put(wallet.getGroup()!!, members)
                }
                members.add(wallet)
            }
        }
        var headerId = ID_GROUP_FIRST
        for (group in groups.entries) {
            val subtotal = Money()
            for (wallet in group.value) {
                subtotal.addMoney(wallet.getMoney())
            }
            // the row is disabled so that it cannot be tapped or checked; the library binds an
            // action view and the title color of a disabled row exactly as it binds an enabled one
            menu.add(GROUP_WALLETS, headerId++, Menu.NONE, group.key)
                    .setActionView(buildMoneyView(subtotal, theme.drawerTextColor))
                    .setEnabled(false)
            for (wallet in group.value) {
                addWalletEntry(menu, wallet, theme)
            }
        }
        for (wallet in ungrouped) {
            addWalletEntry(menu, wallet, theme)
        }
        addEntry(menu, GROUP_WALLETS, ID_ACTION_NEW_WALLET, R.drawable.ic_add_24dp, R.string.action_new_wallet)
        addEntry(menu, GROUP_WALLETS, ID_ACTION_MANAGE_WALLET, R.drawable.ic_settings_24dp, R.string.action_manage_wallets)
        menu.setGroupVisible(GROUP_WALLETS, mWalletListShown)
        if (mWalletListShown && mCurrentWallet != null) {
            mNavigationView.setCheckedItem(walletItemId(mCurrentWallet!!))
        }
    }

    private fun addWalletEntry(menu: Menu, wallet: WalletAccount, theme: ITheme) {
        val textColor = if (wallet === mCurrentWallet) theme.drawerSelectedTextColor else theme.drawerTextColor
        menu.add(GROUP_WALLETS, walletItemId(wallet), Menu.NONE, wallet.getName())
                .setIcon(wallet.getIcon().getDrawable(this))
                .setActionView(buildMoneyView(wallet.getMoney(), textColor))
                .setCheckable(true)
    }

    private fun buildMoneyView(money: Money, textColor: Int): TextView {
        val moneyView = TextView(this)
        moneyView.text = mWalletListFormatter.getNotTintedString(money)
        moneyView.setTextColor(textColor)
        moneyView.gravity = Gravity.CENTER_VERTICAL
        moneyView.textAlignment = View.TEXT_ALIGNMENT_VIEW_END
        return moneyView
    }

    /**
     * Show the current wallet in the header, and the first two other wallets as the one tap
     * switches at its top end.
     */
    private fun bindHeader() {
        if (mCurrentWallet != null) {
            IconLoader.loadInto(mCurrentWallet!!.getIcon(), mWalletIconView)
            mWalletIconView.visibility = View.VISIBLE
            mWalletNameView.text = mCurrentWallet!!.getName()
            mWalletMoneyView.text = mMoneyFormatter.getNotTintedString(mCurrentWallet!!.getMoney())
        } else {
            mWalletIconView.visibility = View.INVISIBLE
            mWalletNameView.setText(R.string.msg_no_wallet_found)
            mWalletMoneyView.setText(R.string.msg_add_one_wallet)
        }
        if (mMissingRates != null && mCurrentWallet != null && mCurrentWallet!!.getId() == PreferenceManager.TOTAL_WALLET_ID) {
            mWalletMissingRateView.text = getString(R.string.message_no_exchange_rate_for, TextUtils.join(", ", mMissingRates!!))
            mWalletMissingRateView.visibility = View.VISIBLE
        } else {
            mWalletMissingRateView.visibility = View.GONE
        }
        val others: MutableList<WalletAccount> = ArrayList(mWallets)
        others.remove(mCurrentWallet)
        bindQuickSwitch(mFirstWalletView, if (others.size > 0) others.get(0) else null)
        bindQuickSwitch(mSecondWalletView, if (others.size > 1) others.get(1) else null)
    }

    private fun bindQuickSwitch(view: ImageView, wallet: WalletAccount?) {
        // keyed, because Glide keeps its own request in the plain tag of any view it loads into
        view.setTag(view.id, wallet)
        view.visibility = if (wallet != null) View.VISIBLE else View.GONE
        if (wallet != null) {
            IconLoader.loadInto(wallet.getIcon(), view)
            view.contentDescription = wallet.getName()
        }
    }

    override fun onLoaderReset(loader: Loader<Cursor>) {
        if (mCursor != null) {
            if (!mCursor!!.isClosed) {
                mCursor!!.close()
            }
            mCursor = null
        }
    }

    override fun onThemeSetup(theme: ITheme) {
        super.onThemeSetup(theme)
        applyNavigationDrawerTheme(theme)
    }

    /**
     * The theme setup rebuilds the wallet menu but not the header, so the header is bound again.
     */
    override fun onThemeChanged(theme: ITheme?) {
        super.onThemeChanged(theme)
        bindHeader()
    }

    private fun applyNavigationDrawerTheme(theme: ITheme) {
        applyNavigationDrawerHeaderTheme(theme)
        applyNavigationDrawerBodyTheme(theme)
    }

    private fun applyNavigationDrawerHeaderTheme(theme: ITheme) {
        val backgroundColor = theme.colorPrimaryBackground
        val textColor = theme.getBestTextColor(backgroundColor)
        mHeaderView.setBackgroundColor(backgroundColor)
        mWalletNameView.setTextColor(textColor)
        mWalletMoneyView.setTextColor(textColor)
        mWalletMissingRateView.setTextColor(textColor)
        mWalletListArrowView.setColorFilter(textColor, PorterDuff.Mode.SRC_ATOP)
        // a thin ring keeps the wallet icon visible when its color is the header's own
        val ring = GradientDrawable()
        ring.shape = GradientDrawable.OVAL
        ring.setStroke(Math.round(resources.displayMetrics.density), ColorUtils.setAlphaComponent(textColor, 0x66))
        mWalletIconView.background = ring
    }

    private fun applyNavigationDrawerBodyTheme(theme: ITheme) {
        // the library gives the drawer its outline, and with it its shadow, only while the background
        // is still the shape drawable it built, so that drawable is recolored and not replaced
        val background = mNavigationView.background
        if (background is MaterialShapeDrawable) {
            background.fillColor = ColorStateList.valueOf(theme.drawerBackgroundColor)
        } else {
            mNavigationView.setBackgroundColor(theme.drawerBackgroundColor)
        }
        mNavigationView.itemTextColor = checkedStates(theme.drawerSelectedTextColor, theme.drawerTextColor)
        // the row's own foreground is the theme's ripple, so the background only marks the open entry
        val checkedBackground = StateListDrawable()
        checkedBackground.addState(intArrayOf(android.R.attr.state_checked), ColorDrawable(theme.drawerSelectedItemColor))
        checkedBackground.addState(IntArray(0), ColorDrawable(Color.TRANSPARENT))
        mNavigationView.itemBackground = checkedBackground
        val menu = mNavigationView.menu
        for (i in 0 until menu.size()) {
            val item = menu.getItem(i)
            if (item.groupId != GROUP_WALLETS) {
                tintEntry(item, theme)
            }
        }
        buildWalletMenu()
        for (i in 0 until mNavigationView.childCount) {
            val child = mNavigationView.getChildAt(i)
            if (child is RecyclerView) {
                ThemedRecyclerView.applyTheme(child, theme)
            }
        }
    }

    /**
     * An open drawer covers the toolbar, and the menu scrolls under the status bar, so what is up
     * there is the drawer's own scrim over its background, not anything the rest of the app
     * painted. The two are composited here instead of guessed, since the drawer background follows
     * the theme and the scrim does not. The drawer is asked directly, because a drawer restored
     * already open after a rotation never fires the opened callback.
     */
    override fun getColorBehindStatusBar(theme: ITheme): Int {
        if (!mDrawerLayout.isDrawerOpen(GravityCompat.START)) {
            return super.getColorBehindStatusBar(theme)
        }
        val scrim = ContextCompat.getColor(this, R.color.system_bar_scrim_dark)
        return ColorUtils.compositeColors(scrim, theme.drawerBackgroundColor)
    }

    private val mBroadcastReceiver: BroadcastReceiver = object : BroadcastReceiver() {

        override fun onReceive(context: Context, intent: Intent?) {
            if (intent != null) {
                if (LocalAction.ACTION_MAIN_CURRENCY_CHANGED == intent.action
                        || LocalAction.ACTION_EXCHANGE_RATES_UPDATED == intent.action) {
                    supportLoaderManager.restartLoader(LOADER_WALLETS, null, this@MainActivity)
                } else if (LocalAction.ACTION_BACKUP_SERVICE_FINISHED == intent.action) {
                    val action = intent.getIntExtra(BackupHandlerIntentService.ACTION, 0)
                    if (action == BackupHandlerIntentService.ACTION_RESTORE) {
                        supportLoaderManager.restartLoader(LOADER_WALLETS, null, this@MainActivity)
                    }
                }
            }
        }

    }
}
