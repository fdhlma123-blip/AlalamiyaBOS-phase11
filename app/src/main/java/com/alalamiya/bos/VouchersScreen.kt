package com.alalamiya.bos

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alalamiya.bos.data.Account
import com.alalamiya.bos.data.BosDatabase
import com.alalamiya.bos.data.Voucher
import com.alalamiya.bos.data.VoucherLine
import com.alalamiya.bos.ui.money
import com.alalamiya.bos.ui.toMilli
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class VDraft(val ref: AccRef, val name: String, val amount: String, val note: String, val sub: String)
private data class Cand(val ref: AccRef, val name: String, val sub: String)

private val ReceiptColor = Color(0xFF2E7D32)
private val PaymentColor = Color(0xFFB3261E)

@Composable
fun VouchersScreen(db: BosDatabase) {
    var editing by remember { mutableStateOf(false) }
    BackHandler(enabled = editing) { editing = false }
    if (editing) VoucherEditor(db) { editing = false } else VoucherList(db) { editing = true }
}

@Composable
private fun VoucherCard(v: Voucher, fmt: SimpleDateFormat, onClick: () -> Unit) {
    val receipt = v.type == "receipt"
    val c = if (receipt) ReceiptColor else PaymentColor
    Card(
        onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(Modifier.padding(12.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(c.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                Icon(if (receipt) Icons.Filled.ArrowDownward else Icons.Filled.ArrowUpward, null, tint = c)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text((if (receipt) "سند قبض" else "سند صرف") + " #${v.id}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    fmt.format(Date(v.date)) + if (v.note.isNotBlank()) "  •  ${v.note}" else "",
                    style = MaterialTheme.typography.bodySmall, color = Color.Gray, maxLines = 1
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(v.amount.money(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = c)
                if (v.currency != "YER" && v.rate > 0) {
                    Text("${Ledger.fromBase(v.amount, v.rate).money()} ${v.currency}", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                }
            }
        }
    }
}

@Composable
private fun VoucherList(db: BosDatabase, onNew: () -> Unit) {
    val list by db.vouchers().observeRecent().collectAsStateWithLifecycle(emptyList())
    val parties by db.customers().observeAll().collectAsStateWithLifecycle(emptyList())
    val accounts by db.accounts().observeAllAccounts().collectAsStateWithLifecycle(emptyList())
    val fmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    var selected by remember { mutableStateOf<Voucher?>(null) }
    val pager = rememberPagerState(pageCount = { 3 })
    val receipts = list.filter { it.type == "receipt" }
    val payments = list.filter { it.type != "receipt" }
    val inSum = receipts.sumOf { it.amount }
    val outSum = payments.sumOf { it.amount }
    val labels = listOf("الكل (${list.size})", "القبض (${receipts.size})", "الصرف (${payments.size})")
    Scaffold(floatingActionButton = {
        if (Session.can(Dest.VOUCHERS, 1)) FloatingActionButton(onClick = onNew, containerColor = BosBlue, contentColor = Color.White) { Icon(Icons.Filled.Add, "سند جديد") }
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            SummaryBar(
                "إجمالي القبض" to inSum.money(), "إجمالي الصرف" to outSum.money(), "الصافي" to (inSum - outSum).money(),
                Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)
            )
            SwipeTabs(labels, pager, Modifier.weight(1f)) { p ->
                val shownList = when (p) { 1 -> receipts; 2 -> payments; else -> list }
                if (shownList.isEmpty()) {
                    EmptyState(Icons.Filled.Folder, "لا توجد سندات")
                } else {
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp, 12.dp, 12.dp, 88.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(shownList, key = { it.id }) { v -> VoucherCard(v, fmt) { selected = v } }
                    }
                }
            }
        }
    }
    selected?.let { v -> VoucherDetail(db, v, parties.associate { it.id to it.name }, accounts.associate { it.id to it.name }) { selected = null } }
}

@Composable
private fun VoucherDetail(db: BosDatabase, v: Voucher, partyNames: Map<Long, String>, accNames: Map<Long, String>, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val fmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    var lines by remember(v.id) { mutableStateOf<List<VoucherLine>>(emptyList()) }
    var confirm by remember { mutableStateOf(false) }
    LaunchedEffect(v.id) { lines = withContext(Dispatchers.IO) { db.vouchers().linesOf(v.id) } }
    val foreign = v.currency != "YER" && v.rate > 0
    val rows = if (lines.isNotEmpty()) lines.map { l ->
        listOf(l.partyId?.let { partyNames[it] } ?: l.accountId?.let { accNames[it] } ?: "—", l.amount.money(), l.note)
    } else listOf(listOf(v.customerId?.let { partyNames[it] } ?: "—", v.amount.money(), ""))
    val title = (if (v.type == "receipt") "سند قبض" else "سند صرف") + " #${v.id}"
    val curNote = if (foreign) "العملة: ${v.currency} (سعر الصرف ${v.rate.money()}) — الإجمالي ${Ledger.fromBase(v.amount, v.rate).money()} ${v.currency}" else ""
    val spec = PdfSpec(
        fileName = "voucher-${v.id}.pdf", title = title,
        subtitle = Prefs.header(ctx) + "\n" + fmt.format(Date(v.date)) + (if (v.note.isNotBlank()) " — ${v.note}" else "") + (if (foreign) "\n$curNote" else ""),
        headers = listOf("الحساب", "المبلغ", "ملاحظة"), rows = rows, footer = listOf("الإجمالي: ${v.amount.money()}"), weights = listOf(2f, 1f, 1.5f)
    )
    AlertDialog(
        onDismissRequest = onClose, title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(fmt.format(Date(v.date)) + if (v.note.isNotBlank()) "  •  ${v.note}" else "", style = MaterialTheme.typography.bodySmall)
                if (foreign) Text(curNote, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                rows.forEach { r ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(r[0], Modifier.weight(1f)); Text(r[1], fontWeight = FontWeight.Bold)
                    }
                    if (r[2].isNotBlank()) Text(r[2], style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                }
                Text("الإجمالي: ${v.amount.money()}", style = MaterialTheme.typography.titleSmall)
                PdfActions(spec)
            }
        },
        confirmButton = { if (Session.can(Dest.VOUCHERS, 3)) TextButton(onClick = { confirm = true }) { Text("حذف السند", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onClose) { Text("إغلاق") } }
    )
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false }, title = { Text("حذف السند") },
            text = { Text("سيُحذف السند وقيوده، وتُعاد أرصدة الأطراف كما كانت قبله.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        try { withContext(Dispatchers.IO) { Ledger(db).deleteVoucher(v.id) }; confirm = false; onClose() }
                        catch (e: Exception) { Toast.makeText(ctx, e.message ?: "تعذّر الحذف", Toast.LENGTH_SHORT).show(); confirm = false }
                    }
                }) { Text("حذف") }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("إلغاء") } }
        )
    }
}

@Composable
private fun TypeToggle(text: String, selected: Boolean, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(10.dp)).background(if (selected) color else Color.Transparent).clickable(onClick = onClick).padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = if (selected) Color.White else Color(0xFF546E7A), fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun VoucherEditor(db: BosDatabase, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val cashAccounts by db.accounts().observeCashAccounts().collectAsStateWithLifecycle(emptyList())
    val currencies by db.currencies().observeAll().collectAsStateWithLifecycle(emptyList())
    val parties by db.customers().observeAll().collectAsStateWithLifecycle(emptyList())
    val accounts by db.accounts().observeAllAccounts().collectAsStateWithLifecycle(emptyList())
    val cashOptions = cashAccounts.ifEmpty { listOf(Account(code = "1100", name = "الصندوق", type = "asset")) }
    val fmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    var receipt by remember { mutableStateOf(true) }
    var fundCode by remember { mutableStateOf("1100") }
    var curCode by remember { mutableStateOf("YER") }
    var date by remember { mutableStateOf(System.currentTimeMillis()) }
    var remarks by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    val lines = remember { mutableStateListOf<VDraft>() }
    var picking by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val fundName = cashOptions.firstOrNull { it.code == fundCode }?.name ?: cashOptions.first().name
    val rate = currencies.firstOrNull { it.code == curCode }?.rate ?: 1000L
    val curLabel = if (curCode == "YER") "محلي" else curCode
    val accent = if (receipt) ReceiptColor else PaymentColor
    val parsed = lines.map { it.amount.toMilli() }
    val valid = lines.isNotEmpty() && parsed.all { it != null && it > 0 }
    val total = parsed.filterNotNull().sum()

    val matches = remember(query, parties, accounts, fundCode) {
        val q = query.trim()
        if (q.isEmpty()) emptyList() else {
            val skip = setOf("1200", "2100", fundCode)
            parties.filter { it.name.contains(q) }.take(5).map {
                Cand(AccRef(partyId = it.id), it.name, (if (it.kind == 1) "مورد" else "عميل") + " · " + balText(it.balance))
            } + accounts.filter { it.code !in skip && it.name.contains(q) }.take(5).map {
                Cand(AccRef(accountId = it.id), it.name, typeNameAr(it.type, it.code))
            }
        }
    }

    Column(Modifier.fillMaxSize().background(RefBg)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFFE8EDF3)).padding(4.dp)) {
                TypeToggle("سند قبض", receipt, ReceiptColor, Modifier.weight(1f)) { receipt = true }
                TypeToggle("سند صرف", !receipt, PaymentColor, Modifier.weight(1f)) { receipt = false }
            }
            RefCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Spinner(fundName, cashOptions.map { it.name }, { fundCode = cashOptions[it].code })
                        if (currencies.isNotEmpty()) {
                            Spinner(curLabel, currencies.map { if (it.code == "YER") "محلي" else it.code }, { curCode = currencies[it].code }, bold = true)
                        }
                        Text(fmt.format(Date(date)), Modifier.clickable { pickDate(ctx, date, false) { date = it } }, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                    UnderlineField(remarks, { remarks = it }, "ملاحظات")
                    if (rate != 1000L) Text("سعر الصرف: ${rate.money()} — تُحفظ المبالغ بالعملة المحلية بعد التحويل", fontSize = 12.sp, color = Color.Gray)
                }
            }
            Text(if (receipt) "الحسابات الدائنة (من أين استُلم المبلغ)" else "الحسابات المدينة (لمن صُرف المبلغ)", fontWeight = FontWeight.Bold, color = accent)
            RefCard {
                Column {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        UnderlineField(query, { query = it }, "اكتب اسم الحساب (عميل / مورد / حساب)", Modifier.weight(1f), centerHint = true)
                        PlusCircle({ picking = true })
                    }
                    matches.forEach { m ->
                        Row(
                            Modifier.fillMaxWidth().background(Color(0xFFF1F5FB))
                                .clickable { lines.add(VDraft(m.ref, m.name, "", "", m.sub)); query = "" }.padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(m.name, Modifier.weight(1f), fontSize = 16.sp, maxLines = 1)
                            Text(m.sub, fontSize = 13.sp, color = Color.Gray)
                        }
                    }
                }
            }
            if (lines.isEmpty()) Text("ابحث عن الحساب أعلاه أو اضغط + لاختياره من القائمة.", fontSize = 13.sp, color = Color.Gray)
            lines.forEachIndexed { i, l ->
                val a = l.amount.toMilli()
                Card(
                    Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(l.name, fontWeight = FontWeight.Bold)
                                Text(l.sub, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                            }
                            IconButton(onClick = { lines.removeAt(i) }) { Icon(Icons.Filled.Close, "حذف", tint = PaymentColor) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
                            NumField(l.amount, { lines[i] = l.copy(amount = it) }, Modifier.weight(1f), isError = a == null || a <= 0)
                            UnderlineField(l.note, { lines[i] = l.copy(note = it) }, "ملاحظة", Modifier.weight(1.4f))
                        }
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth().background(Color.White).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("الإجمالي ($curLabel)", style = MaterialTheme.typography.titleMedium)
                Text(total.money(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = accent)
            }
            if (rate != 1000L) Text("≈ ${Ledger.convert(total, rate).money()} محلي", fontSize = 12.sp, color = Color.Gray)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = valid && !busy, modifier = Modifier.weight(1f), onClick = {
                    scope.launch {
                        busy = true
                        try {
                            withContext(Dispatchers.IO) {
                                Ledger(db).postVoucherMulti(
                                    receipt, fundCode, date, remarks.trim(),
                                    lines.map { VLineIn(it.ref.partyId, it.ref.accountId, it.amount.toMilli() ?: 0L, it.note.trim()) },
                                    curCode, rate
                                )
                            }
                            onClose()
                        } catch (e: Exception) {
                            Toast.makeText(ctx, e.message ?: "تعذّر الحفظ", Toast.LENGTH_LONG).show()
                        }
                        busy = false
                    }
                }) { Text("حفظ السند") }
                OutlinedButton(onClick = onClose) { Text("إلغاء") }
            }
        }
    }
    if (picking) {
        AccountPickerDialog(db, exclude = setOf("1200", "2100", fundCode), onDismiss = { picking = false }) { ref, name ->
            lines.add(VDraft(ref, name, "", "", ""))
            picking = false
        }
    }
}
