package com.alalamiya.bos

import com.alalamiya.bos.data.AppUser
import com.alalamiya.bos.data.UserPriv
import java.security.MessageDigest
import java.security.SecureRandom

/** الشاشة التي تحمل صلاحياتها (الشاشات الفرعية تتبع شاشاتها الرئيسية). */
fun Dest.privKey(): Dest = when (this) {
    Dest.STATEMENT, Dest.ACC_STATEMENT, Dest.ADD_ACCOUNT -> Dest.ACCOUNTS
    Dest.MOVE_TRANSFER, Dest.MOVE_ADJUST, Dest.MOVE_ISSUE, Dest.MOVE_RECEIPT -> Dest.STOCK_OPS
    Dest.CATEGORIES, Dest.GROUPS, Dest.UNITS, Dest.TAX -> Dest.SETTINGS
    else -> this
}

/** الشاشات التي تظهر في مصفوفة الصلاحيات. */
val PRIV_SCREENS = listOf(
    Dest.SALES, Dest.PURCHASES, Dest.QUOTES, Dest.ORDERS, Dest.VOUCHERS, Dest.JOURNAL, Dest.OPENING,
    Dest.ACCOUNTS, Dest.CHART, Dest.CASH, Dest.LIMITS, Dest.EXPENSES, Dest.DUE,
    Dest.ITEMS, Dest.PRICES, Dest.ITEM_UNITS, Dest.MOVES, Dest.STOCK_OPS, Dest.COUNT, Dest.WAREHOUSES, Dest.BARCODE,
    Dest.CURRENCIES, Dest.TRIAL, Dest.PNL, Dest.BALANCE_SHEET, Dest.BAL_CUSTOMERS, Dest.BAL_SUPPLIERS, Dest.STOCK_REMAINING, Dest.LOG,
    Dest.SETTINGS, Dest.BACKUP, Dest.CLOSING
)

/** الجلسة الحالية: إن لم يوجد أي مستخدم فالتطبيق مفتوح بلا تسجيل دخول وكل الصلاحيات متاحة. */
object Session {
    @Volatile var enabled = false
    @Volatile var user: AppUser? = null
    @Volatile var privs: Map<String, UserPriv> = emptyMap()

    /** action: 0 عرض، 1 إضافة، 2 تعديل، 3 حذف. */
    fun can(d: Dest, action: Int): Boolean {
        if (!enabled) return true
        val u = user ?: return false
        if (u.isAdmin) return true
        val k = d.privKey()
        if (k == Dest.HOME || k == Dest.ALERTS) return true
        if (k == Dest.USERS) return false
        val p = privs[k.name] ?: return false
        return when (action) { 0 -> p.canView; 1 -> p.canNew; 2 -> p.canEdit; else -> p.canDelete }
    }

    fun logout() { user = null; privs = emptyMap() }
}

object Auth {
    fun newSalt(): String = ByteArray(16).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
    fun hash(salt: String, pw: String): String =
        MessageDigest.getInstance("SHA-256").digest((salt + pw).toByteArray()).joinToString("") { "%02x".format(it) }
}
