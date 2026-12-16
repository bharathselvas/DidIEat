package com.dideat.app.data

import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** Returns null when the response says "not found" or isn't the expected JSON. */
fun parseOff(barcode: String, json: String): Product? = runCatching {
  val root = Json.parseToJsonElement(json) as JsonObject
  if (root.text("status") != "1") return null
  val p = root["product"] as JsonObject
  val n = p["nutriments"] as? JsonObject
  fun num(key: String) = n?.text(key)?.toDoubleOrNull()?.takeIf { it >= 0 }
  Product(
    barcode = barcode,
    name = p.text("product_name").orEmpty().trim(),
    brand = p.text("brands")?.substringBefore(',')?.trim()?.ifEmpty { null },
    packSizeG = p.text("product_quantity")?.toDoubleOrNull()?.takeIf { it > 0 } ?: packFromText(p.text("quantity")),
    sugar = num("sugars_100g"),
    kcal = num("energy-kcal_100g"),
    fat = num("fat_100g"),
    satFat = num("saturated-fat_100g"),
    salt = num("salt_100g"),
    protein = num("proteins_100g"),
    carbs = num("carbohydrates_100g"),
  )
}.getOrNull()

private val THOUSANDS = Regex("""\d{1,3}(,\d{3})+""")
private val QUANTITY = Regex("""^\s*(\d+(?:,\d{3})*(?:[.,]\d+)?)\s*(kg|g|ml|cl|l)\b""", RegexOption.IGNORE_CASE)

/** "50g", "400 g e", "1,5 kg", "330 ml" -> grams (ml counted as g). Multipacks like "6 x 25 g" stay unknown. */
internal fun packFromText(text: String?): Double? {
  val m = QUANTITY.find(text ?: return null) ?: return null
  val raw = m.groupValues[1]
  // "1,200" is thousands; "1,5" is a decimal comma.
  val n = (if (THOUSANDS.matches(raw)) raw.replace(",", "") else raw.replace(',', '.')).toDoubleOrNull() ?: return null
  val grams = when (m.groupValues[2].lowercase()) {
    "kg", "l" -> n * 1000
    "cl" -> n * 10
    else -> n
  }
  return grams.takeIf { it > 0 }
}

private fun JsonObject.text(key: String) = (this[key] as? JsonPrimitive)?.contentOrNull

sealed interface Lookup {
  data class Found(val product: Product) : Lookup
  data object NotFound : Lookup
  data object Offline : Lookup
}

// OFF omits product_quantity unless quantity is also requested, so ask for both.
private const val FIELDS = "product_name,brands,product_quantity,quantity,nutriments"

suspend fun lookupOff(barcode: String): Lookup = withContext(Dispatchers.IO) {
  if (!barcode.matches(Regex("\\d{4,14}"))) return@withContext Lookup.NotFound
  try {
    val url = URL("https://world.openfoodfacts.org/api/v2/product/$barcode?fields=$FIELDS")
    val http = url.openConnection() as HttpURLConnection
    http.connectTimeout = 8000
    http.readTimeout = 8000
    http.setRequestProperty("User-Agent", "DidIEat/1.0 (personal app)")
    try {
      if (http.responseCode == 404) return@withContext Lookup.NotFound
      val body = http.inputStream.bufferedReader().use { it.readText() }
      parseOff(barcode, body)?.let { Lookup.Found(it) } ?: Lookup.NotFound
    } finally {
      http.disconnect()
    }
  } catch (e: java.io.IOException) {
    Lookup.Offline
  }
}
