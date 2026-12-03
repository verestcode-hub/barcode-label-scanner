package com.example.verestscannerapp

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterNone
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.canhub.cropper.CropImageContract
import com.canhub.cropper.CropImageContractOptions
import com.canhub.cropper.CropImageOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

fun saveBitmapToInternalStorage(context: Context, bitmap: Bitmap): String {
    val filename = "IMG_${UUID.randomUUID()}.png"
    val file = File(context.filesDir, filename)
    return try {
        val fos = FileOutputStream(file)
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
        fos.flush()
        fos.close()
        Uri.fromFile(file).toString()
    } catch (e: Exception) {
        e.printStackTrace()
        ""
    }
}

fun saveImageTransformLocally(context: Context, uri: String, scale: Float, offsetX: Float, offsetY: Float) {
    val prefs = context.getSharedPreferences("img_transforms", Context.MODE_PRIVATE)
    prefs.edit().putString(uri, "$scale,$offsetX,$offsetY").apply()
}

fun getImageTransformLocally(context: Context, uri: String): Triple<Float, Float, Float> {
    val prefs = context.getSharedPreferences("img_transforms", Context.MODE_PRIVATE)
    val str = prefs.getString(uri, "1.0,0.0,0.0") ?: "1.0,0.0,0.0"
    val parts = str.split(",")
    if (parts.size == 3) {
        return Triple(
            parts[0].toFloatOrNull() ?: 1f,
            parts[1].toFloatOrNull() ?: 0f,
            parts[2].toFloatOrNull() ?: 0f
        )
    }
    return Triple(1f, 0f, 0f)
}

fun generateBarcodeBitmap(barcodeValue: String): androidx.compose.ui.graphics.ImageBitmap? {
    if (barcodeValue.isEmpty()) return null
    return try {
        val bitMatrix = MultiFormatWriter().encode(
            barcodeValue,
            BarcodeFormat.CODE_128,
            600, 150
        )
        val width = bitMatrix.width
        val height = bitMatrix.height
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        for (x in 0 until width) {
            for (y in 0 until height) {
                bitmap.setPixel(x, y, if (bitMatrix.get(x, y)) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
            }
        }
        bitmap.asImageBitmap()
    } catch (e: Exception) {
        null
    }
}

private fun resolveIconByGroupName(networkIcons: Map<String, String>, groupName: String): String? {
    val trimmedLower = groupName.trim().lowercase()
    networkIcons[trimmedLower]?.let { return it }

    val normalizedTarget = trimmedLower.replace(Regex("[^\\p{L}\\p{N}]+"), "")
    if (normalizedTarget.isEmpty()) return null

    return networkIcons.entries.firstOrNull { (key, _) ->
        key.replace(Regex("[^\\p{L}\\p{N}]+"), "") == normalizedTarget
    }?.value
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScannerScreen(viewModel: ScannerViewModel) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    var currentMainScreen by rememberSaveable { mutableStateOf("SCANNER") }
    var isViewingFromInventory by rememberSaveable { mutableStateOf(false) }

    val isGridView by viewModel.isGridView.collectAsState()
    val savedGridColumns by viewModel.savedGridColumns.collectAsState()
    val rememberGridChoice by viewModel.rememberGridChoice.collectAsState()
    val fontSizeScale by viewModel.fontSizeScale.collectAsState()

    val sortTypeString by viewModel.sortType.collectAsState()
    val sortType = try { SortType.valueOf(sortTypeString) } catch (e: Exception) { SortType.DATE_ADDED }
    val isSortAscending by viewModel.isSortAscending.collectAsState()

    val showScanButton by viewModel.showScanButton.collectAsState()
    val showMagicButton by viewModel.showMagicButton.collectAsState()
    val showCreateNewBtn by viewModel.showCreateNewBtn.collectAsState()
    val showScanAnotherBtn by viewModel.showScanAnotherBtn.collectAsState()

    val currentTheme by viewModel.themeMode.collectAsState()
    var showThemeDialog by rememberSaveable { mutableStateOf(false) }

    val gridState = rememberLazyGridState()

    val scannedProduct by viewModel.scannedProduct.collectAsState()
    val conflictProducts by viewModel.conflictProducts.collectAsState()
    val resolveWithDialog by viewModel.resolveWithDialog.collectAsState()
    val saveStatus by viewModel.saveStatus.collectAsState()
    val lastScannedBarcode by viewModel.lastScannedBarcode.collectAsState()

    val scanInput by viewModel.scanInput.collectAsState()
    val isCreating by viewModel.isCreating.collectAsState()
    val isManualInputMode by viewModel.isManualInputMode.collectAsState()
    val newNameInput by viewModel.newNameInput.collectAsState()
    val activePrefixes by viewModel.customPrefixes.collectAsState()
    val networkIcons by viewModel.networkIcons.collectAsState()

    val labelNameSize by viewModel.labelNameSize.collectAsState()
    val labelBarcodeSize by viewModel.labelBarcodeSize.collectAsState()
    val isLabelNameCaps by viewModel.isLabelNameCaps.collectAsState()
    val labelLineHeight by viewModel.labelLineHeight.collectAsState()

    var showLayoutSettings by remember { mutableStateOf(false) }
    var isCardEditMode by rememberSaveable { mutableStateOf(false) }

    val rootFocusRequester = remember { FocusRequester() }
    val manualFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    var showBottomSheet by remember { mutableStateOf(false) }
    var isMagicScanning by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val scanner = remember { GmsBarcodeScanning.getClient(context) }

    var smartOcrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var smartOcrFile by remember { mutableStateOf<File?>(null) }

    val excelHeaders by viewModel.excelHeaders.collectAsState()
    val excelPreviewData by viewModel.excelPreviewData.collectAsState()

    if (excelHeaders.isNotEmpty()) {
        var barcodeIdx by remember { mutableStateOf(excelHeaders.indexOfFirst { it.contains("штрих", true) || it.contains("код", true) || it.contains("barcode", true) }) }
        var nameIdx by remember { mutableStateOf(excelHeaders.indexOfFirst { it.contains("назв", true) || it.contains("найменування", true) || it.contains("товар", true) }) }
        var pluIdx by remember { mutableStateOf(excelHeaders.indexOfFirst { it.contains("plu", true) || it.contains("плу", true) }) }
        var groupIdx by remember { mutableStateOf(excelHeaders.indexOfFirst { it.contains("клієнт", true) || it.contains("постачальник", true) || it.contains("група", true) }) }
        var dateIdx by remember { mutableStateOf(excelHeaders.indexOfFirst { it.contains("термін", true) || it.contains("дата", true) || it.contains("придат", true) }) }

        AlertDialog(
            onDismissRequest = { viewModel.clearPendingExcel() },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier
                .fillMaxWidth(0.80f)
                .widthIn(max = 800.dp),
            title = { Text("Налаштування імпорту") },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            "Вкажіть, які колонки з файлу відповідають даним у системі.",
                            modifier = Modifier.padding(bottom = 16.dp)
                        )
                        ColumnMapper("Штрих-код", excelHeaders, barcodeIdx) { barcodeIdx = it }
                        ColumnMapper("Назва товару", excelHeaders, nameIdx) { nameIdx = it }
                        ColumnMapper("PLU-код", excelHeaders, pluIdx) { pluIdx = it }
                        ColumnMapper("Клієнт (Група)", excelHeaders, groupIdx) { groupIdx = it }
                        ColumnMapper("Термін придатності", excelHeaders, dateIdx) { dateIdx = it }

                        if (excelPreviewData.isNotEmpty()) {
                            ExcelPreviewTable(headers = excelHeaders, previewData = excelPreviewData)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.importExcelWithMapping(context, barcodeIdx, nameIdx, pluIdx, groupIdx, dateIdx)
                }) {
                    Text("Імпортувати")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.clearPendingExcel() }) {
                    Text("Скасувати")
                }
            }
        )
    }

    val magicCropLauncher = rememberLauncherForActivityResult(CropImageContract()) { result ->
        if (result.isSuccessful) {
            val croppedUri = result.uriContent
            val originalUri = result.originalUri
            val cropRect = result.cropRect

            if (croppedUri != null && originalUri != null) {
                isMagicScanning = true
                scope.launch(Dispatchers.IO) {
                    try {
                        val origStream = context.contentResolver.openInputStream(originalUri)
                        val origBitmap = android.graphics.BitmapFactory.decodeStream(origStream)
                        origStream?.close()

                        val cropStream = context.contentResolver.openInputStream(croppedUri)
                        val cropBitmap = android.graphics.BitmapFactory.decodeStream(cropStream)
                        cropStream?.close()

                        withContext(Dispatchers.Main) {
                            if (origBitmap != null && cropBitmap != null) {
                                viewModel.performTextRecognition(context, cropBitmap) { text ->
                                    var cleanName = text.replace("\n", " ").replace(Regex("\\s+"), " ").trim()
                                    cleanName = cleanName.replace(Regex("^[^А-Яа-яЄєІіЇїҐґA-Za-z]+"), "")

                                    val correctedName = viewModel.getCorrectedOcrText(cleanName)
                                    viewModel.updateNewNameInput(correctedName)

                                    viewModel.scanBarcodeFromBitmap(origBitmap, cropRect) { barcode ->
                                        isMagicScanning = false
                                        if (barcode != null) {
                                            viewModel.setIsCreating(true)
                                            viewModel.processBarcode(barcode)
                                        } else {
                                            Toast.makeText(context, "Штрих-код не знайдено", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                }
                            } else {
                                isMagicScanning = false
                            }
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                        withContext(Dispatchers.Main) { isMagicScanning = false }
                    }
                }
            }
        } else {
            isMagicScanning = false
        }
    }

    val smartOcrCameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success) {
            smartOcrFile?.let { file ->
                isMagicScanning = true
                scope.launch(Dispatchers.IO) {
                    try {
                        val bitmap = android.graphics.BitmapFactory.decodeFile(file.absolutePath)
                        withContext(Dispatchers.Main) {
                            smartOcrBitmap = bitmap
                            isMagicScanning = false
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                        withContext(Dispatchers.Main) { isMagicScanning = false }
                    }
                }
            }
        } else {
            isMagicScanning = false
        }
    }

    val imageCropLauncher = rememberLauncherForActivityResult(CropImageContract()) { result ->
        if (result.isSuccessful) {
            result.uriContent?.let { croppedUri ->
                scope.launch(Dispatchers.IO) {
                    try {
                        val inputStream = context.contentResolver.openInputStream(croppedUri)
                        val filename = "IMG_${UUID.randomUUID()}.png"
                        val file = File(context.filesDir, filename)
                        val outputStream = FileOutputStream(file)
                        inputStream?.copyTo(outputStream)
                        inputStream?.close()
                        outputStream.close()

                        withContext(Dispatchers.Main) {
                            viewModel.updateProductImage(Uri.fromFile(file).toString())
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            val options = CropImageContractOptions(
                it,
                CropImageOptions(
                    fixAspectRatio = false,
                    imageSourceIncludeCamera = false,
                    outputCompressFormat = Bitmap.CompressFormat.PNG,
                    borderLineColor = android.graphics.Color.BLACK,
                    borderCornerColor = android.graphics.Color.BLACK,
                    guidelinesColor = android.graphics.Color.BLACK
                )
            )
            imageCropLauncher.launch(options)
        }
    }

    var tempImageFile by remember { mutableStateOf<File?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success) {
            tempImageFile?.let { file ->
                val uri = Uri.fromFile(file)
                val options = CropImageContractOptions(
                    uri,
                    CropImageOptions(
                        fixAspectRatio = false,
                        imageSourceIncludeCamera = false,
                        outputCompressFormat = Bitmap.CompressFormat.PNG,
                        borderLineColor = android.graphics.Color.BLACK,
                        borderCornerColor = android.graphics.Color.BLACK,
                        guidelinesColor = android.graphics.Color.BLACK
                    )
                )
                imageCropLauncher.launch(options)
            }
        }
    }

    val backupPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            uri?.let {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                viewModel.importBackup(context, it)
            }
        }
    )

    val excelPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
        onResult = { uri ->
            uri?.let { viewModel.readExcelHeaders(context, it) }
        }
    )

    LaunchedEffect(isManualInputMode) {
        delay(100)
        if (!isManualInputMode) {
            rootFocusRequester.requestFocus()
            keyboardController?.hide()
        } else {
            manualFocusRequester.requestFocus()
        }
    }

    AnimatedContent(
        targetState = currentMainScreen,
        transitionSpec = {
            if (targetState != "SCANNER" && initialState == "SCANNER") {
                slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) togetherWith
                        slideOutHorizontally(targetOffsetX = { -it }, animationSpec = tween(300))
            } else {
                slideInHorizontally(initialOffsetX = { -it }, animationSpec = tween(300)) togetherWith
                        slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300))
            }
        },
        label = "AppScreenTransition"
    ) { screen ->
        when (screen) {
            "SETTINGS" -> {
                SettingsScreen(viewModel = viewModel, onClose = { currentMainScreen = "SCANNER" })
            }
            "INVENTORY" -> {
                InventoryScreen(
                    viewModel = viewModel,
                    onClose = { currentMainScreen = "SCANNER"; isViewingFromInventory = false },
                    onProductSelected = { barcode ->
                        isViewingFromInventory = true
                        currentMainScreen = "SCANNER"
                        viewModel.processBarcode(barcode)
                    },
                    gridState = gridState,
                    isGridView = isGridView,
                    onGridViewChange = { viewModel.setIsGridView(it) },
                    savedGridColumns = savedGridColumns,
                    onColumnsChange = { viewModel.setSavedGridColumns(it) },
                    rememberGridChoice = rememberGridChoice,
                    onRememberChange = { viewModel.setRememberGridChoice(it) },
                    fontSizeScale = fontSizeScale,
                    onFontSizeChange = { viewModel.setFontSizeScale(it) },
                    sortType = sortType,
                    onSortTypeChange = { viewModel.setSortType(it.name) },
                    isSortAscending = isSortAscending,
                    onSortOrderChange = { viewModel.setIsSortAscending(it) }
                )
            }
            "SCANNER" -> {
                if (showBottomSheet) {
                    ModalBottomSheet(onDismissRequest = { showBottomSheet = false }) {
                        Column(modifier = Modifier.fillMaxWidth().padding(16.dp).padding(bottom = 32.dp)) {
                            Text(
                                "Як додати фото етикетки?",
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.padding(bottom = 16.dp)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    showBottomSheet = false
                                    val photoFile = File(context.filesDir, "IMG_${UUID.randomUUID()}.jpg")
                                    tempImageFile = photoFile
                                    val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.provider", photoFile)
                                    cameraLauncher.launch(uri)
                                }.padding(vertical = 16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(imageVector = Icons.Default.PhotoCamera, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(16.dp))
                                Text("Зробити фото", style = MaterialTheme.typography.bodyLarge)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    showBottomSheet = false
                                    photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }.padding(vertical = 16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(imageVector = Icons.Default.PhotoLibrary, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(16.dp))
                                Text("Вибрати з галереї", style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }

                if (showLayoutSettings) {
                    ModalBottomSheet(onDismissRequest = { showLayoutSettings = false }) {
                        Column(modifier = Modifier.fillMaxWidth().padding(16.dp).padding(bottom = 32.dp)) {

                            Row(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Налаштування візуалу",
                                    style = MaterialTheme.typography.titleLarge,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        viewModel.updateLabelSettings(22f, 18f, true, 28f)
                                    }
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Скинути")
                                }
                            }

                            val rawName = scannedProduct?.name?.takeIf { it.isNotBlank() } ?: "САЛЯМІ ДОМАШНЯ\nВИЩОГО СОРТУ"
                            val previewName = if (isLabelNameCaps) rawName.uppercase() else rawName

                            Text(
                                text = previewName,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Black,
                                    fontSize = labelNameSize.sp,
                                    lineHeight = labelLineHeight.sp
                                ),
                                color = Color.Black,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 16.dp)
                                    .background(Color(0xFFF0F0F0), RoundedCornerShape(8.dp))
                                    .padding(16.dp)
                            )

                            Text("Розмір шрифту назви: ${labelNameSize.toInt()}", fontWeight = FontWeight.Bold)
                            Slider(
                                value = labelNameSize,
                                onValueChange = { viewModel.updateLabelSettings(it, labelBarcodeSize, isLabelNameCaps, labelLineHeight) },
                                valueRange = 12f..36f
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Text("Відступ між рядками назви: ${labelLineHeight.toInt()}", fontWeight = FontWeight.Bold)
                            Slider(
                                value = labelLineHeight,
                                onValueChange = { viewModel.updateLabelSettings(labelNameSize, labelBarcodeSize, isLabelNameCaps, it) },
                                valueRange = 16f..48f
                            )

                            Spacer(modifier = Modifier.height(16.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                            Spacer(modifier = Modifier.height(16.dp))

                            Text("Розмір шрифту штрих-коду: ${labelBarcodeSize.toInt()}", fontWeight = FontWeight.Bold)

                            val previewBarcode = scannedProduct?.barcode ?: "4823079700543"
                            val displayPreview = if (previewBarcode.length <= 8 && activePrefixes.isNotEmpty()) {
                                "${activePrefixes.first()}$previewBarcode" + "000000000"
                            } else {
                                previewBarcode
                            }

                            Text(
                                text = displayPreview,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 2.sp,
                                    fontSize = labelBarcodeSize.sp
                                ),
                                color = Color.Black,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp)
                                    .background(Color(0xFFF0F0F0), RoundedCornerShape(8.dp))
                                    .padding(8.dp)
                            )

                            Slider(
                                value = labelBarcodeSize,
                                onValueChange = { viewModel.updateLabelSettings(labelNameSize, it, isLabelNameCaps, labelLineHeight) },
                                valueRange = 12f..32f
                            )

                            Spacer(modifier = Modifier.height(16.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))
                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Всі літери великі (CAPS)", fontWeight = FontWeight.Bold)
                                Switch(
                                    checked = isLabelNameCaps,
                                    onCheckedChange = { viewModel.updateLabelSettings(labelNameSize, labelBarcodeSize, it, labelLineHeight) }
                                )
                            }
                        }
                    }
                }

                if (showThemeDialog) {
                    AlertDialog(
                        onDismissRequest = { showThemeDialog = false },
                        title = { Text("Тема") },
                        text = {
                            Column {
                                ThemeMode.entries.forEach { mode ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                viewModel.setThemeMode(mode)
                                                showThemeDialog = false
                                            }
                                            .padding(vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(selected = currentTheme == mode, onClick = null)
                                        Spacer(modifier = Modifier.width(16.dp))
                                        Text(
                                            when (mode) {
                                                ThemeMode.SYSTEM -> "Системна"
                                                ThemeMode.VEREST -> "Верест"
                                                ThemeMode.LIGHT -> "Світла"
                                                ThemeMode.DARK -> "Темна"
                                            }
                                        )
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { showThemeDialog = false }) {
                                Text("Скасувати")
                            }
                        }
                    )
                }

                if (conflictProducts.isNotEmpty() && resolveWithDialog) {
                    AlertDialog(
                        onDismissRequest = { viewModel.clearConflicts() },
                        title = { Text("Уточнення товару") },
                        text = {
                            Column {
                                Text("Знайдено ${conflictProducts.size} збіги з однаковим базовим кодом. Оберіть потрібний:")
                                Spacer(modifier = Modifier.height(8.dp))

                                LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                                    items(conflictProducts) { product ->
                                        Card(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp)
                                                .clickable {
                                                    viewModel.resolveConflict(product)
                                                    rootFocusRequester.requestFocus()
                                                    keyboardController?.hide()
                                                },
                                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                Text(
                                                    text = product.name.ifEmpty { "Без назви" },
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    if (product.groupPlu.isNotBlank()) {
                                                        NetworkAvatarBadge(
                                                            networkName = product.groupPlu,
                                                            iconValue = resolveIconByGroupName(networkIcons, product.groupPlu),
                                                            size = 22.dp
                                                        )
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                    }
                                                    Text(
                                                        text = "PLU: ${product.plu.ifEmpty { "Немає" }} | Клієнт: ${product.groupPlu.ifEmpty { "Немає" }}",
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                }
                                                Text(
                                                    text = "Код: ${product.barcode}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = Color.Gray
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { viewModel.clearConflicts() }) {
                                Text("Скасувати")
                            }
                        }
                    )
                }

                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        ModalDrawerSheet(
                            modifier = Modifier.width(310.dp),
                            drawerContainerColor = MaterialTheme.colorScheme.background
                        ) {
                            val itemShape = RoundedCornerShape(14.dp)
                            val itemPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)
                            val drawerItemColors = NavigationDrawerItemDefaults.colors(
                                unselectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurface,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                unselectedContainerColor = Color.Transparent,
                                selectedContainerColor = Color.Transparent
                            )

                            Text(
                                text = "Меню",
                                modifier = Modifier.padding(start = 20.dp, end = 16.dp, top = 20.dp, bottom = 12.dp),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )

                            NavigationDrawerItem(
                                icon = { Icon(Icons.Default.List, contentDescription = null) },
                                label = { Text("Показати весь інвентар", fontWeight = FontWeight.SemiBold) },
                                selected = false,
                                shape = itemShape,
                                onClick = { scope.launch { drawerState.close() }; currentMainScreen = "INVENTORY" },
                                modifier = Modifier.padding(itemPadding),
                                colors = drawerItemColors
                            )

                            NavigationDrawerItem(
                                icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                                label = { Text("Налаштування", fontWeight = FontWeight.SemiBold) },
                                selected = false,
                                shape = itemShape,
                                onClick = { scope.launch { drawerState.close() }; currentMainScreen = "SETTINGS" },
                                modifier = Modifier.padding(itemPadding),
                                colors = drawerItemColors
                            )

                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                            )

                            Surface(
                                onClick = { showThemeDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 2.dp),
                                shape = itemShape,
                                color = Color.Transparent
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Palette,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Тема",
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = when (currentTheme) {
                                                ThemeMode.SYSTEM -> "Системна"
                                                ThemeMode.VEREST -> "Верест"
                                                ThemeMode.LIGHT -> "Світла"
                                                ThemeMode.DARK -> "Темна"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Surface(
                                onClick = { isCardEditMode = !isCardEditMode },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 2.dp),
                                shape = itemShape,
                                color = Color.Transparent
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Режим редагування",
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Макет і фото картки",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Switch(
                                        checked = isCardEditMode,
                                        onCheckedChange = { isCardEditMode = it }
                                    )
                                }
                            }

                            Surface(
                                onClick = { viewModel.setResolveWithDialog(!resolveWithDialog) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 2.dp),
                                shape = itemShape,
                                color = Color.Transparent
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FilterNone,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Діалог при збігах",
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Вибір серед дублів коду",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Switch(
                                        checked = resolveWithDialog,
                                        onCheckedChange = { viewModel.setResolveWithDialog(it) }
                                    )
                                }
                            }

                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                            )

                            Text(
                                text = "Дані",
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )

                            NavigationDrawerItem(
                                icon = { Icon(Icons.Default.ArrowDownward, contentDescription = null) },
                                label = { Text("Імпорт з Excel (.xlsx)") },
                                selected = false,
                                shape = itemShape,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    excelPickerLauncher.launch("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                                },
                                modifier = Modifier.padding(itemPadding),
                                colors = drawerItemColors
                            )

                            NavigationDrawerItem(
                                icon = { Icon(Icons.Default.Share, contentDescription = null) },
                                label = { Text("Зробити бекап") },
                                selected = false,
                                shape = itemShape,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    viewModel.exportBackup(context)
                                    scope.launch { delay(1000); viewModel.shareBackup(context) }
                                },
                                modifier = Modifier.padding(itemPadding),
                                colors = drawerItemColors
                            )

                            NavigationDrawerItem(
                                icon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                                label = { Text("Відновити з бекапу") },
                                selected = false,
                                shape = itemShape,
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    backupPickerLauncher.launch(arrayOf("application/zip"))
                                },
                                modifier = Modifier.padding(itemPadding),
                                colors = drawerItemColors
                            )
                        }
                    }
                ) {
                    Scaffold(
                        topBar = {
                            TopAppBar(
                                title = { Text("Складський облік Verest") },
                                navigationIcon = {
                                    IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                        Icon(Icons.Default.Menu, "Відкрити меню")
                                    }
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    titleContentColor = MaterialTheme.colorScheme.primary,
                                    navigationIconContentColor = MaterialTheme.colorScheme.primary,
                                    actionIconContentColor = MaterialTheme.colorScheme.primary
                                )
                            )
                        }
                    ) { paddingValues ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(paddingValues)
                                .imePadding()
                                .padding(16.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    if (!isManualInputMode) {
                                        rootFocusRequester.requestFocus()
                                        keyboardController?.hide()
                                    }
                                }
                                .onPreviewKeyEvent { keyEvent ->
                                    if (!isManualInputMode && keyEvent.type == KeyEventType.KeyUp) {
                                        val key = keyEvent.key
                                        if (key == Key.Enter || key == Key.NumPadEnter) {
                                            if (scanInput.isNotBlank()) {
                                                viewModel.processBarcode(scanInput.trim())
                                                viewModel.updateScanInput("")
                                            }
                                            return@onPreviewKeyEvent true
                                        }
                                        val char = keyEvent.utf16CodePoint.toChar()
                                        if (char in ' '..'~') {
                                            viewModel.updateScanInput(scanInput + char)
                                            return@onPreviewKeyEvent true
                                        }
                                    }
                                    false
                                }
                                .focusRequester(rootFocusRequester)
                                .focusable(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val inputModifier = Modifier
                                .widthIn(max = 560.dp)
                                .fillMaxWidth()

                            if (isManualInputMode) {
                                OutlinedTextField(
                                    value = scanInput,
                                    onValueChange = { viewModel.updateScanInput(it) },
                                    modifier = inputModifier.focusRequester(manualFocusRequester),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                    ),
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.QrCodeScanner,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    label = { Text("Введіть штрих-код вручну") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(
                                        onDone = {
                                            if (scanInput.isNotBlank()) {
                                                viewModel.processBarcode(scanInput.trim())
                                                viewModel.updateScanInput("")
                                            }
                                            viewModel.setIsManualInputMode(false)
                                        }
                                    ),
                                    trailingIcon = {
                                        IconButton(onClick = { viewModel.setIsManualInputMode(false) }) {
                                            Icon(Icons.Default.Close, "Закрити")
                                        }
                                    }
                                )
                            } else {
                                Box(modifier = inputModifier) {
                                    OutlinedTextField(
                                        value = scanInput,
                                        onValueChange = {},
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(16.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                        ),
                                        leadingIcon = {
                                            Icon(
                                                painter = painterResource(id = R.drawable.ic_barcode_input),
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        },
                                        placeholder = {
                                            Text(
                                                text = "Очікується ввід штрих-коду...",
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        },
                                        singleLine = true,
                                        readOnly = true
                                    )
                                    Box(
                                        modifier = Modifier
                                            .matchParentSize()
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable { viewModel.setIsManualInputMode(true) }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            saveStatus?.let {
                                Text(
                                    text = it,
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                            }

                            val productsToShow = if (conflictProducts.isNotEmpty() && !resolveWithDialog) {
                                conflictProducts
                            } else {
                                listOfNotNull(scannedProduct)
                            }

                            if (isMagicScanning) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                        Spacer(modifier = Modifier.height(16.dp))
                                        Text(
                                            text = "Розпізнавання етикетки...",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                    }
                                }
                            } else if (scannedProduct == null && lastScannedBarcode == null && conflictProducts.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Surface(
                                            modifier = Modifier.size(88.dp),
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    painter = painterResource(id = R.drawable.ic_barcode_scanner_gun),
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(44.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(16.dp))
                                        Text(
                                            text = "Візьміть сканер і відскануйте етикетку",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }

                                if (showScanButton || showMagicButton) {
                                    BoxWithConstraints(
                                        modifier = Modifier
                                            .widthIn(max = 640.dp)
                                            .fillMaxWidth()
                                            .padding(bottom = 8.dp)
                                    ) {
                                        val isTabletWidth = maxWidth >= 520.dp

                                        val scanBtn: @Composable (Modifier) -> Unit = { btnModifier ->
                                            Button(
                                                onClick = {
                                                    viewModel.setIsCreating(false)
                                                    scanner.startScan().addOnSuccessListener { barcode ->
                                                        barcode.rawValue?.let { viewModel.processBarcode(it) }
                                                    }
                                                },
                                                modifier = btnModifier.height(56.dp),
                                                shape = RoundedCornerShape(16.dp),
                                                elevation = ButtonDefaults.buttonElevation(
                                                    defaultElevation = 3.dp,
                                                    pressedElevation = 1.dp
                                                ),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = MaterialTheme.colorScheme.primary,
                                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                                )
                                            ) {
                                                Icon(Icons.Default.Search, null, modifier = Modifier.size(22.dp))
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Знайти товар", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }

                                        val magicBtn: @Composable (Modifier) -> Unit = { btnModifier ->
                                            OutlinedButton(
                                                onClick = {
                                                    val file = File(context.filesDir, "smart_ocr_${UUID.randomUUID()}.jpg")
                                                    smartOcrFile = file
                                                    val uri = androidx.core.content.FileProvider.getUriForFile(
                                                        context,
                                                        "${context.packageName}.provider",
                                                        file
                                                    )
                                                    smartOcrCameraLauncher.launch(uri)
                                                },
                                                modifier = btnModifier.height(56.dp),
                                                shape = RoundedCornerShape(16.dp),
                                                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary),
                                                colors = ButtonDefaults.outlinedButtonColors(
                                                    containerColor = MaterialTheme.colorScheme.surface,
                                                    contentColor = MaterialTheme.colorScheme.primary
                                                )
                                            ) {
                                                Icon(Icons.Default.AutoAwesome, null, modifier = Modifier.size(22.dp))
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Створити з фото етикетки", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }

                                        if (isTabletWidth && showScanButton && showMagicButton) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                                            ) {
                                                scanBtn(Modifier.weight(1f))
                                                magicBtn(Modifier.weight(1f))
                                            }
                                        } else {
                                            Column(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                if (showScanButton) scanBtn(Modifier.fillMaxWidth())
                                                if (showMagicButton) magicBtn(Modifier.fillMaxWidth())
                                            }
                                        }
                                    }
                                }
                            } else if (productsToShow.isNotEmpty() || lastScannedBarcode != null) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .verticalScroll(rememberScrollState()),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    if (productsToShow.isNotEmpty()) {

                                        if (productsToShow.size > 1) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Увага: Знайдено ${productsToShow.size} збіги!",
                                                    color = MaterialTheme.colorScheme.error,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                TextButton(
                                                    onClick = {
                                                        viewModel.clearCurrentProduct()
                                                        rootFocusRequester.requestFocus()
                                                    }
                                                ) {
                                                    Text("Скасувати", color = MaterialTheme.colorScheme.error)
                                                }
                                            }
                                        }

                                        val useScroll = productsToShow.size > 2
                                        val rowScrollState = rememberScrollState()
                                        val rowModifier = if (useScroll) {
                                            Modifier.fillMaxWidth().horizontalScroll(rowScrollState)
                                        } else {
                                            Modifier.fillMaxWidth()
                                        }

                                        Row(
                                            modifier = rowModifier,
                                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                                        ) {
                                            productsToShow.forEach { product ->
                                                key(product.barcode, product.plu) {
                                                    var isEditing by remember { mutableStateOf(false) }

                                                    val columnModifier = if (useScroll) {
                                                        Modifier.width(380.dp)
                                                    } else {
                                                        Modifier.weight(1f)
                                                    }

                                                    Column(modifier = columnModifier) {

                                                        if (productsToShow.size > 1) {
                                                            Button(
                                                                onClick = {
                                                                    viewModel.resolveConflict(product)
                                                                    rootFocusRequester.requestFocus()
                                                                    keyboardController?.hide()
                                                                },
                                                                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                                                            ) {
                                                                Icon(Icons.Default.Check, null, modifier = Modifier.size(18.dp))
                                                                Spacer(modifier = Modifier.width(8.dp))
                                                                Text("Обрати цей товар")
                                                            }
                                                        } else {
                                                            OutlinedButton(
                                                                onClick = {
                                                                    viewModel.clearCurrentProduct()
                                                                    if (isViewingFromInventory) {
                                                                        currentMainScreen = "INVENTORY"
                                                                    } else {
                                                                        rootFocusRequester.requestFocus()
                                                                    }
                                                                },
                                                                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                                                            ) {
                                                                Icon(Icons.Default.Close, null, modifier = Modifier.size(18.dp))
                                                                Spacer(modifier = Modifier.width(8.dp))
                                                                Text(if (isViewingFromInventory) "Повернутися в інвентар" else "Закрити картку товару")
                                                            }
                                                        }

                                                        if (isEditing) {
                                                            var nameInput by remember(product.barcode) { mutableStateOf(product.name) }
                                                            var pluInput by remember(product.barcode) { mutableStateOf(product.plu) }
                                                            var dateInput by remember(product.barcode) { mutableStateOf(product.useByDate) }
                                                            var groupInput by remember(product.barcode) { mutableStateOf(product.groupPlu) }

                                                            val networks by viewModel.customNetworks.collectAsState()
                                                            var showClientPickerSheet by remember { mutableStateOf(false) }

                                                            Surface(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                shape = RoundedCornerShape(20.dp),
                                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                                                            ) {
                                                                Column(modifier = Modifier.padding(16.dp)) {
                                                                    Row(
                                                                        verticalAlignment = Alignment.CenterVertically,
                                                                        modifier = Modifier.padding(bottom = 12.dp)
                                                                    ) {
                                                                        Icon(
                                                                            imageVector = Icons.Default.Edit,
                                                                            contentDescription = null,
                                                                            tint = MaterialTheme.colorScheme.primary,
                                                                            modifier = Modifier.size(18.dp)
                                                                        )
                                                                        Spacer(modifier = Modifier.width(8.dp))
                                                                        Text(
                                                                            text = "Редагування даних",
                                                                            style = MaterialTheme.typography.titleSmall,
                                                                            fontWeight = FontWeight.Bold,
                                                                            color = MaterialTheme.colorScheme.primary
                                                                        )
                                                                    }

                                                                    OutlinedTextField(
                                                                        value = nameInput,
                                                                        onValueChange = { nameInput = it },
                                                                        label = { Text("Назва товару") },
                                                                        singleLine = true,
                                                                        shape = RoundedCornerShape(14.dp),
                                                                        colors = OutlinedTextFieldDefaults.colors(
                                                                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                                                                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                                                                        ),
                                                                        modifier = Modifier.fillMaxWidth()
                                                                    )

                                                                    Spacer(modifier = Modifier.height(10.dp))

                                                                    Row(
                                                                        modifier = Modifier.fillMaxWidth(),
                                                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                                    ) {
                                                                        OutlinedTextField(
                                                                            value = pluInput,
                                                                            onValueChange = { pluInput = it },
                                                                            label = { Text("Код PLU") },
                                                                            singleLine = true,
                                                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                                            shape = RoundedCornerShape(14.dp),
                                                                            colors = OutlinedTextFieldDefaults.colors(
                                                                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                                                                unfocusedContainerColor = MaterialTheme.colorScheme.surface
                                                                            ),
                                                                            modifier = Modifier.weight(1f)
                                                                        )

                                                                        OutlinedTextField(
                                                                            value = dateInput,
                                                                            onValueChange = { dateInput = it },
                                                                            label = { Text("Термін (дн.)") },
                                                                            singleLine = true,
                                                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                                            shape = RoundedCornerShape(14.dp),
                                                                            colors = OutlinedTextFieldDefaults.colors(
                                                                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                                                                unfocusedContainerColor = MaterialTheme.colorScheme.surface
                                                                            ),
                                                                            modifier = Modifier.weight(1f)
                                                                        )
                                                                    }

                                                                    Spacer(modifier = Modifier.height(10.dp))

                                                                    Surface(
                                                                        onClick = {
                                                                            focusManager.clearFocus()
                                                                            keyboardController?.hide()
                                                                            showClientPickerSheet = true
                                                                        },
                                                                        modifier = Modifier.fillMaxWidth(),
                                                                        shape = RoundedCornerShape(14.dp),
                                                                        color = MaterialTheme.colorScheme.surface,
                                                                        border = BorderStroke(
                                                                            1.dp,
                                                                            MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                                                        )
                                                                    ) {
                                                                        Row(
                                                                            modifier = Modifier
                                                                                .fillMaxWidth()
                                                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                                                            verticalAlignment = Alignment.CenterVertically,
                                                                            horizontalArrangement = Arrangement.SpaceBetween
                                                                        ) {
                                                                            Row(
                                                                                verticalAlignment = Alignment.CenterVertically,
                                                                                modifier = Modifier.weight(1f)
                                                                            ) {
                                                                                if (groupInput.isNotBlank()) {
                                                                                    NetworkAvatarBadge(
                                                                                        networkName = groupInput,
                                                                                        iconValue = resolveIconByGroupName(networkIcons, groupInput),
                                                                                        size = 32.dp
                                                                                    )
                                                                                    Spacer(modifier = Modifier.width(12.dp))
                                                                                }
                                                                                Column {
                                                                                    Text(
                                                                                        text = "Клієнт",
                                                                                        style = MaterialTheme.typography.labelSmall,
                                                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                                                    )
                                                                                    Text(
                                                                                        text = groupInput.ifBlank { "Обрати клієнта..." },
                                                                                        style = MaterialTheme.typography.bodyLarge,
                                                                                        fontWeight = if (groupInput.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                                                                                        color = if (groupInput.isNotBlank()) {
                                                                                            MaterialTheme.colorScheme.onSurface
                                                                                        } else {
                                                                                            MaterialTheme.colorScheme.onSurfaceVariant
                                                                                        },
                                                                                        maxLines = 1,
                                                                                        overflow = TextOverflow.Ellipsis
                                                                                    )
                                                                                }
                                                                            }

                                                                            Icon(
                                                                                imageVector = Icons.Default.ExpandMore,
                                                                                contentDescription = "Обрати клієнта",
                                                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                                            )
                                                                        }
                                                                    }

                                                                    Spacer(modifier = Modifier.height(16.dp))

                                                                    Row(
                                                                        modifier = Modifier.fillMaxWidth(),
                                                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                                    ) {
                                                                        OutlinedButton(
                                                                            onClick = {
                                                                                isEditing = false
                                                                                focusManager.clearFocus()
                                                                                rootFocusRequester.requestFocus()
                                                                                keyboardController?.hide()
                                                                            },
                                                                            modifier = Modifier
                                                                                .weight(1f)
                                                                                .height(46.dp),
                                                                            shape = RoundedCornerShape(14.dp)
                                                                        ) {
                                                                            Text("Скасувати")
                                                                        }
                                                                        Button(
                                                                            onClick = {
                                                                                viewModel.updateProductDetails(nameInput, pluInput, dateInput, groupInput)
                                                                                isEditing = false
                                                                                focusManager.clearFocus()
                                                                                rootFocusRequester.requestFocus()
                                                                                keyboardController?.hide()
                                                                            },
                                                                            modifier = Modifier
                                                                                .weight(1f)
                                                                                .height(46.dp),
                                                                            shape = RoundedCornerShape(14.dp)
                                                                        ) {
                                                                            Text("Зберегти зміни", fontWeight = FontWeight.Bold)
                                                                        }
                                                                    }
                                                                }
                                                            }

                                                            if (showClientPickerSheet) {
                                                                var clientSearch by remember { mutableStateOf("") }
                                                                val sortedClients = remember(networks) { networks.toList().sorted() }
                                                                val filteredClients = remember(sortedClients, clientSearch) {
                                                                    if (clientSearch.isBlank()) {
                                                                        sortedClients
                                                                    } else {
                                                                        sortedClients.filter {
                                                                            it.contains(clientSearch, ignoreCase = true)
                                                                        }
                                                                    }
                                                                }
                                                                val trimmedQuery = clientSearch.trim()
                                                                val canCreateNewClient = trimmedQuery.isNotEmpty() &&
                                                                        sortedClients.none { it.equals(trimmedQuery, ignoreCase = true) }

                                                                ModalBottomSheet(
                                                                    onDismissRequest = { showClientPickerSheet = false },
                                                                    containerColor = MaterialTheme.colorScheme.surface,
                                                                    sheetMaxWidth = Dp.Unspecified
                                                                ) {
                                                                    Column(
                                                                        modifier = Modifier
                                                                            .fillMaxWidth()
                                                                            .navigationBarsPadding()
                                                                            .padding(horizontal = 20.dp, vertical = 8.dp)
                                                                    ) {
                                                                        Row(
                                                                            modifier = Modifier
                                                                                .fillMaxWidth()
                                                                                .padding(bottom = 12.dp),
                                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                                            verticalAlignment = Alignment.CenterVertically
                                                                        ) {
                                                                            Text(
                                                                                text = "Оберіть клієнта",
                                                                                style = MaterialTheme.typography.titleLarge,
                                                                                fontWeight = FontWeight.Bold,
                                                                                color = MaterialTheme.colorScheme.onSurface
                                                                            )
                                                                            if (groupInput.isNotBlank()) {
                                                                                TextButton(
                                                                                    onClick = {
                                                                                        groupInput = ""
                                                                                        showClientPickerSheet = false
                                                                                    }
                                                                                ) {
                                                                                    Text(
                                                                                        text = "Очистити",
                                                                                        color = MaterialTheme.colorScheme.error
                                                                                    )
                                                                                }
                                                                            }
                                                                        }

                                                                        OutlinedTextField(
                                                                            value = clientSearch,
                                                                            onValueChange = { clientSearch = it },
                                                                            modifier = Modifier
                                                                                .fillMaxWidth()
                                                                                .padding(bottom = 12.dp),
                                                                            placeholder = { Text("Пошук або назва нового клієнта...") },
                                                                            leadingIcon = {
                                                                                Icon(
                                                                                    imageVector = Icons.Default.Search,
                                                                                    contentDescription = null,
                                                                                    tint = MaterialTheme.colorScheme.primary
                                                                                )
                                                                            },
                                                                            trailingIcon = {
                                                                                if (clientSearch.isNotEmpty()) {
                                                                                    IconButton(onClick = { clientSearch = "" }) {
                                                                                        Icon(Icons.Default.Close, contentDescription = "Очистити")
                                                                                    }
                                                                                }
                                                                            },
                                                                            singleLine = true,
                                                                            shape = RoundedCornerShape(16.dp),
                                                                            colors = OutlinedTextFieldDefaults.colors(
                                                                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                                                                unfocusedContainerColor = MaterialTheme.colorScheme.surface
                                                                            )
                                                                        )

                                                                        if (canCreateNewClient) {
                                                                            Surface(
                                                                                onClick = {
                                                                                    viewModel.addNetwork(trimmedQuery)
                                                                                    groupInput = trimmedQuery
                                                                                    showClientPickerSheet = false
                                                                                },
                                                                                modifier = Modifier
                                                                                    .fillMaxWidth()
                                                                                    .padding(bottom = 8.dp),
                                                                                shape = RoundedCornerShape(14.dp),
                                                                                color = MaterialTheme.colorScheme.secondaryContainer
                                                                            ) {
                                                                                Row(
                                                                                    modifier = Modifier
                                                                                        .fillMaxWidth()
                                                                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                                                                    verticalAlignment = Alignment.CenterVertically
                                                                                ) {
                                                                                    Icon(
                                                                                        imageVector = Icons.Default.Add,
                                                                                        contentDescription = null,
                                                                                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                                                                                    )
                                                                                    Spacer(modifier = Modifier.width(10.dp))
                                                                                    Text(
                                                                                        text = "Додати та обрати «$trimmedQuery»",
                                                                                        style = MaterialTheme.typography.bodyMedium,
                                                                                        fontWeight = FontWeight.Bold,
                                                                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                                                                    )
                                                                                }
                                                                            }
                                                                        }

                                                                        LazyColumn(
                                                                            modifier = Modifier
                                                                                .fillMaxWidth()
                                                                                .heightIn(max = 380.dp),
                                                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                                                        ) {
                                                                            items(filteredClients, key = { it }) { option ->
                                                                                val isCurrent = option.equals(groupInput.trim(), ignoreCase = true)
                                                                                Surface(
                                                                                    onClick = {
                                                                                        groupInput = option
                                                                                        showClientPickerSheet = false
                                                                                    },
                                                                                    modifier = Modifier.fillMaxWidth(),
                                                                                    shape = RoundedCornerShape(14.dp),
                                                                                    color = if (isCurrent) {
                                                                                        MaterialTheme.colorScheme.primaryContainer
                                                                                    } else {
                                                                                        MaterialTheme.colorScheme.surfaceVariant
                                                                                    },
                                                                                    border = if (isCurrent) {
                                                                                        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                                                                    } else {
                                                                                        null
                                                                                    }
                                                                                ) {
                                                                                    Row(
                                                                                        modifier = Modifier
                                                                                            .fillMaxWidth()
                                                                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                                                                        verticalAlignment = Alignment.CenterVertically,
                                                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                                                    ) {
                                                                                        Row(
                                                                                            verticalAlignment = Alignment.CenterVertically,
                                                                                            modifier = Modifier.weight(1f)
                                                                                        ) {
                                                                                            NetworkAvatarBadge(
                                                                                                networkName = option,
                                                                                                iconValue = resolveIconByGroupName(networkIcons, option),
                                                                                                size = 34.dp
                                                                                            )
                                                                                            Spacer(modifier = Modifier.width(12.dp))
                                                                                            Text(
                                                                                                text = option,
                                                                                                style = MaterialTheme.typography.bodyLarge,
                                                                                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                                                                                color = if (isCurrent) {
                                                                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                                                                } else {
                                                                                                    MaterialTheme.colorScheme.onSurface
                                                                                                },
                                                                                                maxLines = 1,
                                                                                                overflow = TextOverflow.Ellipsis
                                                                                            )
                                                                                        }

                                                                                        if (isCurrent) {
                                                                                            Icon(
                                                                                                imageVector = Icons.Default.Check,
                                                                                                contentDescription = null,
                                                                                                tint = MaterialTheme.colorScheme.primary,
                                                                                                modifier = Modifier.size(20.dp)
                                                                                            )
                                                                                        }
                                                                                    }
                                                                                }
                                                                            }
                                                                        }

                                                                        Spacer(modifier = Modifier.height(24.dp))
                                                                    }
                                                                }
                                                            }
                                                        } else {
                                                            ExpandableSystemDataCard(
                                                                product = product,
                                                                networkIcon = resolveIconByGroupName(networkIcons, product.groupPlu),
                                                                showEditButton = productsToShow.size == 1,
                                                                initiallyExpanded = productsToShow.size > 1,
                                                                onEditClick = { isEditing = true }
                                                            )
                                                        }

                                                        Spacer(modifier = Modifier.height(16.dp))

                                                        Box(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Card(
                                                                modifier = Modifier
                                                                    .widthIn(max = 420.dp)
                                                                    .fillMaxWidth(),
                                                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                                                border = BorderStroke(2.dp, Color.Black),
                                                                shape = RoundedCornerShape(8.dp)
                                                            ) {
                                                                Column(
                                                                    modifier = Modifier.padding(16.dp),
                                                                    horizontalAlignment = Alignment.CenterHorizontally
                                                                ) {
                                                                    if (isCardEditMode) {
                                                                        Row(
                                                                            modifier = Modifier.fillMaxWidth(),
                                                                            horizontalArrangement = Arrangement.End
                                                                        ) {
                                                                            IconButton(
                                                                                onClick = { showLayoutSettings = true },
                                                                                modifier = Modifier.size(32.dp)
                                                                            ) {
                                                                                Icon(Icons.Default.Settings, "Налаштувати макет", tint = Color.Gray)
                                                                            }
                                                                        }
                                                                    }

                                                                    val displayName = if (isLabelNameCaps) {
                                                                        product.name.ifEmpty { "БЕЗ НАЗВИ" }.uppercase()
                                                                    } else {
                                                                        product.name.ifEmpty { "Без назви" }
                                                                    }

                                                                    Text(
                                                                        text = displayName,
                                                                        style = MaterialTheme.typography.titleLarge.copy(
                                                                            fontWeight = FontWeight.Black,
                                                                            fontSize = labelNameSize.sp,
                                                                            lineHeight = labelLineHeight.sp
                                                                        ),
                                                                        color = Color.Black,
                                                                        textAlign = TextAlign.Center,
                                                                        modifier = Modifier.fillMaxWidth()
                                                                    )

                                                                    Spacer(modifier = Modifier.height(16.dp))

                                                                    if (product.imageHistory.isNotEmpty()) {
                                                                        val initialPage = product.imageHistory.indexOf(product.imagePath).coerceAtLeast(0)
                                                                        val pagerState = rememberPagerState(
                                                                            initialPage = initialPage,
                                                                            pageCount = { product.imageHistory.size }
                                                                        )

                                                                        LaunchedEffect(product.imagePath, product.imageHistory.size) {
                                                                            val targetPage = product.imageHistory.indexOf(product.imagePath).coerceAtLeast(0)
                                                                            if (pagerState.currentPage != targetPage) {
                                                                                pagerState.animateScrollToPage(targetPage)
                                                                            }
                                                                        }

                                                                        HorizontalPager(
                                                                            state = pagerState,
                                                                            modifier = Modifier.fillMaxWidth().height(380.dp),
                                                                            userScrollEnabled = true
                                                                        ) { page ->
                                                                            val photoUri = product.imageHistory[page]
                                                                            val savedTransform = remember(photoUri) { getImageTransformLocally(context, photoUri) }
                                                                            var scale by remember(photoUri) { mutableFloatStateOf(savedTransform.first) }
                                                                            var offsetX by remember(photoUri) { mutableFloatStateOf(savedTransform.second) }
                                                                            var offsetY by remember(photoUri) { mutableFloatStateOf(savedTransform.third) }
                                                                            var isZoomMode by remember { mutableStateOf(false) }

                                                                            Box(
                                                                                modifier = Modifier
                                                                                    .fillMaxSize()
                                                                                    .background(Color.White)
                                                                                    .clip(RoundedCornerShape(8.dp))
                                                                                    .pointerInput(isZoomMode) {
                                                                                        if (isZoomMode) {
                                                                                            detectTransformGestures { _, pan, zoom, _ ->
                                                                                                scale = (scale * zoom).coerceIn(0.3f, 5f)
                                                                                                val maxX = (size.width * kotlin.math.abs(scale - 1)) / 2
                                                                                                val maxY = (size.height * kotlin.math.abs(scale - 1)) / 2
                                                                                                offsetX = (offsetX + pan.x).coerceIn(-maxX, maxX)
                                                                                                offsetY = (offsetY + pan.y).coerceIn(-maxY, maxY)
                                                                                            }
                                                                                        } else {
                                                                                            detectTapGestures(onLongPress = { isZoomMode = true })
                                                                                        }
                                                                                    },
                                                                                contentAlignment = Alignment.Center
                                                                            ) {
                                                                                AsyncImage(
                                                                                    model = photoUri,
                                                                                    contentDescription = "Фото варіант $page",
                                                                                    modifier = Modifier
                                                                                        .fillMaxSize()
                                                                                        .graphicsLayer(
                                                                                            scaleX = scale,
                                                                                            scaleY = scale,
                                                                                            translationX = offsetX,
                                                                                            translationY = offsetY
                                                                                        ),
                                                                                    contentScale = ContentScale.Fit
                                                                                )

                                                                                if (isZoomMode) {
                                                                                    Box(
                                                                                        modifier = Modifier
                                                                                            .fillMaxSize()
                                                                                            .background(Color.Black.copy(alpha = 0.5f))
                                                                                    )
                                                                                    Text(
                                                                                        "Режим налаштування (Зумуйте двома пальцями)",
                                                                                        color = Color.White,
                                                                                        fontWeight = FontWeight.Bold,
                                                                                        modifier = Modifier
                                                                                            .align(Alignment.TopCenter)
                                                                                            .padding(top = 16.dp)
                                                                                    )
                                                                                    IconButton(
                                                                                        onClick = {
                                                                                            saveImageTransformLocally(context, photoUri, scale, offsetX, offsetY)
                                                                                            isZoomMode = false
                                                                                        },
                                                                                        modifier = Modifier
                                                                                            .align(Alignment.BottomEnd)
                                                                                            .padding(16.dp)
                                                                                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                                                                                            .size(48.dp)
                                                                                    ) {
                                                                                        Icon(Icons.Default.Check, "Зберегти", tint = Color.White)
                                                                                    }
                                                                                    IconButton(
                                                                                        onClick = {
                                                                                            val orig = getImageTransformLocally(context, photoUri)
                                                                                            scale = orig.first
                                                                                            offsetX = orig.second
                                                                                            offsetY = orig.third
                                                                                            isZoomMode = false
                                                                                        },
                                                                                        modifier = Modifier
                                                                                            .align(Alignment.BottomStart)
                                                                                            .padding(16.dp)
                                                                                            .background(Color.Gray, CircleShape)
                                                                                            .size(48.dp)
                                                                                    ) {
                                                                                        Icon(Icons.Default.Close, "Скасувати", tint = Color.White)
                                                                                    }
                                                                                }

                                                                                if (!isZoomMode) {
                                                                                    if (isCardEditMode && productsToShow.size == 1) {
                                                                                        IconButton(
                                                                                            onClick = {
                                                                                                val options = CropImageContractOptions(
                                                                                                    Uri.parse(photoUri),
                                                                                                    CropImageOptions(
                                                                                                        fixAspectRatio = false,
                                                                                                        imageSourceIncludeCamera = false,
                                                                                                        outputCompressFormat = Bitmap.CompressFormat.PNG,
                                                                                                        borderLineColor = android.graphics.Color.BLACK,
                                                                                                        borderCornerColor = android.graphics.Color.BLACK,
                                                                                                        guidelinesColor = android.graphics.Color.BLACK
                                                                                                    )
                                                                                                )
                                                                                                imageCropLauncher.launch(options)
                                                                                            },
                                                                                            modifier = Modifier
                                                                                                .align(Alignment.TopStart)
                                                                                                .padding(8.dp)
                                                                                                .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                                                                                                .size(36.dp)
                                                                                        ) {
                                                                                            Icon(Icons.Default.Edit, contentDescription = "Кадрувати", tint = Color.White, modifier = Modifier.size(20.dp))
                                                                                        }
                                                                                    }
                                                                                    if (photoUri == product.imagePath) {
                                                                                        Surface(
                                                                                            color = Color.Black.copy(alpha = 0.6f),
                                                                                            shape = RoundedCornerShape(4.dp),
                                                                                            modifier = Modifier.padding(8.dp).align(Alignment.TopEnd)
                                                                                        ) {
                                                                                            Text("Основне", color = Color.White, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall)
                                                                                        }
                                                                                    }
                                                                                }
                                                                            }
                                                                        }

                                                                        if (isCardEditMode && productsToShow.size == 1) {
                                                                            Spacer(modifier = Modifier.height(8.dp))
                                                                            Row(
                                                                                modifier = Modifier.wrapContentHeight().fillMaxWidth(),
                                                                                horizontalArrangement = Arrangement.Center
                                                                            ) {
                                                                                repeat(product.imageHistory.size) { iteration ->
                                                                                    val color = if (pagerState.currentPage == iteration) Color.DarkGray else Color.LightGray
                                                                                    Box(modifier = Modifier.padding(2.dp).clip(CircleShape).background(color).size(8.dp))
                                                                                }
                                                                            }

                                                                            Spacer(modifier = Modifier.height(8.dp))
                                                                            val currentPagerPhoto = product.imageHistory[pagerState.currentPage]
                                                                            Row(
                                                                                modifier = Modifier.fillMaxWidth(),
                                                                                horizontalArrangement = Arrangement.SpaceEvenly,
                                                                                verticalAlignment = Alignment.CenterVertically
                                                                            ) {
                                                                                if (currentPagerPhoto != product.imagePath) {
                                                                                    Button(
                                                                                        onClick = { viewModel.setPrimaryImage(currentPagerPhoto) },
                                                                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                                                                                    ) {
                                                                                        Icon(Icons.Default.Check, null, modifier = Modifier.size(18.dp))
                                                                                        Spacer(modifier = Modifier.width(8.dp))
                                                                                        Text("Зберегти як основну")
                                                                                    }
                                                                                }
                                                                                TextButton(onClick = { showBottomSheet = true }) {
                                                                                    Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                                                                                    Spacer(modifier = Modifier.width(8.dp))
                                                                                    Text("Додати варіант")
                                                                                }
                                                                            }
                                                                        }

                                                                    } else {
                                                                        Box(
                                                                            modifier = Modifier
                                                                                .fillMaxWidth()
                                                                                .height(260.dp)
                                                                                .background(Color(0xFFF0F0F0), RoundedCornerShape(8.dp))
                                                                                .clickable {
                                                                                    if (productsToShow.size == 1) showBottomSheet = true
                                                                                },
                                                                            contentAlignment = Alignment.Center
                                                                        ) {
                                                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                                                Text("Немає зображення", color = Color.Gray)
                                                                                if (productsToShow.size == 1) {
                                                                                    Spacer(modifier = Modifier.height(12.dp))
                                                                                    Button(onClick = { showBottomSheet = true }) { Text("Додати фото") }
                                                                                }
                                                                            }
                                                                        }
                                                                    }

                                                                    Spacer(modifier = Modifier.height(8.dp))
                                                                    HorizontalDivider(color = Color.Black, thickness = 1.dp)
                                                                    Spacer(modifier = Modifier.height(16.dp))

                                                                    val displayBarcode = remember(product.barcode, activePrefixes) {
                                                                        val code = product.barcode
                                                                        if (code.length <= 8 && activePrefixes.isNotEmpty()) {
                                                                            val prefix = activePrefixes.first()
                                                                            "$prefix$code" + "000000000"
                                                                        } else {
                                                                            code
                                                                        }
                                                                    }

                                                                    val barcodeBitmap = remember(displayBarcode) { generateBarcodeBitmap(displayBarcode) }

                                                                    if (barcodeBitmap != null) {
                                                                        Image(
                                                                            bitmap = barcodeBitmap,
                                                                            contentDescription = "Штрих-код",
                                                                            modifier = Modifier.fillMaxWidth().height(60.dp),
                                                                            contentScale = ContentScale.Fit
                                                                        )
                                                                    }

                                                                    Spacer(modifier = Modifier.height(4.dp))
                                                                    Text(
                                                                        text = displayBarcode,
                                                                        style = MaterialTheme.typography.titleMedium.copy(
                                                                            fontWeight = FontWeight.Bold,
                                                                            letterSpacing = 2.sp,
                                                                            fontSize = labelBarcodeSize.sp
                                                                        ),
                                                                        color = Color.Black,
                                                                        textAlign = TextAlign.Center,
                                                                        modifier = Modifier.fillMaxWidth()
                                                                    )
                                                                }
                                                            }
                                                        }
                                                        Spacer(modifier = Modifier.height(32.dp))
                                                    }
                                                }
                                            }
                                        }
                                    } else if (lastScannedBarcode != null) {
                                        if (isCreating) {
                                            Card(
                                                modifier = Modifier.fillMaxWidth(),
                                                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                                            ) {
                                                Column(modifier = Modifier.padding(16.dp)) {
                                                    Text(
                                                        text = "Новий товар (Код: $lastScannedBarcode)",
                                                        style = MaterialTheme.typography.titleMedium
                                                    )
                                                    Spacer(modifier = Modifier.height(8.dp))

                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        OutlinedTextField(
                                                            value = newNameInput,
                                                            onValueChange = { viewModel.updateNewNameInput(it) },
                                                            label = { Text("Введіть назву для створення") },
                                                            modifier = Modifier.weight(1f),
                                                            maxLines = 3
                                                        )
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        IconButton(
                                                            onClick = {
                                                                val file = File(context.filesDir, "smart_ocr_${UUID.randomUUID()}.jpg")
                                                                smartOcrFile = file
                                                                val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
                                                                smartOcrCameraLauncher.launch(uri)
                                                            },
                                                            modifier = Modifier
                                                                .size(56.dp)
                                                                .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(8.dp))
                                                        ) {
                                                            if (isMagicScanning) {
                                                                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                                                            } else {
                                                                Icon(Icons.Default.Edit, "Розпізнати текст", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                                                            }
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.height(16.dp))
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        TextButton(onClick = { viewModel.clearCurrentProduct() }) {
                                                            Text("Скасувати")
                                                        }
                                                        Button(
                                                            onClick = {
                                                                viewModel.createNewProduct(lastScannedBarcode!!, newNameInput)
                                                                rootFocusRequester.requestFocus()
                                                                keyboardController?.hide()
                                                            }
                                                        ) {
                                                            Text("Створити і зберегти")
                                                        }
                                                    }
                                                }
                                            }
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxWidth(),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                    Surface(
                                                        modifier = Modifier.size(80.dp),
                                                        shape = CircleShape,
                                                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Icon(
                                                                imageVector = Icons.Default.Search,
                                                                contentDescription = null,
                                                                tint = MaterialTheme.colorScheme.error,
                                                                modifier = Modifier.size(36.dp)
                                                            )
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.height(16.dp))
                                                    Text(
                                                        text = "Товар не знайдено",
                                                        color = MaterialTheme.colorScheme.error,
                                                        style = MaterialTheme.typography.titleLarge,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Spacer(modifier = Modifier.height(8.dp))
                                                    Surface(
                                                        shape = RoundedCornerShape(10.dp),
                                                        color = MaterialTheme.colorScheme.surfaceVariant
                                                    ) {
                                                        Text(
                                                            text = "Код: $lastScannedBarcode",
                                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontFamily = FontFamily.Monospace,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            }

                                            Column(
                                                modifier = Modifier
                                                    .widthIn(max = 640.dp)
                                                    .fillMaxWidth()
                                                    .padding(bottom = 4.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                if (showCreateNewBtn || showScanAnotherBtn) {
                                                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                                        val isTabletWidth = maxWidth >= 520.dp

                                                        val createBtn: @Composable (Modifier) -> Unit = { btnModifier ->
                                                            Button(
                                                                onClick = { viewModel.setIsCreating(true) },
                                                                modifier = btnModifier.height(56.dp),
                                                                shape = RoundedCornerShape(16.dp),
                                                                elevation = ButtonDefaults.buttonElevation(
                                                                    defaultElevation = 3.dp,
                                                                    pressedElevation = 1.dp
                                                                ),
                                                                colors = ButtonDefaults.buttonColors(
                                                                    containerColor = MaterialTheme.colorScheme.primary,
                                                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                                                )
                                                            ) {
                                                                Icon(Icons.Default.Add, null, modifier = Modifier.size(22.dp))
                                                                Spacer(modifier = Modifier.width(8.dp))
                                                                Text("Створити новий товар", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                                            }
                                                        }

                                                        val scanAnotherBtn: @Composable (Modifier) -> Unit = { btnModifier ->
                                                            OutlinedButton(
                                                                onClick = {
                                                                    scanner.startScan().addOnSuccessListener { barcode ->
                                                                        barcode.rawValue?.let { viewModel.processBarcode(it) }
                                                                    }
                                                                },
                                                                modifier = btnModifier.height(56.dp),
                                                                shape = RoundedCornerShape(16.dp),
                                                                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary),
                                                                colors = ButtonDefaults.outlinedButtonColors(
                                                                    containerColor = MaterialTheme.colorScheme.surface,
                                                                    contentColor = MaterialTheme.colorScheme.primary
                                                                )
                                                            ) {
                                                                Icon(Icons.Default.QrCodeScanner, null, modifier = Modifier.size(22.dp))
                                                                Spacer(modifier = Modifier.width(8.dp))
                                                                Text("Сканувати інший", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                                            }
                                                        }

                                                        if (isTabletWidth && showCreateNewBtn && showScanAnotherBtn) {
                                                            Row(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                                                            ) {
                                                                createBtn(Modifier.weight(1f))
                                                                scanAnotherBtn(Modifier.weight(1f))
                                                            }
                                                        } else {
                                                            Column(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                verticalArrangement = Arrangement.spacedBy(12.dp)
                                                            ) {
                                                                if (showCreateNewBtn) createBtn(Modifier.fillMaxWidth())
                                                                if (showScanAnotherBtn) scanAnotherBtn(Modifier.fillMaxWidth())
                                                            }
                                                        }
                                                    }
                                                }

                                                Spacer(modifier = Modifier.height(8.dp))

                                                TextButton(
                                                    onClick = { viewModel.clearCurrentProduct() },
                                                    shape = RoundedCornerShape(12.dp)
                                                ) {
                                                    Icon(Icons.Default.Close, null, modifier = Modifier.size(18.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Очистити і закрити", fontWeight = FontWeight.SemiBold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        smartOcrBitmap?.let { bitmap ->
                            Dialog(
                                onDismissRequest = { smartOcrBitmap = null },
                                properties = DialogProperties(usePlatformDefaultWidth = false)
                            ) {
                                SmartOcrScreen(
                                    bitmap = bitmap,
                                    viewModel = viewModel,
                                    onDismiss = { smartOcrBitmap = null },
                                    onBitmapCropped = { croppedBitmap ->
                                        smartOcrBitmap = null
                                        viewModel.performTextRecognition(context, croppedBitmap) { text ->
                                            var cleanName = text.replace("\n", " ").replace(Regex("\\s+"), " ").trim()
                                            cleanName = cleanName.replace(Regex("^[^А-Яа-яЄєІіЇїҐґA-Za-z]+"), "")
                                            val correctedName = viewModel.getCorrectedOcrText(cleanName)
                                            viewModel.updateNewNameInput(correctedName)
                                        }
                                        viewModel.scanBarcodeFromBitmap(bitmap, null) { barcode ->
                                            if (barcode != null) {
                                                viewModel.setIsCreating(true)
                                                viewModel.processBarcode(barcode)
                                            } else {
                                                Toast.makeText(context, "Штрих-код не знайдено на фотографії", Toast.LENGTH_LONG).show()
                                                viewModel.setIsCreating(true)
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ColumnMapper(label: String, headers: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it }
    ) {
        val displayValue = if (selectedIndex in headers.indices) headers[selectedIndex] else "Не вибрано"
        OutlinedTextField(
            value = displayValue,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(),
            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("Не вибрано (Пропустити)") }, onClick = { onSelect(-1); expanded = false })
            headers.forEachIndexed { index, title ->
                DropdownMenuItem(text = { Text(title) }, onClick = { onSelect(index); expanded = false })
            }
        }
    }
    Spacer(modifier = Modifier.height(12.dp))
}

@Composable
fun ExcelPreviewTable(headers: List<String>, previewData: List<List<String>>) {
    var isFullscreen by rememberSaveable { mutableStateOf(false) }

    @Composable
    fun RenderTable(rows: List<List<String>>) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .horizontalScroll(rememberScrollState())
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(1.dp)
        ) {
            headers.forEachIndexed { colIndex, headerText ->
                Column(
                    modifier = Modifier
                        .widthIn(min = 120.dp, max = 220.dp)
                        .background(MaterialTheme.colorScheme.surface)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = headerText,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f))
                    rows.forEach { row ->
                        Box(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                            val cellText = if (colIndex < row.size) row[colIndex] else ""
                            Text(
                                text = cellText.ifEmpty { "-" },
                                maxLines = 1,
                                color = if (cellText.isEmpty()) Color.Gray else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                    }
                }
                if (colIndex < headers.size - 1) {
                    Spacer(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f))
                    )
                }
            }
        }
    }

    val compactRows = remember(previewData) { previewData.take(5) }

    Column(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Попередній перегляд (перші ${compactRows.size} рядків):",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            IconButton(onClick = { isFullscreen = true }) {
                Icon(Icons.Default.Fullscreen, "На весь екран")
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        RenderTable(rows = compactRows)
    }

    if (isFullscreen) {
        Dialog(
            onDismissRequest = { isFullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Повний перегляд файлу (усього ${previewData.size} рядків)",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        IconButton(onClick = { isFullscreen = false }) {
                            Icon(Icons.Default.FullscreenExit, "Згорнути")
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                    ) {
                        RenderTable(rows = previewData)
                    }
                }
            }
        }
    }
}