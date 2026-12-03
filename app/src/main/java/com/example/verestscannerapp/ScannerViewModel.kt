package com.example.verestscannerapp

import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.net.Uri
import androidx.datastore.preferences.core.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.sqrt
import kotlin.time.Duration.Companion.milliseconds
import org.apache.poi.ss.usermodel.WorkbookFactory
import org.apache.poi.ss.usermodel.CellType

enum class ThemeMode { SYSTEM, LIGHT, DARK, VEREST }

class ScannerViewModel(application: Application, private val dao: ProductDao) : AndroidViewModel(application) {

    private val THEME_KEY = stringPreferencesKey("theme_mode")

    private val SHOW_SCAN_BTN_KEY = booleanPreferencesKey("show_scan_btn")
    private val SHOW_MAGIC_BTN_KEY = booleanPreferencesKey("show_magic_btn")

    private val SHOW_CREATE_NEW_BTN_KEY = booleanPreferencesKey("show_create_new_btn")
    private val SHOW_SCAN_ANOTHER_BTN_KEY = booleanPreferencesKey("show_scan_another_btn")

    private val IS_GRID_VIEW_KEY = booleanPreferencesKey("is_grid_view")
    private val GRID_COLUMNS_KEY = intPreferencesKey("grid_columns")
    private val REMEMBER_GRID_CHOICE_KEY = booleanPreferencesKey("remember_grid_choice")
    private val FONT_SIZE_SCALE_KEY = floatPreferencesKey("font_size_scale")
    private val SORT_TYPE_KEY = stringPreferencesKey("sort_type")
    private val IS_SORT_ASCENDING_KEY = booleanPreferencesKey("is_sort_ascending")
    private val QUICK_GROUPS_COUNT_KEY = intPreferencesKey("quick_groups_count")

    private val NETWORKS_KEY = stringSetPreferencesKey("custom_networks")
    private val NETWORK_ICONS_KEY = stringPreferencesKey("custom_network_icons")

    private val PREFIXES_KEY = stringSetPreferencesKey("custom_barcode_prefixes")

    private val LABEL_NAME_SIZE_KEY = floatPreferencesKey("label_name_size")
    private val LABEL_BARCODE_SIZE_KEY = floatPreferencesKey("label_barcode_size")
    private val LABEL_NAME_CAPS_KEY = booleanPreferencesKey("label_name_caps")
    private val LABEL_LINE_HEIGHT_KEY = floatPreferencesKey("label_line_height")

    val labelNameSize: StateFlow<Float> = application.dataStore.data.map { prefs ->
        prefs[LABEL_NAME_SIZE_KEY] ?: 22f
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 22f)

    val labelLineHeight: StateFlow<Float> = application.dataStore.data.map { prefs ->
        prefs[LABEL_LINE_HEIGHT_KEY] ?: 28f
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 28f)

    val labelBarcodeSize: StateFlow<Float> = application.dataStore.data.map { prefs ->
        prefs[LABEL_BARCODE_SIZE_KEY] ?: 18f
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 18f)

    val isLabelNameCaps: StateFlow<Boolean> = application.dataStore.data.map { prefs ->
        prefs[LABEL_NAME_CAPS_KEY] ?: true
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val customPrefixes: StateFlow<Set<String>> = application.dataStore.data.map { prefs ->
        prefs[PREFIXES_KEY] ?: emptySet()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val quickGroupsCount: StateFlow<Int> = application.dataStore.data.map { prefs ->
        prefs[QUICK_GROUPS_COUNT_KEY] ?: 4
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 4)

    fun setQuickGroupsCount(count: Int) = viewModelScope.launch {
        getApplication<Application>().dataStore.edit {
            it[QUICK_GROUPS_COUNT_KEY] = count.coerceIn(0, 8)
        }
    }

    private val _excelHeaders = MutableStateFlow<List<String>>(emptyList())
    val excelHeaders: StateFlow<List<String>> = _excelHeaders

    private val _excelPreviewData = MutableStateFlow<List<List<String>>>(emptyList())
    val excelPreviewData: StateFlow<List<List<String>>> = _excelPreviewData

    private val _pendingExcelUri = MutableStateFlow<Uri?>(null)
    val pendingExcelUri: StateFlow<Uri?> = _pendingExcelUri

    fun clearPendingExcel() {
        _pendingExcelUri.value = null
        _excelHeaders.value = emptyList()
        _excelPreviewData.value = emptyList()
    }

    private val AUTO_BACKUP_FREQ_KEY = stringPreferencesKey("auto_backup_freq")
    private val AUTO_BACKUP_URI_KEY = stringPreferencesKey("auto_backup_uri")

    val autoBackupFrequency: StateFlow<String> = application.dataStore.data.map { prefs ->
        prefs[AUTO_BACKUP_FREQ_KEY] ?: "Ніколи"
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "Ніколи")

    val autoBackupUri: StateFlow<String> = application.dataStore.data.map { prefs ->
        prefs[AUTO_BACKUP_URI_KEY] ?: ""
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    fun setAutoBackupFrequency(freq: String) {
        viewModelScope.launch {
            getApplication<Application>().dataStore.edit { it[AUTO_BACKUP_FREQ_KEY] = freq }
        }
    }

    fun setAutoBackupUri(uri: String) {
        viewModelScope.launch {
            getApplication<Application>().dataStore.edit { it[AUTO_BACKUP_URI_KEY] = uri }
        }
    }

    val themeMode: StateFlow<ThemeMode> = application.dataStore.data.map { prefs ->
        try { ThemeMode.valueOf(prefs[THEME_KEY] ?: ThemeMode.SYSTEM.name) } catch (e: Exception) { ThemeMode.SYSTEM }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.SYSTEM)

    val showScanButton: StateFlow<Boolean> = application.dataStore.data.map { prefs ->
        prefs[SHOW_SCAN_BTN_KEY] ?: true
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val showMagicButton: StateFlow<Boolean> = application.dataStore.data.map { prefs ->
        prefs[SHOW_MAGIC_BTN_KEY] ?: true
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val showCreateNewBtn: StateFlow<Boolean> = application.dataStore.data.map { prefs ->
        prefs[SHOW_CREATE_NEW_BTN_KEY] ?: true
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val showScanAnotherBtn: StateFlow<Boolean> = application.dataStore.data.map { prefs ->
        prefs[SHOW_SCAN_ANOTHER_BTN_KEY] ?: true
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val isGridView: StateFlow<Boolean> = application.dataStore.data.map { prefs ->
        prefs[IS_GRID_VIEW_KEY] ?: false
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val savedGridColumns: StateFlow<Int> = application.dataStore.data.map { prefs ->
        prefs[GRID_COLUMNS_KEY] ?: 2
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 2)

    val rememberGridChoice: StateFlow<Boolean> = application.dataStore.data.map { prefs ->
        prefs[REMEMBER_GRID_CHOICE_KEY] ?: true
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val fontSizeScale: StateFlow<Float> = application.dataStore.data.map { prefs ->
        prefs[FONT_SIZE_SCALE_KEY] ?: 1.0f
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1.0f)

    val sortType: StateFlow<String> = application.dataStore.data.map { prefs ->
        prefs[SORT_TYPE_KEY] ?: "DATE_ADDED"
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "DATE_ADDED")

    val isSortAscending: StateFlow<Boolean> = application.dataStore.data.map { prefs ->
        prefs[IS_SORT_ASCENDING_KEY] ?: false
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val customNetworks: StateFlow<Set<String>> = application.dataStore.data.map { prefs ->
        prefs[NETWORKS_KEY] ?: emptySet()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val networkIcons: StateFlow<Map<String, String>> = application.dataStore.data.map { prefs ->
        val raw = prefs[NETWORK_ICONS_KEY] ?: "{}"
        try {
            val type = object : TypeToken<Map<String, String>>() {}.type
            Gson().fromJson<Map<String, String>>(raw, type) ?: emptyMap()
        } catch (e: Exception) {
            emptyMap()
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private val _scanInput = MutableStateFlow("")
    val scanInput: StateFlow<String> = _scanInput
    fun updateScanInput(input: String) { _scanInput.value = input }

    private val _newNameInput = MutableStateFlow("")
    val newNameInput: StateFlow<String> = _newNameInput
    fun updateNewNameInput(name: String) { _newNameInput.value = name }

    private val RESOLVE_WITH_DIALOG_KEY = booleanPreferencesKey("resolve_with_dialog")

    val resolveWithDialog: StateFlow<Boolean> = application.dataStore.data.map { prefs ->
        prefs[RESOLVE_WITH_DIALOG_KEY] ?: false
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun setResolveWithDialog(useDialog: Boolean) = viewModelScope.launch {
        getApplication<Application>().dataStore.edit { it[RESOLVE_WITH_DIALOG_KEY] = useDialog }
    }

    private val _isCreating = MutableStateFlow(false)
    val isCreating: StateFlow<Boolean> = _isCreating
    fun setIsCreating(isCreating: Boolean) { _isCreating.value = isCreating }

    private val _isManualInputMode = MutableStateFlow(false)
    val isManualInputMode: StateFlow<Boolean> = _isManualInputMode
    fun setIsManualInputMode(isManualMode: Boolean) { _isManualInputMode.value = isManualMode }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch {
        getApplication<Application>().dataStore.edit { it[THEME_KEY] = mode.name }
    }
    fun setShowScanButton(show: Boolean) = viewModelScope.launch {
        getApplication<Application>().dataStore.edit { it[SHOW_SCAN_BTN_KEY] = show }
    }
    fun setShowMagicButton(show: Boolean) = viewModelScope.launch {
        getApplication<Application>().dataStore.edit { it[SHOW_MAGIC_BTN_KEY] = show }
    }
    fun setShowCreateNewBtn(show: Boolean) = viewModelScope.launch {
        getApplication<Application>().dataStore.edit { it[SHOW_CREATE_NEW_BTN_KEY] = show }
    }
    fun setShowScanAnotherBtn(show: Boolean) = viewModelScope.launch {
        getApplication<Application>().dataStore.edit { it[SHOW_SCAN_ANOTHER_BTN_KEY] = show }
    }
    fun setIsGridView(isGrid: Boolean) = viewModelScope.launch {
        getApplication<Application>().dataStore.edit { it[IS_GRID_VIEW_KEY] = isGrid }
    }
    fun setSavedGridColumns(columns: Int) = viewModelScope.launch {
        getApplication<Application>().dataStore.edit { it[GRID_COLUMNS_KEY] = columns }
    }
    fun setRememberGridChoice(remember: Boolean) = viewModelScope.launch {
        getApplication<Application>().dataStore.edit { it[REMEMBER_GRID_CHOICE_KEY] = remember }
    }
    fun setFontSizeScale(scale: Float) = viewModelScope.launch {
        getApplication<Application>().dataStore.edit { it[FONT_SIZE_SCALE_KEY] = scale }
    }
    fun setSortType(type: String) = viewModelScope.launch {
        getApplication<Application>().dataStore.edit { it[SORT_TYPE_KEY] = type }
    }
    fun setIsSortAscending(isAscending: Boolean) = viewModelScope.launch {
        getApplication<Application>().dataStore.edit { it[IS_SORT_ASCENDING_KEY] = isAscending }
    }

    private val ocrDictionary = mutableSetOf<String>()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            buildDictionaryFromDatabase()
        }
    }

    private suspend fun buildDictionaryFromDatabase() {
        try {
            val allProducts = dao.getAllProductsList()
            val uniqueWords = mutableSetOf<String>()

            uniqueWords.addAll(setOf("КОВБАСА", "НАПІВКОПЧЕНА", "ВАРЕНА", "М'ЯСО", "СОСИСКИ", "САЛО", "БОКОВЕ", "СОРТ", "СВИНЯЧА", "ЯЛОВИЧА", "ФІЛЕ", "СУШЕНА", "ОХОЛОДЖЕНИЙ", "НАПІВФАБРИКАТ", "ВЕЛИКОШМАТКОВИЙ", "ДРІБНОШМАТКОВИЙ"))

            for (product in allProducts) {
                val words = product.name.split(Regex("[^А-Яа-яЄєІіЇїҐґA-Za-z'’]+"))
                for (word in words) {
                    if (word.length > 2) {
                        uniqueWords.add(word.uppercase())
                    }
                }
            }

            ocrDictionary.clear()
            ocrDictionary.addAll(uniqueWords)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun getCorrectedOcrText(rawText: String): String {
        return OcrCorrector.correctTextByWords(rawText, ocrDictionary)
    }

    fun addNetwork(network: String) = viewModelScope.launch {
        val trimmed = network.trim()
        val clean = stripEmoji(trimmed)
        val emoji = extractEmoji(trimmed)
        if (clean.isNotEmpty()) {
            getApplication<Application>().dataStore.edit { prefs ->
                val current = prefs[NETWORKS_KEY] ?: emptySet()
                prefs[NETWORKS_KEY] = current + clean
                if (emoji.isNotEmpty()) {
                    val icons = readIcons(prefs)
                    if (icons[clean.lowercase()].isNullOrBlank()) {
                        icons[clean.lowercase()] = emoji
                        prefs[NETWORK_ICONS_KEY] = Gson().toJson(icons)
                    }
                }
            }
        }
    }

    fun removeNetwork(network: String) = viewModelScope.launch {
        getApplication<Application>().dataStore.edit { prefs ->
            val current = prefs[NETWORKS_KEY] ?: emptySet()
            prefs[NETWORKS_KEY] = current - network
        }
        setNetworkIcon(network, "")
    }

    fun setNetworkIcon(networkName: String, iconValue: String) = viewModelScope.launch(Dispatchers.IO) {
        val key = networkName.trim().lowercase()
        if (key.isEmpty()) return@launch
        getApplication<Application>().dataStore.edit { prefs ->
            val type = object : TypeToken<MutableMap<String, String>>() {}.type
            val map: MutableMap<String, String> = try {
                Gson().fromJson(prefs[NETWORK_ICONS_KEY] ?: "{}", type) ?: mutableMapOf()
            } catch (e: Exception) {
                mutableMapOf()
            }
            val oldVal = map[key]
            if (oldVal != null && oldVal.startsWith("file://") && oldVal != iconValue) {
                deleteInternalFile(oldVal)
            }
            if (iconValue.isBlank()) {
                map.remove(key)
            } else {
                map[key] = iconValue.trim()
            }
            prefs[NETWORK_ICONS_KEY] = Gson().toJson(map)
        }
    }

    fun saveNetworkImageFromUri(context: Context, uri: Uri, onSaved: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val inputStream = context.contentResolver.openInputStream(uri) ?: return@launch
                val dir = File(context.filesDir, "network_icons").apply { mkdirs() }
                val outFile = File(dir, "NET_${System.currentTimeMillis()}.jpg")
                FileOutputStream(outFile).use { fos ->
                    inputStream.copyTo(fos)
                }
                inputStream.close()
                val fileUri = Uri.fromFile(outFile).toString()
                launch(Dispatchers.Main) { onSaved(fileUri) }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun renameNetwork(oldName: String, newName: String) = viewModelScope.launch {
        val trimmedOld = oldName.trim()
        val trimmedNew = newName.trim()
        if (trimmedNew.isEmpty() || trimmedOld == trimmedNew) return@launch

        val oldIcon = networkIcons.value[trimmedOld.lowercase()] ?: ""

        getApplication<Application>().dataStore.edit { prefs ->
            val current = prefs[NETWORKS_KEY] ?: emptySet()
            val updated = current
                .filterNot { it.equals(trimmedOld, ignoreCase = true) }
                .toSet() + trimmedNew
            prefs[NETWORKS_KEY] = updated
        }

        if (oldIcon.isNotEmpty() && !trimmedOld.equals(trimmedNew, ignoreCase = true)) {
            setNetworkIcon(trimmedNew, oldIcon)
            setNetworkIcon(trimmedOld, "")
        }

        val matchingProducts = dao.getAllProductsList().filter {
            it.groupPlu.trim().equals(trimmedOld, ignoreCase = true)
        }
        matchingProducts.forEach { product ->
            dao.insertProduct(
                product.copy(
                    groupPlu = trimmedNew,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }

        setStatus("Клієнта перейменовано!")
    }

    fun addPrefix(prefix: String) = viewModelScope.launch {
        val trimmed = prefix.trim()
        if (trimmed.isNotEmpty()) {
            getApplication<Application>().dataStore.edit { prefs ->
                val current = prefs[PREFIXES_KEY] ?: emptySet()
                prefs[PREFIXES_KEY] = current + trimmed
            }
        }
    }

    fun updateLabelSettings(nameSize: Float, barcodeSize: Float, isCaps: Boolean, lineHeight: Float) {
        viewModelScope.launch {
            getApplication<Application>().dataStore.edit { prefs ->
                prefs[LABEL_NAME_SIZE_KEY] = nameSize
                prefs[LABEL_BARCODE_SIZE_KEY] = barcodeSize
                prefs[LABEL_NAME_CAPS_KEY] = isCaps
                prefs[LABEL_LINE_HEIGHT_KEY] = lineHeight
            }
        }
    }

    fun removePrefix(prefix: String) = viewModelScope.launch {
        getApplication<Application>().dataStore.edit { prefs ->
            val current = prefs[PREFIXES_KEY] ?: emptySet()
            prefs[PREFIXES_KEY] = current - prefix
        }
    }

    private val _scannedProduct = MutableStateFlow<Product?>(null)
    val scannedProduct: StateFlow<Product?> = _scannedProduct

    private val _conflictProducts = MutableStateFlow<List<Product>>(emptyList())
    val conflictProducts: StateFlow<List<Product>> = _conflictProducts

    private val _saveStatus = MutableStateFlow<String?>(null)
    val saveStatus: StateFlow<String?> = _saveStatus

    private val _lastScannedBarcode = MutableStateFlow<String?>(null)
    val lastScannedBarcode: StateFlow<String?> = _lastScannedBarcode

    private var statusJob: Job? = null

    val allProducts: StateFlow<List<Product>> = dao.getAllProducts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun resolveConflict(product: Product) {
        _scannedProduct.value = product
        _conflictProducts.value = emptyList()
        _lastScannedBarcode.value = null
    }

    fun clearConflicts() {
        _conflictProducts.value = emptyList()
    }

    private fun setStatus(message: String) {
        statusJob?.cancel()
        statusJob = viewModelScope.launch {
            _saveStatus.value = message
            delay(2000.milliseconds)
            _saveStatus.value = null
        }
    }

    private fun deleteInternalFile(path: String) {
        if (path.startsWith("file://")) {
            try {
                val uri = android.net.Uri.parse(path)
                val file = uri.path?.let { File(it) }
                if (file != null && file.exists()) {
                    file.delete()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun scanBarcodeFromBitmap(bitmap: Bitmap, cropRect: Rect?, onResult: (String?) -> Unit) {
        val image = InputImage.fromBitmap(bitmap, 0)
        val scanner = BarcodeScanning.getClient()

        scanner.process(image)
            .addOnSuccessListener { barcodes ->
                if (barcodes.isEmpty()) {
                    onResult(null)
                    return@addOnSuccessListener
                }

                if (cropRect == null) {
                    val bestBarcode = barcodes.maxByOrNull { it.boundingBox?.width() ?: 0 }
                    onResult(bestBarcode?.rawValue)
                } else {
                    val cropCenterX = cropRect.exactCenterX()
                    val cropCenterY = cropRect.exactCenterY()

                    val closestBarcode = barcodes.minByOrNull { barcode ->
                        val bbox = barcode.boundingBox
                        if (bbox != null) {
                            val dx = bbox.exactCenterX() - cropCenterX
                            val dy = bbox.exactCenterY() - cropCenterY
                            sqrt(dx * dx + dy * dy)
                        } else {
                            Float.MAX_VALUE
                        }
                    }
                    onResult(closestBarcode?.rawValue)
                }
            }
            .addOnFailureListener {
                onResult(null)
            }
    }

    // Емодзі / піктограми, які можуть бути вписані в назву групи
    private val emojiRegex = Regex("[\\p{So}\\p{Sk}\\uFE0F\\u200D]+")

    // "🔴🦜Ашан" -> "Ашан"
    private fun stripEmoji(name: String): String {
        val cleaned = name.replace(emojiRegex, "")
            .replace(Regex("\\s+"), " ")
            .trim()
        return cleaned.ifEmpty { name.trim() }
    }

    // "🔴🦜Ашан" -> "🔴🦜"
    private fun extractEmoji(name: String): String =
        emojiRegex.findAll(name).joinToString("") { it.value }.trim()

    // Ключ для порівняння груп: без емодзі, пробілів, розділових знаків і регістру
    private fun groupKey(name: String): String =
        name.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), "")

    private fun readIcons(prefs: Preferences): MutableMap<String, String> {
        val type = object : TypeToken<MutableMap<String, String>>() {}.type
        return try {
            Gson().fromJson(prefs[NETWORK_ICONS_KEY] ?: "{}", type) ?: mutableMapOf()
        } catch (e: Exception) {
            mutableMapOf()
        }
    }

    // Повертає чисту назву клієнта зі списку (без емодзі).
    // Якщо такого клієнта ще немає — додає його в список мереж
    // (емодзі з назви стає його значком) і повертає чисту назву.
    private suspend fun resolveGroupName(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return trimmed

        val clean = stripEmoji(trimmed)
        val emoji = extractEmoji(trimmed)
        val key = groupKey(clean)
        if (key.isEmpty()) return clean

        val store = getApplication<Application>().dataStore

        val found = (store.data.first()[NETWORKS_KEY] ?: emptySet())
            .firstOrNull { groupKey(it) == key }
        if (found != null) return found

        var result = clean
        store.edit { prefs ->
            val current = prefs[NETWORKS_KEY] ?: emptySet()
            val again = current.firstOrNull { groupKey(it) == key }
            if (again != null) {
                result = again
            } else {
                prefs[NETWORKS_KEY] = current + clean
                if (emoji.isNotEmpty()) {
                    val icons = readIcons(prefs)
                    icons[clean.lowercase()] = emoji
                    prefs[NETWORK_ICONS_KEY] = Gson().toJson(icons)
                }
            }
        }
        return result
    }

    // Одноразово наводить лад:
    //  - прибирає емодзі з назв клієнтів (емодзі стає значком клієнта),
    //  - зливає дублікати (Ашан / 🔴🦜Ашан),
    //  - додає в список клієнтів групи з товарів, яких там ще немає,
    //  - оновлює назву групи в усіх товарах.
    fun normalizeExistingGroups() = viewModelScope.launch(Dispatchers.IO) {
        val store = getApplication<Application>().dataStore
        val products = dao.getAllProductsList()

        val canonicalByKey = LinkedHashMap<String, String>()

        store.edit { prefs ->
            val oldNetworks = prefs[NETWORKS_KEY] ?: emptySet()
            val icons = readIcons(prefs)

            oldNetworks.sorted().forEach { old ->
                val clean = stripEmoji(old)
                val key = groupKey(clean)
                if (key.isEmpty()) return@forEach

                val canonical = canonicalByKey.getOrPut(key) { clean }

                val oldIconKey = old.trim().lowercase()
                val newIconKey = canonical.lowercase()
                val oldIcon = icons[oldIconKey]
                if (oldIconKey != newIconKey) icons.remove(oldIconKey)

                if (icons[newIconKey].isNullOrBlank()) {
                    val candidate = oldIcon?.takeIf { it.isNotBlank() } ?: extractEmoji(old)
                    if (candidate.isNotBlank()) icons[newIconKey] = candidate
                }
            }

            products.forEach { p ->
                val clean = stripEmoji(p.groupPlu)
                val key = groupKey(clean)
                if (key.isEmpty()) return@forEach

                if (!canonicalByKey.containsKey(key)) {
                    canonicalByKey[key] = clean
                    val emoji = extractEmoji(p.groupPlu)
                    if (emoji.isNotEmpty() && icons[clean.lowercase()].isNullOrBlank()) {
                        icons[clean.lowercase()] = emoji
                    }
                }
            }

            prefs[NETWORKS_KEY] = canonicalByKey.values.toSet()
            prefs[NETWORK_ICONS_KEY] = Gson().toJson(icons)
        }

        val now = System.currentTimeMillis()
        var changed = 0
        products.forEach { p ->
            if (p.groupPlu.isBlank()) return@forEach
            val canonical = canonicalByKey[groupKey(stripEmoji(p.groupPlu))] ?: return@forEach
            if (canonical != p.groupPlu) {
                dao.insertProduct(p.copy(groupPlu = canonical, updatedAt = now))
                changed++
            }
        }

        setStatus("Оновлено товарів: $changed, груп у списку: ${canonicalByKey.size}")
    }

    // Переміщує ВСІ товари з однієї чи кількох груп в одну цільову групу
    fun moveProductsToGroup(
        sources: List<String>,
        target: String,
        deleteSources: Boolean
    ) = viewModelScope.launch(Dispatchers.IO) {
        val to = target.trim()
        if (to.isEmpty()) return@launch

        val from = sources
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.equals(to, ignoreCase = true) }
        if (from.isEmpty()) return@launch

        val now = System.currentTimeMillis()
        val toMove = dao.getAllProductsList().filter { p ->
            from.any { it.equals(p.groupPlu.trim(), ignoreCase = true) }
        }
        toMove.forEach { dao.insertProduct(it.copy(groupPlu = to, updatedAt = now)) }

        _scannedProduct.value?.let { current ->
            if (from.any { it.equals(current.groupPlu.trim(), ignoreCase = true) }) {
                _scannedProduct.value = current.copy(groupPlu = to, updatedAt = now)
            }
        }

        if (deleteSources) {
            getApplication<Application>().dataStore.edit { prefs ->
                val current = prefs[NETWORKS_KEY] ?: emptySet()
                prefs[NETWORKS_KEY] = current
                    .filterNot { n -> from.any { it.equals(n, ignoreCase = true) } }
                    .toSet()
            }
            from.forEach { setNetworkIcon(it, "") }
        }

        setStatus("Переміщено ${toMove.size} товарів у «$to»")
    }

    fun updateOrInsertProduct(newProductData: JsonProduct) {
        viewModelScope.launch {
            val isNameEmpty = newProductData.NAME.isNullOrBlank()
            val isEanEmpty = newProductData.EAN.isNullOrBlank()
            val isNumEmpty = newProductData.NUM.isNullOrBlank()

            if (isNameEmpty && isEanEmpty && isNumEmpty) {
                return@launch
            }
            val barcodeValue = newProductData.EAN?.takeIf { it.isNotBlank() }
                ?: newProductData.NUM?.takeIf { it.isNotBlank() }
                ?: java.util.UUID.randomUUID().toString()

            val existing = dao.getProductByBarcode(barcodeValue)
            val resolvedGroup = newProductData.F_GROUPPLU?.let { resolveGroupName(it) }

            if (existing != null) {
                val updated = existing.copy(
                    name = newProductData.NAME?.takeIf { it.isNotBlank() } ?: existing.name,
                    plu = newProductData.NUM?.takeIf { it.isNotBlank() } ?: existing.plu,
                    groupPlu = resolvedGroup?.takeIf { it.isNotBlank() } ?: existing.groupPlu,
                    useByDate = newProductData.USEDBYDATE?.takeIf { it.isNotBlank() } ?: existing.useByDate
                )
                dao.insertProduct(updated)
            } else {
                val product = Product(
                    barcode = barcodeValue,
                    name = newProductData.NAME?.takeIf { it.isNotBlank() } ?: "Без назви",
                    plu = newProductData.NUM ?: "",
                    groupPlu = resolvedGroup ?: "",
                    useByDate = newProductData.USEDBYDATE ?: ""
                )
                dao.insertProduct(product)
            }
        }
    }

    fun exportBackup(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val backupFile = File(context.getExternalFilesDir(null), "backup.zip")
                val zipOut = ZipOutputStream(backupFile.outputStream().buffered())

                val products = dao.getAllProductsList()
                val json = Gson().toJson(products)

                zipOut.putNextEntry(ZipEntry("products.json"))
                zipOut.write(json.toByteArray())
                zipOut.closeEntry()

                val files = context.filesDir.listFiles { _, name -> name.startsWith("IMG_") }
                files?.forEach { file ->
                    zipOut.putNextEntry(ZipEntry("images/${file.name}"))
                    file.inputStream().use { it.copyTo(zipOut) }
                    zipOut.closeEntry()
                }

                zipOut.close()
                setStatus("Бекап створено: ${backupFile.absolutePath}")

            } catch (e: Exception) {
                e.printStackTrace()
                setStatus("Помилка експорту: ${e.message}")
            }
        }
    }

    fun shareBackup(context: Context) {
        val backupFile = File(context.getExternalFilesDir(null), "backup.zip")
        if (!backupFile.exists()) {
            setStatus("Файл бекапу не знайдено!")
            return
        }

        val uri = androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.provider",
            backupFile
        )

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Надіслати бекап через..."))
    }

    fun importBackup(context: Context, zipUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val inputStream = context.contentResolver.openInputStream(zipUri) ?: return@launch
                val zis = ZipInputStream(inputStream)

                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        if (entry.name == "products.json") {
                            val jsonString = zis.bufferedReader().readText()
                            val listType = object : TypeToken<List<Product>>() {}.type
                            val products: List<Product> = Gson().fromJson(jsonString, listType)
                            products.forEach { dao.insertProduct(it) }
                        } else if (entry.name.startsWith("images/")) {
                            val fileName = File(entry.name).name
                            if (fileName.isNotEmpty()) {
                                val outFile = File(context.filesDir, fileName)
                                FileOutputStream(outFile).use { fos ->
                                    val buffer = ByteArray(1024)
                                    var len: Int
                                    while (zis.read(buffer).also { len = it } > 0) {
                                        fos.write(buffer, 0, len)
                                    }
                                }
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
                zis.close()
                inputStream.close()
                setStatus("Бекап успішно відновлено!")
            } catch (e: Exception) {
                e.printStackTrace()
                setStatus("Помилка: ${e.message}")
            }
        }
    }

    private fun calculateEan13Checksum(barcode12: String): Char {
        var sum = 0
        for (i in 0..11) {
            val digit = barcode12[i].digitToIntOrNull() ?: 0
            sum += if (i % 2 == 0) digit else digit * 3
        }
        val checksum = (10 - (sum % 10)) % 10
        return checksum.digitToChar()
    }

    fun processBarcode(barcode: String) {
        var cleanBarcode = barcode.trim()
        if (cleanBarcode.length >= 3 && cleanBarcode.startsWith("]")) {
            cleanBarcode = cleanBarcode.substring(3)
        }

        if (cleanBarcode.isEmpty()) {
            clearCurrentProduct()
            return
        }

        viewModelScope.launch {
            if (cleanBarcode.length == 13 && cleanBarcode.startsWith("2")) {
                val weightBaseCode = cleanBarcode.substring(0, 8)

                val matches = dao.getProductsByPrefix(weightBaseCode)

                when {
                    matches.size == 1 -> {
                        _scannedProduct.value = matches.first()
                        _lastScannedBarcode.value = null
                    }
                    matches.size > 1 -> {
                        _conflictProducts.value = matches
                        _lastScannedBarcode.value = null
                    }
                    else -> {
                        _scannedProduct.value = null
                        _lastScannedBarcode.value = cleanBarcode
                    }
                }
                return@launch
            }

            var existing = dao.getProductByBarcode(cleanBarcode)

            if (existing == null) {
                val prefixes = customPrefixes.value
                for (prefix in prefixes) {
                    val combinedCode = prefix + cleanBarcode
                    existing = dao.getProductByBarcode(combinedCode)
                    if (existing != null) break
                }
            }

            if (existing == null) {
                val prefixes = customPrefixes.value
                for (prefix in prefixes) {
                    if (cleanBarcode.startsWith(prefix)) {
                        val remainder = cleanBarcode.substring(prefix.length)

                        existing = dao.getProductByBarcode(remainder)
                        if (existing != null) break

                        if (remainder.length >= 8) {
                            val extractedShortCode = remainder.substring(0, 8)
                            existing = dao.getProductByBarcode(extractedShortCode)
                            if (existing != null) break
                        }
                    }
                }
            }

            _scannedProduct.value = existing
            _lastScannedBarcode.value = if (existing == null) cleanBarcode else null
        }
    }

    fun createNewProduct(barcode: String, name: String) {
        viewModelScope.launch {
            val newProduct = Product(
                barcode = barcode,
                name = name.trim().ifEmpty { "Без назви" },
                plu = "",
                useByDate = "",
                groupPlu = ""
            )
            dao.insertProduct(newProduct)
            _scannedProduct.value = newProduct
            _lastScannedBarcode.value = null

            _isCreating.value = false
            _newNameInput.value = ""

            setStatus("Товар створено!")
        }
    }

    fun updateProductDetails(name: String, plu: String, useByDate: String, groupPlu: String) {
        val currentProduct = _scannedProduct.value ?: return
        val updatedProduct = currentProduct.copy(
            name = name.trim(),
            plu = plu.trim(),
            useByDate = useByDate.trim(),
            groupPlu = groupPlu.trim(),
            updatedAt = System.currentTimeMillis()
        )
        viewModelScope.launch {
            dao.insertProduct(updatedProduct)
            _scannedProduct.value = updatedProduct
            setStatus("Збережено!")
        }
    }

    fun updateProductImage(imageUri: String) {
        val currentProduct = _scannedProduct.value ?: return
        val updatedHistory = currentProduct.imageHistory.toMutableList()
        updatedHistory.add(imageUri)

        if (updatedHistory.size > 5) {
            val oldestPhoto = updatedHistory.removeAt(0)
            if (oldestPhoto != imageUri && oldestPhoto != currentProduct.imagePath) {
                deleteInternalFile(oldestPhoto)
            }
        }

        val updatedProduct = currentProduct.copy(imagePath = imageUri, imageHistory = updatedHistory)

        viewModelScope.launch {
            dao.insertProduct(updatedProduct)
            _scannedProduct.value = updatedProduct
            setStatus("Фото додано!")
        }
    }

    fun setPrimaryImage(imageUri: String) {
        val currentProduct = _scannedProduct.value ?: return
        val updatedProduct = currentProduct.copy(imagePath = imageUri)

        viewModelScope.launch {
            dao.insertProduct(updatedProduct)
            _scannedProduct.value = updatedProduct
            setStatus("Фото змінено!")
        }
    }

    fun deleteProduct(product: Product) {
        viewModelScope.launch {
            product.imageHistory.forEach { deleteInternalFile(it) }
            dao.deleteProduct(product)
            if (_scannedProduct.value?.barcode == product.barcode) {
                clearCurrentProduct()
            }
        }
    }

    fun clearCurrentProduct() {
        _scannedProduct.value = null
        _lastScannedBarcode.value = null
        _isCreating.value = false
        _newNameInput.value = ""
        _scanInput.value = ""
        _conflictProducts.value = emptyList()
    }

    fun performTextRecognition(context: Context, bitmap: Bitmap, onResult: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val recognizedName = OcrManager.extractTextFromBitmap(context, bitmap)
            launch(Dispatchers.Main) {
                onResult(recognizedName)
            }
        }
    }

    data class OcrTextLine(val text: String, val rect: androidx.compose.ui.geometry.Rect)

    fun performTextRecognitionWithBlocks(
        context: Context,
        bitmap: android.graphics.Bitmap,
        onResult: (List<OcrTextLine>) -> Unit
    ) {
        try {
            val image = com.google.mlkit.vision.common.InputImage.fromBitmap(bitmap, 0)
            val recognizer = com.google.mlkit.vision.text.TextRecognition.getClient(
                com.google.mlkit.vision.text.latin.TextRecognizerOptions.DEFAULT_OPTIONS
            )

            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    val lines = mutableListOf<OcrTextLine>()
                    for (block in visionText.textBlocks) {
                        for (line in block.lines) {
                            line.boundingBox?.let { androidRect ->

                                val composeRect = androidx.compose.ui.geometry.Rect(
                                    left = androidRect.left.toFloat(),
                                    top = androidRect.top.toFloat(),
                                    right = androidRect.right.toFloat(),
                                    bottom = androidRect.bottom.toFloat()
                                )
                                lines.add(OcrTextLine(line.text, composeRect))
                            }
                        }
                    }
                    onResult(lines)
                }
                .addOnFailureListener {
                    onResult(emptyList())
                }
        } catch (e: Exception) {
            e.printStackTrace()
            onResult(emptyList())
        }
    }

    fun importDataFromJson(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val jsonString = context.assets.open("products.json").bufferedReader().use { it.readText() }
                val listType = object : TypeToken<List<JsonProduct>>() {}.type
                val jsonProducts: List<JsonProduct> = Gson().fromJson(jsonString, listType)

                jsonProducts.forEach { json ->
                    updateOrInsertProduct(json)
                }

                setStatus("Імпорт успішно завершено!")
            } catch (e: Exception) {
                e.printStackTrace()
                setStatus("Помилка імпорту")
            }
        }
    }

    fun importCustomJson(context: Context, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val jsonString = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                val listType = object : TypeToken<List<JsonProduct>>() {}.type
                val jsonProducts: List<JsonProduct> = Gson().fromJson(jsonString, listType)

                jsonProducts.forEach { json ->
                    updateOrInsertProduct(json)
                }

                setStatus("Імпортовано ${jsonProducts.size} товарів!")
            } catch (e: Exception) {
                e.printStackTrace()
                setStatus("Помилка імпорту: ${e.message}")
            }
        }
    }

    fun readExcelHeaders(context: Context, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val inputStream = context.contentResolver.openInputStream(uri) ?: return@launch
                val workbook = WorkbookFactory.create(inputStream)
                val sheet = workbook.getSheetAt(0)

                var maxColumns = 0
                for (i in 0..5) {
                    val row = sheet.getRow(i)
                    if (row != null && row.lastCellNum > maxColumns) {
                        maxColumns = row.lastCellNum.toInt()
                    }
                }

                val headers = mutableListOf<String>()
                val previewData = mutableListOf<List<String>>()

                if (maxColumns > 0) {
                    val firstRow = sheet.getRow(0)
                    for (i in 0 until maxColumns) {
                        var colNum = i + 1
                        var colLetter = ""
                        while (colNum > 0) {
                            val rem = (colNum - 1) % 26
                            colLetter = (65 + rem).toChar() + colLetter
                            colNum = (colNum - 1) / 26
                        }

                        val cell = firstRow?.getCell(i)
                        if (cell != null) {
                            cell.setCellType(CellType.STRING)
                            val title = cell.stringCellValue?.trim()?.takeIf { it.isNotBlank() }
                                ?: "Стовпець $colLetter"
                            headers.add(title)
                        } else {
                            headers.add("Стовпець $colLetter (Порожній)")
                        }
                    }

                    val totalRows = sheet.lastRowNum
                    for (rowIndex in 1..totalRows) {
                        val row = sheet.getRow(rowIndex)
                        val rowData = mutableListOf<String>()
                        if (row != null) {
                            for (colIndex in 0 until maxColumns) {
                                val cell = row.getCell(colIndex)
                                if (cell != null) {
                                    cell.setCellType(CellType.STRING)
                                    rowData.add(cell.stringCellValue?.trim() ?: "")
                                } else {
                                    rowData.add("")
                                }
                            }
                        } else {
                            for (colIndex in 0 until maxColumns) {
                                rowData.add("")
                            }
                        }

                        if (rowData.any { it.isNotBlank() }) {
                            previewData.add(rowData)
                        }
                    }
                }

                workbook.close()
                inputStream.close()

                _pendingExcelUri.value = uri
                _excelHeaders.value = headers
                _excelPreviewData.value = previewData
            } catch (e: Exception) {
                e.printStackTrace()
                setStatus("Помилка читання файлу")
            }
        }
    }

    fun importExcelWithMapping(
        context: Context, barcodeIdx: Int, nameIdx: Int, pluIdx: Int, groupIdx: Int, dateIdx: Int
    ) {
        val uri = _pendingExcelUri.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                setStatus("Читання файлу...")
                val inputStream = context.contentResolver.openInputStream(uri) ?: return@launch
                val workbook = WorkbookFactory.create(inputStream)
                val sheet = workbook.getSheetAt(0)

                var importedCount = 0
                var skipHeader = true

                fun getCellStr(row: org.apache.poi.ss.usermodel.Row, index: Int): String {
                    if (index < 0) return ""
                    val cell = row.getCell(index) ?: return ""
                    cell.setCellType(CellType.STRING)
                    return cell.stringCellValue?.trim() ?: ""
                }

                for (row in sheet) {
                    if (skipHeader) {
                        skipHeader = false
                        continue
                    }

                    val ean = getCellStr(row, barcodeIdx)
                    val name = getCellStr(row, nameIdx)
                    val plu = getCellStr(row, pluIdx)
                    val group = getCellStr(row, groupIdx)
                    val expDate = getCellStr(row, dateIdx)

                    if (ean.isNotBlank() || plu.isNotBlank()) {
                        val jsonProduct = JsonProduct(
                            EAN = ean,
                            NAME = name,
                            NUM = plu,
                            F_GROUPPLU = group,
                            USEDBYDATE = expDate
                        )
                        updateOrInsertProduct(jsonProduct)
                        importedCount++
                    }
                }

                workbook.close()
                inputStream.close()

                clearPendingExcel()
                setStatus("Імпортовано $importedCount товарів!")

            } catch (e: Exception) {
                e.printStackTrace()
                setStatus("Помилка імпорту Excel")
                clearPendingExcel()
            }
        }
    }
}

class ScannerViewModelFactory(
    private val application: Application,
    private val dao: ProductDao
) : ViewModelProvider.AndroidViewModelFactory(application) {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ScannerViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return ScannerViewModel(application, dao) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}