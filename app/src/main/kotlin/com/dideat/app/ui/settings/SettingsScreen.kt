package com.dideat.app.ui.settings

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dideat.app.app
import com.dideat.app.backup.AutoBackup
import com.dideat.app.data.AutoBackupState
import com.dideat.app.data.Reminder
import com.dideat.app.data.Repository
import com.dideat.app.data.Settings
import com.dideat.app.data.SettingsStore
import com.dideat.app.data.toBackup
import com.dideat.app.domain.MealType
import com.dideat.app.domain.parsePaise
import com.dideat.app.domain.plainAmount
import com.dideat.app.reminder.Reminders
import com.dideat.app.ui.AppScreen
import com.dideat.app.ui.SectionTitle
import com.dideat.app.ui.theme.LocalPalette
import com.dideat.app.ui.theme.color
import com.dideat.app.ui.theme.icon
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettingsState(val loaded: Boolean = false, val settings: Settings = Settings(), val foods: List<String> = emptyList(), val places: List<String> = emptyList())

class SettingsViewModel(private val context: Application, private val repo: Repository, private val store: SettingsStore) : ViewModel() {
  val state = combine(store.flow, repo.foodNames, repo.places) { s, f, p -> SettingsState(true, s, f, p) }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsState())

  fun setReminder(type: MealType, r: Reminder) = viewModelScope.launch {
    store.setReminder(type, r)
    Reminders.schedule(context)
  }

  fun setSymbol(s: String) = viewModelScope.launch { store.setSymbol(s) }
  fun setSugarLimit(g: Int) = viewModelScope.launch { store.setSugarLimit(g) }

  fun setBudget(paise: Long) = viewModelScope.launch { store.setBudget(paise) }

  /** Keeps access to the picked folder across restarts, then backs up weekly (and once now). */
  fun enableAutoBackup(folder: Uri) = viewModelScope.launch {
    val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    context.contentResolver.takePersistableUriPermission(folder, flags)
    store.flow.first().autoBackup.folder?.takeIf { it != folder.toString() }?.let { release(it.toUri()) }
    store.setAutoBackup(true, folder.toString())
    AutoBackup.schedule(context)
  }

  fun disableAutoBackup() = viewModelScope.launch {
    AutoBackup.cancel(context)
    store.flow.first().autoBackup.folder?.let { release(it.toUri()) }
    store.setAutoBackup(false, null)
  }

  private fun release(folder: Uri) = runCatching {
    context.contentResolver.releasePersistableUriPermission(folder, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
  }

  /** The picked folder's name, e.g. "Download", for the status line. */
  fun folderName(folder: String): String? = runCatching { DocumentFile.fromTreeUri(context, folder.toUri())?.name }.getOrNull()
  fun forgetFood(name: String) = viewModelScope.launch { repo.forgetFood(name) }
  fun forgetPlace(name: String) = viewModelScope.launch { repo.forgetPlace(name) }

  suspend fun export(uri: Uri) = withContext(Dispatchers.IO) {
    val json = repo.exportJson(store.flow.first().toBackup())
    context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(json.toByteArray()) }
  }

  suspend fun import(uri: Uri) = withContext(Dispatchers.IO) {
    val text = context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
    val settings = repo.importJson(text)
    settings?.let { store.restore(it); Reminders.schedule(context) }
    settings != null
  }
}

private val TIME = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

@Composable
fun SettingsScreen(padding: PaddingValues) {
  val context = LocalContext.current
  val app = context.app
  val vm: SettingsViewModel = viewModel { SettingsViewModel(app, app.repository, app.settings) }
  val s by vm.state.collectAsStateWithLifecycle()
  val snackbar = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  var editing by remember { mutableStateOf<MealType?>(null) }
  var pendingImport by remember { mutableStateOf<Uri?>(null) }
  var canNotify by remember { mutableStateOf(Reminders.canNotify(context)) }
  LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { canNotify = Reminders.canNotify(context) }

  val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
    if (uri != null) scope.launch {
      val msg = runCatching { vm.export(uri) }.fold({ "Backup saved." }, { "Couldn't save the backup." })
      snackbar.showSnackbar(msg)
    }
  }
  val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> pendingImport = uri }
  val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri -> uri?.let(vm::enableAutoBackup) }

  AppScreen("Settings") { m ->
  Box(m) {
    LazyColumn(
      Modifier.fillMaxSize(),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 0.dp, bottom = padding.calculateBottomPadding() + 24.dp),
    ) {

      item {
        SettingsGroup {
          SectionTitle("Reminders", subtitle = "Only sent if that meal isn't logged yet.")
          if (!canNotify) {
            Spacer(Modifier.height(12.dp))
            Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.large) {
              Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.NotificationsOff, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                Spacer(Modifier.width(10.dp))
                Text(
                  "Notifications are off for this app.",
                  Modifier.weight(1f),
                  color = MaterialTheme.colorScheme.onErrorContainer,
                  style = MaterialTheme.typography.bodyMedium,
                )
                TextButton(onClick = {
                  context.startActivity(
                    Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName),
                  )
                }) { Text("Turn on") }
              }
            }
          }
          Spacer(Modifier.height(8.dp))
          MealType.entries.forEach { type ->
            val r = s.settings.reminders.getValue(type)
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
              Icon(type.icon, contentDescription = null, tint = type.color)
              Spacer(Modifier.width(12.dp))
              Text(type.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
              TextButton(
                onClick = { editing = type },
                enabled = r.enabled,
                modifier = Modifier.semantics { contentDescription = "${type.label} reminder at ${r.time.format(TIME)}, change time" },
              ) { Text(r.time.format(TIME)) }
              Switch(
                checked = r.enabled,
                onCheckedChange = { vm.setReminder(type, r.copy(enabled = it)) },
                modifier = Modifier.semantics { contentDescription = "${type.label} reminder" },
              )
            }
          }
        }
      }

      item {
        SettingsGroup {
          SectionTitle("Currency")
          Spacer(Modifier.height(8.dp))
          var custom by remember(s.loaded) { mutableStateOf(s.settings.symbol) }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("₹", "$", "€", "£").forEach { sym ->
              FilterChip(
                selected = s.settings.symbol == sym,
                onClick = { custom = sym; vm.setSymbol(sym) },
                label = { Text(sym) },
              )
            }
          }
          OutlinedTextField(
            custom,
            { v -> custom = v.take(4); if (custom.isNotBlank()) vm.setSymbol(custom.trim()) },
            label = { Text("Symbol") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
          )
        }
      }

      item {
        SettingsGroup {
          SectionTitle("Weekly sugar limit", subtitle = "From snacks. Shown as a line on the sugar chart. 0 turns it off.")
          Spacer(Modifier.height(8.dp))
          var text by remember(s.loaded) { mutableStateOf(s.settings.sugarLimitG.takeIf { it > 0 }?.toString().orEmpty()) }
          OutlinedTextField(
            text,
            { v ->
              text = v.filter(Char::isDigit).take(5)
              vm.setSugarLimit(text.toIntOrNull() ?: 0)
            },
            label = { Text("Grams per week") },
            suffix = { Text("g") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
          )
          Text(
            "For reference, the WHO suggests keeping free sugars under 50 g a day, ideally 25 g.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp),
          )
        }
      }

      item {
        SettingsGroup {
          SectionTitle("Monthly food budget", subtitle = "Optional. Outside meals and snacks together.")
          Spacer(Modifier.height(8.dp))
          var text by remember(s.loaded) { mutableStateOf(s.settings.budgetPaise.takeIf { it > 0 }?.let(::plainAmount).orEmpty()) }
          val valid = text.isBlank() || parsePaise(text) != null
          OutlinedTextField(
            text,
            { v ->
              text = v.take(10)
              if (text.isBlank()) vm.setBudget(0) else parsePaise(text)?.let(vm::setBudget)
            },
            label = { Text("Budget per month") },
            prefix = { Text(s.settings.symbol) },
            isError = !valid,
            supportingText = { Text(if (valid) "Insights shows how much is left, and where the month is heading." else "Enter an amount like 5000") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }

      item {
        SettingsGroup {
          SectionTitle("Backup", subtitle = "Your data lives on this phone. Weekly auto-backup saves a copy to a folder you choose.")
          Spacer(Modifier.height(12.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(
              onClick = { exporter.launch("did-i-eat-${LocalDate.now()}.json") },
              modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
              Icon(Icons.Rounded.Upload, contentDescription = null)
              Spacer(Modifier.size(6.dp))
              Text("Export")
            }
            OutlinedButton(
              onClick = { importer.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
              modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
              Icon(Icons.Rounded.Download, contentDescription = null)
              Spacer(Modifier.size(6.dp))
              Text("Import")
            }
          }
          AutoBackupRow(
            state = s.settings.autoBackup,
            folderName = s.settings.autoBackup.folder?.let(vm::folderName),
            onEnable = { folderPicker.launch(null) },
            onDisable = vm::disableAutoBackup,
          )
        }
      }

      item { SavedList("Saved dishes", s.foods, vm::forgetFood) }
      item { SavedList("Saved places", s.places, vm::forgetPlace) }
    }
    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = padding.calculateBottomPadding()))
  }
  }

  editing?.let { type ->
    val r = s.settings.reminders.getValue(type)
    TimeDialog(r.time, onDismiss = { editing = null }, onPick = { vm.setReminder(type, r.copy(time = it)); editing = null })
  }

  pendingImport?.let { uri ->
    AlertDialog(
      onDismissRequest = { pendingImport = null },
      title = { Text("Replace all data?") },
      text = { Text("Everything in the app now will be replaced by the backup. If the file is damaged, nothing changes.") },
      confirmButton = {
        TextButton(onClick = {
          pendingImport = null
          scope.launch {
            val msg = runCatching { vm.import(uri) }.fold({ withSettings -> if (withSettings) "Backup restored, settings included." else "Backup restored." }, { "That file isn't a valid backup. Nothing changed." })
            snackbar.showSnackbar(msg)
          }
        }) { Text("Replace") }
      },
      dismissButton = { TextButton(onClick = { pendingImport = null }) { Text("Cancel") } },
    )
  }
}

@Composable
private fun SavedList(title: String, names: List<String>, onForget: (String) -> Unit) {
  var open by remember { mutableStateOf(false) }
  SettingsGroup {
    Row(verticalAlignment = Alignment.CenterVertically) {
      SectionTitle(title, Modifier.weight(1f), subtitle = "${names.size} remembered for autocomplete. Prices are never saved.")
      IconButton(onClick = { open = !open }) {
        Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = if (open) "Hide $title" else "Show $title")
      }
    }
    if (open) {
      if (names.isEmpty()) Text("Nothing yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
      names.forEach { name ->
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
          Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
          IconButton(onClick = { onForget(name) }) { Icon(Icons.Rounded.Close, contentDescription = "Forget $name") }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(initial: LocalTime, onDismiss: () -> Unit, onPick: (LocalTime) -> Unit) {
  val state = rememberTimePickerState(initial.hour, initial.minute)
  AlertDialog(
    onDismissRequest = onDismiss,
    confirmButton = { TextButton(onClick = { onPick(LocalTime.of(state.hour, state.minute)) }) { Text("OK") } },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    text = { Column(horizontalAlignment = Alignment.CenterHorizontally) { TimePicker(state) } },
  )
}

private val LAST_BACKUP = DateTimeFormatter.ofPattern("d MMM")

@Composable
private fun AutoBackupRow(state: AutoBackupState, folderName: String?, onEnable: () -> Unit, onDisable: () -> Unit) {
  Row(
    Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 48.dp)
      .toggleable(value = state.enabled, role = Role.Switch, onValueChange = { if (it) onEnable() else onDisable() }),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1f)) {
      Text("Weekly auto-backup", style = MaterialTheme.typography.bodyLarge)
      if (!state.enabled) {
        Text(
          "Keeps the last 4 weekly copies. Android won't allow the Download folder itself, so pick or create a folder such as Documents/Did I Eat.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        val status = when {
          state.failed -> "Couldn't back up. Pick the folder again."
          state.lastAt == 0L -> "Waiting for the first backup"
          else -> "Last backup: " + Instant.ofEpochMilli(state.lastAt).atZone(ZoneId.systemDefault()).format(LAST_BACKUP) +
            (folderName?.let { " · $it" } ?: "")
        }
        Text(
          status,
          style = MaterialTheme.typography.bodySmall,
          color = if (state.failed) LocalPalette.current.outside else MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    Switch(checked = state.enabled, onCheckedChange = null)
  }
  if (state.enabled && state.failed) {
    TextButton(onClick = onEnable, modifier = Modifier.heightIn(min = 48.dp)) { Text("Pick folder") }
  }
}

/** One group of settings: a heading and its rows, with a divider under it. No card around it. */
@Composable
private fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
  Column(Modifier.fillMaxWidth().padding(top = 16.dp)) {
    content()
    Spacer(Modifier.height(16.dp))
    HorizontalDivider()
  }
}
