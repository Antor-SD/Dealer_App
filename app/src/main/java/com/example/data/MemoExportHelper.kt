package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

data class ModelDateBreakdown(
    val modelName: String,
    val totalQty: Long,
    val totalSales: Long,
    val totalProfit: Long,
    val qtyByDate: Map<String, Long>,
)

object MemoExportHelper {

    fun buildMemoShareText(memo: Memo, profile: DealerProfile): String = buildString {
        appendLine("══════════════════")
        appendLine(profile.shopName.ifBlank { "ডিলার খাতা" })
        if (profile.phone.isNotBlank()) appendLine("ফোন: ${profile.phone}")
        if (profile.address.isNotBlank()) appendLine(profile.address)
        appendLine("══════════════════")
        appendLine("মেমো নং: ${memo.memoNumber}")
        appendLine("তারিখ: ${FormatUtils.formatShortDateBn(memo.dateKey)}")
        appendLine("ক্রেতা: ${memo.customerName}")
        if (memo.customerShopName.isNotBlank()) appendLine("দোকান: ${memo.customerShopName}")
        if (memo.customerPhone.isNotBlank()) appendLine("মোবাইল: ${memo.customerPhone}")
        appendLine("------------------")
        memo.items.forEachIndexed { idx, item ->
            appendLine("${idx + 1}. ${item.displayName}")
            appendLine("   ${item.quantity} টি x ${FormatUtils.formatTaka(item.unitSellPrice)} = ${FormatUtils.formatTaka(item.lineTotal)}")
        }
        appendLine("------------------")
        appendLine("সাবটোটাল: ${FormatUtils.formatTaka(memo.subtotal)}")
        if (memo.discount > 0) {
            appendLine("কমিশন (${FormatUtils.formatPercent(memo.effectiveCommissionPercent)}): -${FormatUtils.formatTaka(memo.discount)}")
        }
        appendLine("মোট বিল: ${FormatUtils.formatTaka(memo.grandTotal)}")
        appendLine("নগদ জমা: ${FormatUtils.formatTaka(memo.paidAmount)}")
        appendLine("বাকি: ${FormatUtils.formatTaka(memo.dueAmount)}")
        if (memo.note.isNotBlank()) appendLine("নোট: ${memo.note}")
        appendLine("══════════════════")
        appendLine("ধন্যবাদ! (ডিলার খাতা)")
    }

    fun shareText(context: Context, subject: String, text: String): Result<Unit> = runCatching {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, subject))
    }

    /** Generates a clean PDF receipt into cache/memos/ and shares via FileProvider (zero storage permissions). */
    fun shareMemoPdf(context: Context, memo: Memo, profile: DealerProfile): Result<Unit> = runCatching {
        val dir = File(context.cacheDir, "memos").apply { mkdirs() }
        val safeName = memo.memoNumber.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(dir, "$safeName.pdf")

        val doc = PdfDocument()
        val pageHeight = (460 + memo.items.size * 34).coerceAtLeast(620)
        val pageInfo = PdfDocument.PageInfo.Builder(420, pageHeight, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val headerBg = Paint().apply { color = Color.parseColor("#0D4F4B") }
        canvas.drawRect(0f, 0f, 420f, 92f, headerBg)

        val whiteTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D5EBE7")
            textSize = 11f
        }
        val darkText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#10201E")
            textSize = 11f
        }
        val boldText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#10201E")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4F6460")
            textSize = 10f
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#DCE6E2")
            strokeWidth = 1f
        }

        canvas.drawText(profile.shopName.ifBlank { "Dealer Khata" }, 24f, 36f, whiteTitle)
        if (profile.phone.isNotBlank()) canvas.drawText("Tel: ${profile.phone}", 24f, 56f, whiteSub)
        if (profile.address.isNotBlank()) canvas.drawText(profile.address, 24f, 74f, whiteSub)

        var y = 120f
        canvas.drawText("Memo: ${memo.memoNumber}", 24f, y, boldText)
        canvas.drawText("Date: ${memo.dateKey}", 290f, y, darkText)
        y += 22f
        canvas.drawText("Customer: ${memo.customerName}", 24f, y, darkText)
        if (memo.customerPhone.isNotBlank()) {
            canvas.drawText("Phone: ${memo.customerPhone}", 260f, y, darkText)
        }
        y += 14f
        canvas.drawLine(24f, y, 396f, y, linePaint)
        y += 20f

        canvas.drawText("Item", 24f, y, mutedText)
        canvas.drawText("Qty", 230f, y, mutedText)
        canvas.drawText("Rate", 278f, y, mutedText)
        canvas.drawText("Total", 344f, y, mutedText)
        y += 10f
        canvas.drawLine(24f, y, 396f, y, linePaint)
        y += 20f

        for (item in memo.items) {
            val label = item.displayName.take(30)
            canvas.drawText(label, 24f, y, darkText)
            canvas.drawText(item.quantity.toString(), 234f, y, darkText)
            canvas.drawText("Tk ${item.unitSellPrice}", 272f, y, darkText)
            canvas.drawText("Tk ${item.lineTotal}", 338f, y, boldText)
            y += 26f
        }

        canvas.drawLine(24f, y, 396f, y, linePaint)
        y += 24f
        canvas.drawText("Subtotal", 240f, y, darkText)
        canvas.drawText("Tk ${memo.subtotal}", 330f, y, darkText)
        y += 18f
        if (memo.discount > 0) {
            val pct = FormatUtils.formatPercent(memo.effectiveCommissionPercent)
            canvas.drawText("Commission ($pct)", 215f, y, darkText)
            canvas.drawText("-Tk ${memo.discount}", 330f, y, darkText)
            y += 18f
        }
        canvas.drawText("Grand Total", 240f, y, boldText)
        canvas.drawText("Tk ${memo.grandTotal}", 330f, y, boldText)
        y += 20f
        canvas.drawText("Paid", 240f, y, darkText)
        canvas.drawText("Tk ${memo.paidAmount}", 330f, y, darkText)
        y += 20f
        val duePaint = Paint(boldText).apply {
            color = if (memo.dueAmount > 0) Color.parseColor("#C44536") else Color.parseColor("#147A56")
        }
        canvas.drawText("Due / Baki", 240f, y, duePaint)
        canvas.drawText("Tk ${memo.dueAmount}", 330f, y, duePaint)

        y += 40f
        canvas.drawText("Prices locked at sale date. Thank you!", 24f, y, mutedText)

        doc.finishPage(page)
        FileOutputStream(file).use { out -> doc.writeTo(out) }
        doc.close()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, memo.memoNumber)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "মেমো PDF শেয়ার করুন"))
    }

    /** Writes UTF-8 text (JSON/CSV) to a user-selected Storage Access Framework document URI. */
    fun writeTextToUri(context: Context, uri: Uri, content: String): Result<Unit> = runCatching {
        val stream = context.contentResolver.openOutputStream(uri)
            ?: error("ফাইল সংরক্ষণ করা যায়নি।")
        stream.use { out ->
            out.write(content.toByteArray(Charsets.UTF_8))
            out.flush()
        }
    }

    /** Builds a complete, structured JSON backup of all dealership records. */
    fun buildFullBackupJson(
        profile: DealerProfile,
        products: List<Product>,
        customers: List<Customer>,
        memos: List<Memo>,
        payments: List<DuePayment>,
    ): String {
        val root = JSONObject().apply {
            put("app", "Dealer Khata")
            put("version", 1)
            put("exportedAt", FormatUtils.todayDateKey())
            put("profile", JSONObject().apply {
                put("shopName", profile.shopName)
                put("ownerName", profile.ownerName)
                put("phone", profile.phone)
                put("address", profile.address)
            })
            put("products", JSONArray().apply {
                products.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id)
                        put("brand", p.brand)
                        put("modelName", p.modelName)
                        put("variant", p.variant)
                        put("buyPrice", p.buyPrice)
                        put("sellPrice", p.sellPrice)
                        put("stockQty", p.stockQty)
                        put("lowStockThreshold", p.lowStockThreshold)
                    })
                }
            })
            put("customers", JSONArray().apply {
                customers.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("name", c.name)
                        put("shopName", c.shopName)
                        put("phone", c.phone)
                        put("address", c.address)
                        put("totalPurchase", c.totalPurchase)
                        put("totalDue", c.totalDue)
                    })
                }
            })
            put("memos", JSONArray().apply {
                memos.forEach { m ->
                    put(JSONObject().apply {
                        put("id", m.id)
                        put("memoNumber", m.memoNumber)
                        put("dateKey", m.dateKey)
                        put("monthKey", m.monthKey)
                        put("customerId", m.customerId)
                        put("customerName", m.customerName)
                        put("customerShopName", m.customerShopName)
                        put("customerPhone", m.customerPhone)
                        put("totalUnits", m.totalUnits)
                        put("subtotal", m.subtotal)
                        put("commissionPercent", m.effectiveCommissionPercent)
                        put("commissionAmount", m.discount)
                        put("discount", m.discount)
                        put("grandTotal", m.grandTotal)
                        put("paidAmount", m.paidAmount)
                        put("dueAmount", m.dueAmount)
                        put("totalProfit", m.totalProfit)
                        put("note", m.note)
                        put("items", JSONArray().apply {
                            m.items.forEach { itItem ->
                                put(JSONObject().apply {
                                    put("productId", itItem.productId)
                                    put("brand", itItem.brand)
                                    put("modelName", itItem.modelName)
                                    put("variant", itItem.variant)
                                    put("unitBuyPrice", itItem.unitBuyPrice)
                                    put("unitSellPrice", itItem.unitSellPrice)
                                    put("quantity", itItem.quantity)
                                    put("lineTotal", itItem.lineTotal)
                                    put("lineProfit", itItem.lineProfit)
                                })
                            }
                        })
                    })
                }
            })
            put("payments", JSONArray().apply {
                payments.forEach { pay ->
                    put(JSONObject().apply {
                        put("id", pay.id)
                        put("customerId", pay.customerId)
                        put("customerName", pay.customerName)
                        put("amount", pay.amount)
                        put("method", pay.method)
                        put("note", pay.note)
                        put("dateKey", pay.dateKey)
                        put("monthKey", pay.monthKey)
                    })
                }
            })
        }
        return root.toString(2)
    }

    /** Builds a UTF-8 BOM CSV file of all sales memo line items (opens cleanly in Excel with Bengali). */
    fun buildSalesCsv(memos: List<Memo>): String = buildString {
        append('\uFEFF')
        appendLine("Date,MemoNo,Customer,ShopName,Phone,Brand,Model,Variant,Qty,BuyPrice,SellPrice,LineTotal,LineProfit,CommissionPercent,CommissionAmount,MemoPaid,MemoDue,Note")
        memos.forEach { m ->
            m.items.forEach { item ->
                appendLine(
                    listOf(
                        m.dateKey,
                        m.memoNumber,
                        m.customerName,
                        m.customerShopName,
                        m.customerPhone,
                        item.brand,
                        item.modelName,
                        item.variant,
                        item.quantity.toString(),
                        item.unitBuyPrice.toString(),
                        item.unitSellPrice.toString(),
                        item.lineTotal.toString(),
                        item.lineProfit.toString(),
                        FormatUtils.formatPercent(m.effectiveCommissionPercent),
                        m.discount.toString(),
                        m.paidAmount.toString(),
                        m.dueAmount.toString(),
                        m.note,
                    ).joinToString(",") { csvCell(it) }
                )
            }
        }
    }

    /** Builds a UTF-8 BOM CSV file of all commissions paid in a given month. */
    fun buildMonthlyCommissionCsv(commissionMemos: List<Memo>): String = buildString {
        append('\uFEFF')
        appendLine("Date,MemoNo,ShopName,CustomerName,Phone,Subtotal,CommissionPercent,CommissionAmount,GrandTotal")
        commissionMemos.forEach { m ->
            appendLine(
                listOf(
                    m.dateKey,
                    m.memoNumber,
                    m.shopLabel,
                    m.customerName,
                    m.customerPhone,
                    m.subtotal.toString(),
                    FormatUtils.formatPercent(m.effectiveCommissionPercent),
                    m.discount.toString(),
                    m.grandTotal.toString(),
                ).joinToString(",") { csvCell(it) }
            )
        }
    }

    /** Builds a UTF-8 BOM CSV matrix showing each model's sold quantity per date in a month. */
    fun buildMonthlyModelMatrixCsv(
        monthKey: String,
        rows: List<ModelDateBreakdown>,
        dates: List<String>,
    ): String = buildString {
        append('\uFEFF')
        val header = buildList {
            add("Model")
            addAll(dates.map { it.takeLast(2) + "/" + monthKey.takeLast(2) })
            add("TotalQty")
            add("TotalSales")
            add("TotalProfit")
        }
        appendLine(header.joinToString(",") { csvCell(it) })
        rows.forEach { row ->
            val cols = buildList {
                add(row.modelName)
                addAll(dates.map { dk -> (row.qtyByDate[dk] ?: 0L).toString() })
                add(row.totalQty.toString())
                add(row.totalSales.toString())
                add(row.totalProfit.toString())
            }
            appendLine(cols.joinToString(",") { csvCell(it) })
        }
    }

    private fun csvCell(raw: String): String {
        val escaped = raw.replace("\"", "\"\"")
        return if (escaped.contains(',') || escaped.contains('"') || escaped.contains('\n') || escaped.contains('\r')) {
            "\"$escaped\""
        } else {
            escaped
        }
    }
}
