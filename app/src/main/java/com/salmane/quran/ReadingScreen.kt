package com.salmane.quran

import android.app.Activity
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReadingScreen(
    surahNumber: Int,
    ayahs: List<Ayah>,
    readingAyahIndex: Int,
    isDndPreferenceOn: Boolean,
    scrollSpeed: Float,
    fontSize: Float,
    isEnglish: Boolean,
    onSpeedChange: (Float) -> Unit,
    onSurahChange: (Int) -> Unit,
    onSaveBookmark: (String, Int) -> Unit,
    onPositionChange: (Int) -> Unit,
    onBack: () -> Unit,
    onGoHome: () -> Unit
) {
    var lastBackPressTime by remember { mutableLongStateOf(0L) }
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    BackHandler {
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastBackPressTime < 2000) {
            onBack()
        } else {
            lastBackPressTime = currentTime
            Toast.makeText(context, if (isEnglish) "Press again to go back" else "اضغط مرة أخرى للرجوع", Toast.LENGTH_SHORT).show()
        }
    }

    val listItems = remember(ayahs) {
        mutableListOf<Any>().apply {
            ayahs.groupBy { it.page }.forEach { (page, pageAyahs) ->
                add("page_$page")
                addAll(pageAyahs)
            }
        }
    }

    val initialLazyIndex = remember(ayahs) {
        val targetAyah = ayahs.getOrNull(readingAyahIndex)
        if (targetAyah != null) {
            val idx = listItems.indexOf(targetAyah)
            if (idx != -1) idx else 0
        } else 0
    }

    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialLazyIndex)

    // Keep screen on while reading
    KeepScreenOnHandler()

    // --- Logic Helpers ---
    DndHandler(isDndPreferenceOn) // Handles Lifecycle DND logic

    // Header Info
    val firstVisibleIndex by remember { derivedStateOf { listState.firstVisibleItemIndex } }
    val layoutInfo by remember { derivedStateOf { listState.layoutInfo } }
    val visibleItemsCount by remember { derivedStateOf { layoutInfo.visibleItemsInfo.size } }


    val currentAyahInfo by remember {
        derivedStateOf {
            listState.layoutInfo.visibleItemsInfo
                .firstOrNull { it.key is Int }
                ?.let { visibleItem ->
                    val ayahNumber = visibleItem.key as Int
                    val indexInAyahs = ayahs.indexOfFirst { it.number == ayahNumber }
                    if (indexInAyahs != -1) Pair(ayahs[indexInAyahs], indexInAyahs) else null
                }
        }
    }

    val currentAyah = currentAyahInfo?.first
    val surahName = ayahs.firstOrNull()?.surahName ?: ""
    val currentHizbQuarter = currentAyah?.hizbQuarter ?: ayahs.firstOrNull()?.hizbQuarter ?: 0

    val updateReadingPosition by rememberUpdatedState(onPositionChange)
    LaunchedEffect(listState) {
        // The first layout can show earlier verses above the requested verse near the end.
        snapshotFlow { currentAyahInfo?.second }
            .filterNotNull()
            .drop(1)
            .collect { updateReadingPosition(it) }
    }


    var lastHizbQuarter by remember { mutableIntStateOf(-1) }
    LaunchedEffect(currentHizbQuarter) {
        if (lastHizbQuarter != -1 && currentHizbQuarter != lastHizbQuarter && currentHizbQuarter > 0) {
            val text = StringUtils.getHizbNotificationText(currentHizbQuarter, isEnglish)
            Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
        }
        lastHizbQuarter = currentHizbQuarter
    }

    // UI States
    var showMenu by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var isAutoScrolling by remember { mutableStateOf(false) }

    // --- User Interaction Detection ---
    var isUserTouching by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    // Auto Scroll Logic
    LaunchedEffect(isAutoScrolling, scrollSpeed, isUserTouching) {
        if (!isAutoScrolling || isUserTouching) return@LaunchedEffect

        val pixelsPerSecond = scrollSpeed * 15f
        while (listState.canScrollForward) {
            var previousValue = 0f
            listState.scroll {
                AnimationState(initialValue = 0f).animateTo(
                    targetValue = pixelsPerSecond,
                    animationSpec = tween(
                        durationMillis = 1000,
                        easing = LinearEasing
                    )
                ) {
                    scrollBy(value - previousValue)
                    previousValue = value
                    if (!listState.canScrollForward) cancelAnimation()
                }
            }
        }
        isAutoScrolling = false
    }

    // Speed Dialog
    if (showSpeedDialog) {
        SpeedControlDialog(
            currentSpeed = scrollSpeed,
            onSpeedChange = onSpeedChange,
            onDismiss = { showSpeedDialog = false }
        )
    }

    Scaffold(
        topBar = {
            Box {
                ReadingTopBar(
                    surahName = surahName,
                    isEnglish = isEnglish,
                    hizbQuarter = currentHizbQuarter,
                    onBack = { onBack() },
                    onPrevSurah = { if (surahNumber > 1) onSurahChange(surahNumber - 1) },
                    onNextSurah = { if (surahNumber < 114) onSurahChange(surahNumber + 1) },
                    hasPrev = surahNumber > 1,
                    hasNext = surahNumber < 114,
                    onMenuClick = { showMenu = true }
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                        .wrapContentSize(Alignment.TopEnd)
                ) {
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        modifier = Modifier.background(MaterialTheme.colorScheme.surface)
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (isEnglish) "Save Bookmark" else "حفظ علامة مرجعية") },
                            onClick = {
                                val bookmarkIndex = readingAyahIndex.coerceIn(0, ayahs.lastIndex.coerceAtLeast(0))
                                onSaveBookmark(surahName, bookmarkIndex)
                                showMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (isAutoScrolling) (if (isEnglish) "Stop Scroll" else "إيقاف التمرير") else (if (isEnglish) "Auto Scroll" else "تمرير تلقائي")) },
                            onClick = { isAutoScrolling = !isAutoScrolling; showMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text(if (isEnglish) "Adjust Speed" else "ضبط السرعة") },
                            onClick = { showSpeedDialog = true; showMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text(if (isEnglish) "Home" else "الرئيسية") },
                            onClick = { showMenu = false; onGoHome() }
                        )
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            val anyDown = event.changes.any { it.pressed }
                            isUserTouching = anyDown
                        }
                    }
                }
        ) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(bottom = 16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                listItems.forEach { item ->
                    when (item) {
                        is String -> {
                            val pageNum = item.substringAfter("_").toIntOrNull() ?: 0
                            stickyHeader(key = item) {
                                PageSeparator(page = pageNum, isEnglish = isEnglish)
                            }
                        }
                        is Ayah -> {
                            item(key = item.number) {
                                Text(
                                    text = StringUtils.buildSingleAyahText(item.text, item.numberInSurah),
                                    style = TextStyle(
                                        fontSize = fontSize.sp,
                                        lineHeight = (fontSize * 1.8).sp,
                                        textAlign = TextAlign.Center,
                                        textDirection = TextDirection.Rtl,
                                        color = MaterialTheme.colorScheme.onBackground
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp)
                                        .combinedClickable(
                                            onClick = {},
                                            onLongClick = {

                                                val textToCopy = "${item.text}\n\n\nمن ${item.surahName}- آية (${item.numberInSurah})"

                                                clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(textToCopy))

                                                Toast.makeText(
                                                    context,
                                                    if (isEnglish) "Verse copied!" else "تم نسخ الآية الكريمية",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        )
                                )
                            }
                        }
                    }
                }

                item(key = "footer") {
                    if (surahNumber < 114) {
                        Button(
                            onClick = { onSurahChange(surahNumber + 1) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, top = 24.dp)
                        ) { Text(if (isEnglish) "Next Surah" else "السورة التالية") }
                    }
                }
            }

            // --- Scroll Indicator Line ---
            val totalItems = listItems.size
            if (totalItems > 0 && visibleItemsCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 4.dp, top = 16.dp, bottom = 16.dp)
                        .width(30.dp) // Wider touch area
                        .fillMaxHeight()
                        .pointerInput(totalItems) {
                            detectDragGestures(
                                onDragStart = { isUserTouching = true },
                                onDragEnd = { isUserTouching = false },
                                onDragCancel = { isUserTouching = false }
                            ) { change, _ ->
                                val positionY = change.position.y
                                val height = size.height.toFloat()
                                if (height > 0) {
                                    val ratio = (positionY / height).coerceIn(0f, 1f)
                                    val targetIdx = (ratio * totalItems).toInt().coerceAtMost(totalItems - 1)
                                    coroutineScope.launch { listState.scrollToItem(targetIdx) }
                                }
                            }
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .width(4.dp)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.1f), RoundedCornerShape(2.dp))
                    ) {
                        val topWeight = firstVisibleIndex.toFloat()
                        val thumbWeight = visibleItemsCount.toFloat()
                        val bottomWeight = (totalItems.toFloat() - topWeight - thumbWeight).coerceAtLeast(0.01f)

                        Column(modifier = Modifier.fillMaxSize()) {
                            if (topWeight > 0) Spacer(modifier = Modifier.weight(topWeight))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(thumbWeight)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(2.dp))
                            )
                            if (bottomWeight > 0) Spacer(modifier = Modifier.weight(bottomWeight))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PageSeparator(page: Int, isEnglish: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(20.dp),
            tonalElevation = 4.dp
        ) {
            Text(
                text = if (isEnglish) "Page $page" else "صفحة $page",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ReadingTopBar(
    surahName: String,
    isEnglish: Boolean,
    hizbQuarter: Int,
    onBack: () -> Unit,
    onPrevSurah: () -> Unit,
    onNextSurah: () -> Unit,
    hasPrev: Boolean,
    hasNext: Boolean,
    onMenuClick: () -> Unit
) {
    Surface(
        tonalElevation = 3.dp,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = if (isEnglish) "Back" else "رجوع")
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = surahName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )

                    if (hizbQuarter > 0) {
                        Text(
                            text = StringUtils.getHizbText(hizbQuarter, isEnglish),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                            fontWeight = FontWeight.Normal,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onPrevSurah, enabled = hasPrev) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = if (isEnglish) "Previous" else "السابق",
                            tint = if (hasPrev) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.4f)
                        )
                    }

                    Spacer(modifier = Modifier.width(2.dp))

                    IconButton(onClick = onNextSurah, enabled = hasNext) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = if (isEnglish) "Next" else "التالي",
                            tint = if (hasNext) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.4f)
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    IconButton(onClick = onMenuClick) {
                        Icon(Icons.Default.MoreVert, contentDescription = if (isEnglish) "Menu" else "القائمة")
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeedControlDialog(currentSpeed: Float, onSpeedChange: (Float) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("سرعة التمرير التلقائي") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = "${currentSpeed.toInt()}", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("مستوى السرعة", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                Spacer(modifier = Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { onSpeedChange((currentSpeed - 1f).coerceAtLeast(1f)) },
                        shape = CircleShape,
                        modifier = Modifier.size(40.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) { Text("-", fontWeight = FontWeight.Bold) }

                    Slider(
                        value = currentSpeed,
                        onValueChange = onSpeedChange,
                        valueRange = 1f..15f,
                        steps = 14,
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                    )

                    OutlinedButton(
                        onClick = { onSpeedChange((currentSpeed + 1f).coerceAtMost(15f)) },
                        shape = CircleShape,
                        modifier = Modifier.size(40.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) { Text("+", fontWeight = FontWeight.Bold) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("تم") } }
    )
}

@Composable
private fun KeepScreenOnHandler() {
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val activity = context as? Activity
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}
