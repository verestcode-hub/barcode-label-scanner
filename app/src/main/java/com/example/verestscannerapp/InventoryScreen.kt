package com.example.verestscannerapp

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class SortType(val title: String) {
    NAME("За алфавітом (Назва)"),
    PLU("За PLU-кодом"),
    DATE_ADDED("За датою додавання"),
    DATE_MODIFIED("За датою зміни")
}

enum class InventoryFilter(val label: String) {
    ALL("Усі"),
    WITH_PHOTO("З фото"),
    WITHOUT_PHOTO("Без фото")
}

enum class GroupSortMode(val label: String) {
    BY_COUNT("За кількістю"),
    ALPHABETICAL("За алфавітом")
}

private fun findNetworkIcon(networkIcons: Map<String, String>, groupName: String): String? {
    val trimmedLower = groupName.trim().lowercase()
    networkIcons[trimmedLower]?.let { return it }

    val normalizedTarget = trimmedLower.replace(Regex("[^\\p{L}\\p{N}]+"), "")
    if (normalizedTarget.isEmpty()) return null

    return networkIcons.entries.firstOrNull { (key, _) ->
        key.replace(Regex("[^\\p{L}\\p{N}]+"), "") == normalizedTarget
    }?.value
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun InventoryScreen(
    viewModel: ScannerViewModel,
    onClose: () -> Unit,
    onProductSelected: (String) -> Unit,
    gridState: LazyGridState,
    isGridView: Boolean,
    onGridViewChange: (Boolean) -> Unit,
    savedGridColumns: Int,
    onColumnsChange: (Int) -> Unit,
    rememberGridChoice: Boolean,
    onRememberChange: (Boolean) -> Unit,
    fontSizeScale: Float,
    onFontSizeChange: (Float) -> Unit,
    sortType: SortType,
    onSortTypeChange: (SortType) -> Unit,
    isSortAscending: Boolean,
    onSortOrderChange: (Boolean) -> Unit
) {
    val products by viewModel.allProducts.collectAsState()
    val quickGroupsCount by viewModel.quickGroupsCount.collectAsState()
    val networkIcons by viewModel.networkIcons.collectAsState()
    val haptics = LocalHapticFeedback.current

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(InventoryFilter.ALL) }
    var selectedGroups by remember { mutableStateOf(setOf<String>()) }
    var showGroupSheet by remember { mutableStateOf(false) }
    var groupSortMode by remember { mutableStateOf(GroupSortMode.BY_COUNT) }

    var selectedBarcodes by remember { mutableStateOf(setOf<String>()) }
    val isSelectionMode = selectedBarcodes.isNotEmpty()

    var showGridSettings by remember { mutableStateOf(false) }
    var showSortSheet by remember { mutableStateOf(false) }

    val currentColumns = if (isGridView) savedGridColumns else 1
    var showDeleteDialog by remember { mutableStateOf(false) }
    var deleteConfirmationText by remember { mutableStateOf("") }

    var autoScrollSpeed by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(autoScrollSpeed) {
        if (autoScrollSpeed != 0f) {
            while (true) {
                gridState.scrollBy(autoScrollSpeed)
                delay(16L)
            }
        }
    }

    val availableGroups = remember(products, groupSortMode) {
        val counts = products
            .map { it.groupPlu.trim() }
            .filter { it.isNotEmpty() }
            .groupingBy { it }
            .eachCount()
            .toList()

        when (groupSortMode) {
            GroupSortMode.BY_COUNT -> counts.sortedWith(
                compareByDescending<Pair<String, Int>> { it.second }
                    .thenBy { it.first.lowercase() }
            )
            GroupSortMode.ALPHABETICAL -> counts.sortedBy { it.first.lowercase() }
        }
    }

    val quickGroupChips = remember(availableGroups, selectedGroups, quickGroupsCount) {
        val topPopular = availableGroups
            .sortedByDescending { it.second }
            .take(quickGroupsCount)

        val chosen = availableGroups.filter { (name, _) ->
            selectedGroups.any { it.equals(name, ignoreCase = true) }
        }

        val rest = topPopular.filter { (name, _) ->
            chosen.none { it.first.equals(name, ignoreCase = true) }
        }

        (chosen + rest).take(maxOf(quickGroupsCount, chosen.size))
    }

    val toggleGroupSelection: (String) -> Unit = { groupName ->
        val existing = selectedGroups.firstOrNull { it.equals(groupName, ignoreCase = true) }
        selectedGroups = if (existing != null) {
            selectedGroups - existing
        } else {
            selectedGroups + groupName
        }
    }

    val sortedAndFilteredProducts = remember(
        products,
        searchQuery,
        selectedFilter,
        selectedGroups,
        sortType,
        isSortAscending
    ) {
        val byPhotoFilter = when (selectedFilter) {
            InventoryFilter.ALL -> products
            InventoryFilter.WITH_PHOTO -> products.filter { it.imagePath.isNotBlank() }
            InventoryFilter.WITHOUT_PHOTO -> products.filter { it.imagePath.isBlank() }
        }

        val byGroups = if (selectedGroups.isEmpty()) {
            byPhotoFilter
        } else {
            byPhotoFilter.filter { product ->
                val g = product.groupPlu.trim()
                selectedGroups.any { it.equals(g, ignoreCase = true) }
            }
        }

        val filtered = if (searchQuery.isBlank()) {
            byGroups
        } else {
            byGroups.filter {
                it.name.contains(searchQuery, ignoreCase = true) ||
                        it.barcode.contains(searchQuery, ignoreCase = true) ||
                        it.plu.contains(searchQuery, ignoreCase = true) ||
                        it.groupPlu.contains(searchQuery, ignoreCase = true)
            }
        }

        val sorted = when (sortType) {
            SortType.NAME -> filtered.sortedBy {
                it.name.trim().replace("\"", "").replace("«", "").replace("»", "").lowercase()
            }
            SortType.PLU -> filtered.sortedBy { it.plu.toIntOrNull() ?: Int.MAX_VALUE }
            SortType.DATE_ADDED -> filtered.sortedBy { it.createdAt }
            SortType.DATE_MODIFIED -> filtered.sortedBy { it.updatedAt }
        }
        if (isSortAscending) sorted else sorted.reversed()
    }

    val currentProductsState by rememberUpdatedState(sortedAndFilteredProducts)
    val currentSelectedBarcodesState by rememberUpdatedState(selectedBarcodes)

    BackHandler {
        if (isSelectionMode) {
            selectedBarcodes = emptySet()
        } else {
            onClose()
        }
    }

    if (showGroupSheet) {
        var groupSearchQuery by remember { mutableStateOf("") }
        val filteredGroups = remember(availableGroups, groupSearchQuery) {
            if (groupSearchQuery.isBlank()) {
                availableGroups
            } else {
                availableGroups.filter { (name, _) ->
                    name.contains(groupSearchQuery, ignoreCase = true)
                }
            }
        }

        ModalBottomSheet(
            onDismissRequest = { showGroupSheet = false },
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
                        text = if (selectedGroups.isEmpty()) {
                            "Фільтр за групами"
                        } else {
                            "Обрано груп: ${selectedGroups.size}"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (selectedGroups.isNotEmpty()) {
                            TextButton(onClick = { selectedGroups = emptySet() }) {
                                Text("Скинути")
                            }
                        }
                        TextButton(onClick = { showGroupSheet = false }) {
                            Text("Готово", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                ) {
                    GroupSortMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = groupSortMode == mode,
                            onClick = { groupSortMode = mode },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = GroupSortMode.entries.size
                            ),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                inactiveContainerColor = MaterialTheme.colorScheme.surface,
                                inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                if (availableGroups.size > 6) {
                    OutlinedTextField(
                        value = groupSearchQuery,
                        onValueChange = { groupSearchQuery = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        placeholder = { Text("Пошук групи...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        trailingIcon = {
                            if (groupSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { groupSearchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Очистити")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                        )
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    item {
                        GroupOptionRow(
                            title = "Усі групи",
                            count = products.size,
                            selected = selectedGroups.isEmpty(),
                            iconValue = null,
                            showAvatar = false,
                            onClick = { selectedGroups = emptySet() }
                        )
                    }

                    items(filteredGroups, key = { it.first }) { (groupName, count) ->
                        val isChecked = selectedGroups.any { it.equals(groupName, ignoreCase = true) }
                        GroupOptionRow(
                            title = groupName,
                            count = count,
                            selected = isChecked,
                            iconValue = findNetworkIcon(networkIcons, groupName),
                            showAvatar = true,
                            onClick = { toggleGroupSelection(groupName) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showSortSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSortSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
            sheetMaxWidth = Dp.Unspecified
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Сортування",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                SortType.entries.forEach { option ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSortTypeChange(option) }
                            .padding(vertical = 12.dp, horizontal = 8.dp)
                    ) {
                        RadioButton(
                            selected = sortType == option,
                            onClick = { onSortTypeChange(option) },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = MaterialTheme.colorScheme.primary,
                                unselectedColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                            )
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = option.title,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSortOrderChange(!isSortAscending) }
                        .padding(vertical = 12.dp, horizontal = 8.dp)
                ) {
                    Icon(
                        imageVector = if (isSortAscending) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isSortAscending) "За зростанням" else "За спаданням",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isSortAscending) "(А-Я, 0-9, спочатку старі)" else "(Я-А, 9-0, спочатку нові)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isSortAscending,
                        onCheckedChange = { onSortOrderChange(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showGridSettings && !isSelectionMode) {
        ModalBottomSheet(
            onDismissRequest = { showGridSettings = false },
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
                        .padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Налаштування відображення",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(onClick = { showGridSettings = false }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Закрити",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Кількість стовпців",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = "$savedGridColumns",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Slider(
                    value = savedGridColumns.toFloat(),
                    onValueChange = {
                        onColumnsChange(it.toInt())
                        onGridViewChange(true)
                    },
                    valueRange = 2f..6f,
                    steps = 3,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                        activeTickColor = MaterialTheme.colorScheme.onPrimary,
                        inactiveTickColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                    )
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Розмір шрифту",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if ((fontSizeScale * 100).toInt() != 100) {
                            TextButton(
                                onClick = { onFontSizeChange(1f) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier.height(28.dp)
                            ) {
                                Text(
                                    text = "Скинути",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = "${(fontSizeScale * 100).toInt()}%",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Slider(
                    value = fontSizeScale,
                    onValueChange = { onFontSizeChange(it) },
                    valueRange = 0.8f..1.5f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                    )
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp)
                    ) {
                        Text(
                            text = "Швидкі фільтри груп",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (quickGroupsCount == 0) {
                                "Показувати лише кнопку «Групи»"
                            } else {
                                "Популярних груп поруч із кнопкою"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = if (quickGroupsCount == 0) "Вимк." else "$quickGroupsCount",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Slider(
                    value = quickGroupsCount.toFloat(),
                    onValueChange = { viewModel.setQuickGroupsCount(it.toInt()) },
                    valueRange = 0f..8f,
                    steps = 7,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                        activeTickColor = MaterialTheme.colorScheme.onPrimary,
                        inactiveTickColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                    )
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onRememberChange(!rememberGridChoice) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp)
                    ) {
                        Text(
                            text = "Запам'ятати вибір",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Зберігати кількість стовпців при перемиканні",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = rememberGridChoice,
                        onCheckedChange = onRememberChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    if (isSelectionMode) {
                        Text(
                            text = "Вибрано: ${selectedBarcodes.size}",
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Text("Інвентар (${sortedAndFilteredProducts.size})")
                    }
                },
                navigationIcon = {
                    if (isSelectionMode) {
                        IconButton(onClick = { selectedBarcodes = emptySet() }) {
                            Icon(Icons.Default.Close, contentDescription = "Скасувати виділення")
                        }
                    } else {
                        IconButton(onClick = { onClose() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                        }
                    }
                },
                actions = {
                    if (isSelectionMode) {
                        val allVisibleSelected = sortedAndFilteredProducts.isNotEmpty() &&
                                sortedAndFilteredProducts.all { it.barcode in selectedBarcodes }

                        IconButton(
                            onClick = {
                                selectedBarcodes = if (allVisibleSelected) {
                                    emptySet()
                                } else {
                                    sortedAndFilteredProducts.map { it.barcode }.toSet()
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.SelectAll,
                                contentDescription = "Вибрати все"
                            )
                        }

                        Button(
                            onClick = { showDeleteDialog = true },
                            modifier = Modifier.padding(end = 8.dp),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Видалити",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        IconButton(onClick = { showSortSheet = true }) {
                            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Сортувати")
                        }
                        IconButton(onClick = {
                            if (!isGridView && !rememberGridChoice) {
                                onColumnsChange(2)
                            }
                            onGridViewChange(!isGridView)
                        }) {
                            Icon(
                                imageVector = if (isGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                                contentDescription = "Змінити вигляд"
                            )
                        }
                        IconButton(onClick = { showGridSettings = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Налаштування відображення")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = if (isSelectionMode) {
                        MaterialTheme.colorScheme.surfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    titleContentColor = if (isSelectionMode) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onPrimary
                    },
                    navigationIconContentColor = if (isSelectionMode) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onPrimary
                    },
                    actionIconContentColor = if (isSelectionMode) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onPrimary
                    }
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            if (!isSelectionMode) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text(
                                text = "Пошук за назвою, кодом, PLU...",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Пошук",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Очистити пошук"
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                        )
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Рядок 1: Фільтри по фото + лічильник праворуч
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            InventoryFilter.entries.forEach { filter ->
                                FilterChip(
                                    selected = selectedFilter == filter,
                                    onClick = { selectedFilter = filter },
                                    label = { Text(filter.label) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        labelColor = MaterialTheme.colorScheme.onSurface,
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                )
                            }
                        }

                        if (searchQuery.isNotBlank() ||
                            selectedFilter != InventoryFilter.ALL ||
                            selectedGroups.isNotEmpty()
                        ) {
                            Text(
                                text = "${sortedAndFilteredProducts.size} / ${products.size}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Рядок 2: Кнопка списку всіх груп + швидкі фільтри з іконками клієнтів
                    if (availableGroups.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = selectedGroups.isNotEmpty(),
                                onClick = { showGroupSheet = true },
                                label = {
                                    Text(
                                        text = if (selectedGroups.isEmpty()) {
                                            "Групи (${availableGroups.size})"
                                        } else {
                                            "Групи: ${selectedGroups.size}"
                                        },
                                        maxLines = 1
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.FolderOpen,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                trailingIcon = {
                                    if (selectedGroups.isNotEmpty()) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Скинути групи",
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clickable { selectedGroups = emptySet() }
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.ArrowDropDown,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    labelColor = MaterialTheme.colorScheme.onSurface,
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )

                            quickGroupChips.forEach { (groupName, count) ->
                                val isGroupSelected = selectedGroups.any {
                                    it.equals(groupName, ignoreCase = true)
                                }
                                FilterChip(
                                    selected = isGroupSelected,
                                    onClick = { toggleGroupSelection(groupName) },
                                    leadingIcon = {
                                        NetworkAvatarBadge(
                                            networkName = groupName,
                                            iconValue = findNetworkIcon(networkIcons, groupName),
                                            size = 20.dp
                                        )
                                    },
                                    label = { Text("$groupName ($count)") },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        labelColor = MaterialTheme.colorScheme.onSurface,
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                )
                            }
                        }
                    }
                }
            }

            if (products.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "База даних порожня",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (sortedAndFilteredProducts.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "За вашим запитом нічого не знайдено",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    fun findItemIndexAt(position: Offset): Int? {
                        val hitItem = gridState.layoutInfo.visibleItemsInfo.firstOrNull { info ->
                            position.x >= info.offset.x &&
                                    position.x <= info.offset.x + info.size.width &&
                                    position.y >= info.offset.y &&
                                    position.y <= info.offset.y + info.size.height
                        }
                        if (hitItem != null) return hitItem.index

                        return gridState.layoutInfo.visibleItemsInfo.minByOrNull { info ->
                            val cx = info.offset.x + info.size.width / 2f
                            val cy = info.offset.y + info.size.height / 2f
                            (position.x - cx) * (position.x - cx) + (position.y - cy) * (position.y - cy)
                        }?.index
                    }

                    var ignoreNextCardClick by remember { mutableStateOf(false) }

                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(currentColumns),
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                var initialSelectionSnapshot = emptySet<String>()
                                var startIndex: Int? = null
                                var isSelectingAction = true
                                var lastHoveredIndex: Int? = null

                                detectDragGesturesAfterLongPress(
                                    onDragStart = { offset ->
                                        val idx = findItemIndexAt(offset)
                                        val list = currentProductsState
                                        if (idx != null && idx in list.indices) {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            ignoreNextCardClick = true
                                            startIndex = idx
                                            lastHoveredIndex = idx
                                            initialSelectionSnapshot = currentSelectedBarcodesState
                                            val targetBarcode = list[idx].barcode
                                            isSelectingAction = targetBarcode !in initialSelectionSnapshot
                                            selectedBarcodes = if (isSelectingAction) {
                                                initialSelectionSnapshot + targetBarcode
                                            } else {
                                                initialSelectionSnapshot - targetBarcode
                                            }
                                        }
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        ignoreNextCardClick = false
                                        val start = startIndex ?: return@detectDragGesturesAfterLongPress
                                        val list = currentProductsState

                                        val edgeThreshold = 90.dp.toPx()
                                        autoScrollSpeed = when {
                                            change.position.y < edgeThreshold -> -18f
                                            change.position.y > size.height - edgeThreshold -> 18f
                                            else -> 0f
                                        }

                                        val currentIdx = findItemIndexAt(change.position)
                                            ?: return@detectDragGesturesAfterLongPress

                                        if (currentIdx != lastHoveredIndex && currentIdx in list.indices) {
                                            lastHoveredIndex = currentIdx
                                            val range = if (start <= currentIdx) start..currentIdx else currentIdx..start
                                            val rangeBarcodes = range.map { list[it].barcode }.toSet()
                                            selectedBarcodes = if (isSelectingAction) {
                                                initialSelectionSnapshot + rangeBarcodes
                                            } else {
                                                initialSelectionSnapshot - rangeBarcodes
                                            }
                                        }
                                    },
                                    onDragEnd = {
                                        startIndex = null
                                        lastHoveredIndex = null
                                        autoScrollSpeed = 0f
                                    },
                                    onDragCancel = {
                                        startIndex = null
                                        lastHoveredIndex = null
                                        autoScrollSpeed = 0f
                                    }
                                )
                            },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            items = sortedAndFilteredProducts,
                            key = { product -> product.barcode }
                        ) { product ->
                            val isSelected = product.barcode in selectedBarcodes
                            val hasPhoto = product.imagePath.isNotEmpty()

                            val cardTitleColor = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                            val cardSubtitleColor = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }

                            val imageHeight = when (currentColumns) {
                                1 -> 60.dp
                                2 -> 110.dp
                                3 -> 90.dp
                                4 -> 75.dp
                                else -> 60.dp
                            }

                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (ignoreNextCardClick) {
                                            ignoreNextCardClick = false
                                            return@clickable
                                        }
                                        if (isSelectionMode) {
                                            selectedBarcodes = if (isSelected) {
                                                selectedBarcodes - product.barcode
                                            } else {
                                                selectedBarcodes + product.barcode
                                            }
                                        } else {
                                            onProductSelected(product.barcode)
                                        }
                                    },
                                shape = RoundedCornerShape(18.dp),
                                border = if (isSelected) {
                                    BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                                } else {
                                    null
                                },
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    contentColor = cardTitleColor
                                )
                            ) {
                                if (currentColumns > 1) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(imageHeight)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(MaterialTheme.colorScheme.surface)
                                        ) {
                                            if (hasPhoto) {
                                                AsyncImage(
                                                    model = product.imagePath,
                                                    contentDescription = "Фото",
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentScale = ContentScale.Crop
                                                )
                                            } else {
                                                Image(
                                                    painter = painterResource(id = R.drawable.verest_placeholder_img),
                                                    contentDescription = "Немає фото",
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentScale = ContentScale.Crop,
                                                    alpha = 0.4f
                                                )
                                            }

                                            if (isSelectionMode) {
                                                SelectionCircleBadge(
                                                    selected = isSelected,
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(6.dp)
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(8.dp))

                                        Text(
                                            text = product.name.ifEmpty { "Без назви" },
                                            fontWeight = FontWeight.Bold,
                                            color = cardTitleColor,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontSize = (MaterialTheme.typography.bodyMedium.fontSize.value * fontSizeScale).sp
                                            ),
                                            maxLines = if (currentColumns >= 4) 1 else 2,
                                            overflow = TextOverflow.Ellipsis
                                        )

                                        if (currentColumns <= 3) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = product.barcode,
                                                fontFamily = FontFamily.Monospace,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontSize = (MaterialTheme.typography.bodySmall.fontSize.value * fontSizeScale).sp
                                                ),
                                                color = cardSubtitleColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )

                                            if (product.plu.isNotEmpty()) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                PluBadge(
                                                    plu = product.plu,
                                                    fontSizeScale = fontSizeScale
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(60.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(MaterialTheme.colorScheme.surface)
                                        ) {
                                            if (hasPhoto) {
                                                AsyncImage(
                                                    model = product.imagePath,
                                                    contentDescription = "Фото",
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentScale = ContentScale.Crop
                                                )
                                            } else {
                                                Image(
                                                    painter = painterResource(id = R.drawable.verest_placeholder_img),
                                                    contentDescription = "Немає фото",
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentScale = ContentScale.Crop,
                                                    alpha = 0.4f
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(16.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = product.name.ifEmpty { "Без назви" },
                                                fontWeight = FontWeight.Bold,
                                                color = cardTitleColor,
                                                style = MaterialTheme.typography.bodyLarge.copy(
                                                    fontSize = (MaterialTheme.typography.bodyLarge.fontSize.value * fontSizeScale).sp
                                                ),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )

                                            Spacer(modifier = Modifier.height(4.dp))

                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = product.barcode,
                                                    fontFamily = FontFamily.Monospace,
                                                    color = cardSubtitleColor,
                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                        fontSize = (MaterialTheme.typography.bodyMedium.fontSize.value * fontSizeScale).sp
                                                    ),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )

                                                if (product.plu.isNotEmpty()) {
                                                    PluBadge(
                                                        plu = product.plu,
                                                        fontSizeScale = fontSizeScale
                                                    )
                                                }
                                            }
                                        }

                                        if (isSelectionMode) {
                                            Spacer(modifier = Modifier.width(10.dp))
                                            SelectionCircleBadge(selected = isSelected)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    FastScroller(
                        gridState = gridState,
                        totalItems = sortedAndFilteredProducts.size,
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                }
            }
        }

        if (showDeleteDialog) {
            val productsToDelete = remember(products, selectedBarcodes) {
                products.filter { it.barcode in selectedBarcodes }
            }

            Dialog(
                onDismissRequest = {
                    showDeleteDialog = false
                    deleteConfirmationText = ""
                }
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.errorContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteForever,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(32.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = "Видалити ${productsToDelete.size} позицій?",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Обрані товари та прикріплені фото буде видалено без можливості відновлення.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        if (productsToDelete.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    productsToDelete.take(3).forEach { item ->
                                        Text(
                                            text = "• ${item.name.ifEmpty { item.barcode }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (productsToDelete.size > 3) {
                                        Text(
                                            text = "та ще ${productsToDelete.size - 3}...",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = "Введіть DELETE для підтвердження:",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = deleteConfirmationText,
                            onValueChange = { deleteConfirmationText = it.uppercase() },
                            placeholder = { Text("DELETE") },
                            singleLine = true,
                            isError = deleteConfirmationText.isNotEmpty() && deleteConfirmationText != "DELETE",
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.error,
                                cursorColor = MaterialTheme.colorScheme.error
                            )
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    showDeleteDialog = false
                                    deleteConfirmationText = ""
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Скасувати")
                            }

                            Button(
                                onClick = {
                                    productsToDelete.forEach { viewModel.deleteProduct(it) }
                                    showDeleteDialog = false
                                    deleteConfirmationText = ""
                                    selectedBarcodes = emptySet()
                                },
                                enabled = deleteConfirmationText == "DELETE",
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Видалити", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectionCircleBadge(
    selected: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.size(24.dp),
        shape = CircleShape,
        color = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
        },
        border = BorderStroke(
            width = 2.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.outline
            }
        )
    ) {
        if (selected) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun GroupOptionRow(
    title: String,
    count: Int,
    selected: Boolean,
    iconValue: String? = null,
    showAvatar: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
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
                if (showAvatar) {
                    NetworkAvatarBadge(
                        networkName = title,
                        iconValue = iconValue,
                        size = 30.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                } else if (selected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (showAvatar && selected) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Text(
                    text = "$count",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun PluBadge(
    plu: String,
    fontSizeScale: Float
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Text(
            text = "PLU $plu",
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = (MaterialTheme.typography.labelSmall.fontSize.value * fontSizeScale).sp
            ),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun FastScroller(
    gridState: LazyGridState,
    totalItems: Int,
    modifier: Modifier = Modifier
) {
    if (totalItems <= 10) return

    val scope = rememberCoroutineScope()
    val firstVisible by remember { derivedStateOf { gridState.firstVisibleItemIndex } }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight()
            .width(32.dp)
            .padding(end = 4.dp, top = 8.dp, bottom = 8.dp)
    ) {
        val thumbHeight = 48.dp
        val maxOffset = maxHeight - thumbHeight
        val proportion = (firstVisible.toFloat() / totalItems).coerceIn(0f, 1f)
        val thumbY = (proportion * maxOffset.value).dp

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(totalItems) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        val y = change.position.y
                        val dragProportion = (y / size.height.toFloat()).coerceIn(0f, 1f)
                        val target = (dragProportion * totalItems).toInt().coerceIn(0, totalItems - 1)
                        scope.launch { gridState.scrollToItem(target) }
                    }
                }
                .pointerInput(totalItems) {
                    detectTapGestures { offset ->
                        val dragProportion = (offset.y / size.height.toFloat()).coerceIn(0f, 1f)
                        val target = (dragProportion * totalItems).toInt().coerceIn(0, totalItems - 1)
                        scope.launch { gridState.scrollToItem(target) }
                    }
                }
        ) {
            Box(
                modifier = Modifier
                    .offset(y = thumbY)
                    .height(thumbHeight)
                    .width(6.dp)
                    .align(Alignment.TopEnd)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
            )
        }
    }
}