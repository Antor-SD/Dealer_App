package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PriceChange
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.FormatUtils
import com.example.data.PriceHistoryEntry
import com.example.data.Product
import com.example.data.StockLogEntry
import com.example.data.UiState
import com.example.ui.components.EmptyLedgerView
import com.example.ui.components.LoadingCentered
import com.example.ui.components.StatusPill
import com.example.ui.theme.DealerTheme
import kotlinx.coroutines.flow.StateFlow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockScreen(
    products: List<Product>,
    priceHistoryStateFlow: StateFlow<UiState<List<PriceHistoryEntry>>>,
    stockLogsStateFlow: StateFlow<UiState<List<StockLogEntry>>>,
    initialFilterLowStock: Boolean,
    openAddDialogInitially: Boolean,
    onConsumeInitialTriggers: () -> Unit,
    onSelectProductForAudit: (String?) -> Unit,
    onAddProduct: (brand: String, model: String, variant: String, buy: Long, sell: Long, stock: Long, low: Long) -> Unit,
    onUpdatePrice: (productId: String, newBuy: Long, newSell: Long, reason: String) -> Unit,
    onAdjustStock: (productId: String, delta: Long, note: String) -> Unit,
    onDeleteProduct: (productId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf(if (initialFilterLowStock) "LOW" else "ALL") }
    var showAddDialog by remember { mutableStateOf(openAddDialogInitially) }
    var stockDialogProduct by remember { mutableStateOf<Product?>(null) }
    var priceDialogProduct by remember { mutableStateOf<Product?>(null) }
    var historyProduct by remember { mutableStateOf<Product?>(null) }
    var deleteConfirmProduct by remember { mutableStateOf<Product?>(null) }

    LaunchedEffect(initialFilterLowStock, openAddDialogInitially) {
        if (initialFilterLowStock) filterMode = "LOW"
        if (openAddDialogInitially) showAddDialog = true
        if (initialFilterLowStock || openAddDialogInitially) onConsumeInitialTriggers()
    }

    val brands = remember(products) { products.map { it.brand }.distinct().sorted() }
    val filtered = remember(products, searchQuery, filterMode) {
        products.filter { p ->
            val matchesSearch = searchQuery.isBlank() ||
                p.displayName.contains(searchQuery.trim(), ignoreCase = true)
            val matchesFilter = when (filterMode) {
                "ALL" -> true
                "LOW" -> p.lowStock || p.outOfStock
                else -> p.brand.equals(filterMode, ignoreCase = true)
            }
            matchesSearch && matchesFilter
        }
    }

    val totalUnits = remember(products) { products.sumOf { it.stockQty } }
    val totalInventoryValue = remember(products) { products.sumOf { it.stockQty * it.buyPrice } }
    val lowStockCount = remember(products) { products.count { it.lowStock || it.outOfStock } }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_product_fab"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "নতুন মোবাইল যোগ করুন")
            }
        },
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            val columns = when {
                maxWidth >= 1120.dp -> 3
                maxWidth >= 720.dp -> 2
                else -> 1
            }
            val productRows = remember(filtered, columns) { filtered.chunked(columns) }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 1280.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            item {
                Column {
                    Text(
                        text = "স্টক ও মূল্য তালিকা",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "দাম আপডেট করলে আগের মেমো বা হিসাবে কোনো প্রভাব পড়ে না",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Summary strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "মোট হ্যান্ডসেট",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = "$totalUnits টি (${products.size} মডেল)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "স্টকের ক্রয়মূল্য",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Text(
                                text = FormatUtils.formatTaka(totalInventoryValue),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            // Search box
            item(contentType = "search") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("ব্র্যান্ড বা মডেল খুঁজুন...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "মুছে ফেলুন")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stock_search_input"),
                )
            }

            // Filter chips
            item(contentType = "filters") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = filterMode == "ALL",
                        onClick = { filterMode = "ALL" },
                        label = { Text("সকল (${products.size})") },
                    )
                    FilterChip(
                        selected = filterMode == "LOW",
                        onClick = { filterMode = "LOW" },
                        label = { Text("কম স্টক ($lowStockCount)") },
                    )
                    brands.forEach { brand ->
                        FilterChip(
                            selected = filterMode == brand,
                            onClick = { filterMode = brand },
                            label = { Text(brand) },
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyLedgerView(
                        title = if (products.isEmpty()) "স্টক তালিকা খালি" else "কোনো মডেল পাওয়া যায়নি",
                        subtitle = if (products.isEmpty()) {
                            "নিচের + বাটনে ট্যাপ করে আপনার ডিলারশিপের প্রথম মোবাইল মডেল যোগ করুন।"
                        } else {
                            "অন্য নামে খুঁজুন অথবা ফিল্টার পরিবর্তন করুন।"
                        },
                        actionLabel = if (products.isEmpty()) "মোবাইল যোগ করুন" else null,
                        onActionClick = if (products.isEmpty()) ({ showAddDialog = true }) else null,
                    )
                }
            } else {
                items(
                    items = productRows,
                    key = { row -> row.first().id },
                    contentType = { "product_row" },
                ) { rowProducts ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rowProducts.forEach { product ->
                            ProductStockCard(
                                product = product,
                                onAdjustStockClick = { stockDialogProduct = product },
                                onUpdatePriceClick = { priceDialogProduct = product },
                                onViewHistoryClick = {
                                    onSelectProductForAudit(product.id)
                                    historyProduct = product
                                },
                                onDeleteClick = { deleteConfirmProduct = product },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(columns - rowProducts.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        }
    }

    if (showAddDialog) {
        AddProductDialog(
            onDismiss = { showAddDialog = false },
            onSave = { brand, model, variant, buy, sell, stock, low ->
                onAddProduct(brand, model, variant, buy, sell, stock, low)
                showAddDialog = false
            },
        )
    }

    stockDialogProduct?.let { prod ->
        AdjustStockDialog(
            product = prod,
            onDismiss = { stockDialogProduct = null },
            onConfirm = { delta, note ->
                onAdjustStock(prod.id, delta, note)
                stockDialogProduct = null
            },
        )
    }

    priceDialogProduct?.let { prod ->
        UpdatePriceDialog(
            product = prod,
            onDismiss = { priceDialogProduct = null },
            onConfirm = { newBuy, newSell, reason ->
                onUpdatePrice(prod.id, newBuy, newSell, reason)
                priceDialogProduct = null
            },
        )
    }

    deleteConfirmProduct?.let { prod ->
        AlertDialog(
            onDismissRequest = { deleteConfirmProduct = null },
            title = { Text("মডেল মুছে ফেলবেন?") },
            text = {
                Text("${prod.displayName} স্টক তালিকা থেকে মুছে যাবে। তবে পুরোনো মেমো ও হিসাব সম্পূর্ণ নিরাপদ থাকবে।")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProduct(prod.id)
                        deleteConfirmProduct = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("মুছে ফেলুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmProduct = null }) { Text("বাতিল") }
            },
        )
    }

    historyProduct?.let { prod ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var tab by remember { mutableStateOf(0) }
        ModalBottomSheet(
            onDismissRequest = {
                historyProduct = null
                onSelectProductForAudit(null)
            },
            sheetState = sheetState,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
            ) {
                Text(
                    text = prod.displayName,
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = "মূল্য ও স্টক পরিবর্তনের অপরিবর্তনীয় ইতিহাস",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(14.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = tab == 0,
                        onClick = { tab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                    ) { Text("দামের ইতিহাস") }
                    SegmentedButton(
                        selected = tab == 1,
                        onClick = { tab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                    ) { Text("স্টক লগ") }
                }
                Spacer(Modifier.height(14.dp))

                if (tab == 0) {
                    val priceHistoryState by priceHistoryStateFlow.collectAsStateWithLifecycle()
                    when (priceHistoryState) {
                        UiState.Loading -> LoadingCentered()
                        is UiState.Error -> Text((priceHistoryState as UiState.Error).message, color = MaterialTheme.colorScheme.error)
                        is UiState.Success -> {
                            val list = (priceHistoryState as UiState.Success<List<PriceHistoryEntry>>).data
                            if (list.isEmpty()) {
                                Text(
                                    "দামের কোনো পরিবর্তনের ইতিহাস নেই।",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 24.dp),
                                )
                            } else {
                                Column(
                                    modifier = Modifier.verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    list.forEach { entry ->
                                        PriceHistoryRow(entry)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val stockLogsState by stockLogsStateFlow.collectAsStateWithLifecycle()
                    when (stockLogsState) {
                        UiState.Loading -> LoadingCentered()
                        is UiState.Error -> Text((stockLogsState as UiState.Error).message, color = MaterialTheme.colorScheme.error)
                        is UiState.Success -> {
                            val list = (stockLogsState as UiState.Success<List<StockLogEntry>>).data
                            if (list.isEmpty()) {
                                Text(
                                    "স্টক আপডেটের কোনো লগ নেই।",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 24.dp),
                                )
                            } else {
                                Column(
                                    modifier = Modifier.verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    list.forEach { log ->
                                        StockLogRow(log)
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
private fun ProductStockCard(
    product: Product,
    onAdjustStockClick: () -> Unit,
    onUpdatePriceClick: () -> Unit,
    onViewHistoryClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val badgeBg = when {
        product.outOfStock -> DealerTheme.finance.dueBg
        product.lowStock -> MaterialTheme.colorScheme.secondaryContainer
        else -> DealerTheme.finance.profitBg
    }
    val badgeFg = when {
        product.outOfStock -> DealerTheme.finance.due
        product.lowStock -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> DealerTheme.finance.profit
    }
    val badgeText = when {
        product.outOfStock -> "স্টক শেষ (0)"
        product.lowStock -> "কম স্টক (${product.stockQty})"
        else -> "স্টক: ${product.stockQty} টি"
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, DealerTheme.finance.subtleBorder),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Smartphone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${product.brand} ${product.modelName}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (product.variant.isNotBlank()) {
                        Text(
                            text = product.variant,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                StatusPill(text = badgeText, containerColor = badgeBg, contentColor = badgeFg)
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text("ক্রয়মূল্য", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(FormatUtils.formatTaka(product.buyPrice), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("বিক্রয়মূল্য", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        FormatUtils.formatTaka(product.sellPrice),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("লাভ/টি", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        FormatUtils.formatTaka(product.unitProfit, showSign = true),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (product.unitProfit >= 0) DealerTheme.finance.profit else DealerTheme.finance.due,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedButton(
                    onClick = onAdjustStockClick,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.Inventory2, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("স্টক", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onUpdatePriceClick,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1.1f)
                        .testTag("update_price_button_${product.id}"),
                ) {
                    Icon(Icons.Rounded.PriceChange, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("দাম আপডেট", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                IconButton(onClick = onViewHistoryClick) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = "দাম ও স্টক ইতিহাস",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDeleteClick) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "মুছে ফেলুন",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun PriceHistoryRow(entry: PriceHistoryEntry) {
    val sellDelta = entry.newSellPrice - entry.oldSellPrice
    val buyDelta = entry.newBuyPrice - entry.oldBuyPrice
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = FormatUtils.formatTimestamp(entry.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (sellDelta != 0L) {
                    StatusPill(
                        text = FormatUtils.formatTaka(sellDelta, showSign = true),
                        containerColor = if (sellDelta > 0) DealerTheme.finance.dueBg else DealerTheme.finance.infoBg,
                        contentColor = if (sellDelta > 0) DealerTheme.finance.due else DealerTheme.finance.info,
                        icon = if (sellDelta > 0) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "বিক্রয়: ${FormatUtils.formatTaka(entry.oldSellPrice)} → ${FormatUtils.formatTaka(entry.newSellPrice)}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "ক্রয়: ${FormatUtils.formatTaka(entry.oldBuyPrice)} → ${FormatUtils.formatTaka(entry.newBuyPrice)}" +
                    if (buyDelta != 0L) " (${FormatUtils.formatTaka(buyDelta, showSign = true)})" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (entry.reason.isNotBlank()) {
                Text(
                    text = "কারণ: ${entry.reason}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun StockLogRow(log: StockLogEntry) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(log.note, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text(
                    "${log.previousQty} → ${log.newQty} টি • ${FormatUtils.formatTimestamp(log.createdAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StatusPill(
                text = if (log.deltaQty > 0) "+${log.deltaQty}" else "${log.deltaQty}",
                containerColor = if (log.deltaQty > 0) DealerTheme.finance.profitBg else DealerTheme.finance.dueBg,
                contentColor = if (log.deltaQty > 0) DealerTheme.finance.profit else DealerTheme.finance.due,
            )
        }
    }
}

@Composable
private fun AddProductDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, Long, Long, Long, Long) -> Unit,
) {
    var brand by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("") }
    var variant by remember { mutableStateOf("") }
    var buyText by remember { mutableStateOf("") }
    var sellText by remember { mutableStateOf("") }
    var stockText by remember { mutableStateOf("") }
    var lowText by remember { mutableStateOf("3") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("নতুন মোবাইল যোগ করুন") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = brand,
                    onValueChange = { brand = it; error = null },
                    label = { Text("ব্র্যান্ড (যেমন: Samsung, Xiaomi)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("product_brand_input"),
                )
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it; error = null },
                    label = { Text("মডেল নাম (যেমন: Galaxy A16)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("product_model_input"),
                )
                OutlinedTextField(
                    value = variant,
                    onValueChange = { variant = it },
                    label = { Text("ভ্যারিয়েন্ট (যেমন: 8/128GB)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = buyText,
                        onValueChange = { buyText = it.filter(Char::isDigit); error = null },
                        label = { Text("ক্রয়মূল্য ৳") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f).testTag("product_buy_input"),
                    )
                    OutlinedTextField(
                        value = sellText,
                        onValueChange = { sellText = it.filter(Char::isDigit); error = null },
                        label = { Text("বিক্রয়মূল্য ৳") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f).testTag("product_sell_input"),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = stockText,
                        onValueChange = { stockText = it.filter(Char::isDigit); error = null },
                        label = { Text("প্রাথমিক স্টক") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f).testTag("product_stock_input"),
                    )
                    OutlinedTextField(
                        value = lowText,
                        onValueChange = { lowText = it.filter(Char::isDigit) },
                        label = { Text("লো-স্টক সীমা") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
                if (error != null) {
                    Text(error ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val buy = buyText.toLongOrNull()
                    val sell = sellText.toLongOrNull()
                    val stock = stockText.toLongOrNull() ?: 0L
                    val low = lowText.toLongOrNull() ?: 3L
                    when {
                        brand.trim().isEmpty() -> error = "ব্র্যান্ডের নাম লিখুন।"
                        model.trim().isEmpty() -> error = "মডেলের নাম লিখুন।"
                        buy == null -> error = "সঠিক ক্রয়মূল্য লিখুন।"
                        sell == null -> error = "সঠিক বিক্রয়মূল্য লিখুন।"
                        else -> onSave(brand, model, variant, buy, sell, stock, low)
                    }
                },
                modifier = Modifier.testTag("save_product_button"),
            ) { Text("সংরক্ষণ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } },
    )
}

@Composable
private fun AdjustStockDialog(
    product: Product,
    onDismiss: () -> Unit,
    onConfirm: (delta: Long, note: String) -> Unit,
) {
    var mode by remember { mutableStateOf(0) } // 0 = Add (+), 1 = Remove (-)
    var qtyText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("স্টক আপডেট") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "${product.displayName}\nবর্তমান স্টক: ${product.stockQty} টি",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = mode == 0,
                        onClick = { mode = 0; error = null },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                    ) { Text("+ যোগ করুন") }
                    SegmentedButton(
                        selected = mode == 1,
                        onClick = { mode = 1; error = null },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                    ) { Text("- বাদ দিন") }
                }
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it.filter(Char::isDigit); error = null },
                    label = { Text("পরিমাণ (টি)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().testTag("stock_adjust_qty_input"),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("নোট (যেমন: নতুন লট এসেছে)") },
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
                    val qty = qtyText.toLongOrNull() ?: 0L
                    when {
                        qty <= 0L -> error = "সঠিক সংখ্যা লিখুন।"
                        mode == 1 && qty > product.stockQty -> error = "বর্তমান স্টকের (${product.stockQty}) চেয়ে বেশি বাদ দেওয়া যাবে না।"
                        else -> onConfirm(if (mode == 0) qty else -qty, note)
                    }
                },
                modifier = Modifier.testTag("confirm_stock_adjust_button"),
            ) { Text("আপডেট করুন") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } },
    )
}

@Composable
private fun UpdatePriceDialog(
    product: Product,
    onDismiss: () -> Unit,
    onConfirm: (newBuy: Long, newSell: Long, reason: String) -> Unit,
) {
    var buyText by remember(product) { mutableStateOf(product.buyPrice.toString()) }
    var sellText by remember(product) { mutableStateOf(product.sellPrice.toString()) }
    var reason by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val parsedBuy = buyText.toLongOrNull() ?: product.buyPrice
    val parsedSell = sellText.toLongOrNull() ?: product.sellPrice
    val sellDelta = parsedSell - product.sellPrice

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.PriceChange, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            }
        },
        title = { Text("পণ্যের দাম আপডেট") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = product.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Surface(
                    color = DealerTheme.finance.infoBg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = DealerTheme.finance.info,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "আগের সব মেমো ও রিপোর্টে পুরোনো দাম সংরক্ষিত থাকবে—কোনো পরিবর্তন হবে না।",
                            style = MaterialTheme.typography.labelSmall,
                            color = DealerTheme.finance.info,
                        )
                    }
                }
                OutlinedTextField(
                    value = buyText,
                    onValueChange = { buyText = it.filter(Char::isDigit); error = null },
                    label = { Text("নতুন ক্রয়মূল্য ৳ (আগে: ${FormatUtils.formatTaka(product.buyPrice)})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().testTag("price_update_buy_input"),
                )
                OutlinedTextField(
                    value = sellText,
                    onValueChange = { sellText = it.filter(Char::isDigit); error = null },
                    label = { Text("নতুন বিক্রয়মূল্য ৳ (আগে: ${FormatUtils.formatTaka(product.sellPrice)})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().testTag("price_update_sell_input"),
                )
                if (sellDelta != 0L) {
                    Text(
                        text = if (sellDelta > 0) {
                            "বিক্রয়মূল্য বাড়ছে: ${FormatUtils.formatTaka(sellDelta, showSign = true)}"
                        } else {
                            "বিক্রয়মূল্য কমছে: ${FormatUtils.formatTaka(sellDelta, showSign = true)}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (sellDelta > 0) DealerTheme.finance.due else DealerTheme.finance.info,
                        fontWeight = FontWeight.Bold,
                    )
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("পরিবর্তনের কারণ (ঐচ্ছিক)") },
                    placeholder = { Text("যেমন: কোম্পানি রেট বেড়েছে") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                HorizontalDivider()
                Text(
                    text = "নতুন লাভ/টি: ${FormatUtils.formatTaka(parsedSell - parsedBuy, showSign = true)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (error != null) {
                    Text(error ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val b = buyText.toLongOrNull()
                    val s = sellText.toLongOrNull()
                    when {
                        b == null || s == null -> error = "সঠিক দাম লিখুন।"
                        b == product.buyPrice && s == product.sellPrice -> error = "দামে কোনো পরিবর্তন করা হয়নি।"
                        else -> onConfirm(b, s, reason)
                    }
                },
                modifier = Modifier.testTag("confirm_price_update_button"),
            ) { Text("দাম আপডেট") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } },
    )
}
