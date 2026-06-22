package com.salmane.quran

import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.salmane.quran.ui.theme.QuranTheme
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateTo
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.foundation.combinedClickable

import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import androidx.core.content.edit
import androidx.core.net.toUri

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: QuranViewModel = viewModel()
            QuranTheme(darkTheme = viewModel.isDarkMode) {
                QuranApp(viewModel)
            }
        }
    }
}

// ==========================================
// 1. MAIN NAVIGATION & APP STATE
// ==========================================

@Composable
fun QuranApp(viewModel: QuranViewModel) {
    val context = LocalContext.current

    if (!viewModel.isDataLoaded) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Box(contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("جارٍ تحميل القرآن…")
                }
            }
        }
    } else {
        // --- SETTINGS DIALOG ---
        if (viewModel.showSettingsDialog) {
            SettingsDialog(
                isDarkMode = viewModel.isDarkMode,
                onDarkModeToggle = { viewModel.toggleDarkMode(it) },
                fontSize = viewModel.fontSize,
                onFontSizeChange = { viewModel.updateFontSize(it) },
                isEnglish = viewModel.isEnglish,
                onLanguageToggle = { viewModel.toggleLanguage(it) },
                onDismiss = { viewModel.showSettingsDialog = false }
            )
        }

        // --- BOOKMARKS POPUP ---
        if (viewModel.showBookmarksDialog) {
            BookmarksDialog(
                bookmarks = viewModel.bookmarksList,
                onDismiss = { viewModel.showBookmarksDialog = false },
                onSelect = { bookmark ->
                    viewModel.openBookmark(bookmark)
                },
                onDelete = { bookmark ->
                    BookmarkHelper.deleteBookmark(context, bookmark)
                    viewModel.bookmarksList = BookmarkHelper.getBookmarks(context)
                },
                onRename = { bookmark, newName ->
                    viewModel.renameBookmark(bookmark, newName)
                },
                isEnglish = viewModel.isEnglish
            )
        }

        // --- GO TO DIALOG ---
        if (viewModel.showGoToDialog) {
            GoToDialog(
                surahList = QuranRepository.getSurahList(),
                onDismiss = { viewModel.showGoToDialog = false },
                onGo = { surah, ayah -> viewModel.jumpToAyah(surah, ayah) },
                isEnglish = viewModel.isEnglish
            )
        }

        // --- SCREENS ---
        if (viewModel.currentSurah == 0) {
            HomeScreen(
                onNew = { viewModel.startNewKhatma() },
                onContinue = { viewModel.resumeLastPlace() },
                onOpenBookmarks = { viewModel.openBookmarks() },
                onOpenGoTo = { viewModel.showGoToDialog = true },
                onOpenSettings = { viewModel.showSettingsDialog = true },
                isDndEnabled = viewModel.isDndPref,
                onDndToggle = { viewModel.toggleDnd(it) },
                searchQuery = viewModel.searchQuery,
                onSearchQueryChange = { viewModel.onSearchQueryChange(it) },
                searchResults = viewModel.searchResults,
                onSearchResultClick = { viewModel.onSearchResultClick(it) },
                onClearSearch = { viewModel.clearSearch() },
                lastEntryTimestamp = viewModel.lastEntryTimestamp,
                isEnglish = viewModel.isEnglish
            )
        } else {
            // key(currentSurah) forces a refresh when Surah changes, preventing scroll issues
            key(viewModel.currentSurah) {
                ReadingScreen(
                    surahNumber = viewModel.currentSurah,
                    ayahs = viewModel.currentAyahs,
                    initialAyahIndex = viewModel.targetScrollIndex,
                    isDndPreferenceOn = viewModel.isDndPref,
                    scrollSpeed = viewModel.scrollSpeed,
                    fontSize = viewModel.fontSize,
                    isEnglish = viewModel.isEnglish,
                    onSpeedChange = { viewModel.updateScrollSpeed(it) },
                    onSurahChange = { viewModel.onSurahChange(it) },
                    onSaveBookmark = { name, index ->
                        viewModel.saveBookmark(name, index)
                        Toast.makeText(context, if (viewModel.isEnglish) "Bookmark saved" else "تم حفظ العلامة", Toast.LENGTH_SHORT).show()
                    },
                    onPositionChange = { viewModel.updateLastReadIndex(it) },
                    onBack = { viewModel.exitReading() },
                    onGoHome = { viewModel.goHome() }
                )
            }
        }
    }
}

// ==========================================
// 2. HOME SCREEN
// ==========================================

@Composable
fun HomeScreen(
    onNew: () -> Unit,
    onContinue: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenGoTo: () -> Unit,
    onOpenSettings: () -> Unit,
    isDndEnabled: Boolean,
    onDndToggle: (Boolean) -> Unit,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    searchResults: List<Ayah>,
    onSearchResultClick: (Ayah) -> Unit,
    onClearSearch: () -> Unit,
    lastEntryTimestamp: Long,
    isEnglish: Boolean
) {
    val focusManager = LocalFocusManager.current

    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.Top,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(20.dp))

            // Info bar with "Last Visit" and "Settings"
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = onOpenSettings) {
                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isEnglish) "Settings" else "الإعدادات", fontSize = 12.sp)
                }

                if (lastEntryTimestamp > 0) {
                    Text(
                        text = if (isEnglish)
                            "Last visit: ${StringUtils.formatRelativeTimeEn(lastEntryTimestamp)}"
                        else
                            "آخر زيارة: ${StringUtils.formatRelativeTime(lastEntryTimestamp)}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            Text("القرآن الكريم", fontSize = 40.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)


            Spacer(modifier = Modifier.height(24.dp))

            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(if (isEnglish) "Search for a verse" else "البحث عن آية") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = onClearSearch) {
                            Icon(Icons.Default.Close, contentDescription = if (isEnglish) "Clear" else "مسح البحث")
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                shape = RoundedCornerShape(12.dp),
                singleLine = true
            )

            if (searchQuery.isNotEmpty()) {
                // Search Results List
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp)
                ) {
                    items(searchResults, key = { it.number }) { ayah ->
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { onSearchResultClick(ayah) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = ayah.text,
                                    style = TextStyle(textDirection = TextDirection.Rtl, fontSize = 18.sp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (isEnglish)
                                        "${ayah.surahName} | Verse ${ayah.numberInSurah}"
                                    else
                                        "${ayah.surahName} | الآية ${ayah.numberInSurah}",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                )
                            }
                        }
                    }
                    if (searchResults.isEmpty() && searchQuery.length >= 3) {
                        item {
                            Text(if (isEnglish) "No results found" else "لا توجد نتائج", modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                        }
                    }
                }
            } else {
                // Main Buttons (only show when not searching)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Button(onClick = onNew, modifier = Modifier.width(220.dp).height(50.dp)) { Text(if (isEnglish) "New Khatma" else "بدء ختمة جديدة") }
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = onContinue, modifier = Modifier.width(220.dp).height(50.dp)) { Text(if (isEnglish) "Continue Reading" else "متابعة القراءة") }
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = onOpenGoTo, modifier = Modifier.width(220.dp).height(50.dp)) { Text(if (isEnglish) "Go to Surah / Ayah" else "انتقال إلى سورة/آية") }
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = onOpenBookmarks, modifier = Modifier.width(220.dp).height(50.dp)) { Text(if (isEnglish) "Bookmarks" else "العلامات المرجعية") }

                    Spacer(modifier = Modifier.height(40.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (isEnglish) "Auto Do Not Disturb" else "وضع عدم الإزعاج التلقائي", fontWeight = FontWeight.Medium)
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(checked = isDndEnabled, onCheckedChange = onDndToggle)
                    }
                    if (isDndEnabled) {
                        Text(if (isEnglish) "(active while reading)" else "(يُفعل أثناء القراءة)", fontSize = 12.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f))
                    }
                }
            }
        }
    }
}

// ==========================================
// 3. READING SCREEN (The Core)
// ==========================================

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReadingScreen(
    surahNumber: Int,
    ayahs: List<Ayah>,
    initialAyahIndex: Int,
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

    val initialLazyIndex = remember(ayahs, initialAyahIndex, listItems) {
        val targetAyah = ayahs.getOrNull(initialAyahIndex)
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
    val currentAyahIndex = currentAyahInfo?.second ?: 0
    val surahName = ayahs.firstOrNull()?.surahName ?: ""
    val currentHizbQuarter = currentAyah?.hizbQuarter ?: ayahs.firstOrNull()?.hizbQuarter ?: 0

    // Save position as user scrolls (relative to ayahs list)
    LaunchedEffect(currentAyahIndex) {
        onPositionChange(currentAyahIndex)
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
        if (isAutoScrolling && !isUserTouching) {

            val pixelsPerSecond = scrollSpeed * 15f

            while (true) {
                var previousValue = 0f
                val animationState = AnimationState(initialValue = 0f)

                listState.scroll {
                    animationState.animateTo(
                        targetValue = pixelsPerSecond,
                        animationSpec = tween(
                            durationMillis = 1000,
                            easing = LinearEasing
                        )
                    ) {
                        val delta = value - previousValue
                        scrollBy(delta)
                        previousValue = value
                    }
                }
            }
        }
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
                            onClick = { onSaveBookmark(surahName, currentAyahIndex); showMenu = false }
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
fun PageSeparator(page: Int, isEnglish: Boolean) {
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
fun ReadingTopBar(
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
fun SettingsDialog(
    isDarkMode: Boolean,
    onDarkModeToggle: (Boolean) -> Unit,
    fontSize: Float,
    onFontSizeChange: (Float) -> Unit,
    isEnglish: Boolean,
    onLanguageToggle: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val uriHandler = remember { { url: String ->
        val intent = Intent(Intent.ACTION_VIEW, url.toUri())
        context.startActivity(intent)
    } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEnglish) "Settings" else "الإعدادات", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Dark Mode Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(if (isEnglish) "Dark Mode" else "الوضع الداكن")
                    Switch(checked = isDarkMode, onCheckedChange = onDarkModeToggle)
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(16.dp))

                // Language Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(if (isEnglish) "Language" else "اللغة")
                        Text(
                            text = if (isEnglish) "English" else "عربي",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("ع", fontSize = 14.sp, color = if (!isEnglish) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                        Switch(
                            checked = isEnglish,
                            onCheckedChange = onLanguageToggle,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        Text("EN", fontSize = 14.sp, color = if (isEnglish) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(16.dp))

                // Font Size Control
                Text(if (isEnglish) "Font Size: ${fontSize.toInt()}" else "حجم الخط: ${fontSize.toInt()}")
                Slider(
                    value = fontSize,
                    onValueChange = onFontSizeChange,
                    valueRange = 18f..48f,
                    steps = 30
                )

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(16.dp))

                // About section at the footer of settings
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "تطبيق القرآن الكريم بسيط ومفتوح المصدر، يهدف لتوفير تجربة قراءة مريحة مع ميزات التمرير التلقائي والعلامات المرجعية",
                        textAlign = TextAlign.Center,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Salmane Baba : المطور ", fontWeight = FontWeight.Bold, fontSize = 12.sp)

                    Text(
                        text = "salmanebaba@outlook.com",
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 12.sp,
                        modifier = Modifier.clickable {
                            val intent = Intent(Intent.ACTION_SENDTO).apply {
                                data = "mailto:salmanebaba@outlook.com".toUri()
                            }
                            context.startActivity(intent)
                        }
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Text(
                            text = "GitHub",
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 12.sp,
                            textDecoration = TextDecoration.Underline,
                            modifier = Modifier.clickable { uriHandler("https://github.com/salmanebaba") }
                        )
                        Text(
                            text = "LinkedIn",
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 12.sp,
                            textDecoration = TextDecoration.Underline,
                            modifier = Modifier.clickable { uriHandler("https://linkedin.com/in/salmanebaba") }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(if (isEnglish) "Close" else "إغلاق") }
        }
    )
}

@Composable
fun GoToDialog(surahList: List<SurahMetadata>, onDismiss: () -> Unit, onGo: (Int, Int) -> Unit, isEnglish: Boolean = false) {
    var expanded by remember { mutableStateOf(false) }
    var selectedSurah by remember { mutableStateOf(surahList.firstOrNull() ?: SurahMetadata(1, "Al-Fatihah", "", 7)) }
    var ayahInput by remember { mutableStateOf("1") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEnglish) "Go to Ayah" else "الذهاب إلى آية") },
        text = {
            Column {
                Box {
                    OutlinedTextField(
                        value = "${selectedSurah.number}. ${if (isEnglish && selectedSurah.englishName.isNotEmpty()) selectedSurah.englishName else selectedSurah.name}",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(if (isEnglish) "Select Surah" else "اختر السورة") },
                        trailingIcon = {
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clickable { expanded = true }
                    )
                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                        modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp)
                    ) {
                        surahList.forEach { surah ->
                            DropdownMenuItem(
                                text = {
                                    if (isEnglish && surah.englishName.isNotEmpty()) {
                                        Column {
                                            Text("${surah.number}. ${surah.englishName}")
                                            Text(surah.name, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                                        }
                                    } else {
                                        Text("${surah.number}. ${surah.name}")
                                    }
                                },
                                onClick = {
                                    selectedSurah = surah
                                    expanded = false
                                }
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = ayahInput,
                    onValueChange = { ayahInput = it.filter { c -> c.isDigit() } },
                    label = { Text(if (isEnglish) "Ayah number (1-${selectedSurah.ayahCount})" else "رقم الآية (1-${selectedSurah.ayahCount})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val a = ayahInput.toIntOrNull() ?: 1
                onGo(selectedSurah.number, a.coerceIn(1, selectedSurah.ayahCount))
            }) { Text(if (isEnglish) "Go" else "ذهاب") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isEnglish) "Cancel" else "إلغاء") }
        }
    )
}

@Composable
fun SpeedControlDialog(currentSpeed: Float, onSpeedChange: (Float) -> Unit, onDismiss: () -> Unit) {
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
fun BookmarksDialog(
    bookmarks: List<Bookmark>,
    onDismiss: () -> Unit,
    onSelect: (Bookmark) -> Unit,
    onDelete: (Bookmark) -> Unit,
    onRename: (Bookmark, String) -> Unit,
    isEnglish: Boolean = false
) {
    val dateFormat = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()) }
    var bookmarkToRename by remember { mutableStateOf<Bookmark?>(null) }
    var newName by remember { mutableStateOf("") }

    if (bookmarkToRename != null) {
        AlertDialog(
            onDismissRequest = { bookmarkToRename = null },
            title = { Text(if (isEnglish) "Rename Bookmark" else "إعادة تسمية العلامة") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text(if (isEnglish) "New name" else "الاسم الجديد") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    bookmarkToRename?.let { onRename(it, newName) }
                    bookmarkToRename = null
                }) { Text(if (isEnglish) "Save" else "حفظ") }
            },
            dismissButton = {
                TextButton(onClick = { bookmarkToRename = null }) { Text(if (isEnglish) "Cancel" else "إلغاء") }
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEnglish) "Bookmarks" else "العلامات المرجعية") },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 400.dp)) {
                items(bookmarks, key = { it.timestamp }) { bookmark ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(bookmark) }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(bookmark.surahName, fontWeight = FontWeight.Bold)
                            Text(
                                if (isEnglish)
                                    "Ayah ${bookmark.ayahIndex + 1} • ${dateFormat.format(Date(bookmark.timestamp))}"
                                else
                                    "الآية ${bookmark.ayahIndex + 1} • ${dateFormat.format(Date(bookmark.timestamp))}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        }
                        Row {
                            IconButton(onClick = {
                                bookmarkToRename = bookmark
                                newName = bookmark.surahName
                            }) {
                                Icon(Icons.Default.Edit, contentDescription = if (isEnglish) "Rename" else "تعديل", tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                            }
                            IconButton(onClick = { onDelete(bookmark) }) {
                                Icon(Icons.Default.Delete, contentDescription = if (isEnglish) "Delete" else "حذف", tint = Color.Red.copy(alpha = 0.6f))
                            }
                        }
                    }
                    HorizontalDivider()
                }
                if (bookmarks.isEmpty()) item { Text(if (isEnglish) "No bookmarks yet." else "لا توجد علامات مرجعية بعد.") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(if (isEnglish) "Close" else "إغلاق") } }
    )
}

// ==========================================
// 5. HELPER LOGIC (Clean Code)
// ==========================================

// --- KEEP SCREEN ON LOGIC ---
@Composable
fun KeepScreenOnHandler() {
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val activity = context as? Activity
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}

// --- DND LOGIC ---
@Composable
fun DndHandler(isDndOn: Boolean) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, isDndOn) {
        val observer = LifecycleEventObserver { _, event ->
            if (isDndOn) {
                when (event) {
                    Lifecycle.Event.ON_RESUME -> DndHelper.enableDnd(context)
                    Lifecycle.Event.ON_PAUSE -> DndHelper.disableDnd(context)
                    else -> {}
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (isDndOn) DndHelper.disableDnd(context)
        }
    }
}

object DndHelper {
    fun isPermissionGranted(context: Context): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return nm.isNotificationPolicyAccessGranted
    }

    fun requestPermission(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun enableDnd(context: Context) {
        if (isPermissionGranted(context)) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        }
    }

    fun disableDnd(context: Context) {
        if (isPermissionGranted(context)) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        }
    }
}

object BookmarkHelper {
    fun saveOrUpdateBookmark(context: Context, bookmark: Bookmark, oldTimestamp: Long?) {
        val prefs = context.getSharedPreferences("SimpleQuranData", Context.MODE_PRIVATE)
        val gson = Gson()
        val list = getBookmarks(context).toMutableList()

        if (oldTimestamp != null) {
            list.removeAll { it.timestamp == oldTimestamp }
        }

        list.add(0, bookmark)
        prefs.edit { putString("bookmarks_list", gson.toJson(list)) }
    }

    fun deleteBookmark(context: Context, bookmark: Bookmark) {
        val prefs = context.getSharedPreferences("SimpleQuranData", Context.MODE_PRIVATE)
        val gson = Gson()
        val list = getBookmarks(context).toMutableList()
        list.removeAll { it.timestamp == bookmark.timestamp }
        prefs.edit { putString("bookmarks_list", gson.toJson(list)) }
    }

    fun renameBookmark(context: Context, bookmark: Bookmark, newName: String) {
        val prefs = context.getSharedPreferences("SimpleQuranData", Context.MODE_PRIVATE)
        val gson = Gson()
        val list = getBookmarks(context).toMutableList()
        val index = list.indexOfFirst { it.timestamp == bookmark.timestamp }
        if (index != -1) {
            list[index] = list[index].copy(surahName = newName)
            prefs.edit { putString("bookmarks_list", gson.toJson(list)) }
        }
    }

    fun getBookmarks(context: Context): List<Bookmark> {
        val prefs = context.getSharedPreferences("SimpleQuranData", Context.MODE_PRIVATE)
        val json = prefs.getString("bookmarks_list", "[]")
        return try {
            val type = object : TypeToken<List<Bookmark>>() {}.type
            Gson().fromJson(json, type) ?: emptyList()
        } catch (_: Exception) { emptyList() }
    }
}

// --- STRING & FORMATTING LOGIC ---
object StringUtils {
    fun formatRelativeTime(timestamp: Long): String {
        if (timestamp == 0L) return ""
        val diff = System.currentTimeMillis() - timestamp
        val seconds = diff / 1000
        val minutes = seconds / 60
        val hours = minutes / 60
        val days = hours / 24

        return when {
            days > 0 -> "$days يوم مضى"
            hours > 0 -> "$hours ساعة مضت"
            minutes > 0 -> "$minutes دقيقة مضت"
            else -> "الآن"
        }
    }

    fun formatRelativeTimeEn(timestamp: Long): String {
        if (timestamp == 0L) return ""
        val diff = System.currentTimeMillis() - timestamp
        val seconds = diff / 1000
        val minutes = seconds / 60
        val hours = minutes / 60
        val days = hours / 24

        return when {
            days > 0 -> "$days day${if (days > 1) "s" else ""} ago"
            hours > 0 -> "$hours hour${if (hours > 1) "s" else ""} ago"
            minutes > 0 -> "$minutes min ago"
            else -> "just now"
        }
    }

    fun getHizbText(quarterIndex: Int, isEnglish: Boolean): String {
        if (quarterIndex == 0) return ""
        val hizb = ((quarterIndex - 1) / 4) + 1
        val remainder = (quarterIndex - 1) % 4
        val fraction = when (remainder) {
            1 -> "1/4"
            2 -> "1/2"
            3 -> "3/4"
            else -> ""
        }
        return if (isEnglish) {
            if (fraction.isNotEmpty()) "Hizb $hizb | $fraction" else "Hizb $hizb"
        } else {
            if (fraction.isNotEmpty()) " ح $hizb | $fraction" else "$hizb ح"
        }
    }

    fun getHizbNotificationText(quarterIndex: Int, isEnglish: Boolean): String {
        if (quarterIndex == 0) return ""
        val hizb = ((quarterIndex - 1) / 4) + 1
        val remainder = (quarterIndex - 1) % 4
        return if (isEnglish) {
            when (remainder) {
                0 -> "Start of Hizb $hizb"
                1 -> "First Quarter - Hizb $hizb"
                2 -> "Half - Hizb $hizb"
                3 -> "Third Quarter - Hizb $hizb"
                else -> ""
            }
        } else {
            when (remainder) {
                0 -> "بداية الحزب $hizb"
                1 -> "الربع الأول - الحزب $hizb"
                2 -> "النصف - الحزب $hizb"
                3 -> "الربع الثالث - الحزب $hizb"
                else -> ""
            }
        }
    }

    fun buildSingleAyahText(text: String, number: Int) = buildAnnotatedString {
        append(text)
        withStyle(style = SpanStyle(color = Color(0xFFB48E43))) {
            append(" \uFD3F$number\uFD3E")
        }
    }
}