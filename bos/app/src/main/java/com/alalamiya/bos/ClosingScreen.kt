package com.alalamiya.bos

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.alalamiya.bos.data.BosDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun ClosingScreen(db: BosDatabase) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val fmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    var last by remember { mutableStateOf<Long?>(null) }
    var date by remember { mutableStateOf(System.currentTimeMillis()) }
    var ask by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(busy) { last = withContext(Dispatchers.IO) { db.settings().get("closed_until")?.toLongOrNull() } }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("آخر إقفال: " + (last?.let { fmt.format(Date(it)) } ?: "لا يوجد"), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        Text(
            "عند الإقفال يحدث الآتي:\n" +
                "• تُرحَّل أرصدة الحسابات (أصول، التزامات، حقوق ملكية، نقدية) كقيد افتتاحي في اليوم التالي للتاريخ.\n" +
                "• يُرحَّل صافي الربح أو الخسارة إلى رأس المال، ولا تُرحَّل حسابات الإيرادات والمصروفات.\n" +
                "• أرصدة العملاء والموردين وكميات المخزون تبقى كما هي.\n" +
                "• تُحذف نهائيًا كل الفواتير والسندات والقيود والعمليات المخزنية حتى تاريخ الإقفال، ويُقفل ذلك التاريخ فلا يمكن إضافة أو تعديل أي شيء فيه.",
            style = MaterialTheme.typography.bodyMedium
        )
        Text("تُحفظ نسخة احتياطية تلقائيًا قبل التنفيذ، ويمكن استرجاعها من «النسخ الاحتياطي».", color = Color(0xFF1565C0), style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = { pickDate(ctx, date, false) { date = it } }, modifier = Modifier.fillMaxWidth()) { Text("تاريخ الإقفال: " + fmt.format(Date(date))) }
        Button(enabled = !busy, onClick = { typed = ""; ask = true }, modifier = Modifier.fillMaxWidth()) { Text("تنفيذ الإقفال") }
    }

    if (ask) {
        AlertDialog(
            onDismissRequest = { ask = false }, title = { Text("تأكيد الإقفال السنوي") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("سيتم حذف كل البيانات حتى ${fmt.format(Date(date))}. اكتب كلمة (إقفال) للتأكيد.")
                    UnderlineField(typed, { typed = it }, "إقفال")
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (typed.trim() != "إقفال") { Toast.makeText(ctx, "اكتب كلمة إقفال للتأكيد", Toast.LENGTH_SHORT).show(); return@TextButton }
                    ask = false
                    scope.launch {
                        busy = true
                        val end = Calendar.getInstance().apply {
                            timeInMillis = date; set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999)
                        }.timeInMillis
                        val msg = withContext(Dispatchers.IO) {
                            try {
                                Backup.snapshot(ctx, db)
                            } catch (e: Exception) { return@withContext "تعذّر حفظ النسخة الاحتياطية، لم يتم الإقفال" }
                            try { Ledger(db).closeYear(minOf(end, System.currentTimeMillis())); null } catch (e: Exception) { e.message ?: "تعذّر الإقفال" }
                        }
                        Toast.makeText(ctx, msg ?: "تم الإقفال حتى ${fmt.format(Date(date))}", Toast.LENGTH_LONG).show()
                        busy = false
                    }
                }) { Text("إقفال", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { ask = false }) { Text("إلغاء") } }
        )
    }
}
