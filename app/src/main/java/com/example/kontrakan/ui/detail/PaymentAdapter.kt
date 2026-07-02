package com.example.kontrakan.ui.detail

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.kontrakan.data.local.entity.Payment
import com.example.kontrakan.databinding.ItemPaymentBinding
import com.example.kontrakan.util.Formatter

class PaymentAdapter(private val onShareClick: (Payment) -> Unit) :
    ListAdapter<Payment, PaymentAdapter.PaymentViewHolder>(PaymentDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PaymentViewHolder {
        val binding = ItemPaymentBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return PaymentViewHolder(binding)
    }

    override fun onBindViewHolder(holder: PaymentViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class PaymentViewHolder(private val binding: ItemPaymentBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(payment: Payment) {
            binding.tvPaymentAmount.text = Formatter.formatCurrency(payment.amount)
            binding.tvPaymentDate.text = Formatter.formatDate(payment.date)
            binding.tvPaymentNote.text = payment.note
            binding.btnSharePayment.setOnClickListener { onShareClick(payment) }
        }
    }

    class PaymentDiffCallback : DiffUtil.ItemCallback<Payment>() {
        override fun areItemsTheSame(oldItem: Payment, newItem: Payment): Boolean = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Payment, newItem: Payment): Boolean = oldItem == newItem
    }
}
