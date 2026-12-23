package com.alalamiya.bos

import androidx.compose.material3.AlertDialog
import androidx.compose.material.icons.filled.BugReport
import android.content.Context
import android.content.ClipboardManager
import android.content.ClipData
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import com.alalamiya.bos.ui.Fmt
import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.FilterChip
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.fragment.app.FragmentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.alalamiya.bos.data.AppSetting
import com.alalamiya.bos.data.BosDatabase
import androidx.compose.foundation.layout.size
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import kotlinx.coroutines.delay

@Composable
fun SettingsScreen(go: (Dest) -> Unit = {}, onLogout: () -> Unit = {}) {
    val ctx = LocalContext.current
    var name by remember { mutableStateOf(Prefs.storeName(ctx)) }
    var phone by remember { mutableStateOf(Prefs.storePhone(ctx)) }
    var address by remember { mutableStateOf(Prefs.storeAddress(ctx)) }
    var lockOn by remember { mutableStateOf(Prefs.lockEnabled(ctx)) }
    var pin1 by remember { mutableStateOf("") }
    var pin2 by remember { mutableStateOf("") }
    var cur by remember { mutableStateOf("") }
    var auto by remember { mutableStateOf(Prefs.autoBackup(ctx)) }
    var bioOn by remember { mutableStateOf(Prefs.biometric(ctx)) }
    var dec by remember { mutableIntStateOf(Prefs.decimals(ctx)) }
    var lockSec by remember { mutableIntStateOf(Prefs.lockSeconds(ctx)) }
    var printerName by remember { mutableStateOf(Prefs.printerName(ctx)) }
    var paper by remember { mutableIntStateOf(Prefs.paperMm(ctx)) }
    var showPrinters by remember { mutableStateOf(false) }
    var open by remember { mutableIntStateOf(0) }
    val db = remember { BosDatabase.get(ctx) }
    var allowNeg by remember { mutableStateOf(false) }
    var crashText by remember { mutableStateOf(Crash.last(ctx)) }
    var showCrash by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { allowNeg = withContext(Dispatchers.IO) { db.settings().get("allow_negative_stock") == "1" } }
    val scope = rememberCoroutineScope()
    val askBt = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) showPrinters = true }
    var msg by remember { mutableStateOf<String?>(null) }
    val numPin = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
    val toggle = { i: Int -> open = if (open == i) -1 else i }
    val fieldShape = RoundedCornerShape(12.dp)
    val btnShape = RoundedCornerShape(12.dp)

    LaunchedEffect(msg) { if (msg != null) { delay(3000); msg = null } }

    Column(Modifier.fillMaxSize()) {
        msg?.let { SettingsBanner(it) }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {

            SettingsSection(Icons.Filled.Category, "القوائم والتصنيفات", "التصنيفات، مجموعات الأصناف، الوحدات، الضريبة", open == 0, { toggle(0) }) {
                SettingsNavRow(Icons.Filled.Category, "التصنيفات", "تصنيفات العملاء والموردين والحسابات") { go(Dest.CATEGORIES) }
                SettingsNavRow(Icons.Filled.Inventory2, "مجموعة الصنف", "تجميع الأصناف في مجموعات") { go(Dest.GROUPS) }
                SettingsNavRow(Icons.Filled.Straighten, "وحدات القياس", "قطعة، كرتون، كيلو...") { go(Dest.UNITS) }
                SettingsNavRow(Icons.Filled.Calculate, "الضريبة", "نسب الضريبة والضريبة الافتراضية") { go(Dest.TAX) }
            }

            SettingsSection(Icons.Filled.Store, "بيانات المنشأة", name.ifBlank { "تظهر في رأس الفواتير وملفات PDF" }, open == 1, { toggle(1) }) {
                SettingsNote("تظهر في رأس ملفات PDF والفواتير المطبوعة.")
                OutlinedTextField(name, { name = it }, label = { Text("اسم المنشأة") }, singleLine = true, shape = fieldShape, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(phone, { phone = it }, label = { Text("أرقام التواصل") }, singleLine = true, shape = fieldShape, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(address, { address = it }, label = { Text("العنوان") }, singleLine = true, shape = fieldShape, modifier = Modifier.fillMaxWidth())
                Button(
                    onClick = { Prefs.setStore(ctx, name.trim(), phone.trim(), address.trim()); msg = "تم حفظ بيانات المنشأة" },
                    shape = btnShape, modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text("حفظ") }
            }

            SettingsSection(Icons.Filled.Lock, "الأمان والقفل", if (lockOn) "القفل مفعّل" else "القفل غير مفعّل", open == 2, { toggle(2) }) {
                if (!lockOn) {
                    SettingsNote("اختر رمزًا سريًا يُطلب عند فتح التطبيق.")
                    OutlinedTextField(pin1, { pin1 = it.filter(Char::isDigit).take(8) }, label = { Text("رمز سري (4 إلى 8 أرقام)") }, singleLine = true, shape = fieldShape, visualTransformation = PasswordVisualTransformation(), keyboardOptions = numPin, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(pin2, { pin2 = it.filter(Char::isDigit).take(8) }, label = { Text("تأكيد الرمز") }, singleLine = true, shape = fieldShape, visualTransformation = PasswordVisualTransformation(), keyboardOptions = numPin, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            if (pin1.length < 4) msg = "الرمز يجب أن يكون 4 أرقام على الأقل"
                            else if (pin1 != pin2) msg = "الرمزان غير متطابقين"
                            else { Prefs.setPin(ctx, pin1); lockOn = true; pin1 = ""; pin2 = ""; msg = "تم تفعيل القفل" }
                        },
                        shape = btnShape, modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("تفعيل القفل") }
                } else {
                    SettingsNote("القفل مفعّل ويُطلب الرمز عند فتح التطبيق وبعد غيابه المدة المحددة أدناه.")
                    if (Biometric.available(ctx)) {
                        SettingsSwitchRow(Icons.Filled.Fingerprint, "فتح التطبيق بالبصمة", null, bioOn) { bioOn = it; Prefs.setBiometric(ctx, it) }
                    }
                    SettingsLabel("إلغاء القفل")
                    OutlinedTextField(cur, { cur = it.filter(Char::isDigit).take(8) }, label = { Text("الرمز الحالي") }, singleLine = true, shape = fieldShape, visualTransformation = PasswordVisualTransformation(), keyboardOptions = numPin, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            if (Prefs.checkPin(ctx, cur)) { Prefs.clearPin(ctx); lockOn = false; cur = ""; msg = "تم إلغاء القفل" } else msg = "الرمز غير صحيح"
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        shape = btnShape, modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("إلغاء القفل") }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Timer, null, tint = BosBlue, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    SettingsLabel("قفل التطبيق بعد غياب (إن كان القفل مفعّلًا)")
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(30 to "30 ث", 60 to "دقيقة", 180 to "3 دقائق", 600 to "10 دقائق").forEach { (sec, l) ->
                        FilterChip(selected = lockSec == sec, onClick = { lockSec = sec; Prefs.setLockSeconds(ctx, sec) }, label = { Text(l) })
                    }
                }
            }

            SettingsSection(Icons.Filled.Backup, "النسخ الاحتياطي التلقائي", if (auto) "مفعّل: نسخة يومية" else "متوقف", open == 3, { toggle(3) }) {
                SettingsSwitchRow(Icons.Filled.Backup, "نسخة يومية داخل التطبيق", "يُحتفظ بآخر 7 أيام", auto) {
                    auto = it; Prefs.setAutoBackup(ctx, it); Background.setAutoBackup(ctx, it)
                }
                SettingsNote("النسخ التلقائية تُحفظ داخل التطبيق وتُحذف عند إزالته، فصدّر نسخة خارج الجهاز بشكل دوري من «النسخ الاحتياطي».")
                SettingsNavRow(Icons.Filled.Backup, "النسخ الاحتياطي والاستعادة", "تصدير نسخة أو استعادة نسخة سابقة") { go(Dest.BACKUP) }
            }

            SettingsSection(
                Icons.Filled.Print, "الطابعة الحرارية (بلوتوث)",
                if (printerName.isBlank()) "لم تُختر طابعة بعد" else "$printerName · ${if (paper < 80) 58 else 80} مم",
                open == 4, { toggle(4) }
            ) {
                SettingsNote(if (printerName.isBlank()) "اقرن الطابعة من إعدادات بلوتوث الجهاز أولًا ثم اخترها من هنا." else "الطابعة المختارة: $printerName")
                Button(
                    onClick = { if (Thermal.hasPermission(ctx)) showPrinters = true else askBt.launch(Manifest.permission.BLUETOOTH_CONNECT) },
                    shape = btnShape, modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text("اختيار طابعة مقترنة") }
                if (showPrinters) {
                    val devices = Thermal.pairedDevices(ctx)
                    if (devices.isEmpty()) SettingsNote("لا توجد أجهزة مقترنة.")
                    devices.forEach { (n, a) ->
                        SettingsNavRow(Icons.Filled.Bluetooth, n) { Prefs.setPrinter(ctx, n, a); printerName = n; showPrinters = false }
                    }
                }
                SettingsLabel("عرض الورق")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = paper < 80, onClick = { paper = 58; Prefs.setPaperMm(ctx, 58) }, label = { Text("ورق 58 مم") })
                    FilterChip(selected = paper >= 80, onClick = { paper = 80; Prefs.setPaperMm(ctx, 80) }, label = { Text("ورق 80 مم") })
                }
                OutlinedButton(
                    enabled = printerName.isNotBlank(), shape = btnShape, modifier = Modifier.fillMaxWidth().height(48.dp),
                    onClick = {
                        scope.launch {
                            val spec = PdfSpec(
                                fileName = "", title = "اختبار الطباعة", subtitle = Prefs.header(ctx),
                                headers = listOf("", "", "", ""), rows = listOf(listOf("صنف تجريبي", "2", "5", "10")),
                                footer = listOf("الإجمالي: 10")
                            )
                            val m = withContext(Dispatchers.IO) { Thermal.print(ctx, spec) }
                            Toast.makeText(ctx, m, Toast.LENGTH_LONG).show()
                        }
                    }
                ) { Text("طباعة تجريبية") }
            }

            SettingsSection(Icons.Filled.Tune, "خيارات عامة", "الخانات العشرية: $dec" + if (allowNeg) " · البيع بمخزون سالب مسموح" else "", open == 5, { toggle(5) }) {
                SettingsSwitchRow(Icons.Filled.Inventory2, "السماح بالبيع بمخزون غير كافٍ", "عند الإيقاف يُمنع بيع أو صرف كمية أكبر من المتوفر في المستودع", allowNeg) {
                    allowNeg = it
                    scope.launch(Dispatchers.IO) { db.settings().put(AppSetting("allow_negative_stock", if (it) "1" else "0")) }
                }
                if (crashText != null) {
                    SettingsNavRow(Icons.Filled.BugReport, "آخر خطأ في التطبيق", "اضغط للعرض والنسخ وإرساله للمطوّر") { showCrash = true }
                }
                SettingsLabel("عدد الخانات العشرية في عرض المبالغ")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (0..3).forEach { d -> FilterChip(selected = dec == d, onClick = { dec = d; Prefs.setDecimals(ctx, d); Fmt.decimals = d }, label = { Text(d.toString()) }) }
                }
                SettingsNote("يؤثر على العرض والتقارير؛ القيم المخزنة تبقى بدقتها الكاملة، لكن تعديل مبلغ معروض بخانات أقل يحفظه كما ظهر.")
            }

            if (showCrash) {
                AlertDialog(
                    onDismissRequest = { showCrash = false }, title = { Text("آخر خطأ في التطبيق") },
                    text = { Text(crashText ?: "", style = MaterialTheme.typography.bodySmall, modifier = Modifier.verticalScroll(rememberScrollState())) },
                    confirmButton = {
                        TextButton(onClick = {
                            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("crash", crashText ?: ""))
                            Toast.makeText(ctx, "تم النسخ", Toast.LENGTH_SHORT).show()
                        }) { Text("نسخ") }
                    },
                    dismissButton = {
                        Row {
                            TextButton(onClick = { Crash.clear(ctx); crashText = null; showCrash = false }) { Text("مسح") }
                            TextButton(onClick = { showCrash = false }) { Text("إغلاق") }
                        }
                    }
                )
            }
            if (Session.user != null) {
                Button(
                    onClick = onLogout,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = btnShape, modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Icon(Icons.Filled.PowerSettingsNew, null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("تسجيل الخروج (${Session.user?.name})")
                }
            }
        }
    }
}

@Composable
fun LockScreen(onUnlock: () -> Unit) {
    val ctx = LocalContext.current
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableIntStateOf(0) }
    var blockedUntil by remember { mutableLongStateOf(0L) }
    var error by remember { mutableStateOf<String?>(null) }
    val act = ctx as? FragmentActivity
    val bio = Prefs.biometric(ctx) && Biometric.available(ctx) && act != null
    LaunchedEffect(Unit) { if (bio) Biometric.prompt(act!!, onUnlock) }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(BosBlue, BosBlueDark))), contentAlignment = Alignment.Center) {
        Column(Modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("المحاسب الذهبي", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("أدخل الرمز السري", color = Color.White)
            OutlinedTextField(
                pin, { pin = it.filter(Char::isDigit).take(8) }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                    focusedBorderColor = Color.White, unfocusedBorderColor = Color(0xFFBBD7F7), cursorColor = Color.White
                )
            )
            error?.let { Text(it, color = BosGold) }
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = BosGold, contentColor = Color.Black),
                onClick = {
                    val now = System.currentTimeMillis()
                    if (now < blockedUntil) {
                        error = "محاولات كثيرة، انتظر ${(blockedUntil - now) / 1000 + 1} ثانية"
                    } else if (Prefs.checkPin(ctx, pin)) {
                        onUnlock()
                    } else {
                        wrong++
                        pin = ""
                        if (wrong >= 5) { blockedUntil = now + 30_000; wrong = 0; error = "محاولات كثيرة، انتظر 30 ثانية" } else error = "الرمز غير صحيح"
                    }
                }
            ) { Text("فتح") }
            if (bio) TextButton(onClick = { Biometric.prompt(act!!, onUnlock) }) { Text("استخدام البصمة", color = Color.White) }
        }
    }
}
