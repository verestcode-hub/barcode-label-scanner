@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.verestscannerapp

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import java.text.BreakIterator

enum class SettingsItemPosition { SINGLE, TOP, MIDDLE, BOTTOM }

private fun settingsCardShape(position: SettingsItemPosition): RoundedCornerShape {
    return when (position) {
        SettingsItemPosition.SINGLE -> RoundedCornerShape(24.dp)
        SettingsItemPosition.TOP -> RoundedCornerShape(
            topStart = 24.dp, topEnd = 24.dp, bottomStart = 4.dp, bottomEnd = 4.dp
        )
        SettingsItemPosition.MIDDLE -> RoundedCornerShape(4.dp)
        SettingsItemPosition.BOTTOM -> RoundedCornerShape(
            topStart = 4.dp, topEnd = 4.dp, bottomStart = 24.dp, bottomEnd = 24.dp
        )
    }
}

private fun listPosition(index: Int, total: Int): SettingsItemPosition {
    return when {
        total <= 1 -> SettingsItemPosition.SINGLE
        index == 0 -> SettingsItemPosition.TOP
        index == total - 1 -> SettingsItemPosition.BOTTOM
        else -> SettingsItemPosition.MIDDLE
    }
}

@Composable
fun NetworkAvatarBadge(
    networkName: String,
    iconValue: String?,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    val fallbackSymbol = remember(networkName) {
        val trimmed = networkName.trim()
        if (trimmed.isEmpty()) {
            "?"
        } else {
            val iterator = BreakIterator.getCharacterInstance()
            iterator.setText(trimmed)
            val end = iterator.next()
            if (end != BreakIterator.DONE) {
                trimmed.substring(0, end).uppercase()
            } else {
                trimmed.take(1).uppercase()
            }
        }
    }

    val value = iconValue?.trim().orEmpty()
    val isImage = value.startsWith("file://") || value.startsWith("content://")

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.Center
    ) {
        if (isImage) {
            AsyncImage(
                model = value,
                contentDescription = networkName,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            val display = value.ifEmpty { fallbackSymbol }
            val textStyle = when {
                size >= 56.dp -> MaterialTheme.typography.headlineSmall
                display.length > 2 -> MaterialTheme.typography.labelSmall
                else -> MaterialTheme.typography.labelLarge
            }
            Text(
                text = display,
                style = textStyle,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun SettingsScreen(viewModel: ScannerViewModel, onClose: () -> Unit) {
    var currentSubScreen by remember { mutableStateOf<String?>(null) }

    AnimatedContent(
        targetState = currentSubScreen,
        transitionSpec = {
            if (targetState != null && initialState == null) {
                slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) togetherWith
                        slideOutHorizontally(targetOffsetX = { -it }, animationSpec = tween(300))
            } else {
                slideInHorizontally(initialOffsetX = { -it }, animationSpec = tween(300)) togetherWith
                        slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300))
            }
        },
        label = "SettingsTransition"
    ) { targetScreen ->
        when (targetScreen) {
            "Interface" -> InterfaceSettings(viewModel) { currentSubScreen = null }
            "Networks" -> NetworksSettings(viewModel) { currentSubScreen = null }
            "Prefixes" -> PrefixesSettings(viewModel) { currentSubScreen = null }
            "AutoBackup" -> AutoBackupSettings(viewModel) { currentSubScreen = null }
            "About" -> AboutDeveloperScreen { currentSubScreen = null }

            else -> {
                SettingsBaseScaffold("Налаштування", onClose) {
                    Spacer(modifier = Modifier.height(8.dp))

                    SettingsItemCard(
                        title = "Інтерфейс",
                        desc = "Кнопки головного екрана та карток",
                        icon = Icons.Default.DisplaySettings,
                        iconBgColor = MaterialTheme.colorScheme.primary,
                        iconTintColor = MaterialTheme.colorScheme.onPrimary,
                        position = SettingsItemPosition.SINGLE
                    ) { currentSubScreen = "Interface" }

                    Spacer(modifier = Modifier.height(14.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        SettingsItemCard(
                            title = "Клієнти",
                            desc = "Список доступних клієнтів",
                            icon = Icons.Default.Lan,
                            iconBgColor = MaterialTheme.colorScheme.secondary,
                            iconTintColor = MaterialTheme.colorScheme.onSecondary,
                            position = SettingsItemPosition.TOP
                        ) { currentSubScreen = "Networks" }

                        SettingsItemCard(
                            title = "Префікси штрих-кодів",
                            desc = "Внутрішні коди клієнтів",
                            icon = Icons.Default.Dialpad,
                            iconBgColor = MaterialTheme.colorScheme.secondary,
                            iconTintColor = MaterialTheme.colorScheme.onSecondary,
                            position = SettingsItemPosition.MIDDLE
                        ) { currentSubScreen = "Prefixes" }

                        SettingsItemCard(
                            title = "Автобекап",
                            desc = "Налаштування резервного копіювання",
                            icon = Icons.Default.CloudSync,
                            iconBgColor = MaterialTheme.colorScheme.secondary,
                            iconTintColor = MaterialTheme.colorScheme.onSecondary,
                            position = SettingsItemPosition.BOTTOM
                        ) { currentSubScreen = "AutoBackup" }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    SettingsItemCard(
                        title = "Про додаток та Підтримка",
                        desc = "Версія, зв'язок з розробником",
                        icon = Icons.Default.Info,
                        iconBgColor = MaterialTheme.colorScheme.primary,
                        iconTintColor = MaterialTheme.colorScheme.onPrimary,
                        position = SettingsItemPosition.SINGLE
                    ) { currentSubScreen = "About" }

                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
fun AboutDeveloperScreen(onBack: () -> Unit) {
    val context = LocalContext.current

    var clickCount by remember { mutableIntStateOf(0) }
    var showMiniGame by remember { mutableStateOf(false) }

    BackHandler {
        onBack()
    }

    SettingsBaseScaffold("Про додаток", onBack) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .padding(top = 16.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                modifier = Modifier.size(96.dp),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.QrCodeScanner,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Verest Scanner",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(modifier = Modifier.height(8.dp))

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = "Версія 1.0.0",
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Surface(
                    onClick = {
                        clickCount++
                        if (clickCount >= 7) {
                            showMiniGame = true
                            clickCount = 0
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = settingsCardShape(SettingsItemPosition.TOP),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Code,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Розробка та підтримка",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Green Crane",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Surface(
                    onClick = {
                        val intent = Intent(
                            Intent.ACTION_VIEW,
                            android.net.Uri.parse("https://t.me/nazarzajcev3")
                        )
                        context.startActivity(intent)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = settingsCardShape(SettingsItemPosition.MIDDLE),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Написати в Telegram",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "@nazarzajcev3",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    onClick = {
                        val intent = Intent(Intent.ACTION_SENDTO).apply {
                            data = android.net.Uri.parse("mailto:nazarzajcev3@gmail.com")
                            putExtra(Intent.EXTRA_SUBJECT, "Підтримка: Verest Scanner")
                        }
                        try {
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            android.widget.Toast.makeText(
                                context,
                                "Поштовий додаток не знайдено",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = settingsCardShape(SettingsItemPosition.BOTTOM),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Email,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Написати на Email",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "nazarzajcev3@gmail.com",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showMiniGame) {
        Dialog(
            onDismissRequest = { showMiniGame = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                EasterEggMiniGame(onClose = { showMiniGame = false })
            }
        }
    }
}

@Composable
fun SettingsBaseScaffold(
    title: String,
    onBack: () -> Unit,
    isSelectionMode: Boolean = false,
    selectedCount: Int = 0,
    onClearSelection: () -> Unit = {},
    onSelectAll: () -> Unit = {},
    onDeleteSelected: () -> Unit = {},
    onMoveSelected: (() -> Unit)? = null,
    scrollState: androidx.compose.foundation.ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit
) {
    BackHandler {
        if (isSelectionMode) {
            onClearSelection()
        } else {
            onBack()
        }
    }

    val density = LocalDensity.current

    val fadePx = with(density) { 48.dp.toPx() }
    val totalPx = with(density) { 104.dp.toPx() }

    var pull by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isSelectionMode) {
        if (isSelectionMode && pull > 0f) {
            pull = 0f
        }
    }

    val smallAlpha = if (isSelectionMode) 1f else (1f - pull / fadePx).coerceIn(0f, 1f)
    val bigAlpha = if (isSelectionMode) 0f else ((pull - fadePx) / (totalPx - fadePx)).coerceIn(0f, 1f)

    val connection = remember(scrollState, totalPx, isSelectionMode) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (isSelectionMode) return Offset.Zero
                val dy = available.y
                if (dy < 0f && pull > 0f) {
                    val newValue = (pull + dy).coerceAtLeast(0f)
                    val consumed = newValue - pull
                    pull = newValue
                    return Offset(0f, consumed)
                }
                if (dy > 0f && scrollState.value == 0 && pull < totalPx) {
                    val newValue = (pull + dy).coerceAtMost(totalPx)
                    val consumed = newValue - pull
                    pull = newValue
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (isSelectionMode) return Offset.Zero
                if (available.y > 0f && pull < totalPx) {
                    val newValue = (pull + available.y).coerceAtMost(totalPx)
                    val used = newValue - pull
                    pull = newValue
                    return Offset(0f, used)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (!isSelectionMode && pull > 0f && pull < totalPx) {
                    val target = when {
                        available.y > 300f -> totalPx
                        available.y < -300f -> 0f
                        pull > totalPx / 2f -> totalPx
                        else -> 0f
                    }
                    animate(pull, target, animationSpec = tween(220)) { value, _ ->
                        pull = value
                    }
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (isSelectionMode) {
                        Text(
                            text = "Вибрано: $selectedCount",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = title,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.graphicsLayer { alpha = smallAlpha }
                        )
                    }
                },
                navigationIcon = {
                    if (isSelectionMode) {
                        IconButton(onClick = onClearSelection) {
                            Icon(Icons.Default.Close, contentDescription = "Скасувати виділення")
                        }
                    } else {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                        }
                    }
                },
                actions = {
                    if (isSelectionMode) {
                        IconButton(onClick = onSelectAll) {
                            Icon(
                                imageVector = Icons.Default.SelectAll,
                                contentDescription = "Вибрати все"
                            )
                        }

                        if (onMoveSelected != null) {
                            IconButton(onClick = onMoveSelected) {
                                Icon(
                                    imageVector = Icons.Default.SwapHoriz,
                                    contentDescription = "Перемістити товари"
                                )
                            }
                        }

                        Button(
                            onClick = onDeleteSelected,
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
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = if (isSelectionMode) {
                        MaterialTheme.colorScheme.surfaceVariant
                    } else {
                        MaterialTheme.colorScheme.background
                    },
                    scrolledContainerColor = if (isSelectionMode) {
                        MaterialTheme.colorScheme.surfaceVariant
                    } else {
                        MaterialTheme.colorScheme.background
                    },
                    titleContentColor = if (isSelectionMode) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onBackground
                    },
                    navigationIconContentColor = if (isSelectionMode) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onBackground
                    },
                    actionIconContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .nestedScroll(connection)
        ) {
            if (!isSelectionMode) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(with(density) { pull.toDp() })
                        .clipToBounds()
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .layout { measurable, constraints ->
                                val placeable = measurable.measure(
                                    constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity)
                                )
                                val h = constraints.maxHeight
                                layout(placeable.width, h) {
                                    placeable.placeRelative(0, h - placeable.height)
                                }
                            }
                            .padding(start = 24.dp, end = 16.dp, bottom = 24.dp)
                            .graphicsLayer { alpha = bigAlpha }
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp)
                    .animateContentSize(),
                content = content
            )
        }
    }
}

@Composable
fun SettingsItemCard(
    title: String,
    desc: String,
    icon: ImageVector,
    iconBgColor: Color,
    iconTintColor: Color,
    position: SettingsItemPosition = SettingsItemPosition.SINGLE,
    onClick: () -> Unit
) {
    val shape = settingsCardShape(position)

    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(iconBgColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTintColor,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun SettingsSwitchCard(
    title: String,
    checked: Boolean,
    position: SettingsItemPosition = SettingsItemPosition.SINGLE,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        onClick = { onCheckedChange(!checked) },
        modifier = Modifier.fillMaxWidth(),
        shape = settingsCardShape(position),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).padding(end = 12.dp)
            )
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                thumbContent = {
                    Icon(
                        imageVector = if (checked) Icons.Default.Check else Icons.Default.Close,
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                }
            )
        }
    }
}

@Composable
fun SettingsSwitchCard(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    checked: Boolean,
    position: SettingsItemPosition = SettingsItemPosition.SINGLE,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        onClick = { onCheckedChange(!checked) },
        modifier = Modifier.fillMaxWidth(),
        shape = settingsCardShape(position),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (subtitle != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                thumbContent = {
                    Icon(
                        imageVector = if (checked) Icons.Default.Check else Icons.Default.Close,
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize)
                    )
                }
            )
        }
    }
}

@Composable
fun InterfaceSettings(viewModel: ScannerViewModel, onBack: () -> Unit) {
    val showScanButton by viewModel.showScanButton.collectAsState()
    val showMagicButton by viewModel.showMagicButton.collectAsState()
    val showCreateNewBtn by viewModel.showCreateNewBtn.collectAsState()
    val showScanAnotherBtn by viewModel.showScanAnotherBtn.collectAsState()
    val quickGroupsCount by viewModel.quickGroupsCount.collectAsState()

    BackHandler {
        onBack()
    }

    val homeSection: @Composable (Modifier) -> Unit = { sectionModifier ->
        Column(modifier = sectionModifier) {
            Text(
                text = "Головний екран",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 12.dp, bottom = 8.dp, top = 12.dp)
            )

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SettingsSwitchCard(
                    title = "Кнопка 'Знайти товар'",
                    subtitle = "Пошук товару на головному екрані",
                    icon = Icons.Default.Search,
                    checked = showScanButton,
                    position = SettingsItemPosition.TOP
                ) { viewModel.setShowScanButton(it) }

                SettingsSwitchCard(
                    title = "Кнопка 'Створити з фото'",
                    subtitle = "Розпізнавання етикетки через камеру",
                    icon = Icons.Default.AutoAwesome,
                    checked = showMagicButton,
                    position = SettingsItemPosition.BOTTOM
                ) { viewModel.setShowMagicButton(it) }
            }
        }
    }

    val cardSection: @Composable (Modifier) -> Unit = { sectionModifier ->
        Column(modifier = sectionModifier) {
            Text(
                text = "Картка товару",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 12.dp, bottom = 8.dp, top = 12.dp)
            )

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SettingsSwitchCard(
                    title = "Кнопка 'Створити новий'",
                    subtitle = "Додавання позиції, коли штрих-код не знайдено",
                    icon = Icons.Default.Add,
                    checked = showCreateNewBtn,
                    position = SettingsItemPosition.TOP
                ) { viewModel.setShowCreateNewBtn(it) }

                SettingsSwitchCard(
                    title = "Кнопка 'Сканувати інший'",
                    subtitle = "Швидкий перехід до наступного сканування",
                    icon = Icons.Default.QrCodeScanner,
                    checked = showScanAnotherBtn,
                    position = SettingsItemPosition.BOTTOM
                ) { viewModel.setShowScanAnotherBtn(it) }
            }
        }
    }

    val inventorySection: @Composable (Modifier) -> Unit = { sectionModifier ->
        Column(modifier = sectionModifier) {
            Text(
                text = "Екран інвентарю",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 12.dp, bottom = 8.dp, top = 12.dp)
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = settingsCardShape(SettingsItemPosition.SINGLE),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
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
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (quickGroupsCount == 0) {
                                    "Показувати лише кнопку «Групи»"
                                } else {
                                    "Кількість популярних груп у рядку"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surface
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

                    Spacer(modifier = Modifier.height(6.dp))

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
                }
            }
        }
    }

    SettingsBaseScaffold("Інтерфейс", onBack) {
        Spacer(modifier = Modifier.height(4.dp))

        Column(modifier = Modifier.fillMaxWidth()) {
            homeSection(Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(8.dp))
            cardSection(Modifier.fillMaxWidth())
            Spacer(modifier = Modifier.height(8.dp))
            inventorySection(Modifier.fillMaxWidth())
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
fun NetworksSettings(viewModel: ScannerViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val networks by viewModel.customNetworks.collectAsState()
    val networkIcons by viewModel.networkIcons.collectAsState()
    val allProducts by viewModel.allProducts.collectAsState()
    val haptics = LocalHapticFeedback.current
    val scrollState = rememberScrollState()

    var newNet by remember { mutableStateOf("") }
    var selectedNetworks by remember { mutableStateOf(setOf<String>()) }
    val isSelectionMode = selectedNetworks.isNotEmpty()

    var showDeleteDialog by remember { mutableStateOf(false) }
    var deleteConfirmationText by remember { mutableStateOf("") }
    var ignoreNextCardClick by remember { mutableStateOf(false) }

    var moveSources by remember { mutableStateOf<List<String>?>(null) }

    var editingNetwork by remember { mutableStateOf<String?>(null) }
    var editNetworkInput by remember { mutableStateOf("") }
    var editIconInput by remember { mutableStateOf("") }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { pickedUri ->
            viewModel.saveNetworkImageFromUri(context, pickedUri) { savedFileUri ->
                editIconInput = savedFileUri
            }
        }
    }

    val sortedNetworks = remember(networks) { networks.toList().sorted() }
    val currentNetworksState by rememberUpdatedState(sortedNetworks)
    val currentSelectedState by rememberUpdatedState(selectedNetworks)

    var autoScrollSpeed by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(autoScrollSpeed) {
        if (autoScrollSpeed != 0f) {
            while (true) {
                scrollState.scrollBy(autoScrollSpeed)
                delay(16L)
            }
        }
    }

    val addClientAction = {
        if (newNet.isNotBlank()) {
            viewModel.addNetwork(newNet.trim())
            newNet = ""
        }
    }

    val openNetworkEditor: (String) -> Unit = { net ->
        editingNetwork = net
        editNetworkInput = net
        editIconInput = networkIcons[net.trim().lowercase()].orEmpty()
    }

    val allSelected = sortedNetworks.isNotEmpty() && sortedNetworks.all { it in selectedNetworks }

    SettingsBaseScaffold(
        title = "Керування клієнтами",
        onBack = onBack,
        isSelectionMode = isSelectionMode,
        selectedCount = selectedNetworks.size,
        onClearSelection = { selectedNetworks = emptySet() },
        onSelectAll = {
            selectedNetworks = if (allSelected) {
                emptySet()
            } else {
                sortedNetworks.toSet()
            }
        },
        onDeleteSelected = { showDeleteDialog = true },
        onMoveSelected = {
            moveSources = sortedNetworks.filter { it in selectedNetworks }
        },
        scrollState = scrollState
    ) {
        if (!isSelectionMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = newNet,
                    onValueChange = { newNet = it },
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp),
                    placeholder = { Text("Назва клієнта") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Storefront,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    trailingIcon = {
                        if (newNet.isNotEmpty()) {
                            IconButton(onClick = { newNet = "" }) {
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

                Button(
                    onClick = addClientAction,
                    enabled = newNet.isNotBlank(),
                    modifier = Modifier.height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = 2.dp,
                        pressedElevation = 0.dp
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        } else {
            Spacer(modifier = Modifier.height(12.dp))
        }

        if (!isSelectionMode) {
            OutlinedButton(
                onClick = { viewModel.normalizeExistingGroups() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Sync,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Синхронізувати групи з товарів")
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (sortedNetworks.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Список мереж",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (isSelectionMode) {
                        "${selectedNetworks.size} / ${sortedNetworks.size}"
                    } else {
                        "${sortedNetworks.size}"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            val itemBounds = remember { mutableStateMapOf<Int, Pair<Float, Float>>() }

            fun findNetworkIndexAt(y: Float): Int? {
                itemBounds.entries.firstOrNull { (_, range) ->
                    y >= range.first && y <= range.second
                }?.key?.let { return it }

                return itemBounds.entries.minByOrNull { (_, range) ->
                    val center = (range.first + range.second) / 2f
                    kotlin.math.abs(y - center)
                }?.key
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        var initialSelectionSnapshot = emptySet<String>()
                        var startIndex: Int? = null
                        var isSelectingAction = true
                        var lastHoveredIndex: Int? = null

                        detectDragGesturesAfterLongPress(
                            onDragStart = { offset ->
                                val idx = findNetworkIndexAt(offset.y)
                                val list = currentNetworksState
                                if (idx != null && idx in list.indices) {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    ignoreNextCardClick = true
                                    startIndex = idx
                                    lastHoveredIndex = idx
                                    initialSelectionSnapshot = currentSelectedState
                                    val targetNet = list[idx]
                                    isSelectingAction = targetNet !in initialSelectionSnapshot
                                    selectedNetworks = if (isSelectingAction) {
                                        initialSelectionSnapshot + targetNet
                                    } else {
                                        initialSelectionSnapshot - targetNet
                                    }
                                }
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                ignoreNextCardClick = false
                                val start = startIndex ?: return@detectDragGesturesAfterLongPress
                                val list = currentNetworksState

                                val edgeThreshold = 72.dp.toPx()
                                autoScrollSpeed = when {
                                    change.position.y < edgeThreshold -> -14f
                                    change.position.y > size.height - edgeThreshold -> 14f
                                    else -> 0f
                                }

                                val currentIdx = findNetworkIndexAt(change.position.y)
                                    ?: return@detectDragGesturesAfterLongPress

                                if (currentIdx != lastHoveredIndex && currentIdx in list.indices) {
                                    lastHoveredIndex = currentIdx
                                    val range = if (start <= currentIdx) start..currentIdx else currentIdx..start
                                    val rangeItems = range.map { list[it] }.toSet()
                                    selectedNetworks = if (isSelectingAction) {
                                        initialSelectionSnapshot + rangeItems
                                    } else {
                                        initialSelectionSnapshot - rangeItems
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
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                sortedNetworks.forEachIndexed { index, net ->
                    val isSelected = net in selectedNetworks
                    val iconValue = networkIcons[net.trim().lowercase()]

                    val titleColor = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { coords ->
                                val bounds = coords.boundsInParent()
                                itemBounds[index] = bounds.top to bounds.bottom
                            }
                            .clickable {
                                if (ignoreNextCardClick) {
                                    ignoreNextCardClick = false
                                    return@clickable
                                }
                                if (isSelectionMode) {
                                    selectedNetworks = if (isSelected) {
                                        selectedNetworks - net
                                    } else {
                                        selectedNetworks + net
                                    }
                                } else {
                                    openNetworkEditor(net)
                                }
                            },
                        shape = settingsCardShape(listPosition(index, sortedNetworks.size)),
                        border = if (isSelected) {
                            BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                        } else {
                            null
                        },
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        contentColor = titleColor
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            NetworkAvatarBadge(
                                networkName = net,
                                iconValue = iconValue,
                                size = 38.dp
                            )

                            Spacer(modifier = Modifier.width(14.dp))

                            Text(
                                text = net,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = titleColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )

                            Spacer(modifier = Modifier.width(12.dp))

                            if (isSelectionMode) {
                                Surface(
                                    modifier = Modifier.size(24.dp),
                                    shape = CircleShape,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                                    },
                                    border = BorderStroke(
                                        width = 2.dp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.outline
                                        }
                                    )
                                ) {
                                    if (isSelected) {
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
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Редагувати $net",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (editingNetwork != null) {
        val originalName = editingNetwork!!
        val trimmedNew = editNetworkInput.trim()
        val isDuplicate = sortedNetworks.any {
            !it.equals(originalName, ignoreCase = true) && it.equals(trimmedNew, ignoreCase = true)
        }
        val canSave = trimmedNew.isNotEmpty() && !isDuplicate
        val isCustomImage = editIconInput.startsWith("file://") || editIconInput.startsWith("content://")

        Dialog(
            onDismissRequest = {
                editingNetwork = null
                editNetworkInput = ""
                editIconInput = ""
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
                    Text(
                        text = "Редагувати клієнта",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Box(contentAlignment = Alignment.BottomEnd) {
                        NetworkAvatarBadge(
                            networkName = trimmedNew.ifEmpty { originalName },
                            iconValue = editIconInput,
                            size = 76.dp,
                            modifier = Modifier
                                .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                .clickable { imagePickerLauncher.launch("image/*") }
                        )
                        Surface(
                            modifier = Modifier.size(26.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.PhotoCamera,
                                    contentDescription = "Обрати фото",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalButton(
                            onClick = { imagePickerLauncher.launch("image/*") },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Image,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Зображення", style = MaterialTheme.typography.labelLarge)
                        }

                        if (editIconInput.isNotEmpty()) {
                            TextButton(
                                onClick = { editIconInput = "" },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text("Скинути", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = if (isCustomImage) "" else editIconInput,
                        onValueChange = { input ->
                            editIconInput = input.take(4)
                        },
                        label = { Text("Значок (смайл або текст)") },
                        placeholder = {
                            Text(if (isCustomImage) "Обрано зображення" else "Введіть смайл або 1–3 літери")
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = editNetworkInput,
                        onValueChange = { editNetworkInput = it },
                        label = { Text("Назва клієнта") },
                        singleLine = true,
                        isError = isDuplicate,
                        supportingText = if (isDuplicate) {
                            { Text("Клієнт із такою назвою вже існує") }
                        } else null,
                        trailingIcon = {
                            if (editNetworkInput.isNotEmpty()) {
                                IconButton(onClick = { editNetworkInput = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Очистити")
                                }
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = {
                            moveSources = listOf(originalName)
                            editingNetwork = null
                            editNetworkInput = ""
                            editIconInput = ""
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapHoriz,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Перемістити товари в іншу групу")
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                editingNetwork = null
                                editNetworkInput = ""
                                editIconInput = ""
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
                                if (trimmedNew != originalName) {
                                    viewModel.renameNetwork(originalName, trimmedNew)
                                }
                                viewModel.setNetworkIcon(trimmedNew, editIconInput)
                                editingNetwork = null
                                editNetworkInput = ""
                                editIconInput = ""
                            },
                            enabled = canSave,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Зберегти", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    moveSources?.let { sources ->
        MoveProductsDialog(
            sources = sources,
            allNetworks = sortedNetworks,
            networkIcons = networkIcons,
            productCount = allProducts.count { p ->
                sources.any { it.equals(p.groupPlu.trim(), ignoreCase = true) }
            },
            onConfirm = { target, deleteSources ->
                viewModel.moveProductsToGroup(sources, target, deleteSources)
                moveSources = null
                selectedNetworks = emptySet()
            },
            onDismiss = { moveSources = null }
        )
    }

    if (showDeleteDialog) {
        val networksToDelete = remember(sortedNetworks, selectedNetworks) {
            sortedNetworks.filter { it in selectedNetworks }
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
                        text = if (networksToDelete.size == 1) {
                            "Видалити клієнта?"
                        } else {
                            "Видалити ${networksToDelete.size} клієнтів?"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Обрані мережі буде видалено зі списку клієнтів. Товари у базі залишаться без змін.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    if (networksToDelete.isNotEmpty()) {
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
                                networksToDelete.take(3).forEach { item ->
                                    Text(
                                        text = "• $item",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (networksToDelete.size > 3) {
                                    Text(
                                        text = "та ще ${networksToDelete.size - 3}...",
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
                                networksToDelete.forEach { viewModel.removeNetwork(it) }
                                showDeleteDialog = false
                                deleteConfirmationText = ""
                                selectedNetworks = emptySet()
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

@Composable
fun PrefixesSettings(viewModel: ScannerViewModel, onBack: () -> Unit) {
    val prefixes by viewModel.customPrefixes.collectAsState()
    var newPrefix by remember { mutableStateOf("") }

    BackHandler {
        onBack()
    }

    SettingsBaseScaffold("Префікси штрих-кодів", onBack) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = newPrefix,
                onValueChange = { newPrefix = it },
                modifier = Modifier.weight(1f),
                label = { Text("Новий префікс (напр. 1324)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(16.dp)
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    if (newPrefix.isNotBlank()) {
                        viewModel.addPrefix(newPrefix)
                        newPrefix = ""
                    }
                },
                modifier = Modifier.height(54.dp),
                shape = RoundedCornerShape(16.dp)
            ) { Text("Додати") }
        }

        if (prefixes.isNotEmpty()) {
            Text(
                text = "Список активних префіксів",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 12.dp, bottom = 8.dp)
            )

            val sortedPrefixes = remember(prefixes) { prefixes.toList().sorted() }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                sortedPrefixes.forEachIndexed { index, prefix ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = settingsCardShape(listPosition(index, sortedPrefixes.size)),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = prefix,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            IconButton(onClick = { viewModel.removePrefix(prefix) }) {
                                Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun AutoBackupSettings(viewModel: ScannerViewModel, onBack: () -> Unit) {
    val context = LocalContext.current

    val backupFreq by viewModel.autoBackupFrequency.collectAsState()
    val backupUri by viewModel.autoBackupUri.collectAsState()

    val frequencies = listOf(
        "Ніколи" to "Автоматичне збереження вимкнено",
        "Щодня" to "Щодня за наявності змін",
        "Щотижня" to "Раз на 7 днів",
        "Щомісяця" to "Раз на 30 днів"
    )

    val folderPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let {
            context.contentResolver.takePersistableUriPermission(
                it,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            viewModel.setAutoBackupUri(it.toString())
        }
    }

    BackHandler {
        onBack()
    }

    SettingsBaseScaffold("Резервне копіювання", onBack) {
        Text(
            text = "Частота бекапу",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 12.dp, bottom = 8.dp, top = 12.dp)
        )

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            frequencies.forEachIndexed { index, (option, desc) ->
                val selected = option == backupFreq

                Surface(
                    onClick = { viewModel.setAutoBackupFrequency(option) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = settingsCardShape(listPosition(index, frequencies.size)),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = { viewModel.setAutoBackupFrequency(option) }
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = option,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = desc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (backupFreq != "Ніколи") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Місце збереження:",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (backupUri.isEmpty()) "За замовчуванням (внутрішня пам'ять)" else "Власна папка (або Google Диск) обрана",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "💡 Підказка: Виберіть папку вашого Google Диску у системному вікні, щоб бекапи одразу летіли в хмару.",
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedButton(
                        onClick = { folderPickerLauncher.launch(null) },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text("Змінити папку")
                    }

                    if (backupUri.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(
                            onClick = { viewModel.setAutoBackupUri("") },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Скинути за замовчуванням", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
fun EasterEggMiniGame(onClose: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("mini_game_prefs", android.content.Context.MODE_PRIVATE) }

    var highScore by remember { mutableIntStateOf(prefs.getInt("scanner_ninja_high_score", 0)) }
    var score by remember { mutableIntStateOf(0) }
    var lives by remember { mutableIntStateOf(3) }
    var isPlaying by remember { mutableStateOf(false) }
    var isGameOver by remember { mutableStateOf(false) }

    val inventoryItems = listOf(
        "Сканер штрих-кодів Zebra", "Термінал збору даних (ТСД)", "Стрічкова палета 1200х800",
        "Стрійка стрейч-плівки", "Скотч армований 50мм", "Ручний гідравлічний візок",
        "Датчик руху складський", "Акумулятор для навантажувача", "Стелажна балка 2.5м"
    )

    val fakeItems = listOf(
        "Бракована коробка", "Зламаний піддон", "Розлита вода",
        "Прострочений стікер", "Пошкоджений штрих-код", "Сторонній предмет"
    )

    data class ConveyorItem(val name: String, val isGood: Boolean, var xPos: Float)
    var currentItem by remember { mutableStateOf<ConveyorItem?>(null) }
    var conveyorSpeed by remember { mutableFloatStateOf(4f) }

    val currentRank = when {
        score >= 300 -> "⚡ Легенда ТСД"
        score >= 150 -> "🚀 Швидкісний сканер"
        score >= 50 -> "📦 Лінійний оператор"
        else -> "👶 Стажер з негнучким пальцем"
    }

    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect

        score = 0
        lives = 3
        conveyorSpeed = 4f
        currentItem = ConveyorItem(
            name = inventoryItems.random(),
            isGood = true,
            xPos = 350f
        )

        while (isPlaying) {
            kotlinx.coroutines.delay(16L)

            currentItem?.let { item ->
                val newX = item.xPos - conveyorSpeed
                if (newX < -60f) {
                    if (item.isGood) {
                        lives -= 1
                        if (lives <= 0) {
                            isPlaying = false
                            isGameOver = true
                        }
                    }
                    val isNextGood = (0..1).random() == 1
                    currentItem = ConveyorItem(
                        name = if (isNextGood) inventoryItems.random() else fakeItems.random(),
                        isGood = isNextGood,
                        xPos = 350f
                    )
                } else {
                    currentItem = item.copy(xPos = newX)
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(540.dp)
            .background(Color(0xFF1E272C), RoundedCornerShape(24.dp))
            .clip(RoundedCornerShape(24.dp))
            .padding(12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("🥷 Сканер-Ніндзя", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("Бали: $score | Життя: ${"❤️".repeat(maxOf(0, lives))}", color = Color(0xFF81D4FA), fontSize = 11.sp)
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Default.Close, null, tint = Color.White)
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            Text("Ранг: $currentRank", color = Color(0xFFFFCA28), fontSize = 11.sp, fontWeight = FontWeight.Medium)

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0xFF263238), RoundedCornerShape(14.dp))
                    .border(2.dp, Color(0xFF37474F), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .background(Color(0xFF455A64))
                        .align(Alignment.Center)
                )

                currentItem?.let { item ->
                    Box(
                        modifier = Modifier
                            .offset(x = item.xPos.dp, y = 0.dp)
                            .background(
                                if (item.isGood) Color(0xFF388E3C) else Color(0xFFD32F2F),
                                RoundedCornerShape(8.dp)
                            )
                            .border(1.5.dp, Color.White, RoundedCornerShape(8.dp))
                            .clickable {
                                if (isPlaying) {
                                    if (item.isGood) {
                                        score += 10
                                        conveyorSpeed += 0.1f
                                        if (score > highScore) {
                                            highScore = score
                                            prefs.edit().putInt("scanner_ninja_high_score", highScore).apply()
                                        }
                                    } else {
                                        lives -= 1
                                        if (lives <= 0) {
                                            isPlaying = false
                                            isGameOver = true
                                        }
                                    }
                                    val isNextGood = (0..1).random() == 1
                                    currentItem = ConveyorItem(
                                        name = if (isNextGood) inventoryItems.random() else fakeItems.random(),
                                        isGood = isNextGood,
                                        xPos = 350f
                                    )
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(if (item.isGood) "📦" else "⚠️", fontSize = 22.sp)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(item.name, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (isPlaying) {
                Text(
                    text = "Тапай ТІЛЬКИ по реальних товарах з інвентарю! Ігноруй брак 🛑",
                    color = Color(0xFFB0BEC5),
                    fontSize = 10.sp,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
        }

        if (!isPlaying) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF1E272C).copy(alpha = 0.96f), RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(16.dp)
                ) {
                    if (isGameOver) {
                        Text("💥 ЗМІНУ ЗАВЕРШЕНО (ПОМИЛКИ)", color = Color(0xFFEF5350), fontWeight = FontWeight.Bold, fontSize = 15.sp, textAlign = TextAlign.Center)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Твій підсумковий ранг: $currentRank", color = Color(0xFFFFCA28), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("Зароблено балів: $score | Рекорд: $highScore", color = Color.White, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(16.dp))
                    } else {
                        Text("🥷 Сканер-Ніндзя: Швидкий прайс", color = Color(0xFF81D4FA), fontWeight = FontWeight.Bold, fontSize = 16.sp, textAlign = TextAlign.Center)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("На конвеєрі з'являються товари з інвентарю та брак. Твоя мета — тапати виключно по правильних позиціях!", color = Color.LightGray, fontSize = 11.sp, textAlign = TextAlign.Center)
                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    Button(
                        onClick = {
                            isGameOver = false
                            isPlaying = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00897B)),
                        modifier = Modifier.height(44.dp)
                    ) {
                        Text(if (isGameOver) "Спробувати знову" else "Розпочати сканування", fontSize = 14.sp)
                    }
                }
            }
        }
    }
}