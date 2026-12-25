package com.example.data

import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object FormatUtils {
    private val enLocale = Locale.US
    private val dateKeyFormat = ThreadLocal.withInitial { SimpleDateFormat("yyyy-MM-dd", enLocale) }
    private val monthKeyFormat = ThreadLocal.withInitial { SimpleDateFormat("yyyy-MM", enLocale) }
    private val memoDateFormat = ThreadLocal.withInitial { SimpleDateFormat("yyyyMMdd", enLocale) }
    private val displayTimeFormat = ThreadLocal.withInitial { SimpleDateFormat("dd MMM, hh:mm a", enLocale) }
    private val displayDateFormat = ThreadLocal.withInitial { SimpleDateFormat("dd MMM yyyy", enLocale) }

    private val bnMonths = listOf(
        "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
        "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর",
    )

    fun formatTaka(amount: Long, showSign: Boolean = false): String {
        val abs = kotlin.math.abs(amount)
        val formatted = formatIndianNumbering(abs)
        return when {
            amount < 0 -> "-৳$formatted"
            showSign && amount > 0 -> "+৳$formatted"
            else -> "৳$formatted"
        }
    }

    fun formatPercent(percent: Double): String {
        val rounded = kotlin.math.round(percent * 10.0) / 10.0
        return if (rounded % 1.0 == 0.0) "${rounded.toLong()}%" else "$rounded%"
    }

    /** Formats integers with standard South Asian 3,2,2 grouping (e.g., 1,25,000). */
    fun formatIndianNumbering(value: Long): String {
        val s = value.toString()
        if (s.length <= 3) return s
        val lastThree = s.takeLast(3)
        val rest = s.dropLast(3)
        val sb = StringBuilder()
        var count = 0
        for (i in rest.length - 1 downTo 0) {
            sb.append(rest[i])
            count++
            if (count == 2 && i != 0) {
                sb.append(',')
                count = 0
            }
        }
        return sb.reverse().append(',').append(lastThree).toString()
    }

    fun todayDateKey(): String = dateKeyFormat.get()!!.format(Date())

    fun currentMonthKey(): String = monthKeyFormat.get()!!.format(Date())

    fun dateKeyFromOffset(daysOffset: Int, baseDateKey: String = todayDateKey()): String {
        val cal = parseDateKey(baseDateKey)
        cal.add(Calendar.DAY_OF_YEAR, daysOffset)
        return dateKeyFormat.get()!!.format(cal.time)
    }

    fun monthKeyFromOffset(monthsOffset: Int, baseMonthKey: String = currentMonthKey()): String {
        val parts = baseMonthKey.split("-")
        val cal = Calendar.getInstance()
        cal.set(Calendar.YEAR, parts.getOrNull(0)?.toIntOrNull() ?: cal.get(Calendar.YEAR))
        cal.set(Calendar.MONTH, (parts.getOrNull(1)?.toIntOrNull() ?: 1) - 1)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.add(Calendar.MONTH, monthsOffset)
        return monthKeyFormat.get()!!.format(cal.time)
    }

    fun formatDateKeyBn(dateKey: String): String {
        val today = todayDateKey()
        if (dateKey == today) return "আজ (${formatShortDateBn(dateKey)})"
        if (dateKey == dateKeyFromOffset(-1, today)) return "গতকাল (${formatShortDateBn(dateKey)})"
        return formatShortDateBn(dateKey)
    }

    fun formatShortDateBn(dateKey: String): String {
        val parts = dateKey.split("-")
        if (parts.size != 3) return dateKey
        val day = parts[2].toIntOrNull() ?: return dateKey
        val monthIdx = (parts[1].toIntOrNull() ?: 1) - 1
        val year = parts[0]
        val monthName = bnMonths.getOrNull(monthIdx) ?: parts[1]
        return "$day $monthName $year"
    }

    fun formatMonthKeyBn(monthKey: String): String {
        val parts = monthKey.split("-")
        if (parts.size != 2) return monthKey
        val monthIdx = (parts[1].toIntOrNull() ?: 1) - 1
        val year = parts[0]
        val monthName = bnMonths.getOrNull(monthIdx) ?: parts[1]
        return "$monthName $year"
    }

    fun formatTimestamp(timestamp: Timestamp?): String {
        val date = (timestamp ?: Timestamp.now()).toDate()
        return displayTimeFormat.get()!!.format(date)
    }

    fun formatTimestampDateOnly(timestamp: Timestamp?): String {
        val date = (timestamp ?: Timestamp.now()).toDate()
        return displayDateFormat.get()!!.format(date)
    }

    fun generateMemoNumber(existingTodayCount: Int): String {
        val datePart = memoDateFormat.get()!!.format(Date())
        val seq = (existingTodayCount + 1).toString().padStart(3, '0')
        return "MEMO-$datePart-$seq"
    }

    private fun parseDateKey(dateKey: String): Calendar {
        val cal = Calendar.getInstance()
        val parts = dateKey.split("-")
        if (parts.size == 3) {
            cal.set(
                parts[0].toIntOrNull() ?: cal.get(Calendar.YEAR),
                (parts[1].toIntOrNull() ?: 1) - 1,
                parts[2].toIntOrNull() ?: 1,
                0, 0, 0
            )
            cal.set(Calendar.MILLISECOND, 0)
        }
        return cal
    }

    fun last7DateKeys(endDateKey: String): List<String> =
        (-6..0).map { offset -> dateKeyFromOffset(offset, endDateKey) }

    fun shortDayLabel(dateKey: String): String = dateKey.takeLast(2)

    fun daysInMonthKeys(monthKey: String): List<String> {
        val parts = monthKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: return emptyList()
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: 1) - 1
        val cal = Calendar.getInstance()
        cal.set(year, month, 1, 0, 0, 0)
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        return (1..maxDay).map { day ->
            String.format(enLocale, "%04d-%02d-%02d", year, month + 1, day)
        }
    }
}
