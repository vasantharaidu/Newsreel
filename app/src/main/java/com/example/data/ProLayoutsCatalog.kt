package com.example.data

enum class ProLayoutCategory(val label: String) {
    ALL("All (128)"),
    BREAKING_TICKER("Breaking Ticker Pro"),
    ANCHOR_SPLIT("Anchor Split-Screen"),
    CINEMA_REVIEW("Cinematic Movie Review"),
    FUNNY_MEME("Funny Meme Reaction"),
    VIRAL_COUNTDOWN("Viral Countdown"),
    FACT_CARD("Fact Card"),
    TECH_SPOTLIGHT("Tech & AI Spotlight"),
    MARKET_PULSE("Market & Business");
}

data class ProLayoutTemplate(
    val id: String,
    val name: String,
    val category: ProLayoutCategory,
    val subtitle: String,
    val badgeText: String,
    val layoutStyle: VideoLayoutStyle,
    val templatePreset: NewsTemplate,
    val photoFitMode: PhotoFitMode,
    val captionAnimation: CaptionAnimation,
    val colorFilter: ColorFilterPreset,
    val accentColor: CaptionAccentColor,
    val sceneMotion: SceneMotion,
    val showTickerBar: Boolean
)

/**
 * Searchable catalog of 128 Pro YouTube & News video layouts
 * across 8 creator categories (16 studio variations per category).
 */
object ProLayoutsCatalog {

    private data class FamilySeed(
        val category: ProLayoutCategory,
        val prefix: String,
        val layoutStyle: VideoLayoutStyle,
        val templatePreset: NewsTemplate,
        val photoFitMode: PhotoFitMode,
        val captionAnimation: CaptionAnimation,
        val colorFilter: ColorFilterPreset,
        val accentColor: CaptionAccentColor,
        val sceneMotion: SceneMotion,
        val showTickerBar: Boolean,
        val variants: List<Triple<String, String, String>>
    )

    private val SEEDS = listOf(
        FamilySeed(
            category = ProLayoutCategory.BREAKING_TICKER,
            prefix = "brk",
            layoutStyle = VideoLayoutStyle.TICKER_BROADCAST,
            templatePreset = NewsTemplate.BREAKING_RED_BANNER,
            photoFitMode = PhotoFitMode.FULL_FILL,
            captionAnimation = CaptionAnimation.POP_SCALE,
            colorFilter = ColorFilterPreset.HIGH_CONTRAST,
            accentColor = CaptionAccentColor.SIGNAL_RED,
            sceneMotion = SceneMotion.KEN_BURNS_ZOOM,
            showTickerBar = true,
            variants = listOf(
                Triple("Breaking Ticker Pro", "LIVE RED", "Full-bleed flash frame + live bottom ticker"),
                Triple("Flash Alert 24x7", "FLASH", "Urgent headline strip + pulsing signal"),
                Triple("Chennai Prime Bulletin", "TAMIL LIVE", "Regional newsroom red header + bold captions"),
                Triple("Urgent Weather Radar", "ALERT", "Storm & rain alert overlay + vignette"),
                Triple("Parliament Express", "CAPITAL", "Formal news bar + high-contrast punch"),
                Triple("Metro Live Wire", "CITY LIVE", "Urban fast cut + ticker crawl"),
                Triple("Election Desk Pro", "VOTE LIVE", "Seat count banner + sharp headline"),
                Triple("Midnight Breaking", "EXCLUSIVE", "Dark obsidian scrim + amber callout"),
                Triple("Morning Headlines 60s", "MORNING", "Rapid-fire 60s Shorts bulletin"),
                Triple("District Flash Report", "TN NEWS", "District badge + clean bottom caption"),
                Triple("Emergency Traffic Live", "TRAFFIC", "High-alert red pill + urgent motion"),
                Triple("Verified Fact Bulletin", "VERIFIED", "Cyan verification bar + crisp news text"),
                Triple("Global Wire Alert", "WORLD", "International wire ticker + deep contrast"),
                Triple("State Assembly Desk", "ASSEMBLY", "Official policy overlay + bottom crawl"),
                Triple("Sports Flash Ticker", "MATCH", "Fast beat pulse + score bar style"),
                Triple("Late Night Briefing", "TONIGHT", "Sleek dark vignette + golden hook")
            )
        ),
        FamilySeed(
            category = ProLayoutCategory.ANCHOR_SPLIT,
            prefix = "spl",
            layoutStyle = VideoLayoutStyle.SPLIT_HEADLINE,
            templatePreset = NewsTemplate.MINIMAL_TECH_DARK,
            photoFitMode = PhotoFitMode.SPLIT_SCREEN,
            captionAnimation = CaptionAnimation.SLIDE_UP,
            colorFilter = ColorFilterPreset.COOL_NEWS,
            accentColor = CaptionAccentColor.NEON_CYAN,
            sceneMotion = SceneMotion.PAN_DRIFT,
            showTickerBar = true,
            variants = listOf(
                Triple("Anchor Split-Screen Pro", "ANCHOR", "Top/bottom photo split with cyan frame"),
                Triple("Debate Dual Frame", "VS DEBATE", "Two-sided visual framing + bold question"),
                Triple("Studio Reaction Split", "REACTION", "Crisp photo upper frame + commentary bar"),
                Triple("Reporter Field Cut", "ON GROUND", "Live location pill + split photo"),
                Triple("Compare Before / After", "COMPARE", "Split visual comparison + slide-up text"),
                Triple("Policy Impact Split", "IMPACT", "Headline top + full-bleed evidence photo"),
                Triple("Press Meet Breakdown", "SPEECH", "Quote accent bar + speaker credit"),
                Triple("Court Verdict Split", "VERDICT", "Balanced high-contrast legal frame"),
                Triple("Interview Highlight", "INTERVIEW", "Quote pop card + clean lower third"),
                Triple("Tamil + English Twin", "BILINGUAL", "Dual-script friendly split layout"),
                Triple("Morning Coffee Brief", "BRIEFING", "Soft editorial split + smooth drift"),
                Triple("Citizen Voice Split", "PUBLIC", "Poll callout + real photo panel"),
                Triple("Fact vs Rumor Split", "FACT CHECK", "Red vs green split badge + bold text"),
                Triple("Deep Dive Dual Panel", "EXPLAINER", "Long-form 16:9 split anchor layout"),
                Triple("Creator Desk Overlay", "CREATOR", "Channel handle top + full photo lower"),
                Triple("Podcast News Cut", "PODCAST", "Audio waveform + crisp split headline")
            )
        ),
        FamilySeed(
            category = ProLayoutCategory.CINEMA_REVIEW,
            prefix = "cin",
            layoutStyle = VideoLayoutStyle.FULL_CINEMATIC,
            templatePreset = NewsTemplate.DAILY_DIGEST_CLEAN,
            photoFitMode = PhotoFitMode.KEN_BURNS,
            captionAnimation = CaptionAnimation.FADE_GLOW,
            colorFilter = ColorFilterPreset.CINEMA_WARM,
            accentColor = CaptionAccentColor.AMBER_GOLD,
            sceneMotion = SceneMotion.KEN_BURNS_ZOOM,
            showTickerBar = false,
            variants = listOf(
                Triple("Cinematic Movie Review", "REVIEW", "Warm film grade + slow Ken Burns zoom"),
                Triple("Kollywood Box Office", "BOX OFFICE", "Gold collection counter + star spotlight"),
                Triple("Trailer Breakdown 4K", "TRAILER", "Widescreen frame + hidden detail callouts"),
                Triple("First Day First Show", "FDFS", "Audience hype badge + energetic cuts"),
                Triple("OTT Weekend Pick", "OTT HIT", "Clean streaming card + rating pill"),
                Triple("BGM & Music Spotlight", "MUSIC", "Warm amber glow + lyric highlight"),
                Triple("Director Vision Reel", "CINEMA", "Letterbox dark vignette + smooth fade"),
                Triple("Spoiler-Free Verdict", "VERDICT", "Bold rating header + clean photo"),
                Triple("Fan Theory Special", "THEORY", "Violet mystery tint + curiosity hook"),
                Triple("Celebrity Spotlight", "STAR NEWS", "Full-bleed portrait fit + clean title"),
                Triple("Audio Launch Live", "EVENT", "Red carpet warm filter + ticker"),
                Triple("Retro Classic Tribute", "CLASSIC", "Vignette grade + calm storytelling"),
                Triple("Box Office Clash", "CLASH", "Split movie battle + bold stats"),
                Triple("Pan-India Release Buzz", "PAN INDIA", "Multi-state cinema update overlay"),
                Triple("Cameo Alert Reel", "CAMEO", "Pop scale captions + punchy hook"),
                Triple("Oscar & Awards Desk", "AWARDS", "Gold prestige bar + elegant captions")
            )
        ),
        FamilySeed(
            category = ProLayoutCategory.FUNNY_MEME,
            prefix = "fun",
            layoutStyle = VideoLayoutStyle.MINIMAL_CARD,
            templatePreset = NewsTemplate.SPORTS_PULSE,
            photoFitMode = PhotoFitMode.SMART_FIT,
            captionAnimation = CaptionAnimation.POP_SCALE,
            colorFilter = ColorFilterPreset.HIGH_CONTRAST,
            accentColor = CaptionAccentColor.AMBER_GOLD,
            sceneMotion = SceneMotion.PULSE_BEATS,
            showTickerBar = false,
            variants = listOf(
                Triple("Funny Meme Reaction", "FUNNY", "Beat-pulse zoom + comic pop captions"),
                Triple("Tea Kadai Comedy Skit", "TEA KADAI", "Smart Fit blurred backdrop + banter style"),
                Triple("Viral Internet Moment", "VIRAL", "Bright amber border + fire hook"),
                Triple("IPL Banter & Roast", "ROAST", "High-energy beat pulse + large captions"),
                Triple("Expectation vs Reality", "MEME", "Fast pop text + punchy contrast"),
                Triple("Office Humor News", "COMEDY", "Clean smart-fit card + snappy timing"),
                Triple("College Campus Buzz", "CAMPUS", "Youth cyan-violet flair + upbeat beat"),
                Triple("Auto-Cut Laugh Track", "LOL", "Rapid punchline beats + high contrast"),
                Triple("Weekend Troll Roundup", "TRENDING", "Dynamic sticker headline + bold stroke"),
                Triple("Pet & Animal Viral", "CUTE VIRAL", "Clean full photo + warm subtitle box"),
                Triple("Street Food Reaction", "FOODIE", "Warm HDR color + lively captions"),
                Triple("Tech Fail Comedy", "EPIC FAIL", "Glitch accent + punchy callout"),
                Triple("Marriage & Family Skit", "SKIT", "Multi-speaker color badge captions"),
                Triple("Sarcasm News Desk", "SATIRE", "Deadpan red banner + crisp comic timing"),
                Triple("Viral Comment Reply", "COMMENTS", "Viewer poll + playful reaction frame"),
                Triple("Friday Fun Recap", "RECAP", "High-energy weekend compilation style")
            )
        ),
        FamilySeed(
            category = ProLayoutCategory.VIRAL_COUNTDOWN,
            prefix = "cnt",
            layoutStyle = VideoLayoutStyle.TICKER_BROADCAST,
            templatePreset = NewsTemplate.SPORTS_PULSE,
            photoFitMode = PhotoFitMode.FULL_FILL,
            captionAnimation = CaptionAnimation.POP_SCALE,
            colorFilter = ColorFilterPreset.HIGH_CONTRAST,
            accentColor = CaptionAccentColor.NEON_CYAN,
            sceneMotion = SceneMotion.PAN_DRIFT,
            showTickerBar = true,
            variants = listOf(
                Triple("Viral Countdown Top 5", "TOP 5", "Bold rank badge + fast scene transitions"),
                Triple("Top 10 Hidden Facts", "TOP 10", "Number counter pill + punchy zoom"),
                Triple("3 Shocking Changes", "3 FACTS", "High-retention 60s countdown frame"),
                Triple("IPL Top Moments", "TOP PLAYS", "Sports pulse diagonal + beat sync"),
                Triple("5 Must-Know Rules", "RULES", "Clear numbered headline + dark scrim"),
                Triple("Best Gadgets Under ₹20K", "TOP TECH", "Cyan product spotlight + price pop"),
                Triple("4 Mistakes to Avoid", "WARNING", "Signal red badge + crisp checklist"),
                Triple("Top 5 Cities Spotlight", "RANKING", "Map pin callout + full-bleed photo"),
                Triple("7 Days in 60 Seconds", "WEEKLY", "Rapid recap ticker + smooth drift"),
                Triple("Top 3 Career Hacks", "CAREER", "Clean minimal banner + bold white text"),
                Triple("5 Viral Records Broken", "RECORD", "Amber trophy highlight + full frame"),
                Triple("3 Hidden Movie Details", "EASTER EGG", "Zoom-in focus + cinema glow"),
                Triple("Top 5 Travel Gems TN", "TRAVEL", "Scenic full-bleed + clean top label"),
                Triple("60-Second Rapid Fire", "RAPID 60", "Fast typewriter captions + ticker"),
                Triple("3 Big Money Moves", "MONEY", "Emerald/gold accent + sharp contrast"),
                Triple("Countdown Finale Hook", "FINALE", "Seamless loop ending + high CTR bar")
            )
        ),
        FamilySeed(
            category = ProLayoutCategory.FACT_CARD,
            prefix = "fct",
            layoutStyle = VideoLayoutStyle.MINIMAL_CARD,
            templatePreset = NewsTemplate.MINIMAL_TECH_DARK,
            photoFitMode = PhotoFitMode.SMART_FIT,
            captionAnimation = CaptionAnimation.TYPEWRITER,
            colorFilter = ColorFilterPreset.VIGNETTE,
            accentColor = CaptionAccentColor.CLEAN_WHITE,
            sceneMotion = SceneMotion.KEN_BURNS_ZOOM,
            showTickerBar = false,
            variants = listOf(
                Triple("Fact Card Pro", "DID YOU KNOW", "Crisp centered photo over blurred backdrop"),
                Triple("History Mystery Reel", "HISTORY", "Deep vignette + typewriter narration"),
                Triple("ISRO Space Fact", "SPACE", "Dark cosmos tint + cyan telemetry bar"),
                Triple("Myth Buster Card", "MYTH BUSTED", "Red/green contrast pill + verified tag"),
                Triple("Medical & Health Fact", "HEALTH", "Clean cyan card + trustworthy font"),
                Triple("Science in 30 Seconds", "SCIENCE", "Minimal glass frame + clear captions"),
                Triple("Ancient Tamil Heritage", "HERITAGE", "Warm golden vignette + Tamil serif feel"),
                Triple("Psychology Hook Card", "MINDSET", "Violet accent + slow zoom"),
                Triple("Geography Map Fact", "WORLD MAP", "Clean top title + full-bleed photo"),
                Triple("Law & Citizen Rights", "YOUR RIGHTS", "Authoritative badge + structured points"),
                Triple("Exam & GK Capsule", "GK QUIZ", "Poll option overlay + sharp captions"),
                Triple("Ocean & Earth Wonder", "NATURE", "Rich saturation + clean bottom caption"),
                Triple("Unsolved Case Brief", "MYSTERY", "Dark vignette + spotlight contrast"),
                Triple("Sports Trivia Card", "TRIVIA", "Bold stat callout + crisp background"),
                Triple("Quick Glossary Explainer", "EXPLAINED", "Clear subtitle bar + centered photo"),
                Triple("Documentary Quote Card", "QUOTE", "Editorial quotation frame + warm glow")
            )
        ),
        FamilySeed(
            category = ProLayoutCategory.TECH_SPOTLIGHT,
            prefix = "tch",
            layoutStyle = VideoLayoutStyle.FULL_CINEMATIC,
            templatePreset = NewsTemplate.MINIMAL_TECH_DARK,
            photoFitMode = PhotoFitMode.FULL_FILL,
            captionAnimation = CaptionAnimation.SLIDE_UP,
            colorFilter = ColorFilterPreset.COOL_NEWS,
            accentColor = CaptionAccentColor.NEON_CYAN,
            sceneMotion = SceneMotion.PAN_DRIFT,
            showTickerBar = true,
            variants = listOf(
                Triple("Tech & AI Spotlight", "AI UPDATE", "Electric cyan HUD bar + cool news grade"),
                Triple("Smartphone Spec Battle", "TECH VS", "Clean spec header + sharp full photo"),
                Triple("AI Tool of the Day", "AI TOOL", "Neon cyan + violet studio glow"),
                Triple("Cybersecurity Alert", "SECURITY", "Warning red badge + dark tech matrix"),
                Triple("EV & Auto Launch", "AUTO TECH", "Sleek pan drift + crisp headline"),
                Triple("App Privacy Breakdown", "PRIVACY", "Minimal glass overlay + key points"),
                Triple("Chipset & Speed Test", "BENCHMARK", "High-contrast cyan bar + stat focus"),
                Triple("Startup Funding Radar", "STARTUP", "Clean founder frame + ticker"),
                Triple("Coding & Dev Tip", "DEV TIP", "Dark slate canvas + monospace badge"),
                Triple("Gaming FPS Review", "GAMING", "Vibrant neon highlight + fast captions"),
                Triple("Camera Comparison Pro", "CAMERA", "Color-neutral original + split framing"),
                Triple("Future Robot Watch", "ROBOTICS", "Futuristic cyan tint + Ken Burns"),
                Triple("SpaceTech Launch Live", "ROCKET", "Countdown pill + bold bottom title"),
                Triple("Cloud & SaaS Digest", "CLOUD", "Clean corporate cool grade"),
                Triple("Smart Home Gadget", "GADGET", "Smart Fit centered frame + warm edge"),
                Triple("Tech Scam Warning", "SCAM ALERT", "Urgent red ticker + clear protection tip")
            )
        ),
        FamilySeed(
            category = ProLayoutCategory.MARKET_PULSE,
            prefix = "mkt",
            layoutStyle = VideoLayoutStyle.TICKER_BROADCAST,
            templatePreset = NewsTemplate.DAILY_DIGEST_CLEAN,
            photoFitMode = PhotoFitMode.FULL_FILL,
            captionAnimation = CaptionAnimation.SLIDE_UP,
            colorFilter = ColorFilterPreset.NONE,
            accentColor = CaptionAccentColor.AMBER_GOLD,
            sceneMotion = SceneMotion.STATIC_CLEAN,
            showTickerBar = true,
            variants = listOf(
                Triple("Market & Nifty Pulse", "MARKETS", "Clean ticker bar + steady editorial frame"),
                Triple("Gold & Silver Rate Today", "GOLD RATE", "Gold amber accent + crisp price hook"),
                Triple("RBI Policy Explainer", "RBI NEWS", "Authoritative finance desk + dark scrim"),
                Triple("Tax & Budget Impact", "BUDGET", "Structured key-points header + ticker"),
                Triple("SIP & Mutual Fund Guide", "INVESTING", "Trustworthy calm frame + clear text"),
                Triple("Real Estate Chennai", "PROPERTY", "Full-bleed skyline + location badge"),
                Triple("Petrol & Diesel Update", "FUEL RATE", "Daily rate strip + bold headline"),
                Triple("UPI & Fintech Alert", "FINTECH", "Cyan digital payments highlight"),
                Triple("Job & Hiring Market", "JOBS", "Clean professional dark card"),
                Triple("Small Business Grant", "MSME", "Warm violet-amber editorial banner"),
                Triple("Dollar vs Rupee Brief", "FOREX", "Ticker crawl + clear stat accent"),
                Triple("IPO Watchlist Pro", "IPO ALERT", "Bold IPO badge + crisp company photo"),
                Triple("Agri & Commodity News", "COMMODITY", "Regional Tamil/English market strip"),
                Triple("Personal Savings Rule", "FINANCE", "Simple clean caption bar + poll"),
                Triple("Global Trade Headlines", "ECONOMY", "Widescreen ready newsroom pulse"),
                Triple("Weekend Wealth Digest", "WEALTH", "Editorial golden glow + calm pacing")
            )
        )
    )

    val allLayouts: List<ProLayoutTemplate> by lazy {
        SEEDS.flatMap { seed ->
            seed.variants.mapIndexed { idx, (name, badge, subtitle) ->
                ProLayoutTemplate(
                    id = "${seed.prefix}_${idx + 1}",
                    name = name,
                    category = seed.category,
                    subtitle = subtitle,
                    badgeText = badge,
                    layoutStyle = seed.layoutStyle,
                    templatePreset = seed.templatePreset,
                    photoFitMode = seed.photoFitMode,
                    captionAnimation = seed.captionAnimation,
                    colorFilter = seed.colorFilter,
                    accentColor = seed.accentColor,
                    sceneMotion = seed.sceneMotion,
                    showTickerBar = seed.showTickerBar
                )
            }
        }
    }

    fun search(query: String, category: ProLayoutCategory): List<ProLayoutTemplate> {
        val q = query.trim().lowercase()
        return allLayouts.filter { item ->
            val catOk = category == ProLayoutCategory.ALL || item.category == category
            val qOk = q.isBlank() ||
                item.name.lowercase().contains(q) ||
                item.subtitle.lowercase().contains(q) ||
                item.badgeText.lowercase().contains(q) ||
                item.category.label.lowercase().contains(q)
            catOk && qOk
        }
    }

    fun applyLayout(base: VideoEditConfig, layout: ProLayoutTemplate): VideoEditConfig = base.copy(
        activeLayoutId = layout.id,
        layoutStyle = layout.layoutStyle.name,
        templatePreset = layout.templatePreset.name,
        photoFitMode = layout.photoFitMode.name,
        captionAnimation = layout.captionAnimation.name,
        colorFilter = layout.colorFilter.name,
        captionAccentColor = layout.accentColor.name,
        sceneMotion = layout.sceneMotion.name,
        badgeText = layout.badgeText,
        showTickerBar = layout.showTickerBar
    )
}
