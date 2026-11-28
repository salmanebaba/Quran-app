package com.salmane.quran

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.viewmodel.compose.viewModel
import com.salmane.quran.ui.theme.QuranTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
                onDelete = viewModel::deleteBookmark,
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
                    readingAyahIndex = viewModel.targetScrollIndex,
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
