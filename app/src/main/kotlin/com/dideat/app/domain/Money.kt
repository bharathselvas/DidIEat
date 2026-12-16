package com.dideat.app.domain

import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

private val PRICE = Regex("""\d{1,9}(\.\d{0,2})?""")

/** "12.5" -> 1250 paise. Null for blank, negative or malformed input. */
fun parsePaise(text: String): Long? {
  val t = text.trim().replace(",", "")
  if (!PRICE.matches(t)) return null
  return t.toBigDecimal().movePointRight(2).toLong()
}

fun formatMoney(paise: Long, symbol: String): String {
  val format = NumberFormat.getNumberInstance(Locale.US)
  val digits = if (paise % 100 == 0L) 0 else 2
  format.minimumFractionDigits = digits
  format.maximumFractionDigits = digits
  return symbol + format.format(paise / 100.0)
}

/** 1250 -> "12.5": the editable form of a saved amount, which [parsePaise] reads back unchanged. */
fun plainAmount(paise: Long): String = BigDecimal.valueOf(paise, 2).stripTrailingZeros().toPlainString()
