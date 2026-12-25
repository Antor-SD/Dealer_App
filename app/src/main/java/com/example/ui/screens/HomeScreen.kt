package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.PriceChange
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Customer
import com.example.data.DealerProfile
import com.example.data.DuePayment
import com.example.data.FormatUtils
import com.example.data.Memo
import com.example.data.Product
import com.example.ui.components.EmptyLedgerView
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.DealerTheme

@Composable
fun HomeScreen(
    profile: DealerProfile,
    products: List<Product>,
    customers: List<Customer>,
    memos: List<Memo>,
    payments: List<DuePayment>,
    onOpenSettings: () -> Unit,
    onQuickNewMemo: () -> Unit,
    onQuickAddStock: () -> Unit,
    onQuickBakiCollect: () -> Unit,
    onQuickPriceUpdate: () -> Unit,
    onQuickCommission: () -> Unit = {},
    onOpenAiAssistant: () -> Unit = {},
    onOpenMemo: (Memo) -> Unit,
    onGoToMemos: () -> Unit,
    onGoToLowStock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val todayKey = remember { FormatUtils.todayDateKey() }
    val stats = remember(memos, payments, customers, products, todayKey) {
        val todayMemos = memos.filter { it.dateKey == todayKey }
        val todayPayments = payments.filter { it.dateKey == todayKey }
        HomeDashboardStats(
            todaySales = todayMemos.sumOf { it.grandTotal },
            todayProfit = todayMemos.sumOf { it.totalProfit },
            todayCollected = todayMemos.sumOf { it.paidAmount } + todayPayments.sumOf { it.amount },
            totalMarketDue = customers.sumOf { it.totalDue },
            totalStockUnits = products.sumOf { it.stockQty },
            lowStockCount = products.count { it.lowStock || it.outOfStock },
        )
    }
    val todaySales = stats.todaySales
    val todayProfit = stats.todayProfit
    val todayCollected = stats.todayCollected
    val totalMarketDue = stats.totalMarketDue
    val totalStockUnits = stats.totalStockUnits
    val lowStockCount = stats.lowStockCount

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val isWide = maxWidth >= 840.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1160.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
        // Header Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile.shopName.ifBlank { "আমার মোবাইল ডিলারশিপ" },
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = FormatUtils.formatDateKeyBn(todayKey),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenAiAssistant,
                        modifier = Modifier.testTag("home_ai_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "স্মার্ট এআই সহকারী",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("home_settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "দোকানের তথ্য ও সাইন আউট",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }
        }

        if (!isWide) {
            // Deep Emerald Hero Summary Card
            item {
                HomeHeroCard(
                    todaySales = todaySales,
                    todayProfit = todayProfit,
                    todayCollected = todayCollected,
                    totalMarketDue = totalMarketDue,
                    totalStockUnits = totalStockUnits,
                )
            }

            // Quick Actions Grid (2x2)
            item {
                HomeQuickActionsSection(
                    onQuickNewMemo = onQuickNewMemo,
                    onQuickAddStock = onQuickAddStock,
                    onQuickBakiCollect = onQuickBakiCollect,
                    onQuickPriceUpdate = onQuickPriceUpdate,
                    onQuickCommission = onQuickCommission,
                    onOpenAiAssistant = onOpenAiAssistant,
                )
            }

            if (lowStockCount > 0) {
                item {
                    LowStockBanner(lowStockCount = lowStockCount, onClick = onGoToLowStock)
                }
            }

            item {
                SectionHeader(
                    title = "সাম্প্রতিক মেমো",
                    actionLabel = if (memos.isNotEmpty()) "সব দেখুন" else null,
                    onActionClick = onGoToMemos,
                )
            }

            if (memos.isEmpty()) {
                item {
                    HomeEmptyMemosCard(
                        hasProducts = products.isNotEmpty(),
                        onQuickAddStock = onQuickAddStock,
                        onQuickNewMemo = onQuickNewMemo,
                    )
                }
            } else {
                items(
                    items = memos.take(5),
                    key = { it.id },
                    contentType = { "memo_row" },
                ) { memo ->
                    MemoSummaryRow(memo = memo, onClick = { onOpenMemo(memo) })
                }
            }
        } else {
            // Wide PC / Tablet 2-Column Dashboard
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(
                        modifier = Modifier.weight(1.05f),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        HomeHeroCard(
                            todaySales = todaySales,
                            todayProfit = todayProfit,
                            todayCollected = todayCollected,
                            totalMarketDue = totalMarketDue,
                            totalStockUnits = totalStockUnits,
                        )
                        HomeQuickActionsSection(
                            onQuickNewMemo = onQuickNewMemo,
                            onQuickAddStock = onQuickAddStock,
                            onQuickBakiCollect = onQuickBakiCollect,
                            onQuickPriceUpdate = onQuickPriceUpdate,
                            onQuickCommission = onQuickCommission,
                            onOpenAiAssistant = onOpenAiAssistant,
                        )
                        if (lowStockCount > 0) {
                            LowStockBanner(lowStockCount = lowStockCount, onClick = onGoToLowStock)
                        }
                    }
                    Column(
                        modifier = Modifier.weight(0.95f),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SectionHeader(
                            title = "সাম্প্রতিক মেমো",
                            actionLabel = if (memos.isNotEmpty()) "সব দেখুন" else null,
                            onActionClick = onGoToMemos,
                        )
                        if (memos.isEmpty()) {
                            HomeEmptyMemosCard(
                                hasProducts = products.isNotEmpty(),
                                onQuickAddStock = onQuickAddStock,
                                onQuickNewMemo = onQuickNewMemo,
                            )
                        } else {
                            memos.take(8).forEach { memo ->
                                MemoSummaryRow(memo = memo, onClick = { onOpenMemo(memo) })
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
private fun HomeHeroCard(
    todaySales: Long,
    todayProfit: Long,
    todayCollected: Long,
    totalMarketDue: Long,
    totalStockUnits: Long,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        shadowElevation = 4.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF0D4F4B), Color(0xFF146B65), Color(0xFF0A3936))
                    )
                )
                .padding(20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "আজকের মোট বিক্রি",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFFCDE5E0),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = FormatUtils.formatTaka(todaySales),
                        style = MaterialTheme.typography.displaySmall,
                        color = Color.White,
                    )
                }
                Surface(
                    color = Color(0xFFF0BE6A).copy(alpha = 0.2f),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TrendingUp,
                            contentDescription = null,
                            tint = Color(0xFFF0BE6A),
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "লাভ ${FormatUtils.formatTaka(todayProfit)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFFFE5B8),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color.White.copy(alpha = 0.14f))
            )
            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                HeroMiniStat(
                    label = "নগদ আদায়",
                    value = FormatUtils.formatTaka(todayCollected),
                    modifier = Modifier.weight(1f),
                )
                HeroMiniStat(
                    label = "মোট বাকি",
                    value = FormatUtils.formatTaka(totalMarketDue),
                    highlightColor = Color(0xFFFFB4A8),
                    modifier = Modifier.weight(1f),
                )
                HeroMiniStat(
                    label = "মোট স্টক",
                    value = "$totalStockUnits টি",
                    modifier = Modifier.weight(0.9f),
                )
            }
        }
    }
}

@Composable
private fun HomeQuickActionsSection(
    onQuickNewMemo: () -> Unit,
    onQuickAddStock: () -> Unit,
    onQuickBakiCollect: () -> Unit,
    onQuickPriceUpdate: () -> Unit,
    onQuickCommission: () -> Unit,
    onOpenAiAssistant: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "দ্রুত কাজ",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            QuickActionTile(
                title = "নতুন মেমো",
                subtitle = "বিক্রি ও রসিদ",
                icon = Icons.Rounded.ReceiptLong,
                iconTint = MaterialTheme.colorScheme.primary,
                iconBg = MaterialTheme.colorScheme.primaryContainer,
                onClick = onQuickNewMemo,
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_new_memo_button"),
            )
            QuickActionTile(
                title = "স্টক যোগ",
                subtitle = "নতুন ফোন/মডেল",
                icon = Icons.Rounded.AddBox,
                iconTint = DealerTheme.finance.profit,
                iconBg = DealerTheme.finance.profitBg,
                onClick = onQuickAddStock,
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_add_stock_button"),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            QuickActionTile(
                title = "বাকি জমা",
                subtitle = "টাকা আদায় করুন",
                icon = Icons.Rounded.Payments,
                iconTint = DealerTheme.finance.due,
                iconBg = DealerTheme.finance.dueBg,
                onClick = onQuickBakiCollect,
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_baki_collect_button"),
            )
            QuickActionTile(
                title = "দাম আপডেট",
                subtitle = "নতুন রেট সেট করুন",
                icon = Icons.Rounded.PriceChange,
                iconTint = MaterialTheme.colorScheme.secondary,
                iconBg = MaterialTheme.colorScheme.secondaryContainer,
                onClick = onQuickPriceUpdate,
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_price_update_button"),
            )
        }
        QuickActionTile(
            title = "কমিশন হিসাব",
            subtitle = "দোকান ও তারিখভিত্তিক মাসিক কমিশন দেখুন",
            icon = Icons.Rounded.Percent,
            iconTint = MaterialTheme.colorScheme.secondary,
            iconBg = MaterialTheme.colorScheme.secondaryContainer,
            onClick = onQuickCommission,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("quick_commission_button"),
        )
        QuickActionTile(
            title = "স্মার্ট এআই সহকারী",
            subtitle = "বিক্রি বিশ্লেষণ, স্টক ও বাকি আদায়ের পরামর্শ নিন",
            icon = Icons.Rounded.AutoAwesome,
            iconTint = MaterialTheme.colorScheme.primary,
            iconBg = MaterialTheme.colorScheme.primaryContainer,
            onClick = onOpenAiAssistant,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("quick_ai_assistant_button"),
        )
    }
}

@Composable
private fun LowStockBanner(
    lowStockCount: Int,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("low_stock_alert_banner"),
        shape = RoundedCornerShape(16.dp),
        color = DealerTheme.finance.dueBg,
        border = BorderStroke(1.dp, DealerTheme.finance.due.copy(alpha = 0.25f)),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(DealerTheme.finance.due.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = DealerTheme.finance.due,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$lowStockCount টি মডেলের স্টক কম/শেষ",
                    style = MaterialTheme.typography.titleSmall,
                    color = DealerTheme.finance.due,
                )
                Text(
                    text = "স্টক ট্যাবে গিয়ে দ্রুত আপডেট করুন",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun HomeEmptyMemosCard(
    hasProducts: Boolean,
    onQuickAddStock: () -> Unit,
    onQuickNewMemo: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, DealerTheme.finance.subtleBorder),
    ) {
        EmptyLedgerView(
            title = "এখনও কোনো মেমো তৈরি হয়নি",
            subtitle = "প্রথমে স্টকে মোবাইল যোগ করুন, তারপর সহজেই মেমো তৈরি ও বাকির হিসাব রাখুন।",
            actionLabel = if (!hasProducts) "প্রথম মোবাইল যোগ করুন" else "নতুন মেমো তৈরি করুন",
            onActionClick = if (!hasProducts) onQuickAddStock else onQuickNewMemo,
        )
    }
}

@Composable
private fun HeroMiniStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlightColor: Color = Color.White,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFC4DDD8),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = highlightColor,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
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
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun MemoSummaryRow(
    memo: Memo,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, DealerTheme.finance.subtleBorder),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (memo.dueAmount > 0) DealerTheme.finance.dueBg else DealerTheme.finance.profitBg
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (memo.dueAmount > 0) Icons.Rounded.AccountBalanceWallet else Icons.Rounded.ReceiptLong,
                    contentDescription = null,
                    tint = if (memo.dueAmount > 0) DealerTheme.finance.due else DealerTheme.finance.profit,
                    modifier = Modifier.size(21.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = memo.customerName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${memo.memoNumber} • ${memo.totalUnits} টি • ${FormatUtils.formatShortDateBn(memo.dateKey)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = FormatUtils.formatTaka(memo.grandTotal),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(3.dp))
                if (memo.dueAmount > 0) {
                    StatusPill(
                        text = "বাকি ${FormatUtils.formatTaka(memo.dueAmount)}",
                        containerColor = DealerTheme.finance.dueBg,
                        contentColor = DealerTheme.finance.due,
                    )
                } else {
                    StatusPill(
                        text = "পরিশোধিত",
                        containerColor = DealerTheme.finance.profitBg,
                        contentColor = DealerTheme.finance.profit,
                    )
                }
            }
        }
    }
}

private data class HomeDashboardStats(
    val todaySales: Long,
    val todayProfit: Long,
    val todayCollected: Long,
    val totalMarketDue: Long,
    val totalStockUnits: Long,
    val lowStockCount: Int,
)
