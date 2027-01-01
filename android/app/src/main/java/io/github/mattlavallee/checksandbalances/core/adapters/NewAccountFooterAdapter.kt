package io.github.mattlavallee.checksandbalances.core.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import io.github.mattlavallee.checksandbalances.R

class NewAccountFooterAdapter(
    private val onClick: () -> Unit
) : RecyclerView.Adapter<NewAccountFooterAdapter.FooterViewHolder>() {
    private var isVisible: Boolean = false

    class FooterViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val addButton: MaterialButton = itemView.findViewById(R.id.new_account_add_button)
    }

    fun setVisible(visible: Boolean) {
        if (isVisible == visible) {
            return
        }
        isVisible = visible
        if (visible) {
            notifyItemInserted(0)
        } else {
            notifyItemRemoved(0)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FooterViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.fragment_account_new_account, parent, false)
        return FooterViewHolder(view)
    }

    override fun onBindViewHolder(holder: FooterViewHolder, position: Int) {
        holder.itemView.setOnClickListener { onClick() }
        holder.addButton.setOnClickListener { onClick() }
    }

    override fun getItemCount(): Int = if (isVisible) 1 else 0
}
