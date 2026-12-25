package com.example.ui.ai

import com.example.data.Customer
import com.example.data.DealerProfile
import com.example.data.DuePayment
import com.example.data.FormatUtils
import com.example.data.Memo
import com.example.data.Product

/**
 * Builds a compact, token-efficient summary of the dealer's live business data
 * to ground Gemini responses in real numbers from Firestore.
 */
object BusinessContextBuilder {
    fun buildSnapshot(
        profile: DealerProfile,
        products: List<Product>,
        customers: List<Customer>,
        memos: List<Memo>,
        payments: List<DuePayment>,
    ): String {
        val todayKey = FormatUtils.todayDateKey()
        val monthKey = FormatUtils.currentMonthKey()

        val todayMemos = memos.filter { it.dateKey == todayKey }
        val todayPayments = payments.filter { it.dateKey == todayKey }
        val monthMemos = memos.filter { it.monthKey == monthKey }
        val monthPayments = payments.filter { it.monthKey == monthKey }

        val todaySales = todayMemos.sumOf { it.grandTotal }
        val todayProfit = todayMemos.sumOf { it.totalProfit }
        val todayUnits = todayMemos.sumOf { it.totalUnits }
        val todayCommission = todayMemos.sumOf { it.commissionAmount }
        val todayCollected = todayMemos.sumOf { it.paidAmount } + todayPayments.sumOf { it.amount }

        val monthSales = monthMemos.sumOf { it.grandTotal }
        val monthProfit = monthMemos.sumOf { it.totalProfit }
        val monthUnits = monthMemos.sumOf { it.totalUnits }
        val monthCommission = monthMemos.sumOf { it.commissionAmount }
        val monthCollected = monthMemos.sumOf { it.paidAmount } + monthPayments.sumOf { it.amount }

        val totalStockUnits = products.sumOf { it.stockQty }
        val stockValueAtBuy = products.sumOf { it.buyPrice * it.stockQty }
        val lowStockItems = products.filter { it.lowStock }.sortedBy { it.stockQty }.take(10)
        val outOfStockItems = products.filter { it.outOfStock }.take(10)

        val totalMarketDue = customers.sumOf { it.totalDue }
        val topDueCustomers = customers
            .filter { it.totalDue > 0L }
            .sortedByDescending { it.totalDue }
            .take(10)

        val topMonthModels = monthMemos
            .flatMap { it.items }
            .groupBy { it.displayName.ifBlank { it.modelName } }
            .mapValues { (_, list) -> list.sumOf { it.quantity } to list.sumOf { it.lineTotal } }
            .entries
            .sortedByDescending { it.value.first }
            .take(10)

        val topMonthCommissionShops = monthMemos
            .filter { it.commissionAmount > 0L }
            .groupBy { it.shopLabel.ifBlank { "নগদ ক্রেতা" } }
            .mapValues { (_, list) -> list.sumOf { it.commissionAmount } }
            .entries
            .sortedByDescending { it.value }
            .take(8)

        val recentMemos = memos.take(5)

        return buildString {
            appendLine("=== ডিলারশিপের বর্তমান লাইভ হিসাব ===")
            appendLine("দোকান: ${profile.shopName.ifBlank { "আমার মোবাইল ডিলারশিপ" }}")
            appendLine("আজকের তারিখ: $todayKey | চলতি মাস: $monthKey")
            appendLine()
            appendLine("[আজকের সারসংক্ষেপ]")
            appendLine("মেমো: ${todayMemos.size}টি | বিক্রি: $todayUnits পিস | মোট বিক্রি: ৳$todaySales | নিট লাভ: ৳$todayProfit")
            appendLine("কমিশন দেয়া: ৳$todayCommission | নগদ আদায় (মেমো+বাকি জমা): ৳$todayCollected")
            appendLine()
            appendLine("[চলতি মাসের সারসংক্ষেপ]")
            appendLine("মেমো: ${monthMemos.size}টি | বিক্রি: $monthUnits পিস | মোট বিক্রি: ৳$monthSales | নিট লাভ: ৳$monthProfit")
            appendLine("মোট কমিশন দেয়া: ৳$monthCommission | মোট নগদ আদায়: ৳$monthCollected")
            if (topMonthModels.isNotEmpty()) {
                appendLine("মাসের সেরা বিক্রিত মডেলসমূহ:")
                topMonthModels.forEach { (model, stats) ->
                    appendLine("- $model: ${stats.first} পিস (৳${stats.second})")
                }
            }
            if (topMonthCommissionShops.isNotEmpty()) {
                appendLine("মাসে সবচেয়ে বেশি কমিশনপ্রাপ্ত দোকান:")
                topMonthCommissionShops.forEach { (shop, amt) ->
                    appendLine("- $shop: ৳$amt")
                }
            }
            appendLine()
            appendLine("[স্টক অবস্থা]")
            appendLine("মোট মডেল: ${products.size}টি | মোট পিস: $totalStockUnits | ক্রয়মূল্যে স্টক ভ্যালু: ৳$stockValueAtBuy")
            if (outOfStockItems.isNotEmpty()) {
                appendLine("স্টক শেষ (${outOfStockItems.size}): ${outOfStockItems.joinToString(", ") { it.displayName }}")
            }
            if (lowStockItems.isNotEmpty()) {
                appendLine("স্টক কম (${lowStockItems.size}): ${lowStockItems.joinToString(", ") { "${it.displayName} (${it.stockQty}টি বাকি)" }}")
            }
            appendLine()
            appendLine("[বাকির হিসাব]")
            appendLine("মোট ক্রেতা: ${customers.size}জন | বাজারে মোট বাকি: ৳$totalMarketDue")
            if (topDueCustomers.isNotEmpty()) {
                appendLine("শীর্ষ বকেয়া ক্রেতা:")
                topDueCustomers.forEach { c ->
                    val phonePart = if (c.phone.isNotBlank()) " | ফোন: ${c.phone}" else ""
                    appendLine("- ${c.displayTitle}: বাকি ৳${c.totalDue}$phonePart")
                }
            }
            if (recentMemos.isNotEmpty()) {
                appendLine()
                appendLine("[সাম্প্রতিক ৫টি মেমো]")
                recentMemos.forEach { m ->
                    val comm = if (m.commissionAmount > 0L) ", কমিশন ${FormatUtils.formatPercent(m.effectiveCommissionPercent)} (৳${m.commissionAmount})" else ""
                    appendLine("- ${m.memoNumber} (${m.dateKey}) ${m.shopLabel}: মোট ৳${m.grandTotal}, জমা ৳${m.paidAmount}, বাকি ৳${m.dueAmount}$comm")
                }
            }
        }
    }
}
