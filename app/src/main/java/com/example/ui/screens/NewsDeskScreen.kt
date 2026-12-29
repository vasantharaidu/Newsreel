package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.example.data.BackgroundPreset
import com.example.data.NewsArticle
import com.example.data.NewsLanguage
import com.example.data.ShortsLengthPreset
import com.example.data.TrendInsight
import com.example.data.UiState
import com.example.data.YouTubeHookStyle
import com.example.data.YouTubeTrendEngine
import com.example.ui.components.LiveSignalBadge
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
    isGenerating: Boolean,
    channelHandle: String,
    onLanguageChange: (NewsLanguage) -> Unit,
    onRefresh: () -> Unit,
    onGenerateShort: (
        headline: String,
        summary: String,
        sourceName: String,
        sourceUrl: String,
        category: String,
        outputLanguage: NewsLanguage,
        targetSeconds: Int,
        hookStyle: YouTubeHookStyle
    ) -> Unit
) {
    var showCustomComposer by remember { mutableStateOf(false) }
    var targetOutputLang by remember { mutableStateOf(selectedLanguage) }
    var sortByTrend by remember { mutableStateOf(true) }
    var selectedHookStyle by remember { mutableStateOf(YouTubeHookStyle.AUTO) }
    var selectedLength by remember { mutableStateOf(ShortsLengthPreset.FAST_28) }
    var selectedCategory by remember { mutableStateOf("All") }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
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
                        aspectRatio = 16f / 8.5f
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color(0xE60B0E14),
                                        Color(0x990B0E14),
                                        Color(0x330B0E14)
                                    )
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
                            LiveSignalBadge(label = "Live Desk")
                            IconButton(
                                onClick = onRefresh,
                                modifier = Modifier.testTag("refresh_news_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Refresh live news",
                                    tint = InkPrimary
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "TAMIL & ENGLISH\nNEWS TO SHORTS",
                                style = MaterialTheme.typography.headlineLarge,
                                color = InkPrimary
                            )
                            Text(
                                text = "$channelHandle • Tap any story to generate script, captions & video",
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkPrimary.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NewsLanguage.entries.forEach { lang ->
                            val selected = selectedLanguage == lang
                            FilterChip(
                                selected = selected,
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
                                Icon(
                                    imageVector = Icons.Filled.LocalFireDepartment,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(if (sortByTrend) "Trend Rank: ON" else "Latest Order") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CaptionAmber,
                                selectedLabelColor = Color(0xFF0B0E14)
                            ),
                            modifier = Modifier.testTag("trend_sort_toggle_chip")
                        )
                    }

                    // YouTube Algorithm Hook Formula & Pacing Controls
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "YouTube Trend Formula",
                                style = MaterialTheme.typography.labelLarge,
                                color = CaptionAmber
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ShortsLengthPreset.entries.forEach { preset ->
                                    FilterChip(
                                        selected = selectedLength == preset,
                                        onClick = { selectedLength = preset },
                                        label = { Text(preset.label) },
                                        modifier = Modifier.testTag("length_chip_${preset.seconds}")
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                YouTubeHookStyle.entries.forEach { hook ->
                                    FilterChip(
                                        selected = selectedHookStyle == hook,
                                        onClick = { selectedHookStyle = hook },
                                        label = { Text(hook.shortLabel) },
                                        modifier = Modifier.testTag("hook_chip_${hook.name.lowercase()}")
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("All", "Breaking", "Tech", "Sports", "Cinema", "Business").forEach { cat ->
                                    FilterChip(
                                        selected = selectedCategory == cat,
                                        onClick = { selectedCategory = cat },
                                        label = { Text(cat) },
                                        modifier = Modifier.testTag("category_chip_${cat.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (isGenerating) {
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
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = CaptionAmber,
                                strokeWidth = 2.5.dp
                            )
                            Column {
                                Text(
                                    text = "AI Producer is writing your Short…",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = InkPrimary
                                )
                                Text(
                                    text = "Creating script, timed captions, hook & YouTube hashtags",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item {
                StudioSectionHeader(
                    title = "Trending Headlines",
                    subtitle = "Real RSS feeds from Tamil & English newsrooms"
                )
            }

            when (newsState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = BroadcastRed)
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = "Fetching live Tamil & English feeds…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        StudioEmptyState(
                            icon = Icons.Filled.Newspaper,
                            title = "Could not load live feeds",
                            subtitle = "${newsState.message}\nYou can paste any Tamil or English news story with the + button."
                        )
                    }
                }
                is UiState.Success -> {
                    if (newsState.data.isEmpty()) {
                        item {
                            StudioEmptyState(
                                icon = Icons.Filled.Newspaper,
                                title = "No stories loaded yet",
                                subtitle = "Tap refresh or paste your own breaking news headline."
                            )
                        }
                    } else {
                        val filtered = newsState.data.filter { article ->
                            selectedCategory == "All" ||
                                article.category.contains(selectedCategory, ignoreCase = true) ||
                                article.title.contains(selectedCategory, ignoreCase = true)
                        }
                        val ranked = if (sortByTrend) {
                            YouTubeTrendEngine.rankArticlesByTrend(filtered)
                        } else {
                            filtered.map { it to YouTubeTrendEngine.analyzeArticle(it) }
                        }
                        if (ranked.isEmpty()) {
                            item {
                                StudioEmptyState(
                                    icon = Icons.Filled.Newspaper,
                                    title = "No $selectedCategory headlines yet",
                                    subtitle = "Try switching back to All categories or refresh the feed."
                                )
                            }
                        } else {
                            items(ranked, key = { it.first.id }) { (article, insight) ->
                                NewsArticleCard(
                                    article = article,
                                    insight = insight,
                                    isGenerating = isGenerating,
                                    onCreateShort = {
                                        val chosenLength = if (selectedHookStyle == YouTubeHookStyle.AUTO) {
                                            insight.recommendedLength.seconds
                                        } else selectedLength.seconds
                                        onGenerateShort(
                                            article.title,
                                            article.summary,
                                            article.source,
                                            article.link,
                                            article.category,
                                            targetOutputLang,
                                            chosenLength,
                                            selectedHookStyle
                                        )
                                    }
                                )
                            }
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
            Icon(Icons.Filled.Add, contentDescription = "Paste custom news story")
        }
    }

    if (showCustomComposer) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var headline by remember { mutableStateOf("") }
        var details by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Breaking") }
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
                    Text(
                        text = "Paste News Story",
                        style = MaterialTheme.typography.headlineMedium,
                        color = InkPrimary
                    )
                }

                OutlinedTextField(
                    value = headline,
                    onValueChange = { headline = it },
                    label = { Text("Headline (Tamil or English)") },
                    singleLine = false,
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_headline_input")
                )

                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    label = { Text("Key details / article text") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_details_input")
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
                    label = { Text("Category (e.g., Breaking, Tech, Cinema)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        if (headline.isNotBlank()) {
                            showCustomComposer = false
                            onGenerateShort(
                                headline.trim(),
                                details.trim().ifBlank { headline.trim() },
                                "Custom Desk",
                                "",
                                category.trim().ifBlank { "Breaking" },
                                outLang,
                                selectedLength.seconds,
                                selectedHookStyle
                            )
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
                    Text("Generate AI Short & Captions")
                }
            }
        }
    }
}

@Composable
private fun NewsArticleCard(
    article: NewsArticle,
    insight: TrendInsight,
    isGenerating: Boolean,
    onCreateShort: () -> Unit
) {
    val langColor = if (article.language == NewsLanguage.TAMIL) CaptionAmber else VoiceCyan
    val trendColor = when (insight.tier) {
        "VIRAL" -> BroadcastRed
        "RISING" -> CaptionAmber
        else -> StudioGreen
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !isGenerating) { onCreateShort() }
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
                    Surface(
                        color = langColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = article.language.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = langColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        color = trendColor.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocalFireDepartment,
                                contentDescription = null,
                                tint = trendColor,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "${insight.tier} ${insight.score}",
                                style = MaterialTheme.typography.labelSmall,
                                color = trendColor
                            )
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
                    "cinema" in catLower || "movie" in catLower || "trailer" in catLower || "vijay" in catLower || "rajini" in catLower -> BackgroundPreset.CINEMA
                    "business" in catLower || "gold" in catLower || "market" in catLower || "rbi" in catLower -> BackgroundPreset.BUSINESS
                    "tech" in catLower || "ai" in catLower || "isro" in catLower -> BackgroundPreset.TECH
                    else -> BackgroundPreset.BREAKING
                }
                AsyncImage(
                    model = presetDrawableRes(bgPreset),
                    contentDescription = "${article.category} news image",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 66.dp, height = 84.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = article.title,
                        fontFamily = scriptFontFamilyFor(article.title),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary,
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

            // Trend Signals Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${insight.recommendedHook.shortLabel} hook • ${insight.recommendedLength.label} • ${insight.reason}",
                        style = MaterialTheme.typography.labelSmall,
                        color = VoiceCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "Best post: ${insight.bestPostingSlot}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onCreateShort,
                    enabled = !isGenerating,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("create_short_from_article_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = "Generate Short",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Make Short", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
