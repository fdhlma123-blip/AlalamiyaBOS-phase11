package com.alalamiya.bos

import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.alalamiya.bos.data.AppUser
import com.alalamiya.bos.data.BosDatabase
import com.alalamiya.bos.data.UserPriv
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LoginScreen(db: BosDatabase, onLogin: () -> Unit) {
    val scope = rememberCoroutineScope()
    var u by remember { mutableStateOf("") }
    var p by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    val colors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = Color.White,
        unfocusedBorderColor = Color(0xFFBBD7F7), cursorColor = Color.White, focusedLabelColor = Color.White, unfocusedLabelColor = Color(0xFFBBD7F7)
    )
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(BosBlue, BosBlueDark))), contentAlignment = Alignment.Center) {
        Column(Modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("المحاسب الذهبي", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("تسجيل الدخول", color = Color.White)
            OutlinedTextField(u, { u = it }, label = { Text("اسم المستخدم") }, singleLine = true, colors = colors)
            OutlinedTextField(p, { p = it }, label = { Text("كلمة المرور") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), colors = colors)
            err?.let { Text(it, color = BosGold) }
            Button(colors = ButtonDefaults.buttonColors(containerColor = BosGold, contentColor = Color.Black), onClick = {
                scope.launch {
                    try {
                        val user = withContext(Dispatchers.IO) { db.users().findByUserName(u.trim()) }
                        if (user != null && p.isNotEmpty() && Auth.hash(user.salt, p) == user.pwdHash) {
                            val privs = withContext(Dispatchers.IO) { db.users().privsFor(user.id) }
                            Session.user = user
                            Session.privs = privs.associateBy { it.screen }
                            onLogin()
                        } else err = "اسم المستخدم أو كلمة المرور غير صحيحة"
                    } catch (e: Exception) {
                        err = "تعذّر تسجيل الدخول: " + (e.message ?: "")
                    }
                }
            }) { Text("دخول") }
        }
    }
}

@Composable
fun UsersScreen(db: BosDatabase, onSessionChanged: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val users by db.users().observeAll().collectAsStateWithLifecycle(emptyList())
    var showAdd by remember { mutableStateOf(false) }
    var pwUser by remember { mutableStateOf<AppUser?>(null) }
    var privUser by remember { mutableStateOf<AppUser?>(null) }
    var delUser by remember { mutableStateOf<AppUser?>(null) }

    if (users.isEmpty()) {
        var un by remember { mutableStateOf("") }
        var nm by remember { mutableStateOf("") }
        var pw by remember { mutableStateOf("") }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("تسجيل الدخول غير مفعّل حاليًا", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Text("أنشئ حساب المدير لتفعيل تسجيل الدخول. بعدها لن يُفتح التطبيق إلا بمستخدم وكلمة مرور، ويمكنك إضافة مستخدمين وتحديد صلاحيات كل منهم لكل شاشة (عرض، إضافة، تعديل، حذف).", style = MaterialTheme.typography.bodySmall)
            UnderlineField(un, { un = it }, "اسم المستخدم (حرف أو رقم فأكثر)")
            UnderlineField(nm, { nm = it }, "الاسم الظاهر")
            OutlinedTextField(pw, { pw = it }, label = { Text("كلمة المرور (حرف أو رقم فأكثر)") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
            Button(enabled = un.isNotBlank() && pw.isNotEmpty(), onClick = {
                scope.launch {
                    val created = withContext(Dispatchers.IO) {
                        val salt = Auth.newSalt()
                        db.users().insert(AppUser(userName = un.trim(), name = nm.trim().ifBlank { un.trim() }, salt = salt, pwdHash = Auth.hash(salt, pw), isAdmin = true))
                        db.users().findByUserName(un.trim())
                    }
                    Session.enabled = true
                    Session.user = created
                    Session.privs = emptyMap()
                    onSessionChanged()
                }
            }) { Text("تفعيل وإنشاء المدير") }
        }
    } else {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("المستخدمون (${users.size})", fontWeight = FontWeight.Bold)
                Button(onClick = { showAdd = true }) { Text("+ مستخدم") }
            }
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(users, key = { it.id }) { u ->
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(u.name + if (u.isAdmin) "  (مدير)" else "", fontWeight = FontWeight.Bold)
                            Text(u.userName, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (!u.isAdmin) TextButton(onClick = { privUser = u }) { Text("الصلاحيات") }
                                TextButton(onClick = { pwUser = u }) { Text("كلمة المرور") }
                                if (Session.user?.id != u.id) TextButton(onClick = { delUser = u }) { Text("حذف", color = MaterialTheme.colorScheme.error) }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var un by remember { mutableStateOf("") }
        var nm by remember { mutableStateOf("") }
        var pw by remember { mutableStateOf("") }
        var admin by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showAdd = false }, title = { Text("مستخدم جديد") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    UnderlineField(un, { un = it }, "اسم المستخدم (حرف أو رقم فأكثر)")
                    UnderlineField(nm, { nm = it }, "الاسم الظاهر")
                    OutlinedTextField(pw, { pw = it }, label = { Text("كلمة المرور") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("مدير (كل الصلاحيات)"); Switch(checked = admin, onCheckedChange = { admin = it })
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = un.isNotBlank() && pw.isNotEmpty(), onClick = {
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) {
                            if (db.users().findByUserName(un.trim()) != null) false else {
                                val salt = Auth.newSalt()
                                db.users().insert(AppUser(userName = un.trim(), name = nm.trim().ifBlank { un.trim() }, salt = salt, pwdHash = Auth.hash(salt, pw), isAdmin = admin))
                                true
                            }
                        }
                        if (ok) showAdd = false else Toast.makeText(ctx, "اسم المستخدم موجود", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("إلغاء") } }
        )
    }

    pwUser?.let { u ->
        var pw by remember(u.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pwUser = null }, title = { Text("كلمة مرور ${u.name}") },
            text = { OutlinedTextField(pw, { pw = it }, label = { Text("كلمة المرور الجديدة") }, singleLine = true, visualTransformation = PasswordVisualTransformation()) },
            confirmButton = {
                TextButton(enabled = pw.isNotEmpty(), onClick = {
                    scope.launch(Dispatchers.IO) { try { val salt = Auth.newSalt(); db.users().update(u.copy(salt = salt, pwdHash = Auth.hash(salt, pw))) } catch (_: Exception) {} }
                    pwUser = null
                }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { pwUser = null }) { Text("إلغاء") } }
        )
    }

    delUser?.let { u ->
        AlertDialog(
            onDismissRequest = { delUser = null }, title = { Text("حذف ${u.name}") },
            text = { Text("سيُحذف المستخدم وصلاحياته.") },
            confirmButton = {
                TextButton(onClick = {
                    if (Session.user?.id == u.id) {
                        Toast.makeText(ctx, "لا يمكنك حذف المستخدم الذي سجّلت به الدخول", Toast.LENGTH_SHORT).show()
                    } else if (u.isAdmin && users.count { it.isAdmin } <= 1) {
                        Toast.makeText(ctx, "لا يمكن حذف المدير الوحيد", Toast.LENGTH_SHORT).show()
                    } else scope.launch(Dispatchers.IO) { db.users().deletePrivs(u.id); db.users().delete(u.id) }
                    delUser = null
                }) { Text("حذف", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { delUser = null }) { Text("إلغاء") } }
        )
    }

    privUser?.let { u -> PrivDialog(db, u) { privUser = null } }
}

@Composable
private fun PrivDialog(db: BosDatabase, user: AppUser, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    val state = remember { mutableStateMapOf<String, List<Boolean>>() }
    LaunchedEffect(user.id) {
        val ps = withContext(Dispatchers.IO) { db.users().privsFor(user.id) }
        ps.forEach { state[it.screen] = listOf(it.canView, it.canNew, it.canEdit, it.canDelete) }
    }
    AlertDialog(
        onDismissRequest = onClose, title = { Text("صلاحيات ${user.name}") },
        text = {
            Column {
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text("الشاشة", Modifier.weight(1.6f), fontWeight = FontWeight.Bold)
                    listOf("عرض", "إضافة", "تعديل", "حذف").forEach { Text(it, Modifier.weight(1f), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall) }
                }
                LazyColumn(Modifier.height(380.dp)) {
                    items(PRIV_SCREENS, key = { it.name }) { d ->
                        val cur = state[d.name] ?: listOf(false, false, false, false)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(d.title, Modifier.weight(1.6f), style = MaterialTheme.typography.bodySmall)
                            for (k in 0..3) {
                                Box(Modifier.weight(1f)) {
                                    Checkbox(checked = cur[k], onCheckedChange = { v -> state[d.name] = cur.toMutableList().also { it[k] = v } })
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                scope.launch {
                    withContext(Dispatchers.IO) {
                        db.users().deletePrivs(user.id)
                        db.users().insertPrivs(PRIV_SCREENS.map { d ->
                            val v = state[d.name] ?: listOf(false, false, false, false)
                            UserPriv(user.id, d.name, v[0], v[1], v[2], v[3])
                        })
                    }
                    if (Session.user?.id == user.id) Session.privs = withContext(Dispatchers.IO) { db.users().privsFor(user.id) }.associateBy { it.screen }
                    onClose()
                }
            }) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("إلغاء") } }
    )
}
