package com.example.kontrakan

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.work.*
import com.example.kontrakan.data.local.AppDatabase
import com.example.kontrakan.databinding.ActivityMainBinding
import com.example.kontrakan.ui.tenant.AddTenantActivity
import com.example.kontrakan.ui.tenant.TenantAdapter
import com.example.kontrakan.ui.detail.DetailTenantActivity
import com.example.kontrakan.worker.NotificationWorker
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var adapter: TenantAdapter

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            setupWorkManager()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupRecyclerView()
        setupFab()
        checkNotificationPermission()
        observeTenants()
    }

    private fun checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                setupWorkManager()
            }
        } else {
            setupWorkManager()
        }
    }

    private fun setupRecyclerView() {
        adapter = TenantAdapter { tenant ->
            val intent = Intent(this, DetailTenantActivity::class.java)
            intent.putExtra("TENANT_ID", tenant.id)
            startActivity(intent)
        }
        binding.rvTenants.layoutManager = LinearLayoutManager(this)
        binding.rvTenants.adapter = adapter
    }

    private fun setupFab() {
        binding.fabAdd.setOnClickListener {
            startActivity(Intent(this, AddTenantActivity::class.java))
        }
    }

    private fun setupWorkManager() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.NOT_REQUIRED)
            .build()

        val workRequest = PeriodicWorkRequestBuilder<NotificationWorker>(1, TimeUnit.DAYS)
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(applicationContext).enqueueUniquePeriodicWork(
            "TenantExpiryWork",
            ExistingPeriodicWorkPolicy.KEEP,
            workRequest
        )
    }

    private fun observeTenants() {
        lifecycleScope.launch {
            AppDatabase.getDatabase(this@MainActivity).tenantDao().getAllTenants().collect { tenants ->
                adapter.submitList(tenants)
            }
        }
    }
}
