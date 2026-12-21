package com.alalamiya.bos

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alalamiya.bos.data.BosDatabase
import com.alalamiya.bos.data.Lookup
import com.alalamiya.bos.ui.money
import kotlin.math.abs

internal val DebitColor = Color(0xFFB3261E)
internal val CreditColor = Color(0xFF2E7D32)
internal val NeutralColor = Color(0xFF78909C)

internal data class AccStyle(val color: Color, val icon: ImageVector)

/** رقم مجموعة الحساب: 1 عملاء، 2 موردون، 3 نقدية، 4 مصروفات، 5 إيرادات، 6 أخرى. */
internal fun accGroup(type: String, code: String): Int = when {
    code.startsWith("11") -> 3
    type == "expense" -> 4
    type == "income" -> 5
    else -> 6
}

internal fun accStyle(group: Int): AccStyle = when (group) {
    1 -> AccStyle(Color(0xFF1976D2), Icons.Filled.Person)
    2 -> AccStyle(Color(0xFFEF6C00), Icons.Filled.LocalShipping)
    3 -> AccStyle(Color(0xFF2E7D32), Icons.Filled.AccountBalanceWallet)
    4 -> AccStyle(Color(0xFFC62828), Icons.Filled.Payments)
    5 -> AccStyle(Color(0xFF00897B), Icons.Filled.Savings)
    else -> AccStyle(Color(0xFF6A1B9A), Icons.Filled.Folder)
}

@Composable
internal fun TypeAvatar(style: AccStyle, size: Dp = 44.dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(style.color.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(style.icon, null, tint = style.color, modifier = Modifier.size(size * 0.55f))
    }
}

@Composable
internal fun SoftChip(text: String, color: Color) {
    Text(
        text, color = color, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium, maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.12f)).padding(horizontal = 8.dp, vertical = 2.dp)
    )
}

/** الرصيد بمبلغ ملوّن وتحته كلمة «عليه» أو «له». موجب = عليه، سالب = له. */
@Composable
internal fun BalanceView(bal: Long, modifier: Modifier = Modifier) {
    val c = if (bal > 0) DebitColor else if (bal < 0) CreditColor else NeutralColor
    Column(modifier, horizontalAlignment = Alignment.End) {
        Text(abs(bal).money(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = c, maxLines = 1)
        if (bal != 0L) Text(if (bal > 0) "عليه" else "له", style = MaterialTheme.typography.labelSmall, color = c)
    }
}

@Composable
internal fun EmptyState(icon: ImageVector, text: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = Color(0xFFB0BEC5), modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(8.dp))
        Text(text, color = Color.Gray, textAlign = TextAlign.Center)
    }
}

/** شريط ملخص بثلاث قيم على خلفية متدرجة. كل زوج: (العنوان، القيمة). */
@Composable
internal fun SummaryBar(a: Pair<String, String>, b: Pair<String, String>, c: Pair<String, String>, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BarBrush).padding(vertical = 14.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        HeaderStat(a.first, a.second, Modifier.weight(1f))
        HeaderStat(b.first, b.second, Modifier.weight(1f))
        HeaderStat(c.first, c.second, Modifier.weight(1.2f))
    }
}

@Composable
internal fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = BosBlue)
            content()
        }
    }
}

@Composable
internal fun SearchField(value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value, onChange, modifier = modifier.fillMaxWidth(), singleLine = true,
        placeholder = { Text(hint) },
        leadingIcon = { Icon(Icons.Filled.Search, null) },
        trailingIcon = { if (value.isNotEmpty()) IconButton(onClick = { onChange("") }) { Icon(Icons.Filled.Close, "مسح") } },
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.White, unfocusedContainerColor = Color.White)
    )
}

@Composable
private fun ClassifyOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(10.dp))
        Text(label)
    }
}

/** يضيف التصنيف إلى قائمة التصنيفات (الإعدادات ← التصنيفات) إن لم يكن موجودًا. استدعِها من خيط IO. */
internal suspend fun ensureCategory(db: BosDatabase, name: String) {
    val n = name.trim()
    if (n.isEmpty()) return
    if (db.lookups().find(0, n) == null) db.lookups().insert(Lookup(kind = 0, name = n))
}

/** نافذة اختيار تصنيف لحساب: من القائمة المحفوظة أو إنشاء تصنيف جديد أو «بدون تصنيف». */
@Composable
internal fun ClassifyDialog(db: BosDatabase, title: String, current: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    val cats by db.lookups().observeKind(0).collectAsStateWithLifecycle(emptyList())
    var sel by remember { mutableStateOf(current) }
    var fresh by remember { mutableStateOf("") }
    val options = remember(cats, current) { (cats.map { it.name } + current).filter { it.isNotBlank() }.distinct() }
    val value = if (fresh.isNotBlank()) fresh.trim() else sel
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تصنيف: $title", maxLines = 2) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ClassifyOption("بدون تصنيف", sel.isEmpty() && fresh.isBlank()) { sel = ""; fresh = "" }
                options.forEach { o -> ClassifyOption(o, fresh.isBlank() && sel == o) { sel = o; fresh = "" } }
                Spacer(Modifier.height(10.dp))
                UnderlineField(fresh, { fresh = it }, "أو أضف تصنيفًا جديدًا")
            }
        },
        confirmButton = { TextButton(onClick = { onSave(value) }) { Text("حفظ") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
