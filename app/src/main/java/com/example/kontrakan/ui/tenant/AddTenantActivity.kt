package com.example.kontrakan.ui.tenant

import android.app.DatePickerDialog
import android.os.Bundle
import android.widget.Toast
import android.net.Uri
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.example.kontrakan.R
import com.example.kontrakan.data.local.AppDatabase
import com.example.kontrakan.data.local.entity.Tenant
import com.example.kontrakan.databinding.ActivityAddTenantBinding
import com.example.kontrakan.util.Formatter
import kotlinx.coroutines.launch
import java.util.*

class AddTenantActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAddTenantBinding
    private var startDate: Long = 0
    private var endDate: Long = 0
    private var tenantId: Int = -1
    private var ktpPhotoPath: String? = null
    private var receiptPhotoPath: String? = null

    private val pickKtpLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            ktpPhotoPath = com.example.kontrakan.util.ImageUtils.compressAndSaveImage(this, it, "ktp")
            if (ktpPhotoPath != null) {
                Toast.makeText(this, "Foto KTP berhasil disimpan", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val pickReceiptLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            receiptPhotoPath = com.example.kontrakan.util.ImageUtils.compressAndSaveImage(this, it, "receipt_main")
            if (receiptPhotoPath != null) {
                Toast.makeText(this, "Foto Kwitansi berhasil disimpan", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAddTenantBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        binding.toolbar.setNavigationOnClickListener { finish() }

        tenantId = intent.getIntExtra("TENANT_ID", -1)
        if (tenantId != -1) {
            binding.toolbar.title = "Update Penyewa"
            binding.tilInitialPayment.visibility = android.view.View.GONE
            binding.tvRemainingBalance.visibility = android.view.View.GONE
            loadTenantData()
        }

        setupDatePickers()
        setupPhotoButtons()
        setupSaveButton()
        setupPriceListeners()
    }

    private fun setupPriceListeners() {
        binding.etPrice.doAfterTextChanged { calculateRemaining() }
        binding.etInitialPayment.doAfterTextChanged { calculateRemaining() }
    }

    private fun calculateRemaining() {
        val price = binding.etPrice.text.toString().toDoubleOrNull() ?: 0.0
        val initialPayment = binding.etInitialPayment.text.toString().toDoubleOrNull() ?: 0.0
        
        if (startDate != 0L && endDate != 0L) {
            val totalRent = Formatter.calculateTotalRent(price, startDate, endDate)
            val remaining = totalRent - initialPayment
            
            val remainingText = getString(R.string.remaining_balance, Formatter.formatCurrency(remaining))
            val totalText = getString(R.string.total_rent_label, Formatter.formatCurrency(totalRent))
            binding.tvRemainingBalance.text = "$remainingText $totalText"
            
            if (remaining < 0) {
                binding.tvRemainingBalance.setTextColor(android.graphics.Color.RED)
            } else {
                binding.tvRemainingBalance.setTextColor(android.graphics.Color.parseColor("#4CAF50"))
            }
        }
    }

    private fun loadTenantData() {
        lifecycleScope.launch {
            val tenant = AppDatabase.getDatabase(this@AddTenantActivity).tenantDao().getTenantById(tenantId)
            tenant?.let {
                binding.etName.setText(it.name)
                binding.etOrigin.setText(it.origin)
                binding.etPlaceName.setText(it.placeName)
                binding.etPrice.setText(it.price.toString())
                startDate = it.startDate
                endDate = it.endDate
                ktpPhotoPath = it.ktpPhotoPath
                receiptPhotoPath = it.receiptPhotoPath
                binding.etStartDate.setText(Formatter.formatDate(startDate))
                binding.etEndDate.setText(Formatter.formatDate(endDate))
                binding.cbIsPaid.isChecked = it.isPaid
            }
        }
    }

    private fun setupPhotoButtons() {
        binding.btnKtpPhoto.setOnClickListener {
            pickKtpLauncher.launch("image/*")
        }
        binding.btnReceiptPhoto.setOnClickListener {
            pickReceiptLauncher.launch("image/*")
        }
    }

    private fun setupDatePickers() {
        val calendar = Calendar.getInstance()

        binding.etStartDate.setOnClickListener {
            DatePickerDialog(this, { _, year, month, day ->
                val selectedDate = Calendar.getInstance()
                selectedDate.set(year, month, day)
                startDate = selectedDate.timeInMillis
                binding.etStartDate.setText(Formatter.formatDate(startDate))
                calculateRemaining()
            }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
        }

        binding.etEndDate.setOnClickListener {
            DatePickerDialog(this, { _, year, month, day ->
                val selectedDate = Calendar.getInstance()
                selectedDate.set(year, month, day)
                endDate = selectedDate.timeInMillis
                binding.etEndDate.setText(Formatter.formatDate(endDate))
                calculateRemaining()
            }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show()
        }
    }

    private fun setupSaveButton() {
        binding.btnSave.setOnClickListener {
            val name = binding.etName.text.toString()
            val origin = binding.etOrigin.text.toString()
            val placeName = binding.etPlaceName.text.toString()
            val priceStr = binding.etPrice.text.toString()
            val initialPaymentStr = binding.etInitialPayment.text.toString()
            val isPaid = binding.cbIsPaid.isChecked

            if (name.isBlank() || origin.isBlank() || placeName.isBlank() || priceStr.isBlank() || startDate == 0L || endDate == 0L) {
                Toast.makeText(this, "Mohon lengkapi semua data", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val price = priceStr.toDoubleOrNull() ?: 0.0
            val initialPayment = initialPaymentStr.toDoubleOrNull() ?: 0.0
            val totalRent = Formatter.calculateTotalRent(price, startDate, endDate)

            if (initialPayment < 0) {
                Toast.makeText(this, "Pembayaran tidak boleh negatif", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (initialPayment > totalRent) {
                Toast.makeText(this, "Pembayaran tidak boleh melebihi total sewa (${Formatter.formatCurrency(totalRent)})", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val tenant = Tenant(
                id = if (tenantId != -1) tenantId else 0,
                name = name,
                origin = origin,
                ktpPhotoPath = ktpPhotoPath,
                placeName = placeName,
                price = price,
                paymentDate = System.currentTimeMillis(),
                startDate = startDate,
                endDate = endDate,
                receiptPhotoPath = receiptPhotoPath,
                isPaid = initialPayment >= totalRent || isPaid
            )

            if (tenantId != -1) {
                updateTenant(tenant)
            } else {
                saveTenant(tenant, initialPayment)
            }
        }
    }

    private fun updateTenant(tenant: Tenant) {
        lifecycleScope.launch {
            AppDatabase.getDatabase(this@AddTenantActivity).tenantDao().updateTenant(tenant)
            Toast.makeText(this@AddTenantActivity, "Data penyewa berhasil diperbarui", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun saveTenant(tenant: Tenant, initialPayment: Double) {
        lifecycleScope.launch {
            val db = AppDatabase.getDatabase(this@AddTenantActivity)
            db.tenantDao().insertTenant(tenant)
            
            // To get the inserted tenant ID, we might need to modify insertTenant to return Long
            // For now, let's fetch the latest tenant by ID (assuming auto-increment)
            val insertedTenant = db.tenantDao().getAllTenantsList().maxByOrNull { it.id }
            
            if (insertedTenant != null && initialPayment > 0) {
                val payment = com.example.kontrakan.data.local.entity.Payment(
                    tenantId = insertedTenant.id,
                    amount = initialPayment,
                    date = System.currentTimeMillis(),
                    note = "Pembayaran Awal"
                )
                db.paymentDao().insertPayment(payment)
            }

            Toast.makeText(this@AddTenantActivity, "Data penyewa berhasil disimpan", Toast.LENGTH_SHORT).show()
            finish()
        }
    }
}
