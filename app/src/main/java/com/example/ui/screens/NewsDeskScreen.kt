package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.BackgroundPreset
import com.example.data.CustomPresentationStyle
import com.example.data.NewsArticle
import com.example.data.NewsCategoryFilter
import com.example.data.NewsLanguage
import com.example.data.PresentationStyle
import com.example.data.ResearchBrief
import com.example.data.ShortsLengthPreset
import com.example.data.TamilRegister
import com.example.data.TrendInsight
import com.example.data.UiState
import com.example.data.VideoFormatMode
import com.example.data.YouTubeHookStyle
import com.example.data.YouTubeTrendEngine
import com.example.ui.components.CustomStyleEditorDialog
import com.example.ui.components.ImportUrlDialog
import com.example.ui.components.LiveSignalBadge
import com.example.ui.components.ResearchBriefModalSheet
import com.example.ui.components.StudioAsyncBanner
import com.example.ui.components.StudioEmptyState
import com.example.ui.components.StudioSectionHeader
import com.example.ui.components.presetDrawableRes
import com.example.ui.theme.BroadcastRed
import com.example.ui.theme.CaptionAmber
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.StudioGreen
import com.example.ui.theme.VoiceCyan
import com.example.ui.theme.scriptFontFamilyFor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewsDeskScreen(
    newsState: UiState<List<NewsArticle>>,
    selectedLanguage: NewsLanguage,
    selectedCategoryFilter: NewsCategoryFilter,
    isGenerating: Boolean,
    isResearching: Boolean,
    isImportingSource: Boolean,
    researchBrief: ResearchBrief?,
    customStyles: List<CustomPresentationStyle>,
    defaultTamilRegister: TamilRegister,
    channelHandle: String,
    onLanguageChange: (NewsLanguage) -> Unit,
    onSelectCategoryFilter: (NewsCategoryFilter) -> Unit,
    onSearchNews: (String) -> Unit,
    onImportUrl: (String) -> Unit,
    onImportDocument: (Uri) -> Unit,
    onResearchSources: (topic: String, sources: List<NewsArticle>, outputLanguage: NewsLanguage) -> Unit,
    onClearResearchBrief: () -> Unit,
    onSaveCustomStyle: (CustomPresentationStyle) -> Unit,
    onRefresh: () -> Unit,
    onCheckForUpdate: () -> Unit = {},
    onGenerateProScript: (
        headline: String,
        summary: String,
        sourceName: String,
        sourceUrl: String,
        category: String,
        outputLanguage: NewsLanguage,
        presentationStyle: PresentationStyle,
        customStyle: CustomPresentationStyle?,
        tamilRegister: TamilRegister,
        targetSeconds: Int,
        formatMode: VideoFormatMode,
        researchBrief: ResearchBrief?,
        sourceAuthor: String,
        sourcePublishedLabel: String,
        sourceImageUrl: String,
        sourceImageCredit: String
    ) -> Unit,
    onGenerateBilingualTwin: (
        headline: String,
        summary: String,
        sourceName: String,
        sourceUrl: String,
        category: String,
        presentationStyle: PresentationStyle,
        customStyle: CustomPresentationStyle?,
        tamilRegister: TamilRegister,
        targetSeconds: Int,
        formatMode: VideoFormatMode,
        researchBrief: ResearchBrief?,
        sourceAuthor: String,
        sourcePublishedLabel: String,
        sourceImageUrl: String,
        sourceImageCredit: String
    ) -> Unit,
    onGenerateNewsline: (
        articles: List<NewsArticle>,
        outputLanguage: NewsLanguage,
        targetSeconds: Int,
        hookStyle: YouTubeHookStyle
    ) -> Unit = { _, _, _, _ -> }
) {
    var showCustomComposer by remember { mutableStateOf(false) }
    var showUrlImportDialog by remember { mutableStateOf(false) }
    var showCustomStyleDialog by remember { mutableStateOf(false) }
    var targetOutputLang by remember { mutableStateOf(selectedLanguage) }
    var sortByTrend by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedHookStyle by remember { mutableStateOf(YouTubeHookStyle.AUTO) }
    var selectedMode by remember { mutableStateOf(VideoFormatMode.SHORT) }
    var selectedLength by remember { mutableStateOf(ShortsLengthPreset.SHORT_60) }
    var selectedStyle by remember { mutableStateOf(PresentationStyle.TAMIL_NEWS_BULLETIN) }
    var selectedRegister by remember(defaultTamilRegister) { mutableStateOf(defaultTamilRegister) }
    var createBilingualTwin by remember { mutableStateOf(false) }
    var multiSelectMode by remember { mutableStateOf(false) }
    val selectedIds = remember { mutableStateListOf<String>() }

    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportDocument(uri)
    }

    val activeCustomStyle = customStyles.firstOrNull()
    val allArticles = (newsState as? UiState.Success)?.data.orEmpty()
    val selectedSources = allArticles.filter { it.id in selectedIds }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                // Hero Newsroom Banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                ) {
                    StudioAsyncBanner(
                        drawableRes = R.drawable.img_studio_hero,
                        contentDescription = "NewsReel Studio news desk banner",
                        aspectRatio = 16f / 8.0f
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xEB0B0E14), Color(0x990B0E14), Color(0x330B0E14))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .matchParentSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LiveSignalBadge(label = "Discover & Research")
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = onCheckForUpdate,
                                    modifier = Modifier.testTag("check_update_banner_button")
                                ) {
                                    Icon(Icons.Filled.SystemUpdate, contentDescription = "Check for app updates", tint = CaptionAmber)
                                }
                                IconButton(
                                    onClick = onRefresh,
                                    modifier = Modifier.testTag("refresh_news_button")
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh live news", tint = InkPrimary)
                                }
                            }
                        }
                        Column {
                            Text(
                                text = "NEWS DISCOVERY &\nFACT VERIFICATION",
                                style = MaterialTheme.typography.headlineMedium,
                                color = InkPrimary
                            )
                            Text(
                                text = "$channelHandle • 11 categories, URL/PDF import & 9-W/H research",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkPrimary.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Search + URL + PDF/Doc Import Bar
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search topic, ISRO, TN politics, AI…") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("news_search_input")
                        )
                        Button(
                            onClick = { onSearchNews(searchQuery) },
                            enabled = searchQuery.isNotBlank() && !isImportingSource,
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("news_search_button")
                        ) {
                            Text("Search")
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showUrlImportDialog = true },
                            enabled = !isImportingSource,
                            modifier = Modifier.height(48.dp).testTag("import_url_button")
                        ) {
                            Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Paste URL")
                        }
                        OutlinedButton(
                            onClick = {
                                docPicker.launch(arrayOf("application/pdf", "text/plain", "text/markdown"))
                            },
                            enabled = !isImportingSource,
                            modifier = Modifier.height(48.dp).testTag("import_pdf_button")
                        ) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Upload PDF / Doc")
                        }
                        OutlinedButton(
                            onClick = {
                                multiSelectMode = !multiSelectMode
                                if (!multiSelectMode) selectedIds.clear()
                            },
                            modifier = Modifier.height(48.dp).testTag("toggle_multi_source_button")
                        ) {
                            Icon(Icons.Filled.Verified, contentDescription = null, tint = if (multiSelectMode) StudioGreen else VoiceCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (multiSelectMode) "Select: ON (${selectedIds.size})" else "Multi-Source Select")
                        }
                    }
                }
            }

            // Multi-Source Research CTA
            if (multiSelectMode && selectedSources.isNotEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${selectedSources.size} source(s) selected for fact-check research",
                                style = MaterialTheme.typography.titleSmall,
                                color = CaptionAmber
                            )
                            Button(
                                onClick = {
                                    onResearchSources(
                                        selectedSources.first().title,
                                        selectedSources,
                                        targetOutputLang
                                    )
                                },
                                enabled = !isResearching,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("research_selected_sources_button")
                            ) {
                                if (isResearching) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Verifying Facts Across Sources…")
                                } else {
                                    Icon(Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Research & Verify Facts (9-W/H)")
                                }
                            }
                        }
                    }
                }
            }

            // Language + 11 Category Chips
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NewsLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = selectedLanguage == lang,
                                onClick = {
                                    onLanguageChange(lang)
                                    targetOutputLang = lang
                                },
                                label = {
                                    Text(
                                        text = lang.shortLabel,
                                        fontFamily = scriptFontFamilyFor(lang.shortLabel)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = InkPrimary
                                ),
                                modifier = Modifier.testTag("lang_chip_${lang.name.lowercase()}")
                            )
                        }
                        FilterChip(
                            selected = sortByTrend,
                            onClick = { sortByTrend = !sortByTrend },
                            leadingIcon = {
                                Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(if (sortByTrend) "Trend Rank: ON" else "Latest Order") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CaptionAmber,
                                selectedLabelColor = Color(0xFF0B0E14)
                            ),
                            modifier = Modifier.testTag("trend_sort_toggle_chip")
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        NewsCategoryFilter.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedCategoryFilter == cat,
                                onClick = { onSelectCategoryFilter(cat) },
                                label = { Text(cat.label) },
                                modifier = Modifier.testTag("category_chip_${cat.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // Production Format, 10 Presentation Styles, Tamil Register & Bilingual Twin Controls
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Script Style, Format & Voice Register",
                            style = MaterialTheme.typography.labelLarge,
                            color = CaptionAmber
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VideoFormatMode.entries.forEach { mode ->
                                val selectedColor = when (mode) {
                                    VideoFormatMode.FULL -> VoiceCyan
                                    VideoFormatMode.NEWSLINE -> CaptionAmber
                                    VideoFormatMode.SHORT -> BroadcastRed
                                }
                                val selectedInk = if (mode == VideoFormatMode.SHORT) InkPrimary else Color(0xFF04141A)
                                FilterChip(
                                    selected = selectedMode == mode,
                                    onClick = {
                                        selectedMode = mode
                                        selectedLength = ShortsLengthPreset.presetsFor(mode).first()
                                    },
                                    label = { Text(mode.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = selectedColor,
                                        selectedLabelColor = selectedInk
                                    ),
                                    modifier = Modifier.testTag("format_mode_${mode.code.lowercase()}")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ShortsLengthPreset.presetsFor(selectedMode).forEach { preset ->
                                FilterChip(
                                    selected = selectedLength == preset,
                                    onClick = { selectedLength = preset },
                                    label = { Text(preset.label) }
                                )
                            }
                        }

                        Text("Presentation Style (10+ Original Styles)", style = MaterialTheme.typography.labelSmall, color = VoiceCyan)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PresentationStyle.entries.forEach { style ->
                                FilterChip(
                                    selected = selectedStyle == style,
                                    onClick = {
                                        selectedStyle = style
                                        if (style == PresentationStyle.CUSTOM && activeCustomStyle == null) {
                                            showCustomStyleDialog = true
                                        }
                                    },
                                    label = {
                                        Text(if (style == PresentationStyle.CUSTOM && activeCustomStyle != null) activeCustomStyle.name else style.label)
                                    },
                                    modifier = Modifier.testTag("style_chip_${style.name.lowercase()}")
                                )
                            }
                            FilterChip(
                                selected = false,
                                onClick = { showCustomStyleDialog = true },
                                label = { Text("Edit Custom Style") }
                            )
                        }

                        Text("Tamil Narration Style & Bilingual Twins", style = MaterialTheme.typography.labelSmall, color = VoiceCyan)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TamilRegister.entries.forEach { reg ->
                                FilterChip(
                                    selected = selectedRegister == reg,
                                    onClick = { selectedRegister = reg },
                                    label = { Text(reg.label) }
                                )
                            }
                            FilterChip(
                                selected = createBilingualTwin,
                                onClick = { createBilingualTwin = !createBilingualTwin },
                                leadingIcon = {
                                    Icon(Icons.Filled.Translate, contentDescription = null, modifier = Modifier.size(15.dp))
                                },
                                label = { Text(if (createBilingualTwin) "Twin: Tamil + EN ON" else "1-Click Twin (TA+EN)") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = StudioGreen,
                                    selectedLabelColor = Color(0xFF04140A)
                                ),
                                modifier = Modifier.testTag("bilingual_twin_chip")
                            )
                        }
                    }
                }
            }

            if (allArticles.isNotEmpty()) {
                item {
                    val bulletinSeconds = if (selectedMode == VideoFormatMode.NEWSLINE) selectedLength.seconds else ShortsLengthPreset.NEWSLINE_300.seconds
                    val storyCount = minOf(allArticles.size, 7)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Daily Newsline Bulletin (4–6 min)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CaptionAmber
                                )
                                Surface(
                                    color = StudioGreen.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "AD-SAFE • YPP",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StudioGreen,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Combines top $storyCount live headlines into one ${bulletinSeconds / 60}-min newsroom report with chapters & source citations.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Button(
                                onClick = {
                                    onGenerateNewsline(
                                        allArticles,
                                        targetOutputLang,
                                        bulletinSeconds,
                                        selectedHookStyle
                                    )
                                },
                                enabled = !isGenerating,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CaptionAmber,
                                    contentColor = Color(0xFF0B0E14)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("build_newsline_bulletin_button")
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Build ${bulletinSeconds / 60}-Min Newsline ($storyCount Headlines)")
                            }
                        }
                    }
                }
            }

            if (isGenerating || isImportingSource) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), color = CaptionAmber, strokeWidth = 2.5.dp)
                            Column {
                                Text(
                                    text = when {
                                        isImportingSource -> "Extracting article text & verifying source…"
                                        createBilingualTwin -> "Writing 8-Part Tamil + English Twin Scripts…"
                                        else -> "Writing 8-Part ${selectedStyle.label} Script…"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Opening Hook (A) → Deep Context (F) → Watchpoints (G) → Subscribe Takeaway (H)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item {
                StudioSectionHeader(
                    title = if (selectedCategoryFilter == NewsCategoryFilter.ALL) "Live Headlines" else "${selectedCategoryFilter.label} Headlines",
                    subtitle = if (multiSelectMode) "Tap cards to select multiple sources for 9-W/H verification" else "Tap any story to build an 8-part script"
                )
            }

            when (newsState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = BroadcastRed)
                                Spacer(Modifier.height(12.dp))
                                Text("Fetching live Tamil & English feeds…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        StudioEmptyState(
                            icon = Icons.Filled.Newspaper,
                            title = "Could not load live feeds",
                            subtitle = "${newsState.message}\nYou can paste a URL, upload a PDF/Doc, or tap + to enter a topic."
                        )
                    }
                }
                is UiState.Success -> {
                    if (newsState.data.isEmpty()) {
                        item {
                            StudioEmptyState(
                                icon = Icons.Filled.Newspaper,
                                title = "No stories found",
                                subtitle = "Try another category, search term, or import a URL/PDF above."
                            )
                        }
                    } else {
                        val ranked = if (sortByTrend) {
                            YouTubeTrendEngine.rankArticlesByTrend(newsState.data)
                        } else {
                            newsState.data.map { it to YouTubeTrendEngine.analyzeArticle(it) }
                        }
                        items(ranked, key = { it.first.id }) { (article, insight) ->
                            val isSelectedForResearch = article.id in selectedIds
                            NewsArticleCard(
                                article = article,
                                insight = insight,
                                selectedMode = selectedMode,
                                selectedLengthLabel = selectedLength.label,
                                isGenerating = isGenerating,
                                multiSelectMode = multiSelectMode,
                                isSelected = isSelectedForResearch,
                                isBilingualTwin = createBilingualTwin,
                                onToggleSelect = {
                                    if (isSelectedForResearch) selectedIds.remove(article.id)
                                    else selectedIds.add(article.id)
                                },
                                onCreateShort = {
                                    val chosenLength = selectedLength.seconds.coerceAtLeast(selectedMode.minSeconds)
                                    if (createBilingualTwin) {
                                        onGenerateBilingualTwin(
                                            article.title,
                                            article.summary,
                                            article.source,
                                            article.link,
                                            article.category,
                                            selectedStyle,
                                            activeCustomStyle,
                                            selectedRegister,
                                            chosenLength,
                                            selectedMode,
                                            researchBrief,
                                            article.author,
                                            article.publishedLabel,
                                            article.imageUrl,
                                            article.imageCredit
                                        )
                                    } else {
                                        onGenerateProScript(
                                            article.title,
                                            article.summary,
                                            article.source,
                                            article.link,
                                            article.category,
                                            targetOutputLang,
                                            selectedStyle,
                                            activeCustomStyle,
                                            selectedRegister,
                                            chosenLength,
                                            selectedMode,
                                            researchBrief,
                                            article.author,
                                            article.publishedLabel,
                                            article.imageUrl,
                                            article.imageCredit
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showCustomComposer = true },
            containerColor = MaterialTheme.colorScheme.secondary,
            contentColor = MaterialTheme.colorScheme.onSecondary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("custom_story_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Enter topic or paste text")
        }
    }

    if (researchBrief != null) {
        ResearchBriefModalSheet(
            brief = researchBrief,
            isGenerating = isGenerating,
            onDismiss = onClearResearchBrief,
            onBuildSingleScript = {
                val chosenLength = selectedLength.seconds.coerceAtLeast(selectedMode.minSeconds)
                val firstSrc = researchBrief.sources.firstOrNull()
                onGenerateProScript(
                    researchBrief.topic,
                    researchBrief.whatHappened + "\n" + researchBrief.deepExplanationSummary(),
                    firstSrc?.publisher ?: "Multi-Source Research",
                    firstSrc?.url.orEmpty(),
                    selectedCategoryFilter.label,
                    targetOutputLang,
                    selectedStyle,
                    activeCustomStyle,
                    selectedRegister,
                    chosenLength,
                    selectedMode,
                    researchBrief,
                    "",
                    "Verified Brief",
                    "",
                    ""
                )
                onClearResearchBrief()
            },
            onBuildBilingualTwin = {
                val chosenLength = selectedLength.seconds.coerceAtLeast(selectedMode.minSeconds)
                val firstSrc = researchBrief.sources.firstOrNull()
                onGenerateBilingualTwin(
                    researchBrief.topic,
                    researchBrief.whatHappened + "\n" + researchBrief.deepExplanationSummary(),
                    firstSrc?.publisher ?: "Multi-Source Research",
                    firstSrc?.url.orEmpty(),
                    selectedCategoryFilter.label,
                    selectedStyle,
                    activeCustomStyle,
                    selectedRegister,
                    chosenLength,
                    selectedMode,
                    researchBrief,
                    "",
                    "Verified Brief",
                    "",
                    ""
                )
                onClearResearchBrief()
            }
        )
    }

    if (showUrlImportDialog) {
        ImportUrlDialog(
            isLoading = isImportingSource,
            onDismiss = { showUrlImportDialog = false },
            onImport = { url ->
                showUrlImportDialog = false
                onImportUrl(url)
            }
        )
    }

    if (showCustomStyleDialog) {
        CustomStyleEditorDialog(
            existing = activeCustomStyle,
            onDismiss = { showCustomStyleDialog = false },
            onSave = {
                onSaveCustomStyle(it)
                selectedStyle = PresentationStyle.CUSTOM
            }
        )
    }

    if (showCustomComposer) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var headline by remember { mutableStateOf("") }
        var details by remember { mutableStateOf("") }
        var category by remember { mutableStateOf(selectedCategoryFilter.label) }
        var outLang by remember { mutableStateOf(selectedLanguage) }

        ModalBottomSheet(
            onDismissRequest = { showCustomComposer = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.EditNote, contentDescription = null, tint = CaptionAmber)
                    Text("Enter Topic or Paste Text", style = MaterialTheme.typography.headlineSmall)
                }

                OutlinedTextField(
                    value = headline,
                    onValueChange = { headline = it },
                    label = { Text("Topic or Headline (Tamil or English)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("custom_headline_input")
                )

                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    label = { Text("Facts, notes, or pasted article text") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth().testTag("custom_details_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NewsLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = outLang == lang,
                            onClick = { outLang = lang },
                            label = { Text(lang.shortLabel) }
                        )
                    }
                }

                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        if (headline.isNotBlank()) {
                            showCustomComposer = false
                            val chosenLength = selectedLength.seconds.coerceAtLeast(selectedMode.minSeconds)
                            if (createBilingualTwin) {
                                onGenerateBilingualTwin(
                                    headline.trim(),
                                    details.trim().ifBlank { headline.trim() },
                                    "Creator Topic",
                                    "",
                                    category.trim().ifBlank { "Breaking" },
                                    selectedStyle,
                                    activeCustomStyle,
                                    selectedRegister,
                                    chosenLength,
                                    selectedMode,
                                    researchBrief,
                                    "",
                                    "Just now",
                                    "",
                                    ""
                                )
                            } else {
                                onGenerateProScript(
                                    headline.trim(),
                                    details.trim().ifBlank { headline.trim() },
                                    "Creator Topic",
                                    "",
                                    category.trim().ifBlank { "Breaking" },
                                    outLang,
                                    selectedStyle,
                                    activeCustomStyle,
                                    selectedRegister,
                                    chosenLength,
                                    selectedMode,
                                    researchBrief,
                                    "",
                                    "Just now",
                                    "",
                                    ""
                                )
                            }
                        }
                    },
                    enabled = headline.isNotBlank() && !isGenerating,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("generate_custom_short_button")
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (createBilingualTwin) "Generate Tamil + EN Twins" else "Generate 8-Part ${selectedStyle.label}")
                }
            }
        }
    }
}

private fun ResearchBrief.deepExplanationSummary(): String =
    listOf(background, consequences, verifiedFacts.joinToString("; ")).filter { it.isNotBlank() }.joinToString("\n")

@Composable
private fun NewsArticleCard(
    article: NewsArticle,
    insight: TrendInsight,
    selectedMode: VideoFormatMode,
    selectedLengthLabel: String,
    isGenerating: Boolean,
    multiSelectMode: Boolean,
    isSelected: Boolean,
    isBilingualTwin: Boolean,
    onToggleSelect: () -> Unit,
    onCreateShort: () -> Unit
) {
    val context = LocalContext.current
    val langColor = if (article.language == NewsLanguage.TAMIL) CaptionAmber else VoiceCyan
    val trendColor = when (insight.tier) {
        "VIRAL" -> BroadcastRed
        "RISING" -> CaptionAmber
        else -> StudioGreen
    }
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.surfaceContainer
        ),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !isGenerating) {
                if (multiSelectMode) onToggleSelect() else onCreateShort()
            }
            .testTag("news_article_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (multiSelectMode) {
                        Icon(
                            imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                            contentDescription = if (isSelected) "Selected for research" else "Select for research",
                            tint = if (isSelected) StudioGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Surface(color = langColor.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                        Text(
                            text = article.language.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = langColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    Surface(color = trendColor.copy(alpha = 0.18f), shape = RoundedCornerShape(6.dp)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = trendColor, modifier = Modifier.size(12.dp))
                            Text(text = "${insight.tier} ${insight.score}", style = MaterialTheme.typography.labelSmall, color = trendColor)
                        }
                    }
                    Text(
                        text = article.source,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = article.publishedLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                val catLower = "${article.category} ${article.title}".lowercase()
                val bgPreset = when {
                    "sport" in catLower || "cricket" in catLower || "ipl" in catLower -> BackgroundPreset.SPORTS
                    "cinema" in catLower || "movie" in catLower -> BackgroundPreset.CINEMA
                    "business" in catLower || "gold" in catLower || "rbi" in catLower -> BackgroundPreset.BUSINESS
                    "tech" in catLower || "ai" in catLower || "isro" in catLower -> BackgroundPreset.TECH
                    else -> BackgroundPreset.BREAKING
                }
                val fallbackRes = presetDrawableRes(bgPreset)
                val fallbackPainter = painterResource(fallbackRes)
                val hasLiveImage = article.imageUrl.startsWith("https://")
                Box(modifier = Modifier.size(width = 74.dp, height = 88.dp)) {
                    AsyncImage(
                        model = if (hasLiveImage) article.imageUrl else fallbackRes,
                        contentDescription = "${article.source} news image",
                        placeholder = fallbackPainter,
                        error = fallbackPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp))
                    )
                    if (hasLiveImage) {
                        Surface(
                            color = Color(0xCC0B0E14),
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier.align(Alignment.BottomStart).padding(4.dp)
                        ) {
                            Text(
                                text = "LIVE PHOTO",
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioGreen,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = article.title,
                        fontFamily = scriptFontFamilyFor(article.title),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (article.summary.isNotBlank() && article.summary != article.title) {
                        Text(
                            text = article.summary,
                            fontFamily = scriptFontFamilyFor(article.summary),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Source: ${article.source}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${article.publishedLabel} • ${article.category}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (article.link.startsWith("https://")) {
                        IconButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(article.link)))
                                }
                            },
                            modifier = Modifier.testTag("open_article_source_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = "Open original article source",
                                tint = VoiceCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${insight.recommendedHook.shortLabel} hook • ${insight.recommendedLength.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = VoiceCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Filled.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(12.dp))
                        Text("Best post: ${insight.bestPostingSlot}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onCreateShort,
                    enabled = !isGenerating,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.height(48.dp).testTag("create_short_from_article_button")
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = "Generate Script", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = when {
                            isBilingualTwin -> "Make TA+EN"
                            selectedMode != VideoFormatMode.SHORT -> "Make $selectedLengthLabel"
                            else -> "Make Script"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
