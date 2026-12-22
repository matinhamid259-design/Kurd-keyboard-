package com.example.data

import com.example.data.local.WordUsageDao
import com.example.data.local.WordUsageEntity

/**
 * Pure offline word suggestion & next-word prediction engine for
 * Kurdish Sorani, English, and Arabic.
 *
 * No AI. No cloud requests. Auto-correct is strictly OFF by default;
 * suggestions are only inserted when the user explicitly taps them.
 */
class SuggestionEngine(private val wordUsageDao: WordUsageDao? = null) {

    suspend fun getSuggestions(
        language: KeyboardLanguage,
        currentWord: String,
        previousWord: String,
        includeNextWord: Boolean,
        maxResults: Int = 5
    ): List<String> {
        val cleanCurrent = currentWord.trim()
        val cleanPrev = previousWord.trim().lowercase()

        if (cleanCurrent.isNotEmpty()) {
            val baseDict = dictionaryFor(language)
            val prefixLower = cleanCurrent.lowercase()
            val results = LinkedHashSet<String>()

            // Boost locally learned words from Room first
            val learned = try {
                wordUsageDao?.searchByPrefix(language.id, prefixLower).orEmpty()
            } catch (_: Exception) {
                emptyList()
            }
            for (item in learned) {
                if (!item.word.equals(cleanCurrent, ignoreCase = true)) {
                    results.add(matchCase(cleanCurrent, item.word))
                }
            }

            // Prefix matches from bundled frequency-ordered local dictionary
            for (word in baseDict) {
                if (word.lowercase().startsWith(prefixLower) && !word.equals(cleanCurrent, ignoreCase = true)) {
                    results.add(matchCase(cleanCurrent, word))
                }
                if (results.size >= maxResults) break
            }

            // Exact substring fallback if prefix matches are sparse
            if (results.size < maxResults && cleanCurrent.length >= 2) {
                for (word in baseDict) {
                    if (word.lowercase().contains(prefixLower) && !word.equals(cleanCurrent, ignoreCase = true)) {
                        results.add(word)
                    }
                    if (results.size >= maxResults) break
                }
            }

            return results.take(maxResults)
        }

        if (includeNextWord) {
            val bigrams = bigramsFor(language)
            val matched = bigrams[cleanPrev]
            if (!matched.isNullOrEmpty()) return matched.take(maxResults)
            return starterWordsFor(language).take(maxResults)
        }

        return emptyList()
    }

    suspend fun recordCommittedWord(language: KeyboardLanguage, rawWord: String) {
        val word = rawWord.trim()
        if (word.length < 2 || word.length > 32) return
        if (word.any { it.isDigit() }) return
        val dao = wordUsageDao ?: return
        try {
            val normalized = if (language == KeyboardLanguage.ENGLISH) word.lowercase() else word
            val existing = dao.getWord(language.id, normalized)
            dao.upsert(
                WordUsageEntity(
                    languageId = language.id,
                    word = normalized,
                    count = (existing?.count ?: 0) + 1,
                    lastUsed = System.currentTimeMillis()
                )
            )
        } catch (_: Exception) {
            // Never disrupt typing on DB write error
        }
    }

    private fun matchCase(typed: String, suggestion: String): String {
        if (typed.isEmpty()) return suggestion
        return when {
            typed.length > 1 && typed.all { it.isUpperCase() } -> suggestion.uppercase()
            typed[0].isUpperCase() -> suggestion.replaceFirstChar { it.uppercase() }
            else -> suggestion
        }
    }

    private fun dictionaryFor(language: KeyboardLanguage): List<String> = when (language) {
        KeyboardLanguage.SORANI -> SORANI_WORDS
        KeyboardLanguage.ENGLISH -> ENGLISH_WORDS
        KeyboardLanguage.ARABIC -> ARABIC_WORDS
    }

    private fun bigramsFor(language: KeyboardLanguage): Map<String, List<String>> = when (language) {
        KeyboardLanguage.SORANI -> SORANI_BIGRAMS
        KeyboardLanguage.ENGLISH -> ENGLISH_BIGRAMS
        KeyboardLanguage.ARABIC -> ARABIC_BIGRAMS
    }

    private fun starterWordsFor(language: KeyboardLanguage): List<String> = when (language) {
        KeyboardLanguage.SORANI -> listOf("سڵاو", "چۆنیت", "سوپاس", "بەڵێ", "باشە")
        KeyboardLanguage.ENGLISH -> listOf("Hello", "Thank", "Yes", "Sure", "Please")
        KeyboardLanguage.ARABIC -> listOf("مرحباً", "السلام", "شكراً", "نعم", "أهلاً")
    }

    companion object {
        // Frequency-ordered local Kurdish Sorani vocabulary
        val SORANI_WORDS: List<String> = listOf(
            "سڵاو", "چۆنیت", "باشە", "باشم", "سوپاس", "زۆر", "بەڵێ", "نەخێر", "تکایە",
            "بەخێربێیت", "دەستت", "خۆش", "ماڵت", "ئاوا", "بژیت", "خوا", "لەگەڵت", "بێ",
            "کوردستان", "کوردی", "سۆرانی", "هەولێر", "سلێمانی", "دهۆک", "کەرکووک", "هەڵەبجە",
            "من", "تۆ", "ئەو", "ئێمە", "ئێوە", "ئەوان", "چییە", "کێ", "کەی", "کوێ", "بۆچی",
            "ئەمڕۆ", "بەیانی", "دوێنێ", "ئێستا", "پاشان", "دواتر", "کات", "ڕۆژ", "شەو",
            "هاوڕێ", "خێزان", "دایک", "باوک", "برا", "خوشک", "ماڵ", "کار", "قوتابخانە",
            "زانکۆ", "کتێب", "قەڵەم", "مۆبایل", "کیبۆرد", "وشە", "نامە", "وێنە", "ڤیدیۆ",
            "گۆرانی", "ئاو", "نان", "چا", "قاوە", "خواردن", "شیرینی", "سەلامەت", "تەندروست",
            "خۆشەویست", "ژیان", "هیوا", "خەون", "ئاشتی", "ئازادی", "شادی", "پێکەنین", "دڵ",
            "چاو", "دەست", "ڕێگا", "شار", "گوند", "چیا", "ئاسمان", "خۆر", "مانگ", "ئەستێرە",
            "بەهار", "هاوین", "پایز", "زستان", "باران", "بەفر", "گەرم", "سارد", "جوان",
            "باش", "خراپ", "گەورە", "بچووک", "نوێ", "کۆن", "خێرا", "هێواش", "ڕاست", "چەپ",
            "سەرکەوتوو", "پیرۆز", "جەژن", "نەورۆز", "دەڵێم", "دەکەم", "دەچم", "دێم", "دەبینم",
            "دەزانم", "نازانم", "دەوێت", "هەیە", "نییە", "دەبێت", "نابێت", "دەتوانم", "ناتوانم",
            "لێرە", "لەوێ", "پێش", "پاش", "لەسەر", "لەژێر", "لەگەڵ", "بەبێ", "بۆ", "لە",
            "بە", "و", "یان", "بەڵام", "چونکە", "ئەگەر", "هەموو", "هەندێک", "زۆربەی", "کەم",
            "سەرەتا", "کۆتا", "ئاسان", "قورس", "گرنگ", "بەتەواوی", "هەرگیز", "هەمیشە", "بەرەو"
        )

        val SORANI_BIGRAMS: Map<String, List<String>> = mapOf(
            "سڵاو" to listOf("هاوڕێ", "چۆنیت", "لێت", "بەڕێز"),
            "چۆنیت" to listOf("باشیت", "هاوڕێ", "ئەمڕۆ"),
            "سوپاس" to listOf("بۆ", "زۆر", "هاوڕێ", "تکایە"),
            "دەستت" to listOf("خۆش", "سەرکەوتوو", "نەڕزێ"),
            "زۆر" to listOf("سوپاس", "باشە", "جوانە", "خۆشە"),
            "ماڵت" to listOf("ئاوا", "خۆش"),
            "بەیانی" to listOf("باش", "دەتبینم", "کار"),
            "جەژن" to listOf("پیرۆز", "تۆش"),
            "نەورۆز" to listOf("پیرۆز", "بێت"),
            "من" to listOf("باشم", "دەمەوێت", "دەزانم", "لێرەم"),
            "تکایە" to listOf("بۆم", "یارمەتیم", "وەڵام"),
            "خوا" to listOf("لەگەڵت", "حافیز", "ئاگادار")
        )

        // Frequency-ordered local English vocabulary
        val ENGLISH_WORDS: List<String> = listOf(
            "the", "be", "to", "of", "and", "a", "in", "that", "have", "I",
            "it", "for", "not", "on", "with", "he", "as", "you", "do", "at",
            "this", "but", "his", "by", "from", "they", "we", "say", "her", "she",
            "or", "an", "will", "my", "one", "all", "would", "there", "their", "what",
            "so", "up", "out", "if", "about", "who", "get", "which", "go", "me",
            "when", "make", "can", "like", "time", "no", "just", "him", "know", "take",
            "people", "into", "year", "your", "good", "some", "could", "them", "see", "other",
            "than", "then", "now", "look", "only", "come", "its", "over", "think", "also",
            "back", "after", "use", "two", "how", "our", "work", "first", "well", "way",
            "even", "new", "want", "because", "any", "these", "give", "day", "most", "us",
            "hello", "thanks", "thank", "please", "sorry", "great", "awesome", "nice", "yes", "sure",
            "morning", "evening", "night", "today", "tomorrow", "yesterday", "soon", "later", "always", "never",
            "friend", "family", "home", "phone", "message", "keyboard", "kurdish", "arabic", "english", "language",
            "theme", "black", "white", "font", "style", "emoji", "sticker", "voice", "happy", "love",
            "peace", "welcome", "help", "meeting", "schedule", "address", "email", "number", "question", "answer",
            "really", "maybe", "actually", "probably", "already", "together", "everything", "nothing", "something", "someone",
            "here", "right", "okay", "cool", "done", "ready", "waiting", "sending", "working", "typing"
        )

        val ENGLISH_BIGRAMS: Map<String, List<String>> = mapOf(
            "hello" to listOf("everyone", "friend", "how", "there"),
            "thank" to listOf("you", "so", "very"),
            "how" to listOf("are", "is", "do", "about"),
            "are" to listOf("you", "we", "they"),
            "i" to listOf("am", "will", "have", "think", "can"),
            "good" to listOf("morning", "evening", "night", "job", "luck"),
            "see" to listOf("you", "soon", "later"),
            "please" to listOf("let", "send", "help", "check"),
            "thank you" to listOf("so", "very", "for"),
            "on" to listOf("the", "my", "time"),
            "let" to listOf("me", "us", "know"),
            "have" to listOf("a", "to", "you", "not")
        )

        // Frequency-ordered local Arabic vocabulary
        val ARABIC_WORDS: List<String> = listOf(
            "مرحباً", "السلام", "عليكم", "أهلاً", "شكراً", "عفواً", "نعم", "لا", "من", "فضلك",
            "كيف", "حالك", "بخير", "الحمد", "لله", "صباح", "الخير", "مساء", "النور", "تصبح",
            "على", "خير", "مع", "السلامة", "في", "أمان", "الله", "ممتاز", "رائع", "جميل",
            "أنا", "أنت", "أنتِ", "هو", "هي", "نحن", "أنتم", "هم", "هذا", "هذه",
            "ذلك", "تلك", "ما", "ماذا", "متى", "أين", "لماذا", "هل", "الآن", "اليوم",
            "غداً", "أمس", "لاحقاً", "دائماً", "أبداً", "جداً", "قليلاً", "كثيراً", "فقط", "أيضاً",
            "و", "أو", "لكن", "لأن", "إذا", "عندما", "مع", "بدون", "بين", "حول",
            "صديق", "عائلة", "بيت", "عمل", "مدرسة", "جامعة", "كتاب", "قلم", "هاتف", "رسالة",
            "لوحة", "المفاتيح", "العربية", "الكردية", "الإنجليزية", "صورة", "فيديو", "موسيقى", "طعام", "ماء",
            "شاي", "قهوة", "سعيد", "حب", "سلام", "حياة", "أمل", "قلب", "يوم", "ليلة",
            "سريع", "بطيء", "كبير", "صغير", "جديد", "قديم", "سهل", "صعب", "مهم", "جيد",
            "أريد", "أعرف", "أذهب", "آتي", "أعمل", "أكتب", "أقرأ", "أرسل", "أسمع", "أرى",
            "يمكن", "يجب", "موجود", "موافق", "تمام", "حسناً", "إنشاء", "مبارك", "عيد", "سعيد"
        )

        val ARABIC_BIGRAMS: Map<String, List<String>> = mapOf(
            "السلام" to listOf("عليكم"),
            "وعليكم" to listOf("السلام"),
            "صباح" to listOf("الخير", "النور", "الورد"),
            "مساء" to listOf("الخير", "النور"),
            "كيف" to listOf("حالك", "الأمور", "يمكن"),
            "شكراً" to listOf("جزيلاً", "لك", "على"),
            "من" to listOf("فضلك", "أين", "متى"),
            "الحمد" to listOf("لله"),
            "مع" to listOf("السلامة", "الشكر", "التحية"),
            "في" to listOf("أمان", "البيت", "العمل", "الوقت"),
            "عيد" to listOf("مبارك", "سعيد"),
            "مرحباً" to listOf("بك", "يا", "صديقي")
        )
    }
}
