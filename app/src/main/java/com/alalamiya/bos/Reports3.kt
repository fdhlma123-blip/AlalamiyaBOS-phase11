package com.alalamiya.bos

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alalamiya.bos.data.BosDatabase
import com.alalamiya.bos.ui.money

private data class Sheet(val title: String, val amount: Long?, val kind: Int)   // kind: 0 صف، 1 عنوان قسم، 2 إجمالي

/** المركز المالي من دفتر القيود: الأصول = الالتزامات + حقوق الملكية (+ صافي ربح الفترة). */
@Composable
fun BalanceSheetScreen(db: BosDatabase) {
    val ctx = LocalContext.current
    val accs by db.accounts().observeAccBalances().collectAsStateWithLifecycle(emptyList())
    val assets = mutableListOf<Pair<String, Long>>()
    val liab = mutableListOf<Pair<String, Long>>()
    val equity = mutableListOf<Pair<String, Long>>()
    var profit = 0L
    for (a in accs) {
        val b = a.debit - a.credit
        when {
            a.type == "income" -> profit -= b
            a.type == "expense" -> profit -= b
            b == 0L -> {}
            a.type == "asset" || (a.type == "other" && b > 0) -> assets.add(a.name to b)
            a.type == "liability" || (a.type == "other" && b < 0) -> liab.add(a.name to -b)
            a.type == "equity" -> equity.add(a.name to -b)
        }
    }
    val tA = assets.sumOf { it.second }
    val tL = liab.sumOf { it.second }
    val tE = equity.sumOf { it.second } + profit
    val rows = mutableListOf<Sheet>()
    rows.add(Sheet("الأصول", null, 1)); assets.forEach { rows.add(Sheet(it.first, it.second, 0)) }; rows.add(Sheet("إجمالي الأصول", tA, 2))
    rows.add(Sheet("الالتزامات", null, 1)); liab.forEach { rows.add(Sheet(it.first, it.second, 0)) }; rows.add(Sheet("إجمالي الالتزامات", tL, 2))
    rows.add(Sheet("حقوق الملكية", null, 1)); equity.forEach { rows.add(Sheet(it.first, it.second, 0)) }
    rows.add(Sheet("صافي ربح / خسارة الفترة", profit, 0)); rows.add(Sheet("إجمالي حقوق الملكية", tE, 2))
    rows.add(Sheet("إجمالي الالتزامات وحقوق الملكية", tL + tE, 2))
    val spec = PdfSpec(
        fileName = "balance-sheet.pdf", title = "المركز المالي", subtitle = Prefs.header(ctx),
        headers = listOf("البند", "المبلغ"), rows = rows.map { listOf(it.title, it.amount?.money() ?: "") },
        footer = listOf(if (tA == tL + tE) "الميزانية متوازنة" else "فرق: ${(tA - tL - tE).money()}"), weights = listOf(2.4f, 1f)
    )
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        items(rows.size) { i ->
            val r = rows[i]
            when (r.kind) {
                1 -> Text(r.title, Modifier.fillMaxWidth().background(BarBrush).padding(8.dp), color = Color.White, fontWeight = FontWeight.Bold)
                2 -> Row(Modifier.fillMaxWidth().background(Color(0xFFD6E6FA)).padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(r.title, fontWeight = FontWeight.Bold); Text((r.amount ?: 0L).money(), fontWeight = FontWeight.Bold)
                }
                else -> Row(Modifier.fillMaxWidth().background(Color.White).padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(r.title, Modifier.weight(1f)); Text((r.amount ?: 0L).money())
                }
            }
        }
        item {
            Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (tA == tL + tE) "الميزانية متوازنة" else "الميزانية غير متوازنة — الفرق ${(tA - tL - tE).money()}", style = MaterialTheme.typography.bodySmall)
                PdfActions(spec)
            }
        }
    }
}

/** أرصدة العملاء (kind=0) أو الموردين (kind=1). */
@Composable
fun BalancesScreen(db: BosDatabase, kind: Int, onParty: (Long) -> Unit) {
    val ctx = LocalContext.current
    val parties by db.customers().observeKind(kind).collectAsStateWithLifecycle(emptyList())
    var q by remember { mutableStateOf("") }
    val pager = rememberPagerState(pageCount = { 3 })
    val rows = remember(parties, q) {
        val t = q.trim()
        parties.filter { it.balance != 0L && (t.isEmpty() || it.name.contains(t)) }
    }
    val debitRows = rows.filter { it.balance > 0 }
    val creditRows = rows.filter { it.balance < 0 }
    val debit = debitRows.sumOf { it.balance }
    val credit = creditRows.sumOf { -it.balance }
    val net = debit - credit
    val title = if (kind == 0) "أرصدة العملاء" else "أرصدة الموردين"
    val spec = PdfSpec(
        fileName = "balances-$kind.pdf", title = title, subtitle = Prefs.header(ctx),
        headers = listOf("الاسم", "الرصيد"), rows = rows.map { listOf(it.name, balText(it.balance)) },
        footer = listOf("إجمالي عليهم: ${debit.money()}", "إجمالي لهم: ${credit.money()}"), weights = listOf(2.5f, 2f)
    )
    Column(Modifier.fillMaxSize()) {
        SummaryBar(
            "إجمالي عليهم" to debit.money(), "إجمالي لهم" to credit.money(), "الصافي" to (if (net == 0L) "0" else balText(net)),
            Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp)
        )
        SearchField(q, { q = it }, "بحث بالاسم", Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
        SwipeTabs(listOf("الكل (${rows.size})", "عليهم (${debitRows.size})", "لهم (${creditRows.size})"), pager, Modifier.weight(1f)) { page ->
            val pageRows = when (page) { 1 -> debitRows; 2 -> creditRows; else -> rows }
            if (pageRows.isEmpty()) {
                EmptyState(Icons.Filled.Folder, "لا توجد أرصدة")
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(pageRows, key = { it.id }) { party ->
                        Card(
                            onClick = { onParty(party.id) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Row(Modifier.padding(12.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                TypeAvatar(accStyle(if (party.kind == 1) 2 else 1))
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(party.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                                    if (party.groupName.isNotBlank()) SoftChip(party.groupName, Color(0xFF546E7A))
                                }
                                BalanceView(party.balance)
                            }
                        }
                    }
                }
            }
        }
        Box(Modifier.padding(12.dp)) { PdfActions(spec) }
    }
}

/** المخزون المتبقي بالكمية والقيمة (بسعر التكلفة): تبويب لكل مستودع، ويُسحب بينها. */
@Composable
fun StockRemainingScreen(db: BosDatabase) {
    val ctx = LocalContext.current
    val items by db.items().observeAll().collectAsStateWithLifecycle(emptyList())
    val warehouses by db.warehouses().observeAll().collectAsStateWithLifecycle(emptyList())
    val stock by db.stock().observeAll().collectAsStateWithLifecycle(emptyList())
    val pager = rememberPagerState(pageCount = { 1 + warehouses.size })
    fun widOf(page: Int): Long? = if (page == 0) null else warehouses.getOrNull(page - 1)?.id
    fun qtyMap(w: Long?): Map<Long, Long> =
        if (w == null) items.associate { it.id to it.quantity } else stock.filter { it.warehouseId == w }.associate { it.itemId to it.quantity }

    val curQty = remember(items, stock, warehouses, pager.currentPage) { qtyMap(widOf(pager.currentPage)) }
    val curRows = items.filter { (curQty[it.id] ?: 0L) != 0L }
    val total = curRows.sumOf { Ledger.lineTotal(curQty[it.id] ?: 0L, it.costPrice) }
    val lowCount = curRows.count { it.minStock > 0 && (curQty[it.id] ?: 0L) <= it.minStock }
    val spec = PdfSpec(
        fileName = "stock-remaining.pdf", title = "المخزون المتبقي", subtitle = Prefs.header(ctx),
        headers = listOf("الصنف", "الكمية", "القيمة"),
        rows = curRows.map { listOf(it.name, "${(curQty[it.id] ?: 0L).money()} ${it.unit}", Ledger.lineTotal(curQty[it.id] ?: 0L, it.costPrice).money()) },
        footer = listOf("إجمالي القيمة: ${total.money()}"), weights = listOf(3f, 1.4f, 1.4f)
    )
    val tabs = listOf("كل المستودعات") + warehouses.map { it.name }
    Column(Modifier.fillMaxSize()) {
        SummaryBar(
            "عدد الأصناف" to curRows.size.toString(), "القيمة (التكلفة)" to total.money(), "منخفضة" to lowCount.toString(),
            Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)
        )
        SwipeTabs(tabs, pager, Modifier.weight(1f)) { page ->
            val qty = remember(items, stock, warehouses, page) { qtyMap(widOf(page)) }
            val pageRows = items.filter { (qty[it.id] ?: 0L) != 0L }
            if (pageRows.isEmpty()) {
                EmptyState(Icons.Filled.Inventory2, "لا يوجد مخزون")
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(pageRows, key = { it.id }) { i ->
                        val q = qty[i.id] ?: 0L
                        val low = i.minStock > 0 && q <= i.minStock
                        val c = if (q <= 0) DebitColor else if (low) Color(0xFFEF6C00) else CreditColor
                        Card(
                            Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Row(Modifier.padding(12.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                TypeAvatar(AccStyle(c, Icons.Filled.Inventory2))
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(i.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text("تكلفة الوحدة ${i.costPrice.money()}", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("${q.money()} ${i.unit}", fontWeight = FontWeight.Bold, color = c)
                                    Text(Ledger.lineTotal(q, i.costPrice).money(), style = MaterialTheme.typography.labelMedium, color = Color.Gray)
                                }
                            }
                        }
                    }
                }
            }
        }
        Box(Modifier.padding(12.dp)) { PdfActions(spec) }
    }
}
