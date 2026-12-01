package com.example.verestscannerapp

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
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

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(InventoryFilter.ALL) }
    var selectedProducts by remember { mutableStateOf(setOf<Product>()) }
    val isSelectionMode = selectedProducts.isNotEmpty()

    var showGridSettings by remember { mutableStateOf(false) }
    var showSortSheet by remember { mutableStateOf(false) }

    val currentColumns = if (isGridView) savedGridColumns else 1
    var showDeleteDialog by remember { mutableStateOf(false) }
    var deleteConfirmationText by remember { mutableStateOf("") }

    val sortedAndFilteredProducts = remember(
        products,
        searchQuery,
        selectedFilter,
        sortType,
        isSortAscending
    ) {
        val byFilter = when (selectedFilter) {
            InventoryFilter.ALL -> products
            InventoryFilter.WITH_PHOTO -> products.filter { it.imagePath.isNotBlank() }
            InventoryFilter.WITHOUT_PHOTO -> products.filter { it.imagePath.isBlank() }
        }

        val filtered = if (searchQuery.isBlank()) {
            byFilter
        } else {
            byFilter.filter {
                it.name.contains(searchQuery, ignoreCase = true) ||
                        it.barcode.contains(searchQuery, ignoreCase = true) ||
                        it.plu.contains(searchQuery, ignoreCase = true)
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

    BackHandler {
        if (isSelectionMode) {
            selectedProducts = emptySet()
        } else {
            onClose()
        }
    }

    if (showSortSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSortSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
            sheetMaxWidth = androidx.compose.ui.unit.Dp.Unspecified,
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
            sheetMaxWidth = androidx.compose.ui.unit.Dp.Unspecified,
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
                        text = "Налаштування сітки",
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

                // Кількість стовпців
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

                Spacer(modifier = Modifier.height(16.dp))

                // Розмір шрифту + кнопка швидкого скидання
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

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                )

                // Запам'ятати вибір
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
                        Text("Вибрано: ${selectedProducts.size}")
                    } else {
                        Text("Інвентар (${sortedAndFilteredProducts.size})")
                    }
                },
                navigationIcon = {
                    if (isSelectionMode) {
                        IconButton(onClick = { selectedProducts = emptySet() }) {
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
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Видалити вибрані",
                                tint = MaterialTheme.colorScheme.error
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
                            Icon(Icons.Default.MoreVert, contentDescription = "Налаштування сітки")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary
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

                        if (searchQuery.isNotBlank() || selectedFilter != InventoryFilter.ALL) {
                            Text(
                                text = "${sortedAndFilteredProducts.size} / ${products.size}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(currentColumns),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            items = sortedAndFilteredProducts,
                            key = { product -> product.barcode }
                        ) { product ->
                            val isSelected = selectedProducts.contains(product)
                            val hasPhoto = product.imagePath.isNotEmpty()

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
                                    .combinedClickable(
                                        onClick = {
                                            if (isSelectionMode) {
                                                selectedProducts = if (isSelected) {
                                                    selectedProducts - product
                                                } else {
                                                    selectedProducts + product
                                                }
                                            } else {
                                                onProductSelected(product.barcode)
                                            }
                                        },
                                        onLongClick = {
                                            if (!isSelectionMode) {
                                                selectedProducts = selectedProducts + product
                                            }
                                        }
                                    ),
                                shape = RoundedCornerShape(18.dp),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    }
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
                                                Checkbox(
                                                    checked = isSelected,
                                                    onCheckedChange = null,
                                                    modifier = Modifier.align(Alignment.TopEnd)
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(8.dp))

                                        Text(
                                            text = product.name.ifEmpty { "Без назви" },
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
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
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                                color = MaterialTheme.colorScheme.onSurface,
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
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Checkbox(
                                                checked = isSelected,
                                                onCheckedChange = null
                                            )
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
            AlertDialog(
                onDismissRequest = {
                    showDeleteDialog = false
                    deleteConfirmationText = ""
                    if (!isSelectionMode) selectedProducts = emptySet()
                },
                title = { Text("Підтвердження видалення") },
                text = {
                    Column {
                        Text("Ви збираєтесь видалити ${selectedProducts.size} товар(ів). Цю дію неможливо буде скасувати.")
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("Для підтвердження введіть слово DELETE:", fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = deleteConfirmationText,
                            onValueChange = { deleteConfirmationText = it },
                            singleLine = true,
                            isError = deleteConfirmationText.isNotEmpty() && deleteConfirmationText != "DELETE",
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            selectedProducts.forEach { viewModel.deleteProduct(it) }
                            showDeleteDialog = false
                            deleteConfirmationText = ""
                            selectedProducts = emptySet()
                        },
                        enabled = deleteConfirmationText == "DELETE",
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Видалити", color = MaterialTheme.colorScheme.onError)
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        showDeleteDialog = false
                        deleteConfirmationText = ""
                        if (!isSelectionMode && selectedProducts.size == 1) {
                            selectedProducts = emptySet()
                        }
                    }) {
                        Text("Скасувати")
                    }
                }
            )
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