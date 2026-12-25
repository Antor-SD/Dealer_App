package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Customer
import com.example.data.DealerProfile
import com.example.data.DuePayment
import com.example.data.FormatUtils
import com.example.data.Memo
import com.example.data.MemoExportHelper
import com.example.data.PaymentMethod
import com.example.ui.components.EmptyLedgerView
import com.example.ui.components.StatusPill
import com.example.ui.theme.DealerTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BakiScreen(
    profile: DealerProfile,
    customers: List<Customer>,
    memos: List<Memo>,
    payments: List<DuePayment>,
    openQuickCollectInitially: Boolean,
    onConsumeQuickCollect: () -> Unit,
    onAddCustomer: (name: String, shop: String, phone: String, address: String, openingDue: Long) -> Unit,
    onCollectPayment: (customerId: String, amount: Long, method: PaymentMethod, note: String) -> Unit,
    onOpenMemo: (Memo) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var onlyDue by remember { mutableStateOf(false) }
    var showAddCustomer by remember { mutableStateOf(false) }
    var selectedCustomerId by remember { mutableStateOf<String?>(null) }
    var payDialogCustomer by remember { mutableStateOf<Customer?>(null) }

    LaunchedEffect(openQuickCollectInitially) {
        if (openQuickCollectInitially) {
            onlyDue = true
            val firstDue = customers.firstOrNull { it.totalDue > 0 }
            if (firstDue != null) payDialogCustomer = firstDue
            onConsumeQuickCollect()
        }
    }

    val totalMarketDue = remember(customers) { customers.sumOf { it.totalDue } }
    val dueCustomerCount = remember(customers) { customers.count { it.totalDue > 0 } }

    val filtered = remember(customers, search, onlyDue) {
        customers.filter { c ->
            val matchSearch = search.isBlank() ||
                c.name.contains(search, true) ||
                c.shopName.contains(search, true) ||
                c.phone.contains(search, true)
            val matchDue = !onlyDue || c.totalDue > 0
            matchSearch && matchDue
        }
    }

    val selectedCustomer = customers.firstOrNull { it.id == selectedCustomerId }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddCustomer = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_customer_fab"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "নতুন ক্রেতা যোগ করুন")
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
            val customerRows = remember(filtered, columns) { filtered.chunked(columns) }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 1160.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            item(contentType = "header") {
                Text(
                    text = "বাকির হিসাব (খাতা)",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            // Market due hero card
            item(contentType = "hero") {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = DealerTheme.finance.dueBg,
                    border = BorderStroke(1.dp, DealerTheme.finance.due.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = "মোট মার্কেট বাকি",
                                style = MaterialTheme.typography.labelLarge,
                                color = DealerTheme.finance.due,
                            )
                            Text(
                                text = FormatUtils.formatTaka(totalMarketDue),
                                style = MaterialTheme.typography.displaySmall,
                                color = DealerTheme.finance.due,
                            )
                            Text(
                                text = "$dueCustomerCount জন ক্রেতার কাছে পাওনা",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(DealerTheme.finance.due.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalanceWallet,
                                contentDescription = null,
                                tint = DealerTheme.finance.due,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                }
            }

            item(contentType = "search") {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("ক্রেতা, দোকান বা ফোন নম্বর খুঁজুন...") },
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
                        selected = !onlyDue,
                        onClick = { onlyDue = false },
                        label = { Text("সকল ক্রেতা (${customers.size})") },
                    )
                    FilterChip(
                        selected = onlyDue,
                        onClick = { onlyDue = true },
                        label = { Text("শুধু বাকি ($dueCustomerCount)") },
                    )
                }
            }

            if (filtered.isEmpty()) {
                item(contentType = "empty") {
                    EmptyLedgerView(
                        title = if (customers.isEmpty()) "কোনো ক্রেতা যোগ হয়নি" else "কোনো ক্রেতা পাওয়া যায়নি",
                        subtitle = "মেমোতে বাকি রাখলে অথবা + বাটনে চাপ দিয়ে ক্রেতা যোগ করলে এখানে বাকির হিসাব দেখতে পাবেন।",
                        actionLabel = if (customers.isEmpty()) "ক্রেতা যোগ করুন" else null,
                        onActionClick = if (customers.isEmpty()) ({ showAddCustomer = true }) else null,
                    )
                }
            } else {
                items(
                    items = customerRows,
                    key = { row -> row.first().id },
                    contentType = { "customer_row" },
                ) { rowCusts ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rowCusts.forEach { customer ->
                            CustomerBakiCard(
                                customer = customer,
                                onClick = { selectedCustomerId = customer.id },
                                onCollectClick = { payDialogCustomer = customer },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(columns - rowCusts.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        }
    }

    if (showAddCustomer) {
        AddCustomerDialog(
            onDismiss = { showAddCustomer = false },
            onSave = { name, shop, phone, addr, opening ->
                onAddCustomer(name, shop, phone, addr, opening)
                showAddCustomer = false
            },
        )
    }

    payDialogCustomer?.let { cust ->
        CollectPaymentDialog(
            customer = cust,
            onDismiss = { payDialogCustomer = null },
            onConfirm = { amount, method, note ->
                onCollectPayment(cust.id, amount, method, note)
                payDialogCustomer = null
            },
        )
    }

    selectedCustomer?.let { cust ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val custMemos = remember(memos, cust.id) { memos.filter { it.customerId == cust.id } }
        val custPayments = remember(payments, cust.id) { payments.filter { it.customerId == cust.id } }

        ModalBottomSheet(
            onDismissRequest = { selectedCustomerId = null },
            sheetState = sheetState,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(cust.displayTitle, style = MaterialTheme.typography.titleLarge)
                        if (cust.phone.isNotBlank()) {
                            Text("ফোন: ${cust.phone}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (cust.address.isNotBlank()) {
                            Text(cust.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    StatusPill(
                        text = if (cust.totalDue > 0) "বাকি ${FormatUtils.formatTaka(cust.totalDue)}" else "ক্লিয়ার",
                        containerColor = if (cust.totalDue > 0) DealerTheme.finance.dueBg else DealerTheme.finance.profitBg,
                        contentColor = if (cust.totalDue > 0) DealerTheme.finance.due else DealerTheme.finance.profit,
                    )
                }

                // Quick customer actions
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (cust.totalDue > 0) {
                        Button(
                            onClick = { payDialogCustomer = cust },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("বাকি জমা নিন")
                        }
                    }
                    if (cust.phone.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${cust.phone}"))
                                    context.startActivity(intent)
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Rounded.Call, contentDescription = "কল করুন", modifier = Modifier.size(18.dp))
                        }
                    }
                    if (cust.totalDue > 0) {
                        OutlinedButton(
                            onClick = {
                                val msg = buildString {
                                    appendLine("আসসালামু আলাইকুম ${cust.name},")
                                    appendLine("${profile.shopName.ifBlank { "ডিলার খাতা" }}-এ আপনার বর্তমান বাকি: ${FormatUtils.formatTaka(cust.totalDue)}")
                                    appendLine("সুবিধামতো পরিশোধ করার অনুরোধ রইল। ধন্যবাদ।")
                                }
                                MemoExportHelper.shareText(context, "বাকির তাগাদা", msg)
                            },
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "বাকির রিমাইন্ডার শেয়ার", modifier = Modifier.size(18.dp))
                        }
                    }
                }

                HorizontalDivider()

                Text("মোট কেনাকাটা: ${FormatUtils.formatTaka(cust.totalPurchase)}", style = MaterialTheme.typography.labelLarge)

                Text("জমা/আদায় ইতিহাস (${custPayments.size})", style = MaterialTheme.typography.titleSmall)
                if (custPayments.isEmpty()) {
                    Text("এখনও কোনো বাকি জমা নেই।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    custPayments.forEach { pay ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = DealerTheme.finance.profitBg,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(
                                        "${pay.paymentMethod.labelBn} জমা",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = DealerTheme.finance.profit,
                                    )
                                    Text(
                                        "${FormatUtils.formatShortDateBn(pay.dateKey)}" +
                                            if (pay.note.isNotBlank()) " • ${pay.note}" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    "+${FormatUtils.formatTaka(pay.amount)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = DealerTheme.finance.profit,
                                )
                            }
                        }
                    }
                }

                Text("ক্রেতার মেমো সমূহ (${custMemos.size})", style = MaterialTheme.typography.titleSmall)
                if (custMemos.isEmpty()) {
                    Text("কোনো মেমো পাওয়া যায়নি।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    custMemos.forEach { m ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedCustomerId = null
                                    onOpenMemo(m)
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(m.memoNumber, style = MaterialTheme.typography.titleSmall)
                                        Text(FormatUtils.formatShortDateBn(m.dateKey), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(FormatUtils.formatTaka(m.grandTotal), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    if (m.dueAmount > 0) {
                                        Text("বাকি ${FormatUtils.formatTaka(m.dueAmount)}", style = MaterialTheme.typography.labelSmall, color = DealerTheme.finance.due)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomerBakiCard(
    customer: Customer,
    onClick: () -> Unit,
    onCollectClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, DealerTheme.finance.subtleBorder),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (customer.totalDue > 0) DealerTheme.finance.dueBg else DealerTheme.finance.profitBg),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = customer.name.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (customer.totalDue > 0) DealerTheme.finance.due else DealerTheme.finance.profit,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = customer.displayTitle,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (customer.phone.isNotBlank()) customer.phone else "মোট কেনা: ${FormatUtils.formatTaka(customer.totalPurchase)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = FormatUtils.formatTaka(customer.totalDue),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (customer.totalDue > 0) DealerTheme.finance.due else DealerTheme.finance.profit,
                )
                if (customer.totalDue > 0) {
                    androidx.compose.material3.TextButton(
                        onClick = onCollectClick,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "জমা নিন",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                } else {
                    Text(
                        text = "পরিশোধিত",
                        style = MaterialTheme.typography.labelSmall,
                        color = DealerTheme.finance.profit,
                    )
                }
            }
        }
    }
}

@Composable
private fun AddCustomerDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Long) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var shop by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var addr by remember { mutableStateOf("") }
    var openingDue by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("নতুন ক্রেতা যোগ করুন") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("ক্রেতার নাম") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("customer_name_input"),
                )
                OutlinedTextField(
                    value = shop,
                    onValueChange = { shop = it },
                    label = { Text("দোকানের নাম (ঐচ্ছিক)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("মোবাইল নম্বর") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = addr,
                    onValueChange = { addr = it },
                    label = { Text("ঠিকানা (ঐচ্ছিক)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = openingDue,
                    onValueChange = { openingDue = it.filter(Char::isDigit) },
                    label = { Text("পূর্বের বাকি ৳ (যদি থাকে)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) {
                    Text(error ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().isEmpty()) {
                        error = "ক্রেতার নাম লিখুন।"
                    } else {
                        onSave(name, shop, phone, addr, openingDue.toLongOrNull() ?: 0L)
                    }
                },
                modifier = Modifier.testTag("save_customer_button"),
            ) { Text("সংরক্ষণ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } },
    )
}

@Composable
private fun CollectPaymentDialog(
    customer: Customer,
    onDismiss: () -> Unit,
    onConfirm: (amount: Long, method: PaymentMethod, note: String) -> Unit,
) {
    var amountText by remember { mutableStateOf("") }
    var method by remember { mutableStateOf(PaymentMethod.CASH) }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("বাকি জমা নিন") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "${customer.displayTitle}\nবর্তমান বাকি: ${FormatUtils.formatTaka(customer.totalDue)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit); error = null },
                    label = { Text("জমার পরিমাণ ৳") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().testTag("collect_amount_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PaymentMethod.entries.take(2).forEach { pm ->
                        FilterChip(
                            selected = method == pm,
                            onClick = { method = pm },
                            label = { Text(pm.labelBn) },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PaymentMethod.entries.drop(2).forEach { pm ->
                        FilterChip(
                            selected = method == pm,
                            onClick = { method = pm },
                            label = { Text(pm.labelBn) },
                        )
                    }
                }
                TextButton(onClick = { amountText = customer.totalDue.toString() }) {
                    Text("সম্পূর্ণ বাকি (${FormatUtils.formatTaka(customer.totalDue)}) সেট করুন")
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("নোট (যেমন: TrxID)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) {
                    Text(error ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toLongOrNull() ?: 0L
                    when {
                        amt <= 0L -> error = "সঠিক জমার পরিমাণ লিখুন।"
                        amt > customer.totalDue -> error = "বর্তমান বাকির চেয়ে বেশি জমা নেওয়া যাবে না।"
                        else -> onConfirm(amt, method, note)
                    }
                },
                modifier = Modifier.testTag("confirm_collect_payment_button"),
            ) { Text("জমা নিন") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } },
    )
}
