// SPDX-License-Identifier: GPL-3.0-or-later
@file:Suppress("ktlint", "detekt.all")

package be.scri.helpers

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import be.scri.inputmethod.keyboard.ProximityInfo
import be.scri.inputmethod.latin.utils.BinaryDictionaryUtils
import be.scri.latin.NgramContext
import be.scri.latin.common.ComposedData
import be.scri.latin.dictionary.ReadOnlyBinaryDictionary
import be.scri.latin.settings.SettingsValuesForSuggestion
import be.scri.latin.utils.JniUtils
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Handles offloading autocompletion and word suggestions to the native C++ HeliBoard
 * dictionary engine compiled via Android NDK (libjni_latinime.so).
 */
class NativeSuggestionEngine(private val context: Context) {

    companion object {
        private const val TAG = "NativeSuggestionEngine"
        private const val DICT_DIR = "dicts"
        private const val DICT_PREFS = "native_dict_prefs"

        /**
         * Sorts raw native suggestion `(word, score)` pairs by score descending,
         * applies [filter] and [transform], removes case-insensitive duplicates
         * (keeping the highest-scored entry), and caps the result at [limit].
         */
        internal fun rankSuggestions(
            suggestions: List<Pair<String, Int>>?,
            limit: Int,
            filter: (String) -> Boolean = { true },
            transform: (String) -> String = { it },
        ): List<String> {
            if (suggestions.isNullOrEmpty() || limit <= 0) return emptyList()
            return suggestions
                .sortedByDescending { it.second }
                .asSequence()
                .map { it.first }
                .filter(filter)
                .map(transform)
                .filter { it.isNotBlank() }
                .distinctBy { it.lowercase(Locale.ROOT) }
                .take(limit)
                .toList()
        }
    }

    private val engineLock = Any()
    @Volatile private var isClosed = false
    private val loadedDicts = HashMap<String, ReadOnlyBinaryDictionary>()
    @Volatile private var activeProximityInfo: ProximityInfo? = null
    @Volatile private var activeKeyCenters: Map<Int, Pair<Int, Int>> = emptyMap()
    private val engineExecutor =
        Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "scribe-native-engine").apply { isDaemon = true }
        }

    /**
     * Preloads the native dictionary for [language] on the single engine thread so the
     * first keystroke lookup does not block on asset extraction or mmap.
     */
    fun preloadDictionary(language: String) {
        if (!isNativeAvailable || isClosed) return
        try {
            engineExecutor.execute {
                try {
                    getDictionary(language)
                } catch (t: Throwable) {
                    Log.e(TAG, "Error preloading native dictionary for $language", t)
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Skipping preload after engine shutdown", t)
        }
    }

    /**
     * Checks whether the underlying native library (libjni_latinime.so) was loaded successfully.
     */
    val isNativeAvailable: Boolean
        get() = JniUtils.sHaveGestureLib

    private val dummyProximityInfo: ProximityInfo?
        get() =
            synchronized(engineLock) {
                if (isClosed || !isNativeAvailable) return@synchronized null
                cachedDummyProximityInfo ?: try {
                    ProximityInfo().also { cachedDummyProximityInfo = it }
                } catch (t: Throwable) {
                    Log.e(TAG, "Failed to initialize dummy ProximityInfo", t)
                    null
                }
            }

    private var cachedDummyProximityInfo: ProximityInfo? = null

    /**
     * Map a language string to its corresponding main dictionary asset name and Locale.
     */
    private fun getDictInfo(language: String): Pair<String, Locale>? {
        return when (language.lowercase(Locale.ROOT)) {
            "english" -> Pair("main_en-US.dict", Locale.US)
            "german" -> Pair("main_de.dict", Locale.GERMAN)
            "spanish" -> Pair("main_es.dict", Locale("es"))
            "french" -> Pair("main_fr.dict", Locale.FRENCH)
            "italian" -> Pair("main_it.dict", Locale.ITALIAN)
            "portuguese" -> Pair("main_pt-BR.dict", Locale("pt"))
            "russian" -> Pair("main_ru.dict", Locale("ru"))
            "swedish" -> Pair("main_sv.dict", Locale("sv"))
            else -> null
        }
    }

    /**
     * Extracts a dictionary file from the assets to internal storage if not already extracted.
     */
    private fun getOrExtractDictFile(assetName: String): File? {
        val dictsFolder = File(context.filesDir, DICT_DIR)
        if (!dictsFolder.exists() && !dictsFolder.mkdirs()) {
            Log.e(TAG, "Failed to create dicts directory")
            return null
        }

        val targetFile = File(dictsFolder, assetName)
        val existingFile = targetFile.takeIf { it.exists() && it.length() > 0 }
        val prefs = context.getSharedPreferences(DICT_PREFS, Context.MODE_PRIVATE)
        val appUpdateTime = getAppLastUpdateTime()
        if (existingFile != null && prefs.getLong(assetName, -1L) == appUpdateTime) {
            return existingFile
        }

        val tempFile = File(dictsFolder, "$assetName.tmp")
        try {
            context.assets.open("dicts/$assetName").use { inputStream ->
                FileOutputStream(tempFile).use { outputStream ->
                    inputStream.copyTo(outputStream)
                }
            }
            if (!tempFile.renameTo(targetFile)) {
                Log.e(TAG, "Failed to move extracted native dictionary into place: $assetName")
                tempFile.delete()
                return existingFile
            }
            prefs.edit().putLong(assetName, appUpdateTime).apply()
            Log.i(TAG, "Successfully extracted native dictionary: $assetName")
            return targetFile
        } catch (e: IOException) {
            tempFile.delete()
            Log.e(TAG, "Error extracting native dictionary $assetName from assets", e)
            return existingFile
        }
    }

    private fun getAppLastUpdateTime(): Long =
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager
                    .getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
                    .lastUpdateTime
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
            }
        } catch (e: PackageManager.NameNotFoundException) {
            0L
        }

    /**
     * Retrieves or loads the BinaryDictionary for the given language.
     * Protected by [engineLock] so a dictionary is never closed while in use.
     */
    fun getDictionary(language: String): ReadOnlyBinaryDictionary? =
        synchronized(engineLock) {
            if (isClosed || !isNativeAvailable) return@synchronized null

            val cacheKey = language.lowercase(Locale.ROOT)
            loadedDicts[cacheKey]?.let { return@synchronized it }

            val (assetName, locale) = getDictInfo(language) ?: return@synchronized null
            val dictFile = getOrExtractDictFile(assetName) ?: return@synchronized null

            try {
                val dict = ReadOnlyBinaryDictionary(
                    dictFile.absolutePath,
                    0L,
                    dictFile.length(),
                    false, // useFullEditDistance
                    locale,
                    "main"
                )
                if (dict.isValidDictionary) {
                    loadedDicts[cacheKey] = dict
                    Log.i(TAG, "Successfully loaded native dictionary for $language")
                    dict
                } else {
                    Log.e(TAG, "Loaded dictionary for $language is invalid")
                    dict.close()
                    null
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Error initializing ReadOnlyBinaryDictionary for $language", t)
                null
            }
        }

    /**
     * Rebuilds the native [ProximityInfo] from the active [keyboard] layout and
     * releases the previous native handle on the engine thread under [engineLock].
     * Never releases a [ProximityInfo] while a native lookup holds the lock.
     */
    fun updateKeyboardLayout(keyboard: KeyboardBase?) {
        if (!isNativeAvailable || isClosed) return
        val data = ProximityInfoBuilder.fromKeyboard(keyboard) ?: return
        try {
            engineExecutor.execute {
                synchronized(engineLock) {
                    if (isClosed) return@synchronized
                    val previous = activeProximityInfo
                    val replacement =
                        try {
                            data.toNativeProximityInfo()
                        } catch (t: Throwable) {
                            Log.e(TAG, "Failed to build ProximityInfo from keyboard layout", t)
                            return@synchronized
                        }
                    activeProximityInfo = replacement
                    activeKeyCenters = data.keyCenters
                    previous?.release()
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Skipping layout update after engine shutdown", t)
        }
    }

    /**
     * Looks up the center `(x, y)` coordinate for a key code in the active layout.
     */
    fun getKeyCenter(codePoint: Int): Pair<Int, Int>? =
        activeKeyCenters[codePoint] ?: activeKeyCenters[codePoint.toChar().lowercaseChar().code]

    /**
     * Builds an [NgramContext] from up to 3 previous words (most-recent-first)
     * and the sentence-start flag.
     */
    private fun buildNgramContext(context: ExtractedNgramContext): NgramContext {
        if (context.previousWords.isEmpty()) {
            return if (context.isBeginningOfSentence) {
                NgramContext.BEGINNING_OF_SENTENCE
            } else {
                NgramContext.EMPTY_PREV_WORDS_INFO
            }
        }
        val infos =
            context.previousWords
                .take(NgramContextExtractor.MAX_PREVIOUS_WORDS)
                .mapIndexed { index, word ->
                    if (index == context.previousWords.lastIndex && context.isBeginningOfSentence) {
                        NgramContext.WordInfo(word)
                    } else {
                        NgramContext.WordInfo(word)
                    }
                }.toTypedArray()
        return NgramContext(*infos)
    }

    /**
     * Queries the native engine and returns ranked candidates retaining score,
     * candidate kind (completion vs. correction), and autocorrect eligibility.
     */
    fun getRankedCandidates(
        language: String,
        prefix: String,
        ngramContext: ExtractedNgramContext,
        touchCoordinates: List<Pair<Int, Int>>? = null,
        limit: Int = 6,
        profanity: Set<String> = emptySet(),
    ): List<RankedCandidate> =
        synchronized(engineLock) {
            if (isClosed || !isNativeAvailable || prefix.isBlank()) return@synchronized emptyList()
            val proximityInfo = activeProximityInfo ?: dummyProximityInfo ?: return@synchronized emptyList()
            val proxHandle = proximityInfo.nativeProximityInfo
            if (proxHandle == 0L) return@synchronized emptyList()
            val dict = getDictionary(language) ?: return@synchronized emptyList()

            try {
                val composedData = ComposedData.createForWord(prefix, touchCoordinates)
                val nativeContext = buildNgramContext(ngramContext)
                val suggestions = dict.getSuggestions(
                    composedData,
                    nativeContext,
                    proxHandle,
                    SettingsValuesForSuggestion(true, false),
                    1,
                    1.0f,
                    null
                ) ?: return@synchronized emptyList()

                val isCapitalized = StringUtils.isWordCapitalized(prefix)
                suggestions
                    .sortedByDescending { it.mScore }
                    .filter {
                        it.mWord.isNotBlank() &&
                            !StringUtils.containsProfanity(it.mWord, profanity)
                    }
                    .map { info ->
                        val word =
                            if (isCapitalized && info.mWord.firstOrNull()?.isLowerCase() == true) {
                                info.mWord.replaceFirstChar { c -> c.uppercaseChar() }
                            } else {
                                info.mWord
                            }
                        val kind =
                            when {
                                info.mWord.equals(prefix, ignoreCase = true) -> CandidateKind.TYPED
                                info.mWord.startsWith(prefix, ignoreCase = true) -> CandidateKind.COMPLETION
                                else -> CandidateKind.CORRECTION
                            }
                        val isNativeWhitelist =
                            (info.mKindAndFlags and 0xFF) == be.scri.latin.SuggestedWords.SuggestedWordInfo.KIND_WHITELIST ||
                                info.mScore >= Int.MAX_VALUE / 2
                        val appropriate =
                            isNativeWhitelist ||
                                (info.mKindAndFlags and be.scri.latin.SuggestedWords.SuggestedWordInfo.KIND_FLAG_APPROPRIATE_FOR_AUTO_CORRECTION) != 0
                        val normalizedScore =
                            try {
                                BinaryDictionaryUtils.calcNormalizedScore(prefix, word, info.mScore)
                            } catch (t: Throwable) {
                                0.0f
                            }
                        RankedCandidate(
                            word = word,
                            score = info.mScore,
                            kind = kind,
                            autoCommitConfidence = info.mAutoCommitFirstWordConfidence,
                            appropriateForAutocorrect = appropriate,
                            normalizedScore = normalizedScore,
                        )
                    }
                    .distinctBy { it.word.lowercase(Locale.ROOT) }
                    .take(limit)
            } catch (t: Throwable) {
                Log.e(TAG, "Error fetching ranked native candidates", t)
                emptyList()
            }
        }

    /**
     * Queries the native dictionary engine for autocomplete suggestions given a typed prefix.
     */
    fun getAutocompletions(
        language: String,
        prefix: String,
        previousWord: String? = null,
        limit: Int = 3,
        profanity: Set<String> = emptySet(),
        touchCoordinates: List<Pair<Int, Int>>? = null,
    ): List<String> =
        synchronized(engineLock) {
            if (isClosed || !isNativeAvailable || prefix.isBlank()) return@synchronized emptyList()
            val proximityInfo = activeProximityInfo ?: dummyProximityInfo ?: return@synchronized emptyList()
            val proxHandle = proximityInfo.nativeProximityInfo
            if (proxHandle == 0L) return@synchronized emptyList()
            val dict = getDictionary(language) ?: return@synchronized emptyList()

            try {
                val composedData = ComposedData.createForWord(prefix, touchCoordinates)
                val ngramContext =
                    if (previousWord.isNullOrBlank()) {
                        NgramContext.EMPTY_PREV_WORDS_INFO
                    } else {
                        NgramContext(NgramContext.WordInfo(previousWord))
                    }
                val suggestions = dict.getSuggestions(
                    composedData,
                    ngramContext,
                    proxHandle, // proximityInfoHandle
                    SettingsValuesForSuggestion(true, false), // blockPotentiallyOffensive, spaceAwareGesture
                    1, // sessionId
                    1.0f, // weightForLocale
                    null // inOutWeightOfLangModelVsSpatialModel
                )

                val isCapitalized = StringUtils.isWordCapitalized(prefix)
                rankSuggestions(
                    suggestions = suggestions?.map { it.mWord to it.mScore },
                    limit = limit,
                    filter = {
                        it.isNotBlank() &&
                            it.startsWith(prefix, ignoreCase = true) &&
                            it.lowercase(Locale.ROOT) != prefix.lowercase(Locale.ROOT) &&
                            !StringUtils.containsProfanity(it, profanity)
                    },
                    transform = { if (isCapitalized) it.replaceFirstChar { c -> c.uppercaseChar() } else it },
                )
            } catch (t: Throwable) {
                Log.e(TAG, "Error fetching native suggestions", t)
                emptyList()
            }
        }

    /**
     * Checks whether the given word is itself a complete, valid word in the native dictionary,
     * independent of whatever completions [getAutocompletions] returns for it.
     */
    fun isValidWord(language: String, word: String): Boolean =
        synchronized(engineLock) {
            if (isClosed || word.isBlank()) return@synchronized false
            val dict = getDictionary(language) ?: return@synchronized false

            try {
                dict.isValidWord(word) ||
                    dict.isValidWord(word.lowercase(Locale.ROOT)) ||
                    dict.isValidWord(word.replaceFirstChar { it.uppercaseChar() })
            } catch (e: Exception) {
                Log.e(TAG, "Error checking dictionary validity for $word", e)
                false
            }
        }

    /**
     * Queries the native dictionary engine for next-word suggestions (bigram/trigram predictions) given the last typed word.
     */
    fun getNextWordSuggestions(
        language: String,
        lastWord: String?,
        limit: Int = 3,
        profanity: Set<String> = emptySet()
    ): List<String> =
        synchronized(engineLock) {
            if (isClosed || !isNativeAvailable || lastWord.isNullOrBlank()) return@synchronized emptyList()
            val proximityInfo = activeProximityInfo ?: dummyProximityInfo ?: return@synchronized emptyList()
            val proxHandle = proximityInfo.nativeProximityInfo
            if (proxHandle == 0L) return@synchronized emptyList()
            val dict = getDictionary(language) ?: return@synchronized emptyList()

            try {
                val wordInfo = NgramContext.WordInfo(lastWord)
                val ngramContext = NgramContext(wordInfo)
                val composedData = ComposedData.createForWord("")
                val suggestions = dict.getSuggestions(
                    composedData,
                    ngramContext,
                    proxHandle, // proximityInfoHandle
                    SettingsValuesForSuggestion(true, false), // blockPotentiallyOffensive, spaceAwareGesture
                    1, // sessionId
                    1.0f, // weightForLocale
                    null // inOutWeightOfLangModelVsSpatialModel
                )

                rankSuggestions(
                    suggestions = suggestions?.map { it.mWord to it.mScore },
                    limit = limit,
                    filter = {
                        it.isNotBlank() &&
                            it.lowercase(Locale.ROOT) != lastWord.lowercase(Locale.ROOT) &&
                            !StringUtils.containsProfanity(it, profanity)
                    },
                )
            } catch (t: Throwable) {
                Log.e(TAG, "Error fetching native next-word suggestions", t)
                emptyList()
            }
        }

    /**
     * Marks the engine closed, waits for [engineLock] so no native call is in flight,
     * releases all [ProximityInfo] handles and dictionaries, and shuts down [engineExecutor].
     */
    fun close() {
        isClosed = true
        synchronized(engineLock) {
            activeProximityInfo?.release()
            activeProximityInfo = null
            activeKeyCenters = emptyMap()
            cachedDummyProximityInfo?.release()
            cachedDummyProximityInfo = null
            for (dict in loadedDicts.values) {
                try {
                    dict.close()
                } catch (t: Throwable) {
                    Log.e(TAG, "Error closing dictionary", t)
                }
            }
            loadedDicts.clear()
        }
        engineExecutor.shutdown()
    }
}
