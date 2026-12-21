package com.alalamiya.bos

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alalamiya.bos.data.AppSetting
import com.alalamiya.bos.data.BosDatabase
import com.alalamiya.bos.data.Customer
import com.alalamiya.bos.data.Item
import com.alalamiya.bos.ui.money
import com.alalamiya.bos.ui.toMilli
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** kind: 0 نفاد، 1 انخفاض مخزون، 2 اقتراب من سقف الحساب. */
data class AlertItem(val title: String, val detail: String, val kind: Int)

fun buildAlerts(items: List<Item>, parties: List<Customer>, stockOn: Boolean, minDefault: Long, limitOn: Boolean): List<AlertItem> {
    val out = mutableListOf<AlertItem>()
    if (stockOn) {
        for (i in items) {
            val th = if (i.minStock > 0) i.minStock else minDefault
            if (th <= 0 && i.quantity >= 0) continue
            if (i.quantity <= 0) out.add(AlertItem(i.name, "نفد المخزون (الكمية ${i.quantity.money()})", 0))
            else if (i.quantity <= th) out.add(AlertItem(i.name, "انخفض المخزون: ${i.quantity.money()} (الحد ${th.money()})", 1))
        }
    }
    if (limitOn) {
        for (p in parties) {
            if (p.debitLimit > 0 && p.balance * 10 >= p.debitLimit * 9)
                out.add(AlertItem(p.name, "قريب من سقف المديونية: ${p.balance.money()} من ${p.debitLimit.money()}", 2))
            if (p.creditLimit > 0 && -p.balance * 10 >= p.creditLimit * 9)
                out.add(AlertItem(p.name, "قريب من سقف الدائنية: ${(-p.balance).money()} من ${p.creditLimit.money()}", 2))
        }
    }
    return out
}

@Composable
fun rememberAlerts(db: BosDatabase): List<AlertItem> {
    val items by db.items().observeAll().collectAsStateWithLifecycle(emptyList())
    val parties by db.customers().observeAll().collectAsStateWithLifecycle(emptyList())
    val stock by db.settings().observe("alert_stock").collectAsStateWithLifecycle(null)
    val min by db.settings().observe("alert_stock_min").collectAsStateWithLifecycle(null)
    val lim by db.settings().observe("alert_limit").collectAsStateWithLifecycle(null)
    return remember(items, parties, stock, min, lim) { buildAlerts(items, parties, stock != "0", min?.toLongOrNull() ?: 0L, lim != "0") }
}

@Composable
fun AlertBell(db: BosDatabase, onClick: () -> Unit) {
    val n = rememberAlerts(db).size
    Box(Modifier.clickable(onClick = onClick).padding(6.dp)) {
        Icon(Icons.Filled.Notifications, "التنبيهات", tint = Color.White, modifier = Modifier.size(28.dp))
        if (n > 0) {
            Box(Modifier.align(Alignment.TopEnd).size(18.dp).clip(CircleShape).background(Color(0xFFE53935)), contentAlignment = Alignment.Center) {
                Text(if (n > 99) "99+" else n.toString(), color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun AlertsScreen(db: BosDatabase) {
    val scope = rememberCoroutineScope()
    val alerts = rememberAlerts(db)
    val stockOn by db.settings().observe("alert_stock").collectAsStateWithLifecycle(null)
    val limOn by db.settings().observe("alert_limit").collectAsStateWithLifecycle(null)
    val minS by db.settings().observe("alert_stock_min").collectAsStateWithLifecycle(null)
    fun put(k: String, v: String) { scope.launch(Dispatchers.IO) { db.settings().put(AppSetting(k, v)) } }
    Column(Modifier.fillMaxSize()) {
        Card(Modifier.fillMaxWidth().padding(12.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("خيارات التنبيهات", fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("تنبيه نفاد وانخفاض المخزون", Modifier.weight(1f))
                    Switch(checked = stockOn != "0", onCheckedChange = { put("alert_stock", if (it) "1" else "0") })
                }
                var th by remember(minS) { mutableStateOf((minS?.toLongOrNull() ?: 0L).let { if (it == 0L) "" else it.money() }) }
                UnderlineField(th, { th = it; put("alert_stock_min", (it.toMilli() ?: 0L).toString()) }, "تنبيه عندما تكون الكمية أقل من أو تساوي (للأصناف بلا حد طلب)")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("تنبيه الاقتراب من سقف الحساب (90%)", Modifier.weight(1f))
                    Switch(checked = limOn != "0", onCheckedChange = { put("alert_limit", if (it) "1" else "0") })
                }
            }
        }
        if (alerts.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { Text("لا توجد تنبيهات") }
        } else {
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(12.dp, 0.dp, 12.dp, 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(alerts.size) { i ->
                    val a = alerts[i]
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.padding(12.dp)) {
                            Text(a.title, fontWeight = FontWeight.Bold, color = when (a.kind) { 0 -> Color(0xFFB3261E); 1 -> Color(0xFFEF6C00); else -> Color(0xFF1565C0) })
                            Text(a.detail, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}
