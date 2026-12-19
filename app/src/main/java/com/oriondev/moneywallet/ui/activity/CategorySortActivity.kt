package com.oriondev.moneywallet.ui.activity

import android.app.Activity
import android.content.ContentUris
import android.content.ContentValues
import android.database.Cursor
import android.os.Bundle
import androidx.annotation.MenuRes
import androidx.loader.content.CursorLoader
import androidx.loader.content.Loader
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.ItemTouchHelper
import android.view.MenuItem

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.storage.database.Contract
import com.oriondev.moneywallet.storage.database.DataContentProvider
import com.oriondev.moneywallet.ui.activity.base.SinglePanelSimpleListActivity
import com.oriondev.moneywallet.ui.adapter.recycler.AbstractCursorAdapter
import com.oriondev.moneywallet.ui.adapter.recycler.CategorySortCursorAdapter
import com.oriondev.moneywallet.ui.view.AdvancedRecyclerView

/**
 * Created by andrea on 27/12/18.
 */
class CategorySortActivity : SinglePanelSimpleListActivity(), CategorySortCursorAdapter.CategorySortListener {

    companion object {

        const val TYPE = "CategorySortActivity::Arguments::CategoryType"
    }

    private var mCategoryType: Contract.CategoryType? = null

    private var mItemTouchHelper: ItemTouchHelper? = null

    override fun getActivityTitleRes(): Int {
        return R.string.title_activity_category_sort
    }

    @MenuRes
    override fun onInflateMenu(): Int {
        return R.menu.menu_save_changes
    }

    override fun onMenuItemClick(item: MenuItem): Boolean {
        val itemId = item.itemId
        if (itemId == R.id.action_save_changes) {
            saveChanges()
        }
        return false
    }

    override fun isFloatingActionButtonEnabled(): Boolean {
        // floating action button is not used here
        return false
    }

    override fun onPrepareRecyclerView(recyclerView: AdvancedRecyclerView) {
        val intent = intent
        if (intent != null) {
            mCategoryType = intent.getSerializableExtra(TYPE) as Contract.CategoryType?
        }
        if (mCategoryType == null) {
            mCategoryType = Contract.CategoryType.INCOME
        }
        recyclerView.setLayoutManager(LinearLayoutManager(this))
        recyclerView.setEmptyText(R.string.message_no_category_found)
        recyclerView.isEnabled = false
        // setup item touch helper and attach it to the recycler view
        mItemTouchHelper = ItemTouchHelper(object : ItemTouchHelper.Callback() {

            override fun getMovementFlags(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder): Int {
                val dragFlags = ItemTouchHelper.UP or ItemTouchHelper.DOWN
                return makeMovementFlags(dragFlags, 0)
            }

            override fun onMove(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder): Boolean {
                val adapter: RecyclerView.Adapter<*>? = recyclerView.adapter
                if (adapter is CategorySortCursorAdapter) {
                    return adapter.moveItem(
                            viewHolder.adapterPosition,
                            target.adapterPosition
                    )
                }
                return false
            }

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                // not used here, only drag and drop is handled
            }

            override fun isLongPressDragEnabled(): Boolean {
                // disable long press to drag: the only way to drag the categories is to
                // click and drag the appropriate action image view at the end of it
                return false
            }

        })
        mItemTouchHelper!!.attachToRecyclerView(recyclerView.getRecyclerView())
    }

    override fun onCreateAdapter(): AbstractCursorAdapter<*> {
        return CategorySortCursorAdapter(this)
    }

    override fun onCreateLoader(id: Int, args: Bundle?): Loader<Cursor> {
        val uri = DataContentProvider.CONTENT_CATEGORIES
        val projection = arrayOf(
                Contract.Category.ID,
                Contract.Category.ICON,
                Contract.Category.NAME,
                Contract.Category.PARENT
        )
        val selection = Contract.Category.TYPE + " = ? AND " + Contract.Category.PARENT + " IS NULL"
        val selectionArgs = arrayOf(mCategoryType!!.value.toString())
        val sortOrder = Contract.Category.GROUP_INDEX + " ASC, " + Contract.Category.GROUP_NAME +
                " COLLATE LOCALIZED ASC, " + Contract.Category.GROUP_ID + " ASC, " + Contract.Category.PARENT +
                " IS NULL DESC, " + Contract.Category.NAME + " COLLATE LOCALIZED ASC"
        return CursorLoader(this, uri, projection, selection, selectionArgs, sortOrder)
    }

    override fun onCategoryDragStarted(viewHolder: RecyclerView.ViewHolder) {
        mItemTouchHelper!!.startDrag(viewHolder)
    }

    private fun saveChanges() {
        val baseUri = DataContentProvider.CONTENT_CATEGORIES
        val contentResolver = contentResolver
        val adapter: RecyclerView.Adapter<*>? = getAdvancedRecyclerView()!!.getRecyclerView()!!.adapter
        if (adapter is CategorySortCursorAdapter) {
            val categoryIdsList = adapter.getSortedCategoryIds()
            for (i in 0 until categoryIdsList.size) {
                val categoryId = categoryIdsList[i]
                val uri = ContentUris.withAppendedId(baseUri, categoryId)
                val contentValues = ContentValues()
                contentValues.put(Contract.Category.INDEX, i + 1)
                contentResolver.update(uri, contentValues, null, null)
            }
        }
        setResult(Activity.RESULT_OK)
        finish()
    }
}
