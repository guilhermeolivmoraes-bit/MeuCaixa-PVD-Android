package com.oliveira.meucaixa.view.dashboard

import android.content.ActivityNotFoundException
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.oliveira.meucaixa.R
import com.oliveira.meucaixa.databinding.FragmentDashboardBinding
import com.oliveira.meucaixa.model.util.SalesSummary
import com.oliveira.meucaixa.view.common.collectWhenStarted
import com.oliveira.meucaixa.view.common.showMessage
import com.oliveira.meucaixa.view.common.toCurrency
import com.oliveira.meucaixa.viewmodel.common.UiState
import com.oliveira.meucaixa.viewmodel.dashboard.DashboardViewModel
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DashboardFragment : Fragment(R.layout.fragment_dashboard) {

    private val viewModel: DashboardViewModel by viewModels()

    private val chooseBackupFile = registerForActivityResult(CreateDocument("application/octet-stream")) { uri ->
        // null: a pessoa desistiu de salvar.
        if (uri != null) viewModel.exportTo(uri)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val binding = FragmentDashboardBinding.bind(view)

        binding.textDate.text = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())
        binding.buttonRegisterSale.setOnClickListener { findNavController().navigate(R.id.navigation_sale) }
        binding.buttonMyProducts.setOnClickListener { findNavController().navigate(R.id.navigation_products) }
        binding.buttonReports.setOnClickListener { findNavController().navigate(R.id.navigation_reports) }
        binding.buttonBackup.setOnClickListener { askWhereToSaveBackup() }

        collectWhenStarted(viewModel.uiState) { state ->
            when (state) {
                UiState.Loading -> binding.textTodaySalesCount.setText(R.string.loading)
                UiState.Empty -> showSales(binding, SalesSummary(BigDecimal.ZERO, 0))
                is UiState.Success -> showSales(binding, state.data)
                is UiState.Error -> {
                    binding.textTodaySalesCount.text = null
                    showMessage(state.message)
                }
            }
        }
        collectWhenStarted(viewModel.isExporting) { isExporting ->
            binding.progressBackup.isVisible = isExporting
            binding.buttonBackup.isEnabled = !isExporting
            binding.textBackupTitle.setText(if (isExporting) R.string.backup_in_progress else R.string.make_backup)
        }
        collectWhenStarted(viewModel.backupResults) { showMessage(it.message) }
    }

    private fun showSales(binding: FragmentDashboardBinding, sales: SalesSummary) {
        binding.textTodaySalesValue.text = sales.total.toCurrency()
        binding.textTodaySalesCount.text =
            resources.getQuantityString(R.plurals.sales_count, sales.count, sales.count)
    }

    private fun askWhereToSaveBackup() {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        try {
            chooseBackupFile.launch("meu_caixa_$timestamp.sqlite")
        } catch (e: ActivityNotFoundException) {
            showMessage(getString(R.string.backup_failed_to_open))
        }
    }
}
