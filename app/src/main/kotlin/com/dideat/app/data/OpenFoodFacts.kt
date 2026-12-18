package com.dideat.app.data

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** Returns null when the response says "not found" or isn't the expected JSON. */
fun parseOff(barcode: String, json: String): Product? = runCatching {
  val root = Json.parseToJsonElement(json) as JsonObject
  if (root.text("status") != "1") return null
  productFrom(barcode, root["product"] as JsonObject)
}.getOrNull()

/** Search results with a name, those with nutrition first; an empty list for anything unexpected. */
fun parseOffSearch(json: String): List<Product> = runCatching {
  val root = Json.parseToJsonElement(json) as JsonObject
  (root["products"] as JsonArray).mapNotNull { el ->
    val p = el as? JsonObject ?: return@mapNotNull null
    productFrom(p.text("code"), p).takeIf { it.name.isNotBlank() }
  }.sortedBy { if (it.sugar != null && it.packSizeG != null) 0 else 1 }
}.getOrDefault(emptyList())

/** The product's name, falling back to the English and generic names that some entries only have. */
private fun JsonObject.name(): String =
  listOf("product_name", "product_name_en", "generic_name", "generic_name_en")
    .firstNotNullOfOrNull { text(it)?.trim()?.ifEmpty { null } }.orEmpty()

private fun productFrom(barcode: String?, p: JsonObject): Product {
  val n = p["nutriments"] as? JsonObject
  fun num(key: String) = n?.text(key)?.toDoubleOrNull()?.takeIf { it >= 0 }
  return Product(
    barcode = barcode,
    name = p.name(),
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
}

/**
 * Other ways the same pack may be filed: scanners read UPC-A as 12 digits while OFF often stores
 * it as 13 with a leading 0, and the other way round. [code] itself comes first.
 */
fun barcodeVariants(code: String): List<String> = buildList {
  add(code)
  if (code.length == 12) add("0$code")
  if (code.length == 13 && code.startsWith("0")) add(code.drop(1))
}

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
private const val FIELDS = "product_name,product_name_en,generic_name,generic_name_en,brands,product_quantity,quantity,nutriments"

/** The body of a GET, or null for a 404. Throws IOException when offline. */
private fun get(url: String): String? {
  val http = URL(url).openConnection() as HttpURLConnection
  http.connectTimeout = 8000
  http.readTimeout = 8000
  http.setRequestProperty("User-Agent", "DidIEat/1.0 (personal app)")
  try {
    if (http.responseCode == 404) return null
    return http.inputStream.bufferedReader().use { it.readText() }
  } finally {
    http.disconnect()
  }
}

/** Tries [barcode] and its [barcodeVariants]; a hit keeps the scanned [barcode] so the next scan finds it locally. */
suspend fun lookupOff(barcode: String): Lookup = withContext(Dispatchers.IO) {
  if (!barcode.matches(Regex("\\d{4,14}"))) return@withContext Lookup.NotFound
  try {
    for (code in barcodeVariants(barcode)) {
      val body = get("https://world.openfoodfacts.org/api/v2/product/$code?fields=$FIELDS") ?: continue
      parseOff(barcode, body)?.let { return@withContext Lookup.Found(it) }
    }
    Lookup.NotFound
  } catch (e: java.io.IOException) {
    Lookup.Offline
  }
}

/** Products whose name matches [query], for packs whose barcode OFF doesn't know. Null when offline. */
suspend fun searchOff(query: String): List<Product>? = withContext(Dispatchers.IO) {
  val q = query.trim()
  if (q.isEmpty()) return@withContext emptyList()
  try {
    val terms = URLEncoder.encode(q, "UTF-8")
    val body = get(
      "https://world.openfoodfacts.org/cgi/search.pl?search_terms=$terms&search_simple=1&action=process&json=1" +
        "&page_size=15&fields=code,$FIELDS",
    ) ?: return@withContext emptyList()
    parseOffSearch(body)
  } catch (e: java.io.IOException) {
    null
  }
}
