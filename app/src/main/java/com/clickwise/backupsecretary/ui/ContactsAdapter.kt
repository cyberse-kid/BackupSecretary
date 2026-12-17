package com.clickwise.backupsecretary.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.clickwise.backupsecretary.R
import com.clickwise.backupsecretary.databinding.ItemContactBinding
import com.clickwise.backupsecretary.model.Contact

class ContactsAdapter(private val onToggle: (Contact) -> Unit) :
    ListAdapter<Contact, ContactsAdapter.ContactViewHolder>(ContactDiffCallback()) {

    // session_id con una petición en curso: su botón queda deshabilitado
    private var pending = emptySet<String>()

    fun setPending(ids: Set<String>) {
        pending = ids
        notifyDataSetChanged() // lista corta
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ContactViewHolder(ItemContactBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ContactViewHolder, position: Int) {
        val c = getItem(position)
        holder.bind(c, c.session_id !in pending, onToggle)
    }

    class ContactViewHolder(private val binding: ItemContactBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(c: Contact, enabled: Boolean, onToggle: (Contact) -> Unit) {
            val ctx = binding.root.context
            binding.tvContactName.text = contactDisplayName(c)
            binding.tvLeadTag.visibility = if (c.is_lead) View.VISIBLE else View.GONE
            binding.tvLastMessage.text = c.last_message ?: ctx.getString(R.string.no_message)
            binding.tvMessageCount.text = ctx.resources.getQuantityString(
                R.plurals.message_count, c.message_count, c.message_count
            )
            binding.btnToggleBot.setText(if (c.paused) R.string.resume_bot else R.string.pause_bot)
            binding.btnToggleBot.isEnabled = enabled
            binding.btnToggleBot.setOnClickListener { onToggle(c) }
        }
    }

    class ContactDiffCallback : DiffUtil.ItemCallback<Contact>() {
        override fun areItemsTheSame(oldItem: Contact, newItem: Contact) = oldItem.session_id == newItem.session_id
        override fun areContentsTheSame(oldItem: Contact, newItem: Contact) = oldItem == newItem
    }
}
