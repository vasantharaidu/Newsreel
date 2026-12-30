package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.BackgroundPreset
import com.example.data.CustomPresentationStyle
import com.example.data.NewsArticle
import com.example.data.NewsCategoryFilter
import com.example.data.NewsLanguage
import com.example.data.NewsSourceFilter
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
import com.example.ui.components.ResearchBriefModalSheet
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
    selectedSourceFilter: NewsSourceFilter = NewsSourceFilter.ALL,
    isGenerating: Boolean,
    isResearching: Boolean,
    isImportingSource: Boolean,
    researchBrief: ResearchBrief?,
    customStyles: List<CustomPresentationStyle>,
    defaultTamilRegister: TamilRegister,
    channelHandle: String,
    onLanguageChange: (NewsLanguage) -> Unit,
    onSelectCategoryFilter: (NewsCategoryFilter) -> Unit,
    onSelectSourceFilter: (NewsSourceFilter) -> Unit = {},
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
    var showFormatOptions by remember { mutableStateOf(false) }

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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Compact Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StudioSectionHeader(
                        title = "Pick a News Story",
                        subtitle = "$channelHandle • Tap any headline to create your video script",
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("refresh_news_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh live news", tint = InkPrimary)
                    }
                }
            }

            // Search + Quick Actions Bar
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
                            placeholder = { Text("Search topic, ISRO, TN news, AI…") },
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
                            Text("Go")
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
                            Text("Paste Link")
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
                            Text("PDF / Doc")
                        }
                        OutlinedButton(
                            onClick = {
                                multiSelectMode = !multiSelectMode
                                if (!multiSelectMode) selectedIds.clear()
                            },
                            modifier = Modifier.height(48.dp).testTag("toggle_multi_source_button")
                        ) {
                            Icon(
                                Icons.Filled.Verified,
                                contentDescription = null,
                                tint = if (multiSelectMode) StudioGreen else VoiceCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (multiSelectMode) "Fact Check (${selectedIds.size})" else "Fact Check")
                        }
                    }
                }
            }

            // Multi-Source Research CTA (shown only when selecting)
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
                                text = "${selectedSources.size} story selected for cross-check",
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
                                    Text("Verifying Facts…")
                                } else {
                                    Icon(Icons.Filled.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Verify Facts & Build Brief")
                                }
                            }
                        }
                    }
                }
            }

            // Language & Category Filter Chips
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                            label = { Text(if (sortByTrend) "Trending" else "Latest") },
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
                        NewsSourceFilter.entries.forEach { src ->
                            FilterChip(
                                selected = selectedSourceFilter == src,
                                onClick = { onSelectSourceFilter(src) },
                                label = { Text(src.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VoiceCyan,
                                    selectedLabelColor = Color(0xFF04141A)
                                ),
                                modifier = Modifier.testTag("source_chip_${src.name.lowercase()}")
                            )
                        }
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

            // Collapsible Format, Length & Presentation Style Summary Bar (keeps headlines above the fold!)
            item {
                val activeStyleName = if (selectedStyle == PresentationStyle.CUSTOM && activeCustomStyle != null) {
                    activeCustomStyle.name
                } else {
                    selectedStyle.label
                }
                val twinBadge = if (createBilingualTwin) " • TA+EN" else ""
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showFormatOptions = !showFormatOptions }
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Tune, contentDescription = null, tint = CaptionAmber, modifier = Modifier.size(18.dp))
                                Column {
                                    Text(
                                        text = "${selectedMode.label} (${selectedLength.label}) • $activeStyleName$twinBadge",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Tap to change video length, style or build daily bulletin",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Icon(
                                imageVector = if (showFormatOptions) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (showFormatOptions) "Hide video options" else "Customize video options",
                                tint = CaptionAmber
                            )
                        }

                        AnimatedVisibility(visible = showFormatOptions) {
                            Column(
                                modifier = Modifier.padding(top = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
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

                                Text("Presentation Style", style = MaterialTheme.typography.labelSmall, color = VoiceCyan)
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
                                        label = { Text("Custom Style") }
                                    )
                                }

                                Text("Language Tone & Bilingual Twin", style = MaterialTheme.typography.labelSmall, color = VoiceCyan)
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
                                        label = { Text(if (createBilingualTwin) "Twin: TA + EN ON" else "Create TA + EN Twin") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = StudioGreen,
                                            selectedLabelColor = Color(0xFF04140A)
                                        ),
                                        modifier = Modifier.testTag("bilingual_twin_chip")
                                    )
                                }

                                if (allArticles.isNotEmpty()) {
                                    val bulletinSeconds = if (selectedMode == VideoFormatMode.NEWSLINE) selectedLength.seconds else ShortsLengthPreset.NEWSLINE_300.seconds
                                    val storyCount = minOf(allArticles.size, 7)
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
                                        Text("Build ${bulletinSeconds / 60}-Min Bulletin ($storyCount Stories)")
                                    }
                                }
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
                                        isImportingSource -> "Extracting story details…"
                                        createBilingualTwin -> "Writing Tamil + English Twin Scripts…"
                                        else -> "Writing ${selectedStyle.label} Script…"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Opening your Video Studio automatically once ready",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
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
                                Text("Loading live headlines…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        StudioEmptyState(
                            icon = Icons.Filled.Newspaper,
                            title = "Could not load live feeds",
                            subtitle = "${newsState.message}\nYou can paste a link, upload a PDF, or tap + to write a topic."
                        )
                    }
                }
                is UiState.Success -> {
                    if (newsState.data.isEmpty()) {
                        item {
                            StudioEmptyState(
                                icon = Icons.Filled.Newspaper,
                                title = "No stories found",
                                subtitle = "Try another category, search term, or tap + to enter your own story."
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
            Icon(Icons.Filled.Add, contentDescription = "Write custom topic or paste text")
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
                    Text("Write Topic or Paste Story", style = MaterialTheme.typography.headlineSmall)
                }

                OutlinedTextField(
                    value = headline,
                    onValueChange = { headline = it },
                    label = { Text("Headline or Topic (Tamil or English)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("custom_headline_input")
                )

                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    label = { Text("Notes or pasted news details") },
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
                    Text(if (createBilingualTwin) "Generate Tamil + EN Twins" else "Create Script")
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
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (multiSelectMode) {
                        Icon(
                            imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                            contentDescription = if (isSelected) "Selected for fact check" else "Select for fact check",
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
                        text = "${article.source} • ${article.publishedLabel}",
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
                            contentDescription = "Read original article",
                            tint = VoiceCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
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
                AsyncImage(
                    model = if (hasLiveImage) article.imageUrl else fallbackRes,
                    contentDescription = "${article.source} story image",
                    placeholder = fallbackPainter,
                    error = fallbackPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 84.dp, height = 84.dp)
                )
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
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
                    Text(
                        text = "${article.category} • Best post ${insight.bestPostingSlot}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onCreateShort,
                    enabled = !isGenerating,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.height(48.dp).testTag("create_short_from_article_button")
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = when {
                            isBilingualTwin -> "Make TA+EN"
                            selectedMode != VideoFormatMode.SHORT -> "Use Story ($selectedLengthLabel)"
                            else -> "Use Story + Photo"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
