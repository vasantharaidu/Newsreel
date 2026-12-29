package com.example.data

import java.util.Locale

enum class ScriptLanguageMix(val label: String, val sarvamCode: String, val shortBadge: String) {
    TAMIL("Tamil (தமிழ்)", "ta-IN", "TA"),
    TANGLISH("Tanglish (TA+EN)", "ta-IN", "TANGLISH"),
    ENGLISH("Indian English", "en-IN", "EN-IN")
}

enum class SpeechEmotionCue(
    val label: String,
    val stylePrompt: String,
    val paceMultiplier: Float,
    val pitchOffset: Float,
    val pauseAfterMs: Int
) {
    URGENT_ANCHOR(
        label = "Breaking Anchor",
        stylePrompt = "Energetic, crisp breaking-news TV anchor with clear pacing",
        paceMultiplier = 1.08f,
        pitchOffset = 0.02f,
        pauseAfterMs = 260
    ),
    EXCITED(
        label = "Lively / Excited",
        stylePrompt = "Lively, enthusiastic, smiling conversational delivery",
        paceMultiplier = 1.10f,
        pitchOffset = 0.05f,
        pauseAfterMs = 240
    ),
    CURIOUS_UP(
        label = "Curious / Question",
        stylePrompt = "Curious, friendly tone with natural upward inflection at the end",
        paceMultiplier = 1.04f,
        pitchOffset = 0.04f,
        pauseAfterMs = 340
    ),
    CASUAL_POLITE_REFUSAL(
        label = "Polite Refusal",
        stylePrompt = "Warm, casual, polite everyday refusal like chatting at a Chennai tea shop",
        paceMultiplier = 1.01f,
        pitchOffset = -0.02f,
        pauseAfterMs = 300
    ),
    WARM_EXPLAINER(
        label = "Warm Explainer",
        stylePrompt = "Warm, trustworthy, conversational explainer tone",
        paceMultiplier = 1.02f,
        pitchOffset = 0.0f,
        pauseAfterMs = 320
    ),
    CALM_STORYTELLER(
        label = "Calm Storyteller",
        stylePrompt = "Calm, deep, empathetic storyteller with natural breathing pauses",
        paceMultiplier = 0.96f,
        pitchOffset = -0.04f,
        pauseAfterMs = 420
    ),
    BANTER_BRISK(
        label = "Brisk Banter",
        stylePrompt = "Quick, expressive, natural street-level banter with crisp timing",
        paceMultiplier = 1.12f,
        pitchOffset = 0.03f,
        pauseAfterMs = 210
    )
}

data class ProcessedSpeechResult(
    val normalizedText: String,
    val ssmlFriendlyText: String,
    val emotionCue: SpeechEmotionCue,
    val appliedRules: List<String>
)

/**
 * Smart bilingual Tamil, Tanglish, and Indian-English speech pre-processor.
 * Normalizes currency, numbers before items, tea-shop/casual abbreviations,
 * dates, percentages, and injects micro-pauses & emotion hints before TTS.
 */
object TanglishPreprocessor {

    private val TAMIL_UNICODE = Regex("[\\u0B80-\\u0BFF]")
    private val LATIN_WORD = Regex("[A-Za-z]{2,}")

    private val TANGLISH_MARKERS = setOf(
        "master", "bhai", "anna", "akka", "machan", "machi", "da", "di", "pa", "ma",
        "enna", "venum", "venda", "vanga", "vanguga", "kudu", "kudunga", "poda", "ponga",
        "illa", "illai", "romba", "konjam", "nalla", "super", "semma", "mass", "vera",
        "level", "sollunga", "irukku", "iruku", "unakku", "enakku", "ungalukku", "evlo",
        "thala", "kitta", "kooda", "athu", "ithu", "oru", "rendu", "moonu", "naalu",
        "anje", "tea", "chai", "boost", "vada", "bajji", "samosa", "parotta", "dosa",
        "idli", "pongal", "kapi", "kaapi", "parcel", "token", "without", "sugar",
        "strong", "light", "medium", "oru", "pottu", "vachirukken", "vanakkam", "nandri"
    )

    private val URGENT_KEYWORDS = setOf(
        "breaking", "urgent", "alert", "ipl", "wicket", "six", "goal", "match", "final",
        "live", "just in", "score", "win", "won", "shocking", "massive", "record", "crash"
    )

    private val REFUSAL_KEYWORDS = listOf(
        "no tea master", "no thanks", "venda", "vendam", "illa master", "illai master",
        "not now", "enough", "skip", "podhum", "pothum", "no sugar", "without sugar"
    )

    private val STORY_KEYWORDS = setOf(
        "story", "inspire", "inspiration", "journey", "remember", "dream", "life",
        "hope", "family", "mother", "father", "emotional", "lesson", "quiet", "peace"
    )

    private val NUMBER_WORDS_EN = arrayOf(
        "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine",
        "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen",
        "seventeen", "eighteen", "nineteen"
    )
    private val TENS_WORDS_EN = arrayOf(
        "", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety"
    )

    private val ITEM_NOUNS = setOf(
        "tea", "teas", "chai", "coffee", "coffees", "black coffee", "black coffees",
        "boost", "horlicks", "vada", "vadas", "bajji", "samosa", "samosas", "puff", "puffs",
        "biscuit", "biscuits", "bun", "buns", "dosa", "dosas", "idli", "idlis", "parotta",
        "token", "tokens", "glass", "glasses", "cup", "cups", "plate", "plates", "parcel",
        "water", "juice", "lime", "rose milk", "badam milk", "special", "special tea"
    )

    private val SPECIAL_RUPEE_TAMIL = mapOf(
        10 to "பத்து ரூபாய்",
        15 to "பதினைந்து ரூபாய்",
        20 to "இருபது ரூபாய்",
        25 to "இருபத்தைந்து ரூபாய்",
        30 to "முப்பது ரூபாய்",
        40 to "நாற்பது ரூபாய்",
        50 to "ஐம்பது ரூபாய்",
        60 to "அறுபது ரூபாய்",
        75 to "எழுபத்தைந்து ரூபாய்",
        80 to "எண்பது ரூபாய்",
        100 to "நூறு ரூபாய்",
        120 to "நூத்தி இருபது ரூபாய்",
        150 to "நூத்தி ஐம்பது ரூபாய்",
        200 to "இருநூறு ரூபாய்",
        250 to "இருநூத்தி ஐம்பது ரூபாய்",
        300 to "முந்நூறு ரூபாய்",
        500 to "ஐந்நூறு ரூபாய்",
        1000 to "ஆயிரம் ரூபாய்",
        2000 to "இரண்டாயிரம் ரூபாய்"
    )

    fun detectLanguageMix(text: String): ScriptLanguageMix {
        val sample = text.trim()
        if (sample.isEmpty()) return ScriptLanguageMix.ENGLISH
        val hasTamil = TAMIL_UNICODE.containsMatchIn(sample)
        val latinTokens = LATIN_WORD.findAll(sample).map { it.value.lowercase(Locale.US) }.toList()
        val hasLatin = latinTokens.isNotEmpty()
        val tanglishHits = latinTokens.count { it in TANGLISH_MARKERS }

        return when {
            hasTamil && hasLatin -> ScriptLanguageMix.TANGLISH
            hasTamil -> ScriptLanguageMix.TAMIL
            tanglishHits >= 2 -> ScriptLanguageMix.TANGLISH
            tanglishHits == 1 && latinTokens.size <= 12 -> ScriptLanguageMix.TANGLISH
            else -> ScriptLanguageMix.ENGLISH
        }
    }

    fun preprocessForSpeech(
        rawText: String,
        languageMix: ScriptLanguageMix,
        category: String = "Breaking",
        isSkitDialogue: Boolean = false
    ): ProcessedSpeechResult {
        val applied = mutableListOf<String>()
        var text = rawText
            .replace(Regex("https?://\\S+"), "")
            .replace(Regex("[#*_`~>•▪■]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        if (text.isBlank()) {
            return ProcessedSpeechResult("", "", SpeechEmotionCue.WARM_EXPLAINER, emptyList())
        }

        // 1. Expand currency values including Crore/Lakh (₹500 Cr, Rs. 120, INR 250)
        val currencyUnitRegex = Regex(
            "(?:₹|Rs\\.?|INR)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)\\s*(Cr(?:ore)?s?|L(?:akh)?s?|K|Bn|Mn)?\\b",
            RegexOption.IGNORE_CASE
        )
        if (currencyUnitRegex.containsMatchIn(text)) {
            applied.add("Currency normalized")
            text = currencyUnitRegex.replace(text) { m ->
                val numStr = m.groupValues[1].replace(",", "")
                val unitRaw = m.groupValues[2].lowercase(Locale.US)
                val unitWordEn = when {
                    unitRaw.startsWith("cr") -> " crore"
                    unitRaw.startsWith("l") -> " lakh"
                    unitRaw == "k" -> " thousand"
                    unitRaw == "bn" -> " billion"
                    unitRaw == "mn" -> " million"
                    else -> ""
                }
                val unitWordTa = when {
                    unitRaw.startsWith("cr") -> " கோடி"
                    unitRaw.startsWith("l") -> " லட்சம்"
                    unitRaw == "k" -> " ஆயிரம்"
                    else -> ""
                }
                val intVal = numStr.toDoubleOrNull()?.toInt()
                if (intVal == null) {
                    m.value
                } else if (languageMix == ScriptLanguageMix.TAMIL) {
                    val baseTa = if (unitWordTa.isNotEmpty()) "${numberToEnglishWords(intVal)}$unitWordTa ரூபாய்"
                    else SPECIAL_RUPEE_TAMIL[intVal] ?: "${numberToEnglishWords(intVal)} ரூபாய்"
                    baseTa
                } else {
                    if (unitWordEn.isNotEmpty()) "${numberToEnglishWords(intVal)}$unitWordEn rupees"
                    else "${numberToIndianSpokenRupees(intVal)} rupees"
                }
            }
        }

        // 2. Expand percentages
        val pctRegex = Regex("(\\d+(?:\\.\\d+)?)\\s*%")
        if (pctRegex.containsMatchIn(text)) {
            applied.add("Percentages expanded")
            text = pctRegex.replace(text) { m ->
                if (languageMix == ScriptLanguageMix.TAMIL) "${m.groupValues[1]} சதவீதம்"
                else "${m.groupValues[1]} percent"
            }
        }

        // 3. Expand numeric & short-month dates (29/12/2026 or 29 Dec 2026)
        val dateRegex = Regex("\\b(0?[1-9]|[12][0-9]|3[01])/(0?[1-9]|1[0-2])/(20\\d{2})\\b")
        if (dateRegex.containsMatchIn(text)) {
            applied.add("Dates expanded")
            val months = listOf(
                "", "January", "February", "March", "April", "May", "June",
                "July", "August", "September", "October", "November", "December"
            )
            text = dateRegex.replace(text) { m ->
                val day = m.groupValues[1].toIntOrNull() ?: 1
                val mon = m.groupValues[2].toIntOrNull() ?: 1
                val yr = m.groupValues[3]
                "$day ${months.getOrElse(mon) { "" }} $yr"
            }
        }
        val shortMonthMap = mapOf(
            "jan" to "January", "feb" to "February", "mar" to "March", "apr" to "April",
            "jun" to "June", "jul" to "July", "aug" to "August", "sep" to "September",
            "sept" to "September", "oct" to "October", "nov" to "November", "dec" to "December"
        )
        val shortMonthRegex = Regex("\\b(Jan|Feb|Mar|Apr|Jun|Jul|Aug|Sept?|Oct|Nov|Dec)\\.?\\b", RegexOption.IGNORE_CASE)
        if (shortMonthRegex.containsMatchIn(text)) {
            text = shortMonthRegex.replace(text) { m ->
                shortMonthMap[m.value.trimEnd('.').lowercase(Locale.US)] ?: m.value
            }
        }

        // 3b. Expand comma-separated numbers (1,250 -> one thousand two hundred and fifty)
        val commaNumRegex = Regex("\\b\\d{1,3}(?:,\\d{2,3})+\\b")
        if (commaNumRegex.containsMatchIn(text)) {
            applied.add("Large numbers spoken")
            text = commaNumRegex.replace(text) { m ->
                val n = m.value.replace(",", "").toIntOrNull()
                if (n != null && n < 10_000_000) numberToEnglishWords(n) else m.value.replace(",", "")
            }
        }

        // 4. Smart tea-shop & Tanglish abbreviations
        val spRegex = Regex("\\bSP\\b(?=\\s+(?:tea|chai|coffee|boost|dosa|parotta|vada|cup|glass|parcel|one|two|special))", RegexOption.IGNORE_CASE)
        val spStandalone = Regex("\\bSP\\b")
        if (spRegex.containsMatchIn(text) || (isSkitDialogue && spStandalone.containsMatchIn(text))) {
            applied.add("SP → special")
            text = spRegex.replace(text, "special")
            if (isSkitDialogue) text = spStandalone.replace(text, "special")
        }

        val bcRegex = Regex("\\bBC\\b")
        if (bcRegex.containsMatchIn(text)) {
            applied.add("BC → black coffee")
            text = bcRegex.replace(text) { m ->
                val prev = text.substring(0, m.range.first).trimEnd()
                val plural = Regex("(?:\\b[2-9]|\\b\\d{2,}|two|three|four|five|rendu|moonu)$", RegexOption.IGNORE_CASE)
                    .containsMatchIn(prev)
                if (plural) "black coffees" else "black coffee"
            }
        }

        val abbrevMap = listOf(
            Regex("\\bw/o\\b", RegexOption.IGNORE_CASE) to "without",
            Regex("\\bqty\\b", RegexOption.IGNORE_CASE) to "quantity",
            Regex("\\bDr\\.", RegexOption.IGNORE_CASE) to "Doctor",
            Regex("\\bMr\\.", RegexOption.IGNORE_CASE) to "Mister",
            Regex("\\bMrs\\.", RegexOption.IGNORE_CASE) to "Misses",
            Regex("\\bGovt\\.?\\b", RegexOption.IGNORE_CASE) to "Government",
            Regex("\\bkm\\b", RegexOption.IGNORE_CASE) to "kilometers",
            Regex("\\bmins?\\b", RegexOption.IGNORE_CASE) to "minutes",
            Regex("\\bsecs?\\b", RegexOption.IGNORE_CASE) to "seconds",
            Regex("\\bIPL\\b") to "I P L",
            Regex("\\bRBI\\b") to "R B I",
            Regex("\\bAI\\b") to "A I",
            Regex("\\bISRO\\b") to "Isro",
            Regex("\\bCM\\b") to "Chief Minister",
            Regex("\\bPM\\b") to "Prime Minister"
        )
        abbrevMap.forEach { (regex, replacement) ->
            if (regex.containsMatchIn(text)) {
                text = regex.replace(text, replacement)
                if ("Abbreviations expanded" !in applied) applied.add("Abbreviations expanded")
            }
        }

        // 5. Naturalize counts before items (e.g., "1 tea", "2 black coffees", "3 vada")
        val itemCountRegex = Regex(
            "\\b([1-9])\\s+(${ITEM_NOUNS.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }})\\b",
            RegexOption.IGNORE_CASE
        )
        if (itemCountRegex.containsMatchIn(text)) {
            applied.add("Item counts spoken naturally")
            text = itemCountRegex.replace(text) { m ->
                val count = m.groupValues[1].toIntOrNull() ?: 1
                var noun = m.groupValues[2]
                if (count > 1 && !noun.endsWith("s", ignoreCase = true) &&
                    noun.lowercase(Locale.US) in setOf("tea", "coffee", "black coffee", "vada", "samosa", "puff", "dosa", "idli", "token", "cup", "glass", "plate")
                ) {
                    noun += "s"
                }
                "${NUMBER_WORDS_EN.getOrElse(count) { count.toString() }} $noun"
            }
        }

        // 6. Clean punctuation spacing & inject gentle breathing pauses
        text = text
            .replace(Regex("\\s*([,.!?])\\s*"), "$1 ")
            .replace(Regex("\\.{2,}"), ", ")
            .replace(Regex("\\s{2,}"), " ")
            .trim()

        val emotion = detectEmotionCue(rawText, category, isSkitDialogue)

        // Add subtle micro-pause before punchline / exclamation or polite turn-around
        val ssmlText = text
            .replace("!", ",! ")
            .replace("?", "?")
            .replace(Regex("\\s+(but|aana|anna|bhai|master)\\b", RegexOption.IGNORE_CASE)) { ", ${it.groupValues[1]}" }
            .replace(Regex(",\\s*,"), ",")
            .replace(Regex("\\s{2,}"), " ")
            .trim()

        return ProcessedSpeechResult(
            normalizedText = text,
            ssmlFriendlyText = ssmlText,
            emotionCue = emotion,
            appliedRules = applied
        )
    }

    fun detectEmotionCue(
        rawText: String,
        category: String = "",
        isSkitDialogue: Boolean = false
    ): SpeechEmotionCue {
        val lower = rawText.lowercase(Locale.US)
        val catLower = category.lowercase(Locale.US)
        return when {
            REFUSAL_KEYWORDS.any { it in lower } -> SpeechEmotionCue.CASUAL_POLITE_REFUSAL
            rawText.trimEnd().endsWith("?") -> SpeechEmotionCue.CURIOUS_UP
            rawText.contains("!") && (isSkitDialogue || lower.contains("super") || lower.contains("semma")) ->
                SpeechEmotionCue.EXCITED
            URGENT_KEYWORDS.any { it in lower } || "sport" in catLower || "break" in catLower || "ipl" in catLower ->
                if (rawText.contains("!")) SpeechEmotionCue.EXCITED else SpeechEmotionCue.URGENT_ANCHOR
            STORY_KEYWORDS.any { it in lower } || "story" in catLower || "inspir" in catLower ->
                SpeechEmotionCue.CALM_STORYTELLER
            isSkitDialogue -> SpeechEmotionCue.BANTER_BRISK
            "tech" in catLower || "finan" in catLower || "business" in catLower || "explain" in catLower ->
                SpeechEmotionCue.WARM_EXPLAINER
            else -> SpeechEmotionCue.WARM_EXPLAINER
        }
    }

    /** Indian spoken shorthand: e.g., 120 -> "one twenty", 500 -> "five hundred". */
    fun numberToIndianSpokenRupees(value: Int): String = when {
        value == 120 -> "one twenty"
        value == 150 -> "one fifty"
        value == 250 -> "two fifty"
        value in 101..999 && value % 100 != 0 && value % 100 in 10..99 && value / 100 in 1..9 ->
            "${NUMBER_WORDS_EN[value / 100]} ${numberToEnglishWords(value % 100)}"
        else -> numberToEnglishWords(value)
    }

    fun numberToEnglishWords(n: Int): String {
        if (n < 0) return "minus ${numberToEnglishWords(-n)}"
        return when {
            n < 20 -> NUMBER_WORDS_EN[n]
            n < 100 -> {
                val tens = TENS_WORDS_EN[n / 10]
                val rem = n % 10
                if (rem == 0) tens else "$tens ${NUMBER_WORDS_EN[rem]}"
            }
            n < 1000 -> {
                val h = n / 100
                val rem = n % 100
                if (rem == 0) "${NUMBER_WORDS_EN[h]} hundred"
                else "${NUMBER_WORDS_EN[h]} hundred and ${numberToEnglishWords(rem)}"
            }
            n < 100_000 -> {
                val k = n / 1000
                val rem = n % 1000
                if (rem == 0) "${numberToEnglishWords(k)} thousand"
                else "${numberToEnglishWords(k)} thousand ${numberToEnglishWords(rem)}"
            }
            n < 10_000_000 -> {
                val l = n / 100_000
                val rem = n % 100_000
                if (rem == 0) "${numberToEnglishWords(l)} lakh"
                else "${numberToEnglishWords(l)} lakh ${numberToEnglishWords(rem)}"
            }
            else -> n.toString()
        }
    }
}
