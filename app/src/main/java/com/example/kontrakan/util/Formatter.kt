package com.example.kontrakan.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

object Formatter {
    fun formatCurrency(amount: Double): String {
        val format = NumberFormat.getCurrencyInstance(Locale("in", "ID"))
        return format.format(amount)
    }

    fun formatDate(timestamp: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }

    fun calculateDaysRemaining(endDate: Long): Int {
        val diff = endDate - System.currentTimeMillis()
        return (diff / (1000 * 60 * 60 * 24)).toInt()
    }

    fun calculateMonths(startDate: Long, endDate: Long): Int {
        val start = Calendar.getInstance().apply { timeInMillis = startDate }
        val end = Calendar.getInstance().apply { timeInMillis = endDate }
        
        var months = (end.get(Calendar.YEAR) - start.get(Calendar.YEAR)) * 12 +
                (end.get(Calendar.MONTH) - start.get(Calendar.MONTH))
        
        // If the end day is less than the start day, it's not a full month yet
        // but for rental usually any portion counts or we use days.
        // User asked for "lama dia menyewa", let's assume if it's 1 day it's at least 1 month or use a ceiling.
        // Let's use a simple month difference first.
        if (months <= 0) months = 1
        
        return months
    }

    fun calculateTotalRent(pricePerMonth: Double, startDate: Long, endDate: Long): Double {
        return pricePerMonth * calculateMonths(startDate, endDate)
    }
}
