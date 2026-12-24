package com.alalamiya.bos

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.sp
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alalamiya.bos.data.BosDatabase
import com.alalamiya.bos.data.Currency
import com.alalamiya.bos.data.OperationLog
import com.alalamiya.bos.ui.money
import com.alalamiya.bos.ui.toMilli
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun CurrenciesScreen(db: BosDatabase) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val list by db.currencies().observeAll().collectAsStateWithLifecycle(emptyList())
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Currency?>(null) }

    Scaffold(floatingActionButton = {
        if (Session.can(Dest.CURRENCIES, 1)) FloatingActionButton(onClick = { adding = true }, containerColor = BosBlue, contentColor = Color.White) { Icon(Icons.Filled.Add, "عملة جديدة") }
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Text(
                "العملة الأساسية (YER) تُحفظ بها كل الحسابات. الفواتير بعملة أخرى تُحوَّل بسعر الصرف المسجَّل وقت الحفظ، ولا يتغير أثرها لو تغيّر السعر لاحقًا.",
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp)
            )
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(list, key = { it.id }) { c ->
                    val base = c.code == "YER"
                    val baseName = list.firstOrNull { it.code == "YER" }?.name ?: "ريال"
                    Card(
                        onClick = { if (!base && Session.can(Dest.CURRENCIES, 2)) editing = c }, modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Row(Modifier.padding(12.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(46.dp).clip(CircleShape).background((if (base) Color(0xFF2E7D32) else BosBlue).copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(c.code, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = if (base) Color(0xFF2E7D32) else BosBlue, maxLines = 1)
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(c.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    if (base) "العملة الأساسية: تُحفظ بها كل الحسابات" else "1 ${c.code} = ${c.rate.money()} $baseName",
                                    style = MaterialTheme.typography.bodySmall, color = Color.Gray
                                )
                            }
                            if (base) SoftChip("أساسية", Color(0xFF2E7D32))
                        }
                    }
                }
            }
        }
    }

    if (adding) {
        var code by remember { mutableStateOf("") }
        var name by remember { mutableStateOf("") }
        var rate by remember { mutableStateOf("") }
        val r = rate.toMilli()
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text("عملة جديدة") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(code, { code = it.uppercase().take(5) }, label = { Text("الرمز (مثل USD أو SAR)") }, singleLine = true)
                    OutlinedTextField(name, { name = it }, label = { Text("الاسم") }, singleLine = true)
                    OutlinedTextField(rate, { rate = it }, label = { Text("كم ريال تساوي وحدة واحدة؟") }, singleLine = true, isError = rate.isNotBlank() && (r == null || r <= 0))
                }
            },
            confirmButton = {
                TextButton(enabled = code.length >= 2 && name.isNotBlank() && r != null && r > 0, onClick = {
                    scope.launch {
                        val exists = withContext(Dispatchers.IO) { db.currencies().findByCode(code) != null }
                        if (exists) {
                            Toast.makeText(ctx, "الرمز مستخدم مسبقًا", Toast.LENGTH_SHORT).show()
                        } else {
                            withContext(Dispatchers.IO) {
                                db.currencies().insert(Currency(code = code, name = name.trim(), rate = r ?: 1000))
                                db.log().insert(OperationLog(action = "add_currency", details = code))
                            }
                            adding = false
                        }
                    }
                }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { adding = false }) { Text("إلغاء") } }
        )
    }

    editing?.let { c ->
        var name by remember(c.id) { mutableStateOf(c.name) }
        var rate by remember(c.id) { mutableStateOf(c.rate.money()) }
        val r = rate.toMilli()
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("تعديل ${c.code}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("الاسم") }, singleLine = true)
                    OutlinedTextField(rate, { rate = it }, label = { Text("سعر الصرف") }, singleLine = true, isError = r == null || r <= 0)
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank() && r != null && r > 0, onClick = {
                    scope.launch(Dispatchers.IO) {
                        db.currencies().update(c.copy(name = name.trim(), rate = r ?: c.rate))
                        db.log().insert(OperationLog(action = "edit_currency", details = c.code))
                    }
                    editing = null
                }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("إلغاء") } }
        )
    }
}
