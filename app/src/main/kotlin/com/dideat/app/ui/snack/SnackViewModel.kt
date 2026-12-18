package com.dideat.app.ui.snack

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dideat.app.data.Lookup
import com.dideat.app.data.Product
import com.dideat.app.data.Repository
import com.dideat.app.data.lookupOff
import com.dideat.app.data.searchOff
import java.time.Instant
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface SnackStep {
  data object Scanning : SnackStep
  data class Looking(val barcode: String) : SnackStep
  /**
   * [note] explains why the form is blank when a lookup failed. [canSearch]: the barcode wasn't found,
   * so offer a search by name.
   */
  data class Form(
    val product: Product,
    val note: String? = null,
    val fromCache: Boolean = false,
    val canSearch: Boolean = false,
  ) : SnackStep
}

/** Searching Open Food Facts by name, for a barcode it doesn't know. */
sealed interface NameSearch {
  data object Idle : NameSearch
  data object Searching : NameSearch
  data class Results(val query: String, val products: List<Product>) : NameSearch
  data object Offline : NameSearch
}

class SnackViewModel(
  private val repo: Repository,
  private val lookup: suspend (String) -> Lookup = ::lookupOff,
  private val searchByName: suspend (String) -> List<Product>? = ::searchOff,
) : ViewModel() {
  private val _step = MutableStateFlow<SnackStep>(SnackStep.Scanning)
  val step = _step.asStateFlow()
  private var job: Job? = null
  private val _search = MutableStateFlow<NameSearch>(NameSearch.Idle)
  val search = _search.asStateFlow()
  private var searchJob: Job? = null

  /** Snacks bought before, for logging again without retyping. */
  val recent = repo.recentProducts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

  fun onBarcode(raw: String) {
    val code = raw.trim()
    if (_step.value !is SnackStep.Scanning || code.isEmpty()) return
    _step.value = SnackStep.Looking(code)
    job = viewModelScope.launch {
      val cached = repo.findProduct(code)
      _step.value = when {
        cached != null -> SnackStep.Form(cached, fromCache = true)
        else -> when (val r = lookup(code)) {
          is Lookup.Found -> SnackStep.Form(r.product, if (r.product.name.isBlank()) "Found it, but it has no name. Add one." else null)
          Lookup.NotFound -> SnackStep.Form(
            Product(barcode = code, name = ""),
            "Barcode not found on Open Food Facts. Search by name, or enter the details from the pack.",
            canSearch = true,
          )
          Lookup.Offline -> SnackStep.Form(
            Product(barcode = code, name = ""),
            "Couldn't reach Open Food Facts. Enter it by hand; the barcode is saved for next time.",
          )
        }
      }
    }
  }

  fun manual() { _step.value = SnackStep.Form(Product(name = "")) }

  fun reuse(product: Product) { _step.value = SnackStep.Form(product, fromCache = true) }

  fun back() {
    job?.cancel()
    clearSearch()
    _step.value = SnackStep.Scanning
  }

  fun searchName(query: String) {
    if (query.isBlank()) return
    searchJob?.cancel()
    _search.value = NameSearch.Searching
    searchJob = viewModelScope.launch {
      _search.value = searchByName(query)?.let { NameSearch.Results(query.trim(), it) } ?: NameSearch.Offline
    }
  }

  fun clearSearch() {
    searchJob?.cancel()
    _search.value = NameSearch.Idle
  }

  /** Fill the form from a search result, keeping the scanned barcode so the next scan finds this product. */
  fun useMatch(match: Product) {
    val form = _step.value as? SnackStep.Form ?: return
    clearSearch()
    _step.value = SnackStep.Form(
      match.copy(id = 0, barcode = form.product.barcode),
      "Details copied from a matching product. Check them against your pack.",
    )
  }

  fun save(product: Product, quantity: Int, paise: Long, at: Instant, onDone: () -> Unit) = viewModelScope.launch {
    repo.addSnack(product, quantity, paise, at)
    _step.value = SnackStep.Scanning
    onDone()
  }
}
