package com.example.kontrakan.ui.detail

import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.example.kontrakan.data.local.AppDatabase
import android.view.Menu
import android.view.MenuItem
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.kontrakan.data.local.entity.Payment
import com.example.kontrakan.data.local.entity.Tenant
import com.example.kontrakan.databinding.ActivityDetailTenantBinding
import com.example.kontrakan.databinding.DialogAddPaymentBinding
import com.example.kontrakan.databinding.DialogViewPhotoBinding
import com.example.kontrakan.ui.tenant.AddTenantActivity
import com.example.kontrakan.util.Formatter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import android.graphics.BitmapFactory

import androidx.core.widget.doAfterTextChanged

class DetailTenantActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDetailTenantBinding
    private lateinit var paymentAdapter: PaymentAdapter
    private var tenantId: Int = -1
    private var currentTenant: Tenant? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDetailTenantBinding.inflate(layoutInflater)
        setContentView(binding.root)

        tenantId = intent.getIntExtra("TENANT_ID", -1)
        if (tenantId == -1) {
            finish()
            return
        }

        setSupportActionBar(binding.toolbar)
        binding.toolbar.setNavigationOnClickListener { finish() }

        setupRecyclerView()
        loadTenantData()
        loadPaymentData()
        setupButtons()
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(com.example.kontrakan.R.menu.menu_detail, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            com.example.kontrakan.R.id.action_edit -> {
                val intent = Intent(this, AddTenantActivity::class.java)
                intent.putExtra("TENANT_ID", tenantId)
                startActivity(intent)
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun setupRecyclerView() {
        paymentAdapter = PaymentAdapter { payment ->
            generateAndSharePaymentPdf(payment)
        }
        binding.rvPayments.apply {
            layoutManager = LinearLayoutManager(this@DetailTenantActivity)
            adapter = paymentAdapter
        }
    }

    private fun loadTenantData() {
        lifecycleScope.launch {
            AppDatabase.getDatabase(this@DetailTenantActivity).tenantDao().getTenantById(tenantId).let {
                currentTenant = it
                it?.let { displayTenant(it) }
            }
        }
    }

    private fun loadPaymentData() {
        lifecycleScope.launch {
            AppDatabase.getDatabase(this@DetailTenantActivity).paymentDao().getPaymentsByTenantId(tenantId).collect { payments ->
                paymentAdapter.submitList(payments)
                updateTotalPaid(payments)
            }
        }
    }

    private fun updateTotalPaid(payments: List<Payment>) {
        val total = payments.sumOf { it.amount }
        binding.tvDetailPaidAmount.text = "Sudah Dibayar: ${Formatter.formatCurrency(total)}"
    }

    private fun displayTenant(tenant: Tenant) {
        binding.tvDetailName.text = tenant.name
        binding.tvDetailOrigin.text = "Asal: ${tenant.origin}"
        binding.tvDetailPlace.text = "Tempat: ${tenant.placeName}"
        
        val totalRent = Formatter.calculateTotalRent(tenant.price, tenant.startDate, tenant.endDate)
        binding.tvDetailPrice.text = "Harga Sewa Perbulan: ${Formatter.formatCurrency(tenant.price)} (Total: ${Formatter.formatCurrency(totalRent)})"
        binding.tvDetailDates.text = "Periode: ${Formatter.formatDate(tenant.startDate)} - ${Formatter.formatDate(tenant.endDate)}"
        
        val days = Formatter.calculateDaysRemaining(tenant.endDate)
        binding.tvDetailRemaining.text = "Sisa Waktu: $days Hari"
        
        binding.tvDetailStatus.text = if (tenant.isPaid) "LUNAS" else "BELUM LUNAS"
        binding.tvDetailStatus.setBackgroundResource(if (tenant.isPaid) com.example.kontrakan.R.drawable.bg_status_paid else com.example.kontrakan.R.drawable.bg_status_unpaid)

        binding.btnViewKtp.isEnabled = !tenant.ktpPhotoPath.isNullOrEmpty()
        binding.btnViewReceipt.isEnabled = !tenant.receiptPhotoPath.isNullOrEmpty()
    }

    private fun setupButtons() {
        binding.btnGenerateNota.setOnClickListener {
            currentTenant?.let { generateAndSharePdf(it) }
        }

        binding.btnAddPayment.setOnClickListener {
            showAddPaymentDialog()
        }

        binding.btnDelete.setOnClickListener {
            showDeleteDialog()
        }

        binding.btnViewKtp.setOnClickListener {
            currentTenant?.ktpPhotoPath?.let { showPhotoDialog(it, "Foto KTP") }
        }

        binding.btnViewReceipt.setOnClickListener {
            currentTenant?.receiptPhotoPath?.let { showPhotoDialog(it, "Foto Kwitansi") }
        }
    }

    private fun showPhotoDialog(path: String, title: String) {
        val dialogBinding = DialogViewPhotoBinding.inflate(layoutInflater)
        val bitmap = BitmapFactory.decodeFile(path)
        if (bitmap != null) {
            dialogBinding.ivPhoto.setImageBitmap(bitmap)
            AlertDialog.Builder(this)
                .setTitle(title)
                .setView(dialogBinding.root)
                .setPositiveButton("Tutup", null)
                .show()
        } else {
            Toast.makeText(this, "Gagal memuat foto", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showAddPaymentDialog() {
        val tenant = currentTenant ?: return
        if (tenant.isPaid) {
            Toast.makeText(this, "Status sudah LUNAS", Toast.LENGTH_SHORT).show()
            return
        }

        val dialogBinding = DialogAddPaymentBinding.inflate(layoutInflater)
        val totalRent = Formatter.calculateTotalRent(tenant.price, tenant.startDate, tenant.endDate)
        
        lifecycleScope.launch {
            val payments = AppDatabase.getDatabase(this@DetailTenantActivity).paymentDao().getPaymentsByTenantId(tenantId).first()
            val currentTotal = payments.sumOf { it.amount }
            val initialRemaining = totalRent - currentTotal
            dialogBinding.tvRemainingBalanceDialog.text = getString(com.example.kontrakan.R.string.remaining_dialog, Formatter.formatCurrency(initialRemaining))

            dialogBinding.etPaymentAmount.doAfterTextChanged {
                val input = it.toString().toDoubleOrNull() ?: 0.0
                val remaining = initialRemaining - input
                dialogBinding.tvRemainingBalanceDialog.text = getString(com.example.kontrakan.R.string.remaining_dialog, Formatter.formatCurrency(remaining))
                if (remaining < 0) {
                    dialogBinding.tvRemainingBalanceDialog.setTextColor(Color.RED)
                } else {
                    dialogBinding.tvRemainingBalanceDialog.setTextColor(Color.parseColor("#4CAF50"))
                }
            }

            AlertDialog.Builder(this@DetailTenantActivity)
                .setView(dialogBinding.root)
                .setPositiveButton("Simpan") { _, _ ->
                    val amountStr = dialogBinding.etPaymentAmount.text.toString()
                    val note = dialogBinding.etPaymentNote.text.toString()
                    
                    if (amountStr.isNotBlank()) {
                        val amount = amountStr.toDoubleOrNull() ?: 0.0
                        val newTotal = currentTotal + amount

                        if (amount <= 0) {
                            Toast.makeText(this@DetailTenantActivity, "Pembayaran harus lebih dari 0", Toast.LENGTH_SHORT).show()
                        } else if (newTotal > totalRent + 1) { // Allowance for rounding
                            Toast.makeText(this@DetailTenantActivity, "Total pembayaran tidak boleh melebihi total sewa (${Formatter.formatCurrency(totalRent)})", Toast.LENGTH_LONG).show()
                        } else {
                            if (newTotal >= totalRent - 1) {
                                showLunasConfirmationDialog(amount, note)
                            } else {
                                savePayment(amount, note, false)
                            }
                        }
                    }
                }
                .setNegativeButton("Batal", null)
                .show()
        }
    }

    private fun showLunasConfirmationDialog(amount: Double, note: String) {
        AlertDialog.Builder(this)
            .setTitle("Konfirmasi Pelunasan")
            .setMessage("Pembayaran ini akan melunasi seluruh tagihan. Lanjutkan?")
            .setPositiveButton("Ya, Lunaskan") { _, _ ->
                savePayment(amount, note, true)
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun savePayment(amount: Double, note: String, isFullPayment: Boolean) {
        lifecycleScope.launch {
            val db = AppDatabase.getDatabase(this@DetailTenantActivity)
            val payment = Payment(
                tenantId = tenantId,
                amount = amount,
                date = System.currentTimeMillis(),
                note = note
            )
            db.paymentDao().insertPayment(payment)
            
            if (isFullPayment) {
                currentTenant?.let {
                    val updatedTenant = it.copy(isPaid = true)
                    db.tenantDao().updateTenant(updatedTenant)
                    currentTenant = updatedTenant
                    displayTenant(updatedTenant)
                }
            }

            Toast.makeText(this@DetailTenantActivity, "Pembayaran berhasil dicatat", Toast.LENGTH_SHORT).show()
        }
    }

    private fun generateAndSharePaymentPdf(payment: Payment) {
        val tenant = currentTenant ?: return
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(300, 400, 1).create()
        val page = pdfDocument.startPage(pageInfo)
        val canvas: Canvas = page.canvas
        val paint = Paint()

        paint.color = Color.BLACK
        paint.textSize = 14f
        paint.isFakeBoldText = true
        canvas.drawText("KWITANSI PEMBAYARAN", 60f, 40f, paint)

        paint.isFakeBoldText = false
        paint.textSize = 10f
        
        // Watermark
        val watermarkPaint = Paint().apply {
            color = Color.LTGRAY
            alpha = 30
            textSize = 40f
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        canvas.save()
        canvas.rotate(-45f, 150f, 200f)
        canvas.drawText("KONTRAKAN APP", 150f, 200f, watermarkPaint)
        canvas.restore()

        var yPos = 80f
        val lineSpacing = 20f

        canvas.drawText("Diterima Dari: ${tenant.name}", 20f, yPos, paint); yPos += lineSpacing
        canvas.drawText("Untuk: ${tenant.placeName}", 20f, yPos, paint); yPos += lineSpacing
        canvas.drawText("Harga Sewa/Bulan: ${Formatter.formatCurrency(tenant.price)}", 20f, yPos, paint); yPos += lineSpacing
        canvas.drawText("Keterangan: ${payment.note}", 20f, yPos, paint); yPos += lineSpacing
        canvas.drawText("Jumlah: ${Formatter.formatCurrency(payment.amount)}", 20f, yPos, paint); yPos += lineSpacing
        canvas.drawText("Tanggal: ${Formatter.formatDate(payment.date)}", 20f, yPos, paint); yPos += 150f
        
        canvas.drawText("Dicetak pada: ${Formatter.formatDate(System.currentTimeMillis())}", 20f, yPos, paint)

        pdfDocument.finishPage(page)

        val file = File(cacheDir, "Kwitansi_${tenant.name.replace(" ", "_")}_${payment.id}.pdf")
        try {
            pdfDocument.writeTo(FileOutputStream(file))
            shareFile(file)
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "Gagal membuat PDF", Toast.LENGTH_SHORT).show()
        } finally {
            pdfDocument.close()
        }
    }

    private fun generateAndSharePdf(tenant: Tenant) {
        lifecycleScope.launch {
            val payments = AppDatabase.getDatabase(this@DetailTenantActivity).paymentDao().getPaymentsByTenantId(tenantId).first()
            createTenantPdf(tenant, payments)
        }
    }

    private fun createTenantPdf(tenant: Tenant, payments: List<Payment>) {
        val pdfDocument = PdfDocument()
        val pageWidth = 595 // A4 width in points
        val pageHeight = 842 // A4 height in points
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = pdfDocument.startPage(pageInfo)
        val canvas: Canvas = page.canvas
        val paint = Paint()
        val titlePaint = Paint().apply {
            color = Color.BLACK
            textSize = 20f
            isFakeBoldText = true
        }
        val headerPaint = Paint().apply {
            color = Color.BLACK
            textSize = 12f
            isFakeBoldText = true
        }
        val textPaint = Paint().apply {
            color = Color.BLACK
            textSize = 12f
        }
        val linePaint = Paint().apply {
            color = Color.LTGRAY
            strokeWidth = 1f
        }

        // Watermark
        val watermarkPaint = Paint().apply {
            color = Color.LTGRAY
            alpha = 30
            textSize = 60f
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        canvas.save()
        canvas.rotate(-45f, pageWidth / 2f, pageHeight / 2f)
        canvas.drawText("KONTRAKAN APP - OFFICIAL", pageWidth / 2f, pageHeight / 2f, watermarkPaint)
        canvas.drawText("DATA VALID & TERVERIFIKASI", pageWidth / 2f, (pageHeight / 2f) + 80f, watermarkPaint)
        canvas.restore()

        var yPos = 50f
        canvas.drawText("LAPORAN DATA PENYEWA", 180f, yPos, titlePaint)
        yPos += 40f

        canvas.drawLine(50f, yPos, 545f, yPos, linePaint)
        yPos += 25f

        // Info Penyewa
        canvas.drawText("Nama Penyewa:", 50f, yPos, headerPaint)
        canvas.drawText(tenant.name, 200f, yPos, textPaint)
        yPos += 20f
        canvas.drawText("Asal:", 50f, yPos, headerPaint)
        canvas.drawText(tenant.origin, 200f, yPos, textPaint)
        yPos += 20f
        canvas.drawText("Tempat Sewa:", 50f, yPos, headerPaint)
        canvas.drawText(tenant.placeName, 200f, yPos, textPaint)
        yPos += 20f
        canvas.drawText("Periode Sewa:", 50f, yPos, headerPaint)
        canvas.drawText("${Formatter.formatDate(tenant.startDate)} - ${Formatter.formatDate(tenant.endDate)}", 200f, yPos, textPaint)
        yPos += 20f
        
        canvas.drawText("Harga Sewa/Bulan:", 50f, yPos, headerPaint)
        canvas.drawText(Formatter.formatCurrency(tenant.price), 200f, yPos, textPaint)
        yPos += 20f
        
        val totalRent = Formatter.calculateTotalRent(tenant.price, tenant.startDate, tenant.endDate)
        canvas.drawText("Total Biaya Sewa:", 50f, yPos, headerPaint)
        canvas.drawText(Formatter.formatCurrency(totalRent), 200f, yPos, textPaint)
        yPos += 20f
        
        val totalPaid = payments.sumOf { it.amount }
        canvas.drawText("Total Dibayar:", 50f, yPos, headerPaint)
        canvas.drawText(Formatter.formatCurrency(totalPaid), 200f, yPos, textPaint)
        yPos += 20f
        
        canvas.drawText("Sisa Pembayaran:", 50f, yPos, headerPaint)
        canvas.drawText(Formatter.formatCurrency(totalRent - totalPaid), 200f, yPos, textPaint)
        yPos += 20f
        
        canvas.drawText("Status:", 50f, yPos, headerPaint)
        canvas.drawText(if (tenant.isPaid) "LUNAS" else "BELUM LUNAS", 200f, yPos, textPaint)
        yPos += 40f

        // Tabel Riwayat
        canvas.drawLine(50f, yPos, 545f, yPos, linePaint)
        yPos += 20f
        canvas.drawText("RIWAYAT PEMBAYARAN", 50f, yPos, headerPaint)
        yPos += 15f

        // Table Header
        paint.color = Color.parseColor("#EEEEEE")
        canvas.drawRect(50f, yPos, 545f, yPos + 25f, paint)
        canvas.drawText("No", 60f, yPos + 18f, headerPaint)
        canvas.drawText("Tanggal", 100f, yPos + 18f, headerPaint)
        canvas.drawText("Keterangan", 220f, yPos + 18f, headerPaint)
        canvas.drawText("Jumlah", 450f, yPos + 18f, headerPaint)
        yPos += 25f

        payments.forEachIndexed { index, payment ->
            canvas.drawText("${index + 1}", 60f, yPos + 18f, textPaint)
            canvas.drawText(Formatter.formatDate(payment.date), 100f, yPos + 18f, textPaint)
            canvas.drawText(payment.note, 220f, yPos + 18f, textPaint)
            canvas.drawText(Formatter.formatCurrency(payment.amount), 450f, yPos + 18f, textPaint)
            yPos += 25f
            canvas.drawLine(50f, yPos, 545f, yPos, linePaint)
        }

        yPos += 50f
        canvas.drawText("Dicetak pada: ${Formatter.formatDate(System.currentTimeMillis())}", 50f, yPos, textPaint)

        pdfDocument.finishPage(page)

        val file = File(cacheDir, "Laporan_${tenant.name.replace(" ", "_")}.pdf")
        try {
            pdfDocument.writeTo(FileOutputStream(file))
            shareFile(file)
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "Gagal membuat PDF", Toast.LENGTH_SHORT).show()
        } finally {
            pdfDocument.close()
        }
    }

    private fun shareFile(file: File) {
        val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, "Bagikan Nota PDF"))
    }

    private fun showDeleteDialog() {
        AlertDialog.Builder(this)
            .setTitle("Hapus Data")
            .setMessage("Apakah Anda yakin ingin menghapus data penyewa ini?")
            .setPositiveButton("Hapus") { _, _ ->
                deleteTenant()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun deleteTenant() {
        lifecycleScope.launch {
            currentTenant?.let {
                AppDatabase.getDatabase(this@DetailTenantActivity).tenantDao().deleteTenant(it)
                Toast.makeText(this@DetailTenantActivity, "Data dihapus", Toast.LENGTH_SHORT).show()
                finish()
            }
        }
    }
}
