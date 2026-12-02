package com.example.data.remote

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiAiRepository"

enum class AiStudioMode(
    val key: String,
    val title: String,
    val subtitle: String,
    val modelName: String,
    val usesSearchGrounding: Boolean,
    val isLowLatency: Boolean
) {
    SCRIPT(
        key = "SCRIPT",
        title = "Video Script",
        subtitle = "Scene-by-scene hook, body, CTA & visual cues",
        modelName = "gemini-3.8-flash",
        usesSearchGrounding = false,
        isLowLatency = false
    ),
    TITLES(
        key = "TITLES",
        title = "Viral Titles",
        subtitle = "Ultra-fast high-CTR title hooks",
        modelName = "gemini-3.1-flash-lite",
        usesSearchGrounding = false,
        isLowLatency = true
    ),
    CAPTIONS(
        key = "CAPTIONS",
        title = "Captions & Tags",
        subtitle = "Instant social captions, hashtags & timing",
        modelName = "gemini-3.1-flash-lite",
        usesSearchGrounding = false,
        isLowLatency = true
    ),
    IDEAS(
        key = "IDEAS",
        title = "Trending Ideas",
        subtitle = "Live Google Search grounded creator trends",
        modelName = "gemini-4-hydrogen",
        usesSearchGrounding = true,
        isLowLatency = false
    ),
    STORY(
        key = "STORY",
        title = "AI Storytelling",
        subtitle = "Cinematic narrative arc & shot breakdown",
        modelName = "gemini-3.8-flash",
        usesSearchGrounding = false,
        isLowLatency = false
    ),
    EDIT_ADVICE(
        key = "EDIT_ADVICE",
        title = "Smart Edit Coach",
        subtitle = "Pacing, color grade, transitions & AutoCut plan",
        modelName = "gemini-3.1-flash-lite",
        usesSearchGrounding = false,
        isLowLatency = true
    ),
    VOICEOVER(
        key = "VOICEOVER",
        title = "AI Voiceover",
        subtitle = "Narration script ready for on-device TTS & timeline",
        modelName = "gemini-3.8-flash",
        usesSearchGrounding = false,
        isLowLatency = false
    )
}

data class AutoCutSuggestion(
    val suggestedFilterKey: String,
    val suggestedTransition: String,
    val clipDurationSec: Int,
    val overlayTitle: String,
    val pacingTip: String
)

data class AiConnectionTestResult(
    val modelName: String,
    val success: Boolean,
    val latencyMs: Long,
    val message: String
)

class GeminiAiRepository {

    private val scriptCreativeModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel("gemini-3.8-flash")
    }

    private val fastLiteModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel("gemini-3.1-flash-lite")
    }

    private val groundedSearchModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel(
                modelName = "gemini-4-hydrogen",
                tools = listOf(Tool.googleSearch())
            )
    }

    private val autoCutStructuredModel by lazy {
        val schema = Schema.obj(
            properties = mapOf(
                "suggestedFilterKey" to Schema.enumeration(
                    values = listOf(
                        "CYBER_NEON",
                        "CINEMA_TEAL",
                        "WARM_GOLDEN",
                        "NOIR_MONO",
                        "VINTAGE_FILM",
                        "VIVID_POP",
                        "DREAMY_SOFT"
                    ),
                    description = "Best color grading filter preset key"
                ),
                "suggestedTransition" to Schema.enumeration(
                    values = listOf("CROSSFADE", "DISSOLVE", "SLIDE_LEFT", "ZOOM_IN", "FLASH_WHITE", "GLITCH_CUT"),
                    description = "Best clip transition"
                ),
                "clipDurationSec" to Schema.integer(description = "Recommended seconds per clip (2 to 6)"),
                "overlayTitle" to Schema.string(description = "Short punchy 2-4 word video title overlay"),
                "pacingTip" to Schema.string(description = "One-sentence editing pacing recommendation")
            )
        )
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = "gemini-3.1-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
            }
        )
    }

    fun streamContent(mode: AiStudioMode, userTopic: String, projectContext: String): Flow<String> = flow {
        val model = when {
            mode.usesSearchGrounding -> groundedSearchModel
            mode.isLowLatency -> fastLiteModel
            else -> scriptCreativeModel
        }
        val prompt = buildPrompt(mode, userTopic, projectContext)
        val accumulated = StringBuilder()
        withTimeout(60_000L) {
            model.generateContentStream(prompt).collect { chunk ->
                val text = chunk.text.orEmpty()
                if (text.isNotEmpty()) {
                    accumulated.append(text)
                    emit(accumulated.toString())
                }
            }
        }
        if (accumulated.isBlank()) {
            throw IllegalStateException("Gemini returned an empty response.")
        }
    }

    suspend fun generateAutoCutPlan(clipCount: Int, clipTitles: List<String>, mood: String): Result<AutoCutSuggestion> {
        return try {
            val prompt = buildString {
                append("You are an expert CapCut/Premiere video editor for Maya Video AI Studio. ")
                append("Create an AutoCut plan for $clipCount clips (${clipTitles.joinToString(", ")}). ")
                append("Desired vibe/mood: $mood. Keep overlayTitle under 28 characters.")
            }
            val response = withTimeout(45_000L) {
                autoCutStructuredModel.generateContent(prompt)
            }
            val raw = response.text ?: throw IllegalStateException("Model returned empty AutoCut plan.")
            val json = JSONObject(raw)
            Result.success(
                AutoCutSuggestion(
                    suggestedFilterKey = json.optString("suggestedFilterKey", "CINEMA_TEAL"),
                    suggestedTransition = json.optString("suggestedTransition", "ZOOM_IN"),
                    clipDurationSec = json.optInt("clipDurationSec", 3).coerceIn(2, 8),
                    overlayTitle = json.optString("overlayTitle", "MAYA STUDIO CUT"),
                    pacingTip = json.optString("pacingTip", "Sync cuts to the downbeat for maximum retention.")
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AutoCut timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AutoCut failed", e)
            Result.failure(e)
        }
    }

    suspend fun testModelConnection(modelName: String): AiConnectionTestResult {
        val start = System.currentTimeMillis()
        return try {
            val model = when (modelName) {
                "gemini-4-hydrogen" -> groundedSearchModel
                "gemini-3.1-flash-lite" -> fastLiteModel
                else -> scriptCreativeModel
            }
            val response = withTimeout(30_000L) {
                model.generateContent("Reply with: OK")
            }
            val elapsed = System.currentTimeMillis() - start
            val text = response.text?.trim().orEmpty()
            if (text.isNotEmpty()) {
                AiConnectionTestResult(
                    modelName = modelName,
                    success = true,
                    latencyMs = elapsed,
                    message = "Connected (${elapsed}ms): $text"
                )
            } else {
                AiConnectionTestResult(
                    modelName = modelName,
                    success = false,
                    latencyMs = elapsed,
                    message = "Empty response from $modelName"
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val elapsed = System.currentTimeMillis() - start
            Log.e(TAG, "Connection test failed for $modelName", e)
            AiConnectionTestResult(
                modelName = modelName,
                success = false,
                latencyMs = elapsed,
                message = e.localizedMessage ?: "Connection failed"
            )
        }
    }

    private fun buildPrompt(mode: AiStudioMode, topic: String, projectContext: String): String {
        return when (mode) {
            AiStudioMode.SCRIPT -> """
                You are the lead creative director at Maya Video AI Studio.
                Write a production-ready short-form video script about: "$topic".
                Current project context: $projectContext.
                Format clearly with:
                - HOOK (0-3s)
                - SCENE BREAKDOWN (Visuals + On-Screen Text + Camera Motion)
                - VOICEOVER LINES
                - CALL TO ACTION
            """.trimIndent()

            AiStudioMode.TITLES -> """
                Generate 6 punchy, high-CTR video titles and thumbnail hooks for: "$topic".
                Project context: $projectContext.
                Keep each title crisp and creator-focused.
            """.trimIndent()

            AiStudioMode.CAPTIONS -> """
                Write 3 engaging social media captions (Instagram Reels, YouTube Shorts, TikTok) + 12 targeted hashtags for: "$topic".
                Project context: $projectContext.
            """.trimIndent()

            AiStudioMode.IDEAS -> """
                Use up-to-date Google Search data to suggest 5 trending 2026 short-form video concepts, visual formats, and audio pacing trends for: "$topic".
                Explain why each trend is working right now and how to shoot/edit it in Maya Video AI Studio.
            """.trimIndent()

            AiStudioMode.STORY -> """
                Craft a cinematic 3-act visual storytelling treatment (Setup, Tension/Turn, Payoff) for a video about: "$topic".
                Include lighting notes, color grading suggestions, and transition rhythm.
            """.trimIndent()

            AiStudioMode.EDIT_ADVICE -> """
                Act as a senior video editor reviewing this timeline: $projectContext.
                User goal: "$topic".
                Give 5 concrete, actionable editing improvements (cuts, speed ramps, transitions, audio ducking, and color grading).
            """.trimIndent()

            AiStudioMode.VOICEOVER -> """
                Write a clean, natural-sounding voiceover narration script (ready to be read aloud by TTS or recorded) for: "$topic".
                Output ONLY the spoken narration lines separated into short timed beats so it fits a 15-30 second edit cleanly.
            """.trimIndent()
        }
    }
}
