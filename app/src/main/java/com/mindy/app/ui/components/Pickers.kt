package com.mindy.app.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import com.mindy.app.util.Dates
import java.time.LocalDate
import java.time.LocalTime

fun pickDate(context: Context, initialMillis: Long?, onPicked: (Long) -> Unit) {
    val initial = initialMillis ?: System.currentTimeMillis()
    val date = Dates.toLocalDate(initial)
    DatePickerDialog(
        context,
        { _, year, month, day ->
            onPicked(Dates.toMillis(LocalDate.of(year, month + 1, day)))
        },
        date.year,
        date.monthValue - 1,
        date.dayOfMonth
    ).show()
}

fun pickDateTime(context: Context, initialMillis: Long?, onPicked: (Long) -> Unit) {
    val initial = initialMillis ?: System.currentTimeMillis()
    val date = Dates.toLocalDate(initial)
    val time = Dates.toLocalDateTime(initial).toLocalTime()
    DatePickerDialog(
        context,
        { _, year, month, day ->
            val picked = LocalDate.of(year, month + 1, day)
            TimePickerDialog(
                context,
                { _, hour, minute ->
                    onPicked(Dates.toMillis(picked, LocalTime.of(hour, minute)))
                },
                time.hour,
                time.minute,
                false
            ).show()
        },
        date.year,
        date.monthValue - 1,
        date.dayOfMonth
    ).show()
}

fun pickTime(context: Context, hour: Int, minute: Int, onPicked: (Int, Int) -> Unit) {
    TimePickerDialog(context, { _, h, m -> onPicked(h, m) }, hour, minute, false).show()
}
