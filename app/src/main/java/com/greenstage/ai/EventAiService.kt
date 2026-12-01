package com.greenstage.ai

import com.greenstage.data.model.CampusConstants
import com.greenstage.data.model.Event
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.sqrt

data class AiEventAnalysis(
    val suggestedPrimaryCategory: String,
    val suggestedSecondaryCategories: List<String>,
    val extractedSkills: List<String>,
    val suggestedEventType: String,
    val summary: String,
    val isFromRemoteAi: Boolean = false
)

data class AiModerationAssessment(
    val flaggedReasons: List<String>,
    val spamRiskScore: Int,
    val summaryNote: String,
    val isFromRemoteAi: Boolean = false
)

data class AiSemanticMatch(
    val similarityScore: Double,
    val matchedConcepts: List<String>,
    val explanation: String
)

interface EventAiService {
    suspend fun analyzeEvent(title: String, description: String): AiEventAnalysis
    suspend fun assessModeration(event: Event, existingEvents: List<Event>): AiModerationAssessment
    fun computeSemanticMatch(interests: List<String>, event: Event): AiSemanticMatch
}

/**
 * Deterministic on-device semantic and NLP engine.
 * Works fully offline without API keys and acts as a guaranteed fallback
 * if a remote AI backend is unavailable or unconfigured.
 */
class LocalSemanticAiService : EventAiService {

    private val conceptOntology: Map<String, List<String>> = mapOf(
        "Artificial Intelligence" to listOf("ai", "artificial intelligence", "generative ai", "llm", "llms", "large language model", "chatgpt", "gemini", "rag", "prompt", "agent", "agents", "intelligent", "neural"),
        "Machine Learning" to listOf("ml", "machine learning", "deep learning", "tensorflow", "pytorch", "scikit", "neural network", "model training", "data science", "computer vision", "nlp", "classification"),
        "Android Development" to listOf("android", "kotlin", "jetpack compose", "compose", "mobile application", "mobile app", "apk", "gradle", "material 3", "viewmodel", "coroutines", "play store"),
        "Web Development" to listOf("web", "html", "css", "javascript", "typescript", "react", "nextjs", "angular", "vue", "node", "frontend", "backend", "full stack", "api", "rest"),
        "Cybersecurity" to listOf("cyber", "cybersecurity", "security", "ctf", "capture the flag", "pentest", "ethical hacking", "infosec", "vulnerability", "encryption", "owasp", "firewall", "malware"),
        "Cloud Computing" to listOf("cloud", "aws", "gcp", "google cloud", "azure", "docker", "kubernetes", "devops", "serverless", "firebase", "ci/cd", "microservices"),
        "Hackathons" to listOf("hackathon", "hack", "buildathon", "ideathon", "prototype", "24-hour", "48-hour", "sprint", "team coding"),
        "Entrepreneurship" to listOf("startup", "entrepreneurship", "founder", "pitch", "venture", "business model", "mvp", "incubation", "funding", "product management"),
        "Music" to listOf("music", "concert", "band", "jam", "acoustic", "singing", "vocal", "orchestra", "dj", "jazz", "classical", "instrument"),
        "Dance" to listOf("dance", "choreography", "hip hop", "classical dance", "freestyle", "flashmob", "stage performance"),
        "Sports" to listOf("sports", "tournament", "cricket", "football", "basketball", "badminton", "athletics", "marathon", "chess", "esports", "match"),
        "Photography" to listOf("photography", "camera", "dslr", "photo walk", "portrait", "editing", "lightroom", "videography", "film", "cinematography"),
        "Debate" to listOf("debate", "mun", "model united nations", "public speaking", "oratory", "parliamentary", "speech", "panel"),
        "Cultural Activities" to listOf("cultural", "fest", "drama", "theatre", "art", "literature", "poetry", "heritage", "festival"),
        "Design" to listOf("design", "ui", "ux", "figma", "graphic", "typography", "illustration", "branding", "prototyping", "product design"),
        "Robotics" to listOf("robotics", "robot", "arduino", "raspberry pi", "iot", "embedded", "drone", "hardware", "sensors", "mechatronics", "ros"),
        "Research" to listOf("research", "paper", "journal", "symposium", "thesis", "ieee", "publication", "experiment", "conference", "academic"),
        "Career Development" to listOf("career", "resume", "interview", "placement", "internship", "linkedin", "networking", "alumni", "mentorship", "mock interview")
    )

    private val spamKeywords = listOf(
        "guaranteed income", "crypto giveaway", "win free iphone", "click now",
        "urgent cash", "earn money fast", "wire transfer", "whatsapp me", "telegram group"
    )

    override suspend fun analyzeEvent(title: String, description: String): AiEventAnalysis {
        val text = "$title $description".lowercase()
        val scoredCategories = conceptOntology.mapValues { (_, keywords) ->
            keywords.sumOf { kw -> if (text.contains(kw)) (if (title.lowercase().contains(kw)) 3 else 1) else 0 }
        }.filter { it.value > 0 }.entries.sortedByDescending { it.value }

        val primary = scoredCategories.firstOrNull()?.key ?: inferFallbackCategory(text)
        val secondary = scoredCategories.drop(1).take(3).map { it.key }
        val skills = extractSkills(text)
        val eventType = inferEventType(text)
        val summary = summarize(title, description)

        return AiEventAnalysis(
            suggestedPrimaryCategory = primary,
            suggestedSecondaryCategories = secondary,
            extractedSkills = skills,
            suggestedEventType = eventType,
            summary = summary,
            isFromRemoteAi = false
        )
    }

    override suspend fun assessModeration(event: Event, existingEvents: List<Event>): AiModerationAssessment {
        val flags = mutableListOf<String>()
        var score = 0
        val combined = "${event.title} ${event.description}".lowercase()

        val matchedSpam = spamKeywords.filter { combined.contains(it) }
        if (matchedSpam.isNotEmpty()) {
            flags += "Spam-like phrasing detected (${matchedSpam.joinToString(", ")})"
            score += 45
        }

        val upperLetters = event.title.count { it.isUpperCase() }
        if (event.title.length > 8 && upperLetters.toDouble() / event.title.length > 0.7) {
            flags += "Excessive capitalization in title"
            score += 15
        }

        if (event.description.contains("!!!") || event.title.contains("!!!")) {
            flags += "Sensational punctuation detected"
            score += 10
        }

        val nearDuplicate = existingEvents.firstOrNull { other ->
            other.id != event.id && !other.isCancelled &&
                cosineSimilarity(tokenize("${event.title} ${event.description}"), tokenize("${other.title} ${other.description}")) > 0.78
        }
        if (nearDuplicate != null) {
            flags += "Near-duplicate content to '${nearDuplicate.title}'"
            score += 30
        }

        val note = if (flags.isEmpty()) {
            "Assistive check found no obvious spam or policy anomalies."
        } else {
            "Assistive moderation flags (${flags.size}): review recommended before approval."
        }

        return AiModerationAssessment(
            flaggedReasons = flags,
            spamRiskScore = score.coerceIn(0, 100),
            summaryNote = note,
            isFromRemoteAi = false
        )
    }

    override fun computeSemanticMatch(interests: List<String>, event: Event): AiSemanticMatch {
        if (interests.isEmpty()) {
            return AiSemanticMatch(0.0, emptyList(), "Popular campus event")
        }

        val eventBlob = buildString {
            append(event.title).append(' ')
            append(event.description).append(' ')
            append(event.category).append(' ')
            append(event.secondaryCategories.joinToString(" ")).append(' ')
            append(event.tags.joinToString(" ")).append(' ')
            append(event.aiExtractedSkills.joinToString(" ")).append(' ')
            append(event.eventType)
        }.lowercase()

        val eventTokens = expandConcepts(tokenize(eventBlob))
        val matchedInterests = mutableListOf<String>()
        val matchedKeywords = mutableSetOf<String>()
        var bestScore = 0.0

        for (interest in interests) {
            val interestLower = interest.lowercase().trim()
            val baseTokens = tokenize(interestLower)
            val expanded = expandInterestTokens(interest, baseTokens)
            val sim = cosineSimilarity(expanded, eventTokens)

            val ontologyHits = conceptOntology.entries
                .filter { (key, kws) ->
                    key.equals(interest, ignoreCase = true) ||
                        kws.any { interestLower.contains(it) } ||
                        interestLower.contains(key.lowercase())
                }
                .flatMap { it.value }
                .filter { kw -> eventBlob.contains(kw) }

            val directHit = eventBlob.contains(interestLower)
            val combinedInterestScore = (sim * 0.75) + (if (directHit) 0.35 else 0.0) + (ontologyHits.size.coerceAtMost(4) * 0.12)

            if (combinedInterestScore >= 0.18 || directHit || ontologyHits.isNotEmpty()) {
                matchedInterests += interest
                matchedKeywords.addAll(ontologyHits.take(2))
            }
            if (combinedInterestScore > bestScore) {
                bestScore = combinedInterestScore
            }
        }

        val finalScore = (bestScore + (matchedInterests.size * 0.08)).coerceIn(0.0, 1.0)
        val explanation = when {
            matchedInterests.isNotEmpty() && matchedKeywords.isNotEmpty() ->
                "Recommended because you are interested in ${matchedInterests.take(2).joinToString(" & ")} (${matchedKeywords.take(2).joinToString(", ")})."
            matchedInterests.isNotEmpty() ->
                "Recommended because you are interested in ${matchedInterests.take(2).joinToString(" & ")}."
            else ->
                "Matches your campus profile and upcoming activity."
        }

        return AiSemanticMatch(
            similarityScore = finalScore,
            matchedConcepts = matchedInterests.distinct(),
            explanation = explanation
        )
    }

    private fun expandInterestTokens(interest: String, baseTokens: Map<String, Double>): Map<String, Double> {
        val result = baseTokens.toMutableMap()
        val lower = interest.lowercase()
        conceptOntology.forEach { (key, synonyms) ->
            if (key.equals(interest, ignoreCase = true) || synonyms.any { lower.contains(it) } || lower.contains(key.lowercase())) {
                synonyms.forEach { syn ->
                    syn.split(" ").forEach { tok ->
                        if (tok.length > 1) result[tok] = (result[tok] ?: 0.0) + 0.8
                    }
                }
            }
        }
        return result
    }

    private fun expandConcepts(tokens: Map<String, Double>): Map<String, Double> {
        val result = tokens.toMutableMap()
        conceptOntology.forEach { (concept, synonyms) ->
            val hits = synonyms.count { syn -> tokens.keys.any { it == syn || syn.contains(it) && it.length > 3 } }
            if (hits > 0) {
                concept.lowercase().split(" ").forEach { tok ->
                    result[tok] = (result[tok] ?: 0.0) + 0.7
                }
            }
        }
        return result
    }

    private fun tokenize(text: String): Map<String, Double> {
        val stopWords = setOf("the", "and", "for", "with", "your", "you", "this", "that", "from", "into", "are", "about", "build", "building")
        val counts = mutableMapOf<String, Double>()
        text.lowercase()
            .replace(Regex("[^a-z0-9+# ]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length > 1 && it !in stopWords }
            .forEach { token ->
                val stemmed = when {
                    token.endsWith("ing") && token.length > 5 -> token.dropLast(3)
                    token.endsWith("s") && token.length > 4 && !token.endsWith("ss") -> token.dropLast(1)
                    else -> token
                }
                counts[stemmed] = (counts[stemmed] ?: 0.0) + 1.0
            }
        return counts
    }

    private fun cosineSimilarity(a: Map<String, Double>, b: Map<String, Double>): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        var dot = 0.0
        var normA = 0.0
        var normB = 0.0
        for ((k, v) in a) {
            normA += v * v
            dot += v * (b[k] ?: 0.0)
        }
        for (v in b.values) {
            normB += v * v
        }
        val denom = sqrt(normA) * sqrt(normB)
        return if (denom == 0.0) 0.0 else dot / denom
    }

    private fun extractSkills(text: String): List<String> {
        val knownSkills = listOf(
            "Kotlin", "Jetpack Compose", "Android", "Python", "TensorFlow", "PyTorch",
            "LLMs", "Generative AI", "React", "TypeScript", "Node.js", "Firebase",
            "Docker", "Kubernetes", "AWS", "Google Cloud", "Cybersecurity", "UI/UX",
            "Figma", "Robotics", "Arduino", "IoT", "Public Speaking", "Photography",
            "Sustainability", "Leadership", "Machine Learning"
        )
        return knownSkills.filter { text.contains(it.lowercase()) }.take(6)
    }

    private fun inferEventType(text: String): String {
        return when {
            text.contains("hackathon") || text.contains("buildathon") -> "Hackathon"
            text.contains("workshop") || text.contains("hands-on") || text.contains("bootcamp") -> "Workshop"
            text.contains("competition") || text.contains("contest") || text.contains("tournament") -> "Competition"
            text.contains("seminar") || text.contains("symposium") || text.contains("conference") -> "Seminar"
            text.contains("concert") || text.contains("fest") || text.contains("cultural") || text.contains("dance") -> "Cultural"
            text.contains("match") || text.contains("sports") || text.contains("marathon") -> "Sports"
            text.contains("talk") || text.contains("keynote") || text.contains("speaker") -> "Talk"
            else -> "Workshop"
        }
    }

    private fun inferFallbackCategory(text: String): String {
        return when {
            text.contains("sustainab") || text.contains("green") || text.contains("climate") -> "Sustainability"
            text.contains("tech") || text.contains("software") || text.contains("code") -> "Technology"
            text.contains("workshop") -> "Workshop"
            else -> CampusConstants.EVENT_CATEGORIES.first()
        }
    }

    private fun summarize(title: String, description: String): String {
        val clean = description.trim().replace(Regex("\\s+"), " ")
        if (clean.isBlank()) return title
        val firstSentence = clean.split(Regex("(?<=[.!?])\\s+")).firstOrNull()?.takeIf { it.length >= 24 } ?: clean
        return if (firstSentence.length <= 140) firstSentence else firstSentence.take(137).trimEnd() + "..."
    }
}

/**
 * Optional remote AI backend proxy (e.g. Firebase Cloud Function) that NEVER embeds API keys
 * in the Android binary, validates structured JSON output, and safely falls back to
 * [LocalSemanticAiService] whenever unconfigured or unreachable.
 */
class HybridEventAiService(
    private val aiBackendUrl: String = "",
    private val fallback: LocalSemanticAiService = LocalSemanticAiService()
) : EventAiService {

    override suspend fun analyzeEvent(title: String, description: String): AiEventAnalysis {
        if (aiBackendUrl.isBlank()) {
            return fallback.analyzeEvent(title, description)
        }
        return runCatching {
            withContext(Dispatchers.IO) {
                val payload = JSONObject().apply {
                    put("action", "analyzeEvent")
                    put("title", title)
                    put("description", description)
                }
                val response = postJson("$aiBackendUrl/analyzeEvent", payload)
                AiEventAnalysis(
                    suggestedPrimaryCategory = response.optString("primaryCategory")
                        .takeIf { it.isNotBlank() } ?: error("Invalid primaryCategory"),
                    suggestedSecondaryCategories = response.optJSONArray("secondaryCategories").toStringList(),
                    extractedSkills = response.optJSONArray("skills").toStringList(),
                    suggestedEventType = response.optString("eventType", "Workshop"),
                    summary = response.optString("summary").takeIf { it.isNotBlank() }
                        ?: title,
                    isFromRemoteAi = true
                )
            }
        }.getOrElse {
            fallback.analyzeEvent(title, description)
        }
    }

    override suspend fun assessModeration(event: Event, existingEvents: List<Event>): AiModerationAssessment {
        if (aiBackendUrl.isBlank()) {
            return fallback.assessModeration(event, existingEvents)
        }
        return runCatching {
            withContext(Dispatchers.IO) {
                val payload = JSONObject().apply {
                    put("action", "assessModeration")
                    put("title", event.title)
                    put("description", event.description)
                    put("venue", event.venue)
                }
                val response = postJson("$aiBackendUrl/assessModeration", payload)
                AiModerationAssessment(
                    flaggedReasons = response.optJSONArray("flaggedReasons").toStringList(),
                    spamRiskScore = response.optInt("spamRiskScore", 0).coerceIn(0, 100),
                    summaryNote = response.optString("summaryNote", "Remote AI moderation check completed."),
                    isFromRemoteAi = true
                )
            }
        }.getOrElse {
            fallback.assessModeration(event, existingEvents)
        }
    }

    override fun computeSemanticMatch(interests: List<String>, event: Event): AiSemanticMatch {
        return fallback.computeSemanticMatch(interests, event)
    }

    private fun postJson(urlString: String, body: JSONObject): JSONObject {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 5000
            readTimeout = 8000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
        }
        return try {
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            JSONObject(text)
        } finally {
            conn.disconnect()
        }
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { idx -> optString(idx).takeIf { it.isNotBlank() } }
    }
}
