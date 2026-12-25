package com.sunny.supernotepocket.data

import android.graphics.Bitmap
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

enum class AiMode {
    TRANSCRIBE,
    SUMMARIZE,
}

enum class AiScope {
    CURRENT_PAGE,
    WHOLE_NOTE,
}

data class GeminiModelOption(
    val id: String,
    val displayName: String,
    val description: String = "",
)

class GeminiNoteClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .build(),
) {

    suspend fun analyzePage(
        apiKey: String,
        bitmap: Bitmap,
        mode: AiMode,
        modelId: String = AppPreferencesStore.DEFAULT_GEMINI_MODEL,
    ): String = withContext(Dispatchers.IO) {
        val trimmedKey = requireValidKey(apiKey)

        val pngBytes = ByteArrayOutputStream().use { output ->
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                throw IOException("Failed to encode the active page bitmap as PNG.")
            }
            output.toByteArray()
        }
        val base64Png = Base64.encodeToString(pngBytes, Base64.NO_WRAP)

        val prompt = when (mode) {
            AiMode.TRANSCRIBE -> TRANSCRIBE_PROMPT
            AiMode.SUMMARIZE -> SUMMARIZE_PROMPT
        }

        val parts = JSONArray()
            .put(JSONObject().put("text", prompt))
            .put(
                JSONObject().put(
                    "inline_data",
                    JSONObject()
                        .put("mime_type", "image/png")
                        .put("data", base64Png),
                ),
            )

        executeGenerateContent(trimmedKey, modelId, parts)
    }

    suspend fun analyzeWholeNote(
        apiKey: String,
        pages: List<Pair<Int, ByteArray>>,
        mode: AiMode,
        modelId: String = AppPreferencesStore.DEFAULT_GEMINI_MODEL,
        onStatus: (String) -> Unit = {},
    ): String = withContext(Dispatchers.IO) {
        val trimmedKey = requireValidKey(apiKey)
        if (pages.isEmpty()) {
            throw IllegalArgumentException("No pages available to process.")
        }

        val batches = partitionIntoBatches(pages)
        val batchPrompt = when (mode) {
            AiMode.TRANSCRIBE -> WHOLE_NOTE_TRANSCRIBE_PROMPT
            AiMode.SUMMARIZE -> WHOLE_NOTE_SUMMARIZE_PROMPT
        }

        val partialResults = mutableListOf<String>()
        batches.forEachIndexed { index, batch ->
            coroutineContext.ensureActive()
            val statusMessage = if (batches.size == 1) {
                when (mode) {
                    AiMode.TRANSCRIBE -> "Transcribing all ${pages.size} pages to Markdown…"
                    AiMode.SUMMARIZE -> "Summarizing all ${pages.size} pages with Gemini…"
                }
            } else {
                when (mode) {
                    AiMode.TRANSCRIBE -> "Transcribing part ${index + 1} of ${batches.size} with Gemini…"
                    AiMode.SUMMARIZE -> "Summarizing part ${index + 1} of ${batches.size} with Gemini…"
                }
            }
            onStatus(statusMessage)

            val parts = JSONArray().put(JSONObject().put("text", batchPrompt))
            for ((pageNumber, pngBytes) in batch) {
                val base64Png = Base64.encodeToString(pngBytes, Base64.NO_WRAP)
                parts.put(JSONObject().put("text", "Page $pageNumber:"))
                parts.put(
                    JSONObject().put(
                        "inline_data",
                        JSONObject()
                            .put("mime_type", "image/png")
                            .put("data", base64Png),
                    ),
                )
            }
            partialResults.add(executeGenerateContent(trimmedKey, modelId, parts))
        }

        if (partialResults.size == 1) {
            return@withContext partialResults.first()
        }

        return@withContext when (mode) {
            AiMode.TRANSCRIBE -> partialResults.joinToString(separator = "\n\n")
            AiMode.SUMMARIZE -> {
                coroutineContext.ensureActive()
                onStatus("Combining summary across all ${pages.size} pages…")
                val combinedInput = partialResults.mapIndexed { idx, summary ->
                    "### Part ${idx + 1}\n$summary"
                }.joinToString(separator = "\n\n")
                val mergeParts = JSONArray().put(
                    JSONObject().put(
                        "text",
                        "$MERGE_SUMMARIES_PROMPT\n\n$combinedInput",
                    ),
                )
                executeGenerateContent(trimmedKey, modelId, mergeParts)
            }
        }
    }

    suspend fun fetchAvailableModels(apiKey: String): List<GeminiModelOption> =
        withContext(Dispatchers.IO) {
            val trimmedKey = requireValidKey(apiKey)
            val request = Request.Builder()
                .url("$MODELS_BASE_URL?pageSize=100")
                .addHeader("x-goog-api-key", trimmedKey)
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                val responseBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val apiError = parseErrorMessage(responseBody)
                    throw IOException(
                        apiError ?: "Failed to fetch Gemini models (HTTP ${response.code})."
                    )
                }

                val root = JSONObject(responseBody)
                val modelsArray = root.optJSONArray("models") ?: return@use emptyList()
                val excludedTokens = listOf("embedding", "tts", "imagen", "aqa", "learnlm")

                buildList {
                    for (i in 0 until modelsArray.length()) {
                        val obj = modelsArray.optJSONObject(i) ?: continue
                        val rawName = obj.optString("name")
                        val id = rawName.removePrefix("models/").trim()
                        if (!id.startsWith("gemini-")) continue
                        if (excludedTokens.any { id.contains(it, ignoreCase = true) }) continue

                        val methods = obj.optJSONArray("supportedGenerationMethods") ?: continue
                        var supportsGenerate = false
                        for (j in 0 until methods.length()) {
                            if (methods.optString(j) == "generateContent") {
                                supportsGenerate = true
                                break
                            }
                        }
                        if (!supportsGenerate) continue

                        val displayName = obj.optString("displayName").ifBlank { id }
                        val description = obj.optString("description")
                        add(
                            GeminiModelOption(
                                id = id,
                                displayName = displayName,
                                description = description,
                            ),
                        )
                    }
                }
            }
        }

    private fun requireValidKey(apiKey: String): String {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            throw IllegalStateException("Please set your Gemini API key first.")
        }
        return trimmedKey
    }

    private fun partitionIntoBatches(
        pages: List<Pair<Int, ByteArray>>,
    ): List<List<Pair<Int, ByteArray>>> {
        val batches = mutableListOf<MutableList<Pair<Int, ByteArray>>>()
        var currentBatch = mutableListOf<Pair<Int, ByteArray>>()
        var currentBytes = 0

        for (entry in pages) {
            val pageSize = entry.second.size
            val wouldExceedCount = currentBatch.size >= MAX_PAGES_PER_BATCH
            val wouldExceedBytes =
                currentBatch.isNotEmpty() && (currentBytes + pageSize) > MAX_RAW_BYTES_PER_BATCH

            if (wouldExceedCount || wouldExceedBytes) {
                batches.add(currentBatch)
                currentBatch = mutableListOf()
                currentBytes = 0
            }

            currentBatch.add(entry)
            currentBytes += pageSize
        }

        if (currentBatch.isNotEmpty()) {
            batches.add(currentBatch)
        }
        return batches
    }

    private fun executeGenerateContent(
        apiKey: String,
        modelId: String,
        parts: JSONArray,
    ): String {
        val normalizedModel = modelId.trim().removePrefix("models/")
            .ifBlank { AppPreferencesStore.DEFAULT_GEMINI_MODEL }
        val endpoint = "$MODELS_BASE_URL/$normalizedModel:generateContent"

        val payload = JSONObject().put(
            "contents",
            JSONArray().put(JSONObject().put("parts", parts)),
        )

        val request = Request.Builder()
            .url(endpoint)
            .addHeader("x-goog-api-key", apiKey)
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val responseBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val apiError = parseErrorMessage(responseBody)
                throw IOException(
                    apiError ?: "Gemini API request failed (HTTP ${response.code})."
                )
            }
            return extractGeneratedText(responseBody)
        }
    }

    private fun parseErrorMessage(rawBody: String): String? {
        return try {
            val json = JSONObject(rawBody)
            json.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    private fun extractGeneratedText(rawBody: String): String {
        val root = JSONObject(rawBody)
        val candidates = root.optJSONArray("candidates")
            ?: throw IOException("Gemini returned no candidates for this request.")
        if (candidates.length() == 0) {
            val blockReason = root.optJSONObject("promptFeedback")?.optString("blockReason")
            throw IOException(
                if (!blockReason.isNullOrBlank()) {
                    "Gemini blocked this request ($blockReason)."
                } else {
                    "Gemini returned an empty response."
                }
            )
        }

        val firstCandidate = candidates.getJSONObject(0)
        val parts = firstCandidate.optJSONObject("content")?.optJSONArray("parts")
            ?: throw IOException("Gemini response did not contain any text content.")

        val textBuilder = StringBuilder()
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            // Skip internal reasoning/thought parts emitted by thinking models (e.g., Gemini Helium / 4).
            if (part.optBoolean("thought", false)) continue
            val partText = part.optString("text")
            if (partText.isNotEmpty()) {
                if (textBuilder.isNotEmpty()) textBuilder.append('\n')
                textBuilder.append(partText)
            }
        }

        val result = textBuilder.toString().trim()
        if (result.isEmpty()) {
            throw IOException("Gemini returned blank output for this request.")
        }
        return result
    }

    companion object {
        private const val MODELS_BASE_URL =
            "https://generativelanguage.googleapis.com/v1beta/models"
        private const val MAX_PAGES_PER_BATCH = 12
        private const val MAX_RAW_BYTES_PER_BATCH = 10 * 1024 * 1024
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        val PRESET_MODELS: List<GeminiModelOption> = listOf(
            GeminiModelOption(
                id = "gemini-helium",
                displayName = "Gemini Helium",
                description = "Default — fast, high-efficiency 1M-context model",
            ),
            GeminiModelOption(
                id = "gemini-4-neon",
                displayName = "Gemini 4 Neon",
                description = "Flagship reasoning for dense notes & diagrams",
            ),
            GeminiModelOption(
                id = "gemini-4-carbon",
                displayName = "Gemini 4 Carbon",
                description = "Balanced speed and intelligence",
            ),
            GeminiModelOption(
                id = "gemini-3.7-flash",
                displayName = "Gemini 3.7 Flash",
                description = "High-efficiency Gemini 3 Flash",
            ),
            GeminiModelOption(
                id = "gemini-2.5-flash",
                displayName = "Gemini 2.5 Flash",
                description = "Legacy fallback",
            ),
        )

        private val TRANSCRIBE_PROMPT = """
            Transcribe all handwritten text, lists, and diagrams from this Supernote notebook page into clean, well-structured Obsidian Markdown.
            Preserve headings, bullet hierarchies, `- [ ]` checkboxes, and Markdown tables.
            Describe diagrams concisely in structured Markdown (or a simple Mermaid/bullet outline when helpful).
            Output only the Markdown transcription with zero filler commentary, preamble, or wrapping code fences.
        """.trimIndent()

        private val WHOLE_NOTE_TRANSCRIBE_PROMPT = """
            Transcribe all handwritten text, lists, and diagrams from the provided Supernote notebook pages in exact page order into clean, well-structured Obsidian Markdown.
            Start each page's transcription with a `## Page N` heading matching the provided page label.
            Preserve headings (using `###` or lower inside each page), bullet hierarchies, `- [ ]` checkboxes, and Markdown tables.
            Describe diagrams concisely in structured Markdown (or a simple Mermaid/bullet outline when helpful).
            Output only the Markdown transcription with zero filler commentary, preamble, or wrapping code fences.
        """.trimIndent()

        private val SUMMARIZE_PROMPT = """
            Analyze this Supernote notebook page and return clean Markdown with exactly these two sections:

            ## Key Takeaways
            (Concise bullet points summarizing the core ideas, notes, and decisions on this page.)

            ## Action Items
            (Every concrete task or follow-up formatted as `- [ ] Task description` ready for TickTick. If no action items exist, write `- None listed.`.)

            Output only the Markdown with zero filler commentary or wrapping code fences.
        """.trimIndent()

        private val WHOLE_NOTE_SUMMARIZE_PROMPT = """
            Analyze all of the provided Supernote notebook pages together and return clean Markdown with exactly these two sections:

            ## Key Takeaways
            (Concise, unified bullet points summarizing the core ideas, notes, and decisions across these pages.)

            ## Action Items
            (Every concrete task or follow-up formatted as `- [ ] Task description` ready for TickTick, deduplicated across pages. If no action items exist, write `- None listed.`.)

            Output only the Markdown with zero filler commentary or wrapping code fences.
        """.trimIndent()

        private val MERGE_SUMMARIES_PROMPT = """
            Merge the partial notebook summaries below into a single cohesive Markdown summary with exactly these two sections, deduplicating overlapping points and tasks:

            ## Key Takeaways
            (Concise bullet points summarizing the entire notebook.)

            ## Action Items
            (All unique concrete tasks formatted as `- [ ] Task description` ready for TickTick. If no action items exist, write `- None listed.`.)

            Output only the Markdown with zero filler commentary or wrapping code fences.
        """.trimIndent()
    }
}
