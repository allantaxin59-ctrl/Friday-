
package com.example.ai

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class FridayAiEngine {

    private val model by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI())
            .generativeModel("gemini-3.5-flash")
    }

    suspend fun sendMessage(message: String): String =
        withContext(Dispatchers.IO) {
            try {
                val response = model.generateContent(message)
                response.text ?: "I couldn't generate a response. Please try again."
            } catch (e: Exception) {
                "FRIDAY connection error: ${e.localizedMessage ?: "Unknown error"}"
            }
        }
}
