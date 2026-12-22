package com.alalamiya.bos.ui

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

/** عدد الخانات العشرية في عرض المبالغ (0..3). يؤثر على العرض فقط؛ القيم المخزنة تبقى بدقتها الكاملة. */
object Fmt {
    @Volatile var decimals: Int = 3
}

/** يحوّل القيمة المخزنة (×1000) إلى نص مقروء بفواصل الآلاف. */
fun Long.money(): String {
    val d = Fmt.decimals.coerceIn(0, 3)
    val bd = BigDecimal.valueOf(this).movePointLeft(3).setScale(d, RoundingMode.HALF_UP)
    val s = String.format(Locale.US, "%,." + d + "f", bd)
    return if (d > 0) s.trimEnd('0').trimEnd('.') else s
}

/** يحوّل نصًا مُدخلًا إلى القيمة المخزنة، أو null إذا كان غير صالح. */
fun String.toMilli(): Long? {
    val t = trim().replace(",", "").replace("٬", "").replace("٫", ".")
    if (t.isEmpty()) return 0
    // تقريب إلى أقرب جزء من ألف، ورفض الأرقام الأكبر من الحد الممكن بدل التفاف القيمة بصمت
    return try {
        t.toBigDecimalOrNull()?.movePointRight(3)?.setScale(0, RoundingMode.HALF_UP)?.longValueExact()
    } catch (e: ArithmeticException) { null }
}
