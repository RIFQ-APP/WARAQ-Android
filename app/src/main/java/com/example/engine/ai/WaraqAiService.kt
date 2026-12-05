package com.example.engine.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class GeneratedFlashcard(
    val front: String,
    val back: String,
    val pageNumber: Int
)

data class GeneratedMcqQuestion(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
    val pageNumber: Int
)

class WaraqAiService {

    private val model by lazy {
        Firebase.ai.generativeModel("gemini-3.8-flash")
    }

    private val flashcardsSchema = Schema.obj(
        properties = mapOf(
            "cards" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "front" to Schema.string(description = "Question or term prompt"),
                        "back" to Schema.string(description = "Concise answer or definition"),
                        "pageNumber" to Schema.integer(description = "1-based page number source")
                    )
                )
            )
        )
    )

    private val quizSchema = Schema.obj(
        properties = mapOf(
            "questions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "question" to Schema.string(description = "Question text"),
                        "options" to Schema.array(items = Schema.string(), description = "4 answer choices"),
                        "correctIndex" to Schema.integer(description = "0-based index of the correct option"),
                        "explanation" to Schema.string(description = "Brief explanation citing the page"),
                        "pageNumber" to Schema.integer(description = "1-based source page number")
                    )
                )
            )
        )
    )

    private val flashcardModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = flashcardsSchema
            }
        )
    }

    private val quizModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = quizSchema
            }
        )
    }

    fun streamDocumentAction(
        systemPrompt: String,
        pagesContext: List<Pair<Int, String>>,
        userInstruction: String
    ): Flow<String> = flow {
        val contextBlock = buildGroundedContext(pagesContext)
        val fullPrompt = """
            $systemPrompt
            
            STRICT GROUNDING RULES:
            - Answer ONLY using facts explicitly present in the provided document pages below.
            - Always cite the source page number in brackets, e.g. [صفحة 3] or [Page 3].
            - If the answer or requested information is not present in the provided pages, state clearly that it is not found in the document and do NOT fabricate information.
            
            DOCUMENT PAGES:
            $contextBlock
            
            USER REQUEST:
            $userInstruction
        """.trimIndent()

        val sb = StringBuilder()
        try {
            withTimeout(60_000L) {
                model.generateContentStream(fullPrompt).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        sb.append(piece)
                        emit(sb.toString())
                    }
                }
            }
            if (sb.isBlank()) {
                throw IllegalStateException("Model returned an empty response.")
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI stream timed out", e)
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI stream failed", e)
            throw e
        }
    }

    suspend fun generateFlashcards(
        pagesContext: List<Pair<Int, String>>,
        languageCode: String,
        count: Int = 6
    ): Result<List<GeneratedFlashcard>> {
        val contextBlock = buildGroundedContext(pagesContext)
        val langLabel = if (languageCode == "ar") "Arabic" else "English"
        val prompt = """
            Create $count concise, high-value study flashcards in $langLabel strictly from the document pages below.
            Each card must cite the exact 1-based pageNumber where the fact appears. Do not invent facts outside the text.
            
            $contextBlock
        """.trimIndent()
        return try {
            val response = withTimeout(60_000L) {
                flashcardModel.generateContent(prompt)
            }
            val json = JSONObject(response.text ?: throw IllegalStateException("Empty JSON response"))
            val arr = json.getJSONArray("cards")
            val cards = (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                GeneratedFlashcard(
                    front = obj.getString("front"),
                    back = obj.getString("back"),
                    pageNumber = obj.optInt("pageNumber", 1).coerceAtLeast(1)
                )
            }
            Result.success(cards)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Flashcard generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateMcqQuiz(
        pagesContext: List<Pair<Int, String>>,
        languageCode: String,
        count: Int = 5
    ): Result<List<GeneratedMcqQuestion>> {
        val contextBlock = buildGroundedContext(pagesContext)
        val langLabel = if (languageCode == "ar") "Arabic" else "English"
        val prompt = """
            Create $count multiple-choice questions (4 options each) in $langLabel strictly grounded in the document pages below.
            Include exact 1-based pageNumber and a short explanation citing that page. Do not invent facts outside the text.
            
            $contextBlock
        """.trimIndent()
        return try {
            val response = withTimeout(60_000L) {
                quizModel.generateContent(prompt)
            }
            val json = JSONObject(response.text ?: throw IllegalStateException("Empty JSON response"))
            val arr = json.getJSONArray("questions")
            val questions = (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                val optsArr = obj.getJSONArray("options")
                val opts = (0 until optsArr.length()).map { j -> optsArr.getString(j) }
                GeneratedMcqQuestion(
                    question = obj.getString("question"),
                    options = opts,
                    correctIndex = obj.optInt("correctIndex", 0).coerceIn(0, (opts.size - 1).coerceAtLeast(0)),
                    explanation = obj.optString("explanation", ""),
                    pageNumber = obj.optInt("pageNumber", 1).coerceAtLeast(1)
                )
            }
            Result.success(questions)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Quiz generation failed", e)
            Result.failure(e)
        }
    }

    private fun buildGroundedContext(pagesContext: List<Pair<Int, String>>): String {
        if (pagesContext.isEmpty()) return "(No extractable text available in this document. Run OCR first if scanned.)"
        val sb = StringBuilder()
        var totalChars = 0
        for ((zeroBasedIdx, text) in pagesContext) {
            if (text.isBlank()) continue
            val chunk = "--- [Page ${zeroBasedIdx + 1}] ---\n${text.take(4000)}\n"
            if (totalChars + chunk.length > 32_000) break
            sb.append(chunk)
            totalChars += chunk.length
        }
        return sb.toString().ifBlank { "(No extractable text available. Run OCR first if scanned.)" }
    }

    private companion object {
        const val TAG = "WaraqAiService"
    }
}
