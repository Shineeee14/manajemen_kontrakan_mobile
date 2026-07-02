package com.example.kontrakan.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tenants")
data class Tenant(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val name: String,
    val origin: String,
    val ktpPhotoPath: String?,
    val placeName: String,
    val price: Double,
    val paymentDate: Long,
    val startDate: Long,
    val endDate: Long,
    val receiptPhotoPath: String?,
    val isPaid: Boolean
)
