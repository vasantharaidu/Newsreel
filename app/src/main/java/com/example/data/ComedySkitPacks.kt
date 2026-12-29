package com.example.data

data class ComedySkitPack(
    val id: String,
    val title: String,
    val badgeText: String,
    val subtitle: String,
    val emoji: String,
    val template: NewsTemplate,
    val layoutStyle: VideoLayoutStyle,
    val accentColor: CaptionAccentColor,
    val musicTrack: MusicTrack,
    val script: String,
    val copyrightSafeTip: String
)

/**
 * Ready-made 100% original, copyright-safe Tamil/Tanglish comedy & commentary packs
 * for high YouTube Shorts reach without Content ID or reused-content strikes.
 */
object ComedySkitPacks {
    val packs: List<ComedySkitPack> = listOf(
        ComedySkitPack(
            id = "tea_shop",
            title = "Tea-Shop Banter",
            badgeText = "TEA KADAI",
            subtitle = "Master vs Buyers • News roast",
            emoji = "☕",
            template = NewsTemplate.SPORTS_PULSE,
            layoutStyle = VideoLayoutStyle.SPLIT_HEADLINE,
            accentColor = CaptionAccentColor.AMBER_GOLD,
            musicTrack = MusicTrack.ENERGETIC_BEAT,
            script = NeuralVoiceCatalog.sampleTeaShopTanglishSkit,
            copyrightSafeTip = "100% original Tanglish banter — safe for YouTube monetization."
        ),
        ComedySkitPack(
            id = "ipl_fan_zone",
            title = "IPL Fan War",
            badgeText = "FAN ZONE",
            subtitle = "Stadium reaction • Match twist",
            emoji = "🏏",
            template = NewsTemplate.SPORTS_PULSE,
            layoutStyle = VideoLayoutStyle.TICKER_BROADCAST,
            accentColor = CaptionAccentColor.NEON_CYAN,
            musicTrack = MusicTrack.ENERGETIC_BEAT,
            script = """
                Anchor: Breaking IPL update! Last over six needed, stadium going wild!
                Fan 1: Machan heart beat 200 percent da! Bowler yorker poda poraan!
                Fan 2: Chill pannu bhai, Captain finisher mode-la irukkaar!
                Anchor: And BOOM! Straight six over long-on — ₹500 Cr fan happiness!
                Fan 1: Whistle podu master! One SP tea everyone-ku parcel!
                Fan 2: No tea master-nu yaravadhu sonna, match ticket cancel!
            """.trimIndent(),
            copyrightSafeTip = "Original fan commentary — never reuse live match TV clips."
        ),
        ComedySkitPack(
            id = "office_chai",
            title = "Office Chai Meme",
            badgeText = "FUN TAKE",
            subtitle = "Salary day & weekend jokes",
            emoji = "😂",
            template = NewsTemplate.MINIMAL_TECH_DARK,
            layoutStyle = VideoLayoutStyle.MINIMAL_CARD,
            accentColor = CaptionAccentColor.CLEAN_WHITE,
            musicTrack = MusicTrack.TECH_AMBIENT,
            script = """
                Boss: Team, AI era-la productivity 33% increase aaganum!
                Employee 1: Sir, first Monday morning Wi-Fi 100% work aaganum!
                Employee 2: Coffee machine-la 2 BC kidaikkala sir, romba critical!
                Boss: Okay fine, ₹1,250 team snack budget approved today!
                Employee 1: Semma boss! Immediate impact confirmed across Chennai desk!
                Employee 2: Breaking news — weekend leave mail draft ready!
            """.trimIndent(),
            copyrightSafeTip = "Original meme dialogue — built-in royalty-free music & SFX."
        ),
        ComedySkitPack(
            id = "family_news",
            title = "Home Roast News",
            badgeText = "SKIT TIME",
            subtitle = "Breaking alerts at home",
            emoji = "🏠",
            template = NewsTemplate.DAILY_DIGEST_CLEAN,
            layoutStyle = VideoLayoutStyle.FULL_CINEMATIC,
            accentColor = CaptionAccentColor.SIGNAL_RED,
            musicTrack = MusicTrack.BREAKING_PULSE,
            script = """
                Anchor: Tonight's top headline from the living room!
                Amma: Phone charge 15% irundhaalum scrolling 100% speed-la pogudhu!
                Son: Amma, breaking news research pannitu irukken, 5 mins!
                Appa: Electricity bill ₹500 extra vandhaa next headline un per dhaan!
                Anchor: Sources confirm instant shutdown of Wi-Fi is likely by 10 PM!
            """.trimIndent(),
            copyrightSafeTip = "Safe family satire — zero third-party movie clips or audio."
        )
    )
}
