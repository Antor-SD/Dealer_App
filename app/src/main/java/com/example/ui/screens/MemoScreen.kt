package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Customer
import com.example.data.DealerProfile
import com.example.data.FormatUtils
import com.example.data.Memo
import com.example.data.MemoExportHelper
import com.example.data.NewMemoItemInput
import com.example.data.Product
import com.example.ui.components.EmptyLedgerView
import com.example.ui.components.StatusPill
import com.example.ui.theme.DealerTheme

@Composable
fun MemoScreen(
    profile: DealerProfile,
    products: List<Product>,
    customers: List<Customer>,
    memos: List<Memo>,
    isBusy: Boolean,
    openCreateInitially: Boolean,
    selectedMemo: Memo?,
    onSelectMemo: (Memo?) -> Unit,
    onConsumeCreateTrigger: () -> Unit,
    onCreateMemo: (
        existingCustomerId: String?,
        customerName: String,
        customerShopName: String,
        customerPhone: String,
        customerAddress: String,
        items: List<NewMemoItemInput>,
        discount: Long,
        commissionPercent: Double,
        paidAmount: Long,
        note: String,
    ) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCreate by remember { mutableStateOf(openCreateInitially) }
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("ALL") } // ALL, DUE, PAID

    LaunchedEffect(openCreateInitially) {
        if (openCreateInitially) {
            showCreate = true
            onConsumeCreateTrigger()
        }
    }

    if (selectedMemo != null) {
        BackHandler { onSelectMemo(null) }
        MemoDetailView(
            memo = selectedMemo,
            profile = profile,
            onBack = { onSelectMemo(null) },
            modifier = modifier,
        )
        return
    }

    if (showCreate) {
        BackHandler { showCreate = false }
        CreateMemoView(
            products = products,
            customers = customers,
            isBusy = isBusy,
            onCancel = { showCreate = false },
            onSubmit = { custId, name, shop, phone, addr, items, discount, commPct, paid, note ->
                onCreateMemo(custId, name, shop, phone, addr, items, discount, commPct, paid, note)
                showCreate = false
            },
            modifier = modifier,
        )
        return
    }

    val dueCount = remember(memos) { memos.count { it.dueAmount > 0 } }
    val paidCount = remember(memos) { memos.count { it.dueAmount == 0L } }

    val filtered = remember(memos, search, filter) {
        val q = search.trim()
        memos.filter { memo ->
            val matchSearch = q.isEmpty() ||
                memo.customerName.contains(q, true) ||
                memo.memoNumber.contains(q, true) ||
                memo.customerPhone.contains(q, true)
            val matchFilter = when (filter) {
                "DUE" -> memo.dueAmount > 0
                "PAID" -> memo.dueAmount == 0L
                else -> true
            }
            matchSearch && matchFilter
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreate = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("create_memo_fab"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "নতুন মেমো তৈরি করুন")
            }
        },
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            val columns = if (maxWidth >= 820.dp) 2 else 1
            val memoRows = remember(filtered, columns) { filtered.chunked(columns) }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 1160.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            item(contentType = "header") {
                Column {
                    Text(
                        text = "মেমো ও ইনভয়েস",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "প্রতিটি মেমোতে বিক্রির সময়ের দাম স্থায়ীভাবে লক থাকে",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item(contentType = "search") {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("মেমো নং, ক্রেতা বা ফোন খুঁজুন...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (search.isNotEmpty()) {
                            IconButton(onClick = { search = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "মুছে ফেলুন")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item(contentType = "filters") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = filter == "ALL",
                        onClick = { filter = "ALL" },
                        label = { Text("সকল (${memos.size})") },
                    )
                    FilterChip(
                        selected = filter == "DUE",
                        onClick = { filter = "DUE" },
                        label = { Text("বাকি ($dueCount)") },
                    )
                    FilterChip(
                        selected = filter == "PAID",
                        onClick = { filter = "PAID" },
                        label = { Text("পরিশোধিত ($paidCount)") },
                    )
                }
            }
            if (filtered.isEmpty()) {
                item(contentType = "empty") {
                    EmptyLedgerView(
                        title = "কোনো মেমো নেই",
                        subtitle = "নতুন বিক্রি হলে + বাটনে চাপ দিয়ে দ্রুত মেমো তৈরি করুন এবং রসিদ শেয়ার করুন।",
                        actionLabel = "নতুন মেমো তৈরি করুন",
                        onActionClick = { showCreate = true },
                    )
                }
            } else {
                items(
                    items = memoRows,
                    key = { row -> row.first().id },
                    contentType = { "memo_row" },
                ) { rowMemos ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rowMemos.forEach { memo ->
                            MemoSummaryRow(
                                memo = memo,
                                onClick = { onSelectMemo(memo) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(columns - rowMemos.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        }
    }
}

private data class DraftLine(
    val product: Product,
    val quantity: Long,
    val unitSellPrice: Long,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateMemoView(
    products: List<Product>,
    customers: List<Customer>,
    isBusy: Boolean,
    onCancel: () -> Unit,
    onSubmit: (
        existingCustomerId: String?,
        customerName: String,
        customerShopName: String,
        customerPhone: String,
        customerAddress: String,
        items: List<NewMemoItemInput>,
        discount: Long,
        commissionPercent: Double,
        paidAmount: Long,
        note: String,
    ) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedCustomer by remember { mutableStateOf<Customer?>(null) }
    var customerMenuExpanded by remember { mutableStateOf(false) }
    var custName by remember { mutableStateOf("") }
    var custShop by remember { mutableStateOf("") }
    var custPhone by remember { mutableStateOf("") }
    var custAddr by remember { mutableStateOf("") }
    val draftLines = remember { mutableStateListOf<DraftLine>() }
    var showProductPicker by remember { mutableStateOf(false) }
    var commissionPercentText by remember { mutableStateOf("") }
    var paidText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val subtotal = draftLines.sumOf { it.unitSellPrice * it.quantity }
    val commissionPercent = (commissionPercentText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0)
    val commissionAmount = kotlin.math.round(subtotal * commissionPercent / 100.0).toLong().coerceIn(0L, subtotal)
    val grandTotal = subtotal - commissionAmount
    val paidAmount = (paidText.toLongOrNull() ?: grandTotal).coerceIn(0L, grandTotal)
    val dueAmount = grandTotal - paidAmount
    val totalProfit = draftLines.sumOf { (it.unitSellPrice - it.product.buyPrice) * it.quantity } - commissionAmount

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Top Bar
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onCancel) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "ফিরে যান")
                }
                Text(
                    text = "নতুন মেমো তৈরি করুন",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 780.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Customer selection card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, DealerTheme.finance.subtleBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("ক্রেতার তথ্য", style = MaterialTheme.typography.titleSmall)
                    if (customers.isNotEmpty()) {
                        ExposedDropdownMenuBox(
                            expanded = customerMenuExpanded,
                            onExpandedChange = { customerMenuExpanded = !customerMenuExpanded },
                        ) {
                            OutlinedTextField(
                                value = selectedCustomer?.displayTitle ?: "নতুন ক্রেতা / নগদ বিক্রি",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("সংরক্ষিত ক্রেতা বাছুন") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = customerMenuExpanded) },
                                modifier = Modifier
                                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth(),
                            )
                            ExposedDropdownMenu(
                                expanded = customerMenuExpanded,
                                onDismissRequest = { customerMenuExpanded = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("নতুন ক্রেতা / নগদ বিক্রি") },
                                    onClick = {
                                        selectedCustomer = null
                                        custName = ""
                                        custShop = ""
                                        custPhone = ""
                                        custAddr = ""
                                        customerMenuExpanded = false
                                    },
                                )
                                customers.forEach { c ->
                                    DropdownMenuItem(
                                        text = {
                                            Text("${c.displayTitle} (বাকি: ${FormatUtils.formatTaka(c.totalDue)})")
                                        },
                                        onClick = {
                                            selectedCustomer = c
                                            custName = c.name
                                            custShop = c.shopName
                                            custPhone = c.phone
                                            custAddr = c.address
                                            customerMenuExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                    }

                    if (selectedCustomer == null) {
                        OutlinedTextField(
                            value = custName,
                            onValueChange = { custName = it; error = null },
                            label = { Text("ক্রেতার নাম") },
                            placeholder = { Text("বাকি রাখতে হলে নাম লিখুন") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("memo_customer_name_input"),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = custShop,
                                onValueChange = { custShop = it },
                                label = { Text("দোকানের নাম") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = custPhone,
                                onValueChange = { custPhone = it },
                                label = { Text("মোবাইল নম্বর") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    } else {
                        Text(
                            text = "বর্তমান বাকি: ${FormatUtils.formatTaka(selectedCustomer!!.totalDue)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = DealerTheme.finance.due,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // Items section
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, DealerTheme.finance.subtleBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("পণ্য তালিকা (${draftLines.size})", style = MaterialTheme.typography.titleSmall)
                        TextButton(
                            onClick = { showProductPicker = true },
                            modifier = Modifier.testTag("memo_add_item_button"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("মোবাইল যোগ")
                        }
                    }

                    if (draftLines.isEmpty()) {
                        Text(
                            text = "স্টক থেকে মোবাইল বাছাই করুন।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    } else {
                        draftLines.forEachIndexed { idx, line ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                line.product.displayName,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                "স্টক আছে: ${line.product.stockQty} টি",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        IconButton(onClick = { draftLines.removeAt(idx) }) {
                                            Icon(Icons.Rounded.Close, contentDescription = "বাদ দিন", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        // Qty stepper with 48dp touch targets
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = {
                                                    if (line.quantity > 1) {
                                                        draftLines[idx] = line.copy(quantity = line.quantity - 1)
                                                    }
                                                },
                                            ) {
                                                Icon(Icons.Rounded.Remove, contentDescription = "কমান")
                                            }
                                            Text(
                                                text = line.quantity.toString(),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            IconButton(
                                                onClick = {
                                                    if (line.quantity < line.product.stockQty) {
                                                        draftLines[idx] = line.copy(quantity = line.quantity + 1)
                                                    }
                                                },
                                            ) {
                                                Icon(Icons.Rounded.Add, contentDescription = "বাড়ান")
                                            }
                                        }
                                        OutlinedTextField(
                                            value = line.unitSellPrice.toString(),
                                            onValueChange = { raw ->
                                                val parsed = raw.filter(Char::isDigit).toLongOrNull() ?: 0L
                                                draftLines[idx] = line.copy(unitSellPrice = parsed)
                                            },
                                            label = { Text("দর ৳") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = FormatUtils.formatTaka(line.unitSellPrice * line.quantity),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Totals & Payment section
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, DealerTheme.finance.subtleBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("হিসাব ও পেমেন্ট", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = commissionPercentText,
                            onValueChange = { raw ->
                                val filtered = buildString {
                                    var hasDot = false
                                    raw.forEach { ch ->
                                        when {
                                            ch.isDigit() -> append(ch)
                                            ch == '.' && !hasDot -> {
                                                hasDot = true
                                                append(ch)
                                            }
                                        }
                                    }
                                }
                                val num = filtered.toDoubleOrNull()
                                if (filtered.isEmpty() || (num != null && num <= 100.0)) {
                                    commissionPercentText = filtered
                                }
                            },
                            label = { Text("কমিশন (%)") },
                            placeholder = { Text("যেমন: 2.5") },
                            singleLine = true,
                            suffix = { Text("%") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("memo_commission_percent_input"),
                        )
                        OutlinedTextField(
                            value = paidText,
                            onValueChange = { paidText = it.filter(Char::isDigit) },
                            label = { Text("নগদ জমা ৳") },
                            placeholder = { Text(grandTotal.toString()) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f).testTag("memo_paid_input"),
                        )
                    }
                    // Quick commission % chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf("0", "1", "2", "3", "5").forEach { pctLabel ->
                            val selected = (commissionPercentText.toDoubleOrNull() ?: 0.0) == pctLabel.toDouble()
                            FilterChip(
                                selected = selected,
                                onClick = { commissionPercentText = if (pctLabel == "0") "" else pctLabel },
                                label = { Text("$pctLabel%", style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                    if (commissionAmount > 0L) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "কমিশন (${FormatUtils.formatPercent(commissionPercent)})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "-${FormatUtils.formatTaka(commissionAmount)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = dueAmount == 0L && grandTotal > 0L,
                            onClick = { paidText = grandTotal.toString() },
                            label = { Text("সম্পূর্ণ নগদ") },
                        )
                        FilterChip(
                            selected = paidAmount == 0L && grandTotal > 0L,
                            onClick = { paidText = "0" },
                            label = { Text("সম্পূর্ণ বাকি") },
                        )
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("নোট (ঐচ্ছিক)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("মোট বিল", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(FormatUtils.formatTaka(grandTotal), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("বাকি থাকবে", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            FormatUtils.formatTaka(dueAmount),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (dueAmount > 0) DealerTheme.finance.due else DealerTheme.finance.profit,
                        )
                    }
                    Text(
                        text = "আনুমানিক লাভ: ${FormatUtils.formatTaka(totalProfit, showSign = true)} • দাম এই মেমোতে লক হবে",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
        }
        }

        // Sticky bottom total & save bar for easy one-tap saving without scrolling
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, DealerTheme.finance.subtleBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 780.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (error != null) {
                        Text(
                            text = error ?: "",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "মোট: ${FormatUtils.formatTaka(grandTotal)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (dueAmount > 0) "বাকি: ${FormatUtils.formatTaka(dueAmount)}" else "সম্পূর্ণ পরিশোধিত",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (dueAmount > 0) DealerTheme.finance.due else DealerTheme.finance.profit,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Button(
                            onClick = {
                                when {
                                    draftLines.isEmpty() -> error = "কমপক্ষে ১টি মোবাইল যোগ করুন।"
                                    dueAmount > 0 && selectedCustomer == null && custName.trim().isEmpty() ->
                                        error = "বাকি রাখার জন্য ক্রেতার নাম লিখুন।"
                                    else -> {
                                        onSubmit(
                                            selectedCustomer?.id,
                                            custName.ifBlank { "নগদ ক্রেতা" },
                                            custShop,
                                            custPhone,
                                            custAddr,
                                            draftLines.map {
                                                NewMemoItemInput(
                                                    productId = it.product.id,
                                                    brand = it.product.brand,
                                                    modelName = it.product.modelName,
                                                    variant = it.product.variant,
                                                    unitBuyPrice = it.product.buyPrice,
                                                    unitSellPrice = it.unitSellPrice,
                                                    quantity = it.quantity,
                                                )
                                            },
                                            commissionAmount,
                                            commissionPercent,
                                            paidAmount,
                                            note,
                                        )
                                    }
                                }
                            },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("save_memo_button"),
                        ) {
                            Text(
                                text = "মেমো সংরক্ষণ করুন",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showProductPicker) {
        var pickerQuery by remember { mutableStateOf("") }
        val available = remember(products, pickerQuery) {
            val q = pickerQuery.trim()
            products.filter { prod ->
                prod.stockQty > 0L && (q.isEmpty() || prod.displayName.contains(q, ignoreCase = true))
            }
        }
        AlertDialog(
            onDismissRequest = { showProductPicker = false },
            title = { Text("স্টক থেকে মোবাইল বাছুন") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = pickerQuery,
                        onValueChange = { pickerQuery = it },
                        placeholder = { Text("ব্র্যান্ড বা মডেল খুঁজুন...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (pickerQuery.isNotEmpty()) {
                                IconButton(onClick = { pickerQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "মুছে ফেলুন")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("memo_picker_search_input"),
                    )
                    if (available.isEmpty()) {
                        Text(
                            text = if (pickerQuery.isBlank()) {
                                "স্টকে পর্যাপ্ত কোনো মোবাইল নেই। আগে স্টক যোগ করুন।"
                            } else {
                                "এই নামে কোনো মোবাইল স্টকে পাওয়া যায়নি।"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(
                                items = available,
                                key = { it.id },
                                contentType = { "picker_product" },
                            ) { prod ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            val existingIdx = draftLines.indexOfFirst { it.product.id == prod.id }
                                            if (existingIdx >= 0) {
                                                val cur = draftLines[existingIdx]
                                                if (cur.quantity < prod.stockQty) {
                                                    draftLines[existingIdx] = cur.copy(quantity = cur.quantity + 1)
                                                }
                                            } else {
                                                draftLines.add(DraftLine(prod, 1L, prod.sellPrice))
                                            }
                                            error = null
                                            showProductPicker = false
                                        },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(prod.displayName, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                "স্টক: ${prod.stockQty} টি",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Text(
                                            FormatUtils.formatTaka(prod.sellPrice),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showProductPicker = false }) { Text("বন্ধ") }
            },
        )
    }
}

@Composable
private fun MemoDetailView(
    memo: Memo,
    profile: DealerProfile,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "ফিরে যান")
                }
                Text(
                    text = memo.memoNumber,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Receipt card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, DealerTheme.finance.subtleBorder),
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    // Header band
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                            .background(MaterialTheme.colorScheme.primary)
                            .padding(18.dp),
                    ) {
                        Text(
                            text = profile.shopName.ifBlank { "ডিলার খাতা" },
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                        )
                        if (profile.phone.isNotBlank() || profile.address.isNotBlank()) {
                            Text(
                                text = listOf(profile.phone, profile.address).filter { it.isNotBlank() }.joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFD5EBE7),
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = memo.memoNumber,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFFFFE5B8),
                            )
                            Text(
                                text = FormatUtils.formatShortDateBn(memo.dateKey),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                            )
                        }
                    }

                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatusPill(
                            text = "দাম সংরক্ষিত — ভবিষ্যতে দাম বদলালেও অপরিবর্তিত",
                            containerColor = DealerTheme.finance.infoBg,
                            contentColor = DealerTheme.finance.info,
                            icon = Icons.Rounded.Lock,
                        )

                        Column {
                            Text("ক্রেতা: ${memo.customerName}", style = MaterialTheme.typography.titleSmall)
                            if (memo.customerShopName.isNotBlank()) {
                                Text("দোকান: ${memo.customerShopName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (memo.customerPhone.isNotBlank()) {
                                Text("মোবাইল: ${memo.customerPhone}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }

                        HorizontalDivider()

                        memo.items.forEachIndexed { idx, item ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${idx + 1}. ${item.displayName}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${item.quantity} টি × ${FormatUtils.formatTaka(item.unitSellPrice)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    FormatUtils.formatTaka(item.lineTotal),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        HorizontalDivider()

                        ReceiptTotalRow("সাবটোটাল", FormatUtils.formatTaka(memo.subtotal))
                        if (memo.discount > 0) {
                            ReceiptTotalRow(
                                "কমিশন (${FormatUtils.formatPercent(memo.effectiveCommissionPercent)})",
                                "-${FormatUtils.formatTaka(memo.discount)}",
                                valueColor = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        ReceiptTotalRow(
                            "মোট বিল",
                            FormatUtils.formatTaka(memo.grandTotal),
                            bold = true,
                            valueColor = MaterialTheme.colorScheme.primary,
                        )
                        ReceiptTotalRow("নগদ জমা", FormatUtils.formatTaka(memo.paidAmount), valueColor = DealerTheme.finance.profit)
                        ReceiptTotalRow(
                            "বাকি",
                            FormatUtils.formatTaka(memo.dueAmount),
                            bold = true,
                            valueColor = if (memo.dueAmount > 0) DealerTheme.finance.due else DealerTheme.finance.profit,
                        )
                        if (memo.note.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text("নোট: ${memo.note}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        HorizontalDivider()
                        ReceiptTotalRow(
                            "এই মেমোতে লাভ (লকড)",
                            FormatUtils.formatTaka(memo.totalProfit, showSign = true),
                            valueColor = if (memo.totalProfit >= 0) DealerTheme.finance.profit else DealerTheme.finance.due,
                        )
                    }
                }
            }

            // Share actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        val txt = MemoExportHelper.buildMemoShareText(memo, profile)
                        MemoExportHelper.shareText(context, memo.memoNumber, txt)
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(50.dp),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("টেক্সট শেয়ার")
                }
                Button(
                    onClick = { MemoExportHelper.shareMemoPdf(context, memo, profile) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(50.dp).testTag("share_memo_pdf_button"),
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("PDF শেয়ার")
                }
            }
        }
        }
    }
}

@Composable
private fun ReceiptTotalRow(
    label: String,
    value: String,
    bold: Boolean = false,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        )
        Text(
            text = value,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = valueColor,
        )
    }
}
