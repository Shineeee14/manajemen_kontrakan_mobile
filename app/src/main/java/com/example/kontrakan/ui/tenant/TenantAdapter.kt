package com.example.kontrakan.ui.tenant

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.kontrakan.R
import com.example.kontrakan.data.local.entity.Tenant
import com.example.kontrakan.databinding.ItemTenantBinding
import com.example.kontrakan.util.Formatter

import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class TenantAdapter(private val onItemClick: (Tenant) -> Unit) : ListAdapter<Tenant, TenantAdapter.ViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemTenantBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val tenant = getItem(position)
        holder.bind(tenant)
    }

    inner class ViewHolder(private val binding: ItemTenantBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(tenant: Tenant) {
            binding.tvTenantName.text = tenant.name
            binding.tvPlaceName.text = tenant.placeName
            binding.tvPrice.text = "Harga Sewa Perbulan: ${Formatter.formatCurrency(tenant.price)}"
            
            val days = Formatter.calculateDaysRemaining(tenant.endDate)
            binding.tvRemainingDays.text = if (days < 0) "Sewa Habis" else "Habis dalam $days hari"
            
            if (days in 0..3) {
                binding.tvRemainingDays.setTextColor(ContextCompat.getColor(binding.root.context, android.R.color.holo_red_dark))
            } else {
                binding.tvRemainingDays.setTextColor(ContextCompat.getColor(binding.root.context, android.R.color.darker_gray))
            }

            binding.tvStatus.text = if (tenant.isPaid) "Lunas" else "Belum Lunas"
            binding.tvStatus.setBackgroundResource(if (tenant.isPaid) R.drawable.bg_status_paid else R.drawable.bg_status_unpaid)

            val db = com.example.kontrakan.data.local.AppDatabase.getDatabase(binding.root.context)
            binding.root.findViewTreeLifecycleOwner()?.lifecycleScope?.launch {
                db.paymentDao().getPaymentsByTenantId(tenant.id).collect { payments ->
                    val total = payments.sumOf { it.amount }
                    binding.tvPaidAmount.text = "Dibayar: ${Formatter.formatCurrency(total)}"
                }
            }

            binding.root.setOnClickListener { onItemClick(tenant) }
        }
    }

    companion object DiffCallback : DiffUtil.ItemCallback<Tenant>() {
        override fun areItemsTheSame(oldItem: Tenant, newItem: Tenant): Boolean = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Tenant, newItem: Tenant): Boolean = oldItem == newItem
    }
}
