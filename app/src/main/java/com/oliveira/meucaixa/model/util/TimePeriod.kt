package com.oliveira.meucaixa.model.util

import java.util.Calendar

/** Intervalo em epoch ms: inclui [start] e exclui [end]. */
data class TimePeriod(val start: Long, val end: Long) {

    companion object {
        fun dayOf(moment: Calendar = Calendar.getInstance()): TimePeriod =
            startingAt(moment.atMidnight(), Calendar.DAY_OF_YEAR)

        fun monthOf(moment: Calendar = Calendar.getInstance()): TimePeriod =
            startingAt(moment.atMidnight().apply { set(Calendar.DAY_OF_MONTH, 1) }, Calendar.MONTH)

        private fun startingAt(start: Calendar, field: Int): TimePeriod {
            val end = (start.clone() as Calendar).apply { add(field, 1) }
            return TimePeriod(start.timeInMillis, end.timeInMillis)
        }

        private fun Calendar.atMidnight(): Calendar = (clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }
}
