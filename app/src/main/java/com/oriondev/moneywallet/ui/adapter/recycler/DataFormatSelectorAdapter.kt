package com.oriondev.moneywallet.ui.adapter.recycler

import androidx.core.view.ViewCompat
import androidx.recyclerview.widget.RecyclerView
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView

import com.oriondev.moneywallet.R
import com.oriondev.moneywallet.model.DataFormat

/**
 * Created by andrea on 20/12/18.
 */
class DataFormatSelectorAdapter : RecyclerView.Adapter<DataFormatSelectorAdapter.ViewHolder> {

    private val mDataFormats: Array<DataFormat>?
    private val mController: Controller?

    constructor(dataFormats: Array<DataFormat>?, controller: Controller?) {
        mDataFormats = dataFormats
        mController = controller
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DataFormatSelectorAdapter.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        val itemView = inflater.inflate(R.layout.adapter_data_format_selector_item, parent, false)
        return ViewHolder(itemView)
    }

    override fun onBindViewHolder(holder: DataFormatSelectorAdapter.ViewHolder, position: Int) {
        val dataFormat = mDataFormats!![position]
        when (dataFormat) {
            DataFormat.CSV -> {
                holder.mAvatarImageView.setImageResource(R.drawable.ic_file_csv_24dp)
                holder.mPrimaryTextView.setText(R.string.hint_data_format_csv)
            }
            DataFormat.XLS -> {
                holder.mAvatarImageView.setImageResource(R.drawable.ic_file_xls_24dp)
                holder.mPrimaryTextView.setText(R.string.hint_data_format_xls)
            }
            DataFormat.PDF -> {
                holder.mAvatarImageView.setImageResource(R.drawable.ic_file_pdf_24dp)
                holder.mPrimaryTextView.setText(R.string.hint_data_format_pdf)
            }
        }
        val selected = mController!!.isDataFormatSelected(dataFormat)
        holder.mSelectorImageView.visibility = if (selected) View.VISIBLE else View.GONE
        ViewCompat.setAccessibilityDelegate(holder.itemView, SelectableRowAccessibilityDelegate(selected))
    }

    override fun getItemCount(): Int {
        return if (mDataFormats != null) mDataFormats.size else 0
    }

    /*package-local*/ inner class ViewHolder /*package-local*/ internal constructor(itemView: View) : RecyclerView.ViewHolder(itemView), View.OnClickListener {

        internal val mAvatarImageView: ImageView = itemView.findViewById(R.id.avatar_image_view)
        internal val mPrimaryTextView: TextView = itemView.findViewById(R.id.primary_text_view)
        internal val mSelectorImageView: ImageView = itemView.findViewById(R.id.selector_image_view)

        init {
            itemView.setOnClickListener(this)
        }

        override fun onClick(v: View) {
            if (mController != null) {
                mController.onDataFormatSelected(mDataFormats!![adapterPosition])
            }
        }
    }

    interface Controller {

        fun onDataFormatSelected(dataFormat: DataFormat)

        fun isDataFormatSelected(dataFormat: DataFormat): Boolean
    }
}
