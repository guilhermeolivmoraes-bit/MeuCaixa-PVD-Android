package com.oliveira.meucaixa.view.sales

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import com.oliveira.meucaixa.R
import com.oliveira.meucaixa.databinding.FragmentReportsBinding
import com.oliveira.meucaixa.model.util.SalesSummary
import com.oliveira.meucaixa.view.common.collectWhenStarted
import com.oliveira.meucaixa.view.common.toCurrency
import com.oliveira.meucaixa.viewmodel.common.UiState
import com.oliveira.meucaixa.viewmodel.sales.PeriodReport
import com.oliveira.meucaixa.viewmodel.sales.ReportsData
import com.oliveira.meucaixa.viewmodel.sales.ReportsViewModel
import java.math.BigDecimal

class ReportsFragment : Fragment(R.layout.fragment_reports) {

    private val viewModel: ReportsViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val binding = FragmentReportsBinding.bind(view)

        collectWhenStarted(viewModel.uiState) { state ->
            if (state is UiState.Success) showReports(binding, state.data)
            if (state is UiState.Empty) showReports(binding, NO_SALES)

            binding.textStatus.isVisible = state !is UiState.Success
            binding.textStatus.text = when (state) {
                UiState.Loading -> getString(R.string.loading)
                UiState.Empty -> getString(R.string.no_sales_this_month)
                is UiState.Error -> state.message
                is UiState.Success -> null
            }
        }
    }

    private fun showReports(binding: FragmentReportsBinding, data: ReportsData) {
        showPeriod(data.day, binding.textTodaySalesValue, binding.textTodaySalesCount, binding.textNetProfitDay)
        showPeriod(data.month, binding.textMonthSalesValue, binding.textMonthSalesCount, binding.textNetProfitMonth)
    }

    private fun showPeriod(report: PeriodReport, total: TextView, count: TextView, profit: TextView) {
        total.text = report.sales.total.toCurrency()
        count.text = resources.getQuantityString(R.plurals.sales_count, report.sales.count, report.sales.count)
        profit.text = report.netProfit.toCurrency()
    }

    private companion object {
        val NO_SALES = PeriodReport(SalesSummary(BigDecimal.ZERO, 0), BigDecimal.ZERO).let { ReportsData(it, it) }
    }
}
