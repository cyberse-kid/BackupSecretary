package com.clickwise.backupsecretary.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.clickwise.backupsecretary.databinding.ItemLeadBinding
import com.clickwise.backupsecretary.model.Lead

class LeadsAdapter(private val onClick: (Lead) -> Unit) :
    ListAdapter<Lead, LeadsAdapter.LeadViewHolder>(LeadDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        LeadViewHolder(ItemLeadBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: LeadViewHolder, position: Int) {
        holder.bind(getItem(position), onClick)
    }

    class LeadViewHolder(private val binding: ItemLeadBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(lead: Lead, onClick: (Lead) -> Unit) {
            binding.tvContactName.text = lead.sender_name.ifBlank { "Sin nombre" }
            binding.tvContactPhone.text = lead.sender_phone
            binding.tvMessage.text = lead.text_content
            binding.tvStatus.text = leadStatusLabel(lead.status)
            binding.tvDate.text = lead.created_at.take(16).replace('T', ' ')
            binding.root.setOnClickListener { onClick(lead) }
            binding.tvStatus.setOnClickListener { onClick(lead) }
        }
    }

    class LeadDiffCallback : DiffUtil.ItemCallback<Lead>() {
        override fun areItemsTheSame(oldItem: Lead, newItem: Lead) = oldItem._id == newItem._id
        override fun areContentsTheSame(oldItem: Lead, newItem: Lead) = oldItem == newItem
    }
}
