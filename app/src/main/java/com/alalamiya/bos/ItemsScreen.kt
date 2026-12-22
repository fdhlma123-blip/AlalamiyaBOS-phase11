package com.alalamiya.bos

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material3.CardDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alalamiya.bos.data.BosDatabase
import com.alalamiya.bos.data.Item
import com.alalamiya.bos.data.ItemStock
import com.alalamiya.bos.data.OperationLog
import com.alalamiya.bos.ui.money
import com.alalamiya.bos.ui.toMilli
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ItemDialog(db: BosDatabase, initial: Item?, onDismiss: () -> Unit, onSave: (Item) -> Unit) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var unit by remember { mutableStateOf(initial?.unit ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "") }
    var group by remember { mutableStateOf(initial?.groupName ?: "") }
    var barcode by remember { mutableStateOf(initial?.barcode ?: "") }
    var cost by remember { mutableStateOf(initial?.costPrice?.money() ?: "") }
    var sale by remember { mutableStateOf(initial?.salePrice?.money() ?: "") }
    var min by remember { mutableStateOf(initial?.minStock?.money() ?: "") }
    var qty by remember { mutableStateOf("") }
    val scan = rememberLauncherForActivityResult(ScanContract()) { r -> r.contents?.let { barcode = it } }
    val c = cost.toMilli()
    val s = sale.toMilli()
    val m = min.toMilli()
    val q = qty.toMilli()
    val valid = name.isNotBlank() && c != null && c >= 0 && s != null && s >= 0 && m != null && m >= 0 && (initial != null || (q != null && q >= 0))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "صنف جديد" else "تعديل الصنف") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("اسم الصنف") })
                LookupField(db, 2, "الوحدة الأساسية", unit) { unit = it }
                LookupField(db, 0, "التصنيف", category) { category = it }
                LookupField(db, 1, "مجموعة الصنف", group) { group = it }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(barcode, { barcode = it }, label = { Text("الباركود") }, singleLine = true, modifier = Modifier.weight(1f))
                    TextButton(onClick = { scan.launch(ScanOptions().setPrompt("امسح الباركود")) }) { Text("مسح") }
                }
                OutlinedTextField(cost, { cost = it }, label = { Text("سعر التكلفة") }, singleLine = true, isError = c == null)
                OutlinedTextField(sale, { sale = it }, label = { Text("سعر البيع") }, singleLine = true, isError = s == null)
                OutlinedTextField(min, { min = it }, label = { Text("حد الطلب (الكمية الدنيا)") }, singleLine = true, isError = m == null)
                if (initial == null) {
                    OutlinedTextField(qty, { qty = it }, label = { Text("الكمية الافتتاحية") }, singleLine = true, isError = q == null)
                } else {
                    Text("الكمية الحالية: ${initial.quantity.money()} (تتغير بالفواتير فقط)", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = {
                val item = initial?.copy(
                    name = name.trim(), unit = unit.trim(), category = category.trim(), barcode = barcode.trim(), groupName = group.trim(),
                    costPrice = c ?: 0, salePrice = s ?: 0, minStock = m ?: 0
                ) ?: Item(
                    name = name.trim(), unit = unit.trim(), category = category.trim(), barcode = barcode.trim(), groupName = group.trim(),
                    costPrice = c ?: 0, salePrice = s ?: 0, minStock = m ?: 0, quantity = q ?: 0
                )
                onSave(item)
            }) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}

@Composable
private fun ItemCard(i: Item, onClick: () -> Unit) {
    val out = i.quantity <= 0
    val low = i.minStock > 0 && i.quantity > 0 && i.quantity <= i.minStock
    val c = if (out) Color(0xFFB3261E) else if (low) Color(0xFFEF6C00) else Color(0xFF2E7D32)
    Card(
        onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(Modifier.padding(12.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(c.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Inventory2, null, tint = c)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(i.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (i.unit.isNotBlank()) SoftChip(i.unit, Color(0xFF546E7A))
                    if (i.category.isNotBlank()) SoftChip(i.category, BosBlue)
                    if (i.salePrice > 0) SoftChip("بيع ${i.salePrice.money()}", Color(0xFF00897B))
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(i.quantity.money(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = c)
                Text(if (out) "نافد" else if (low) "منخفض" else "متوفر", style = MaterialTheme.typography.labelSmall, color = c)
            }
        }
    }
}

@Composable
fun ItemsScreen(db: BosDatabase) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val list by db.items().observeAll().collectAsStateWithLifecycle(emptyList())
    var query by remember { mutableStateOf("") }
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Item?>(null) }
    val categories = remember(list) { list.map { it.category }.filter { it.isNotBlank() }.distinct().sorted() }
    val pager = rememberPagerState(pageCount = { 3 + categories.size })
    val searched = remember(list, query) {
        val q = query.trim()
        if (q.isEmpty()) list else list.filter { it.name.contains(q) || it.barcode.contains(q) || it.category.contains(q) }
    }
    fun isOut(i: Item) = i.quantity <= 0
    fun isLow(i: Item) = i.minStock > 0 && i.quantity > 0 && i.quantity <= i.minStock
    fun pageItems(p: Int): List<Item> = when (p) {
        0 -> searched
        1 -> searched.filter { isLow(it) }
        2 -> searched.filter { isOut(it) }
        else -> searched.filter { it.category == categories.getOrNull(p - 3) }
    }
    val tabLabels = listOf("الكل (${searched.size})", "منخفضة (${searched.count { isLow(it) }})", "نافدة (${searched.count { isOut(it) }})") +
        categories.map { c -> "$c (${searched.count { it.category == c }})" }
    val stockValue = list.sumOf { Ledger.lineTotal(it.quantity, it.costPrice) }

    Scaffold(floatingActionButton = {
        if (Session.can(Dest.ITEMS, 1)) FloatingActionButton(onClick = { creating = true }, containerColor = BosBlue, contentColor = Color.White) { Icon(Icons.Filled.Add, "إضافة") }
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            SummaryBar(
                "عدد الأصناف" to list.size.toString(), "تحتاج طلب" to list.count { isLow(it) || isOut(it) }.toString(),
                "قيمة المخزون" to stockValue.money(), Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp)
            )
            SearchField(query, { query = it }, "بحث بالاسم أو الباركود", Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
            SwipeTabs(tabLabels, pager, Modifier.weight(1f)) { p ->
                val pageList = pageItems(p)
                if (pageList.isEmpty()) {
                    EmptyState(Icons.Filled.Inventory2, "لا توجد أصناف في هذا القسم")
                } else {
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp, 8.dp, 12.dp, 88.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(pageList, key = { it.id }) { i -> ItemCard(i) { if (Session.can(Dest.ITEMS, 2)) editing = i } }
                    }
                }
            }
        }
    }

    if (creating) {
        ItemDialog(db, null, { creating = false }) { item ->
            scope.launch {
                val dup = withContext(Dispatchers.IO) { db.items().findByName(item.name) != null }
                if (dup) {
                    Toast.makeText(ctx, "يوجد صنف بنفس الاسم", Toast.LENGTH_SHORT).show()
                } else {
                    try {
                        withContext(Dispatchers.IO) {
                            // الكمية الافتتاحية تُسجَّل بتوريد مخزني بقيده (من المخزون إلى مقابل التوريد) ليتطابق المخزون مع الدفاتر
                            val newId = db.items().insert(item.copy(quantity = 0))
                            if (item.quantity > 0L) {
                                Ledger(db).postStockMove(
                                    "receipt", db.warehouses().defaultId() ?: 1L, null,
                                    listOf(MoveLineIn(newId, item.quantity, item.costPrice)), "رصيد افتتاحي للصنف «${item.name}»"
                                )
                            }
                            db.log().insert(OperationLog(action = "add_item", details = item.name))
                        }
                        creating = false
                    } catch (e: Exception) {
                        Toast.makeText(ctx, e.message ?: "تعذّر حفظ الصنف", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }
    editing?.let { cur ->
        ItemDialog(db, cur, { editing = null }) { item ->
            scope.launch {
                withContext(Dispatchers.IO) {
                    db.items().update(item)
                    db.log().insert(OperationLog(action = "edit_item", details = item.name))
                }
                editing = null
            }
        }
    }
}
