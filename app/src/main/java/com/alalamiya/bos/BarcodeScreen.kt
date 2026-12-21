package com.alalamiya.bos

import android.content.Context
import android.graphics.Color as AColor
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alalamiya.bos.data.BosDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/** ملصقات باركود Code128 على A4: 3 أعمدة × 9 صفوف = 27 ملصقًا في الصفحة. */
object BarcodeLabels {
    private val C128 = ("212222 222122 222221 121223 121322 131222 122213 122312 132212 221213 221312 231212 112232 122132 122231 113222 " +
        "123122 123221 223211 221132 221231 213212 223112 312131 311222 321122 321221 312212 322112 322211 212123 212321 232121 111323 " +
        "131123 131321 112313 132113 132311 211313 231113 231311 112133 112331 132131 113123 113321 133121 313121 211331 231131 213113 " +
        "213311 213131 311123 311321 331121 312113 312311 332111 314111 221411 431111 111224 111422 121124 121421 141122 141221 112214 " +
        "112412 122114 122411 142112 142211 241211 221114 413111 241112 134111 111242 121142 121241 114212 124112 124211 411212 421112 " +
        "421211 212141 214121 412121 111143 111341 131141 114113 114311 411113 411311 113141 114131 311141 411131 211412 211214 211232 2331112").split(" ")

    fun code128(s: String): String? {
        if (s.isEmpty() || s.any { it.code !in 32..126 }) return null
        val codes = ArrayList<Int>()
        codes.add(104)                                   // Code B
        s.forEach { codes.add(it.code - 32) }
        var sum = codes[0]
        for (i in 1 until codes.size) sum += i * codes[i]
        codes.add(sum % 103); codes.add(106)
        return codes.joinToString("") { C128[it] }
    }

    private const val PW = 595
    private const val PH = 842
    private const val M = 24f

    fun write(ctx: Context, labels: List<Pair<String, String>>): File {
        val doc = PdfDocument()
        val cols = 3
        val rowsPer = 9
        val lw = (PW - 2 * M) / cols
        val lh = (PH - 2 * M) / rowsPer
        val np = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 8f; color = AColor.BLACK; textAlign = Paint.Align.CENTER }
        val bar = Paint().apply { color = AColor.BLACK }
        var pageNo = 0
        var page: PdfDocument.Page? = null
        labels.forEachIndexed { idx, (name, code) ->
            val pos = idx % (cols * rowsPer)
            if (pos == 0) {
                page?.let { doc.finishPage(it) }
                pageNo++
                page = doc.startPage(PdfDocument.PageInfo.Builder(PW, PH, pageNo).create())
            }
            val cv = page!!.canvas
            val col = pos % cols
            val row = pos / cols
            val left = M + col * lw
            val top = M + row * lh
            val bars = code128(code) ?: return@forEachIndexed
            val modules = bars.sumOf { it.digitToInt() } + 20
            val mw = (lw - 16f) / modules
            val k = np.breakText(name, true, lw - 8f, null)
            cv.drawText(if (k < name.length) name.substring(0, k) else name, left + lw / 2, top + 12, np)
            var x = left + 8f + 10 * mw
            var isBar = true
            bars.forEach { ch ->
                val w = ch.digitToInt() * mw
                if (isBar) cv.drawRect(x, top + 18, x + w, top + lh - 18, bar)
                x += w
                isBar = !isBar
            }
            cv.drawText(code, left + lw / 2, top + lh - 6, np)
        }
        page?.let { doc.finishPage(it) }
        val f = File(ctx.cacheDir, "barcodes.pdf")
        FileOutputStream(f).use { doc.writeTo(it) }
        doc.close()
        return f
    }
}

@Composable
fun BarcodeScreen(db: BosDatabase) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val items by db.items().observeAll().collectAsStateWithLifecycle(emptyList())
    var q by remember { mutableStateOf("") }
    val counts = remember { mutableStateMapOf<Long, Int>() }
    var file by remember { mutableStateOf<File?>(null) }
    val shown = remember(q, items) { if (q.isBlank()) items else items.filter { it.name.contains(q.trim()) || it.barcode.contains(q.trim()) } }
    val total = counts.values.sum()
    Column(Modifier.fillMaxSize()) {
        UnderlineField(q, { q = it }, "بحث بالاسم أو الباركود", Modifier.padding(12.dp))
        Text(
            "اضغط على الصنف لزيادة عدد ملصقاته، وزر (−) لإنقاصها. الأصناف التي بلا باركود يُولَّد لها رقم تلقائيًا ويُحفظ في الصنف ليعمل المسح.",
            style = MaterialTheme.typography.bodySmall, color = Color.Gray, modifier = Modifier.padding(horizontal = 12.dp)
        )
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(shown, key = { it.id }) { i ->
                val c = counts[i.id] ?: 0
                Card(
                    onClick = { counts[i.id] = c + 1 }, modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = if (c > 0) Color(0xFFE3F0FF) else Color.White)
                ) {
                    Row(Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(i.name, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(i.barcode.ifBlank { "سيُولَّد تلقائيًا" }, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                        }
                        if (c > 0) {
                            TextButton(onClick = { if (c <= 1) counts.remove(i.id) else counts[i.id] = c - 1 }) { Text("−") }
                            Text(c.toString(), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().background(Color.White).padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("عدد الملصقات: $total")
            Button(enabled = total > 0, onClick = {
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        try {
                            val labels = mutableListOf<Pair<String, String>>()
                            var skipped = 0
                            for (item in items.filter { (counts[it.id] ?: 0) > 0 }) {
                                var code = item.barcode
                                if (code.isBlank()) {
                                    code = item.id.toString().padStart(6, '0')
                                    db.items().update(item.copy(barcode = code))
                                }
                                if (BarcodeLabels.code128(code) == null) { skipped++; continue }
                                val n = counts[item.id] ?: 0
                                repeat(n) { labels.add(item.name to code) }
                            }
                            if (labels.isEmpty()) null to "لا توجد باركودات صالحة (Code128 يقبل الأحرف والأرقام الإنجليزية فقط)"
                            else BarcodeLabels.write(ctx, labels) to (if (skipped > 0) "تم تخطي $skipped صنف لباركوده غير صالح" else null)
                        } catch (e: Exception) { null to (e.message ?: "تعذّر الإنشاء") }
                    }
                    result.second?.let { Toast.makeText(ctx, it, Toast.LENGTH_LONG).show() }
                    file = result.first
                }
            }) { Text("إنشاء الملصقات") }
        }
    }
    file?.let { f ->
        PdfPreview(f, PdfSpec("barcodes.pdf", "ملصقات الباركود", "", emptyList(), emptyList(), emptyList())) { file = null }
    }
}
