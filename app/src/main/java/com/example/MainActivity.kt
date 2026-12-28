
package com.example

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.launch
import java.util.Locale
import com.example.ai.FridayAiEngine

class MainActivity : ComponentActivity() {

    private var speaker: TextToSpeech? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        speaker = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                speaker?.language = Locale.getDefault()
            }
        }

        setContent {
            FridayScreen()
        }
    }

    fun speak(text: String, speed: Float) {
        speaker?.setSpeechRate(speed)
        speaker?.speak(
            text,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "FRIDAY_REPLY"
        )
    }

    override fun onDestroy() {
        speaker?.stop()
        speaker?.shutdown()
        speaker = null
        super.onDestroy()
    }
}

data class FridayMessage(
    val text: String,
    val isUser: Boolean
)

@Composable
fun FridayScreen() {

    val context = LocalContext.current
    val activity = context as? MainActivity

    var input by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var voiceEnabled by remember { mutableStateOf(true) }
    var speechSpeed by remember { mutableFloatStateOf(1.0f) }

    val scope = rememberCoroutineScope()
    val ai = remember { FridayAiEngine() }

    val messages = remember {
        mutableStateListOf(
            FridayMessage(
                "Hello. I'm FRIDAY. How can I assist you?",
                false
            )
        )
    }

    fun sendMessage(message: String) {
        val question = message.trim()

        if (question.isBlank() || isSending) return

        input = ""
        messages.add(FridayMessage(question, true))
        isSending = true

        scope.launch {
            try {
                val answer = ai.sendMessage(question)
                messages.add(FridayMessage(answer, false))

                if (voiceEnabled) {
                    activity?.speak(answer, speechSpeed)
                }
            } catch (e: Exception) {
                messages.add(
                    FridayMessage(
                        "FRIDAY connection error: ${e.message ?: "Please try again."}",
                        false
                    )
                )
            } finally {
                isSending = false
            }
        }
    }

    val speechLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->

            if (result.resultCode == Activity.RESULT_OK) {
                val spokenText = result.data
                    ?.getStringArrayListExtra(
                        RecognizerIntent.EXTRA_RESULTS
                    )
                    ?.firstOrNull()

                if (!spokenText.isNullOrBlank()) {
                    sendMessage(spokenText)
                }
            }
        }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->

            if (granted) {
                val intent = Intent(
                    RecognizerIntent.ACTION_RECOGNIZE_SPEECH
                ).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                    )
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE,
                        Locale.getDefault()
                    )
                    putExtra(
                        RecognizerIntent.EXTRA_PROMPT,
                        "Speak to FRIDAY"
                    )
                }

                try {
                    speechLauncher.launch(intent)
                } catch (e: Exception) {
                    messages.add(
                        FridayMessage(
                            "Speech recognition is unavailable on this phone.",
                            false
                        )
                    )
                }
            } else {
                messages.add(
                    FridayMessage(
                        "Microphone permission is needed for voice input.",
                        false
                    )
                )
            }
        }

    fun startListening() {
        val intent = Intent(
            RecognizerIntent.ACTION_RECOGNIZE_SPEECH
        ).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE,
                Locale.getDefault()
            )
            putExtra(
                RecognizerIntent.EXTRA_PROMPT,
                "Speak to FRIDAY"
            )
        }

        try {
            speechLauncher.launch(intent)
        } catch (e: Exception) {
            messages.add(
                FridayMessage(
                    "Speech recognition is unavailable.",
                    false
                )
            )
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFF00D9FF),
            background = Color(0xFF07111F),
            surface = Color(0xFF101E30)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF07111F))
                .padding(16.dp)
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "✦ FRIDAY",
                        color = Color(0xFF00D9FF),
                        fontSize = 30.sp
                    )
                    Text(
                        "PERSONAL AI ASSISTANT",
                        color = Color.LightGray,
                        fontSize = 11.sp
                    )
                }

                Button(
                    onClick = {
                        settingsOpen = !settingsOpen
                    }
                ) {
                    Text(if (settingsOpen) "← Back" else "⚙ Settings")
                }
            }

            Spacer(Modifier.height(20.dp))

            if (settingsOpen) {

                Text(
                    "FRIDAY SETTINGS",
                    color = Color(0xFF00D9FF),
                    fontSize = 23.sp
                )

                Spacer(Modifier.height(22.dp))

                Surface(
                    color = Color(0xFF13263B),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp)
                    ) {
                        Text(
                            "VOICE RESPONSE",
                            color = Color.White,
                            fontSize = 17.sp
                        )

                        Spacer(Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "FRIDAY speaks replies",
                                color = Color.LightGray,
                                modifier = Modifier.weight(1f)
                            )

                            Switch(
                                checked = voiceEnabled,
                                onCheckedChange = {
                                    voiceEnabled = it
                                }
                            )
                        }

                        Spacer(Modifier.height(18.dp))

                        Text(
                            "SPEAKING SPEED",
                            color = Color.White,
                            fontSize = 17.sp
                        )

                        Text(
                            String.format(
                                Locale.US,
                                "%.1fx",
                                speechSpeed
                            ),
                            color = Color(0xFF00D9FF),
                            fontSize = 20.sp
                        )

                        Slider(
                            value = speechSpeed,
                            onValueChange = {
                                speechSpeed = it
                            },
                            valueRange = 0.5f..2.0f
                        )

                        Text(
                            "Slow                         Normal                         Fast",
                            color = Color.LightGray,
                            fontSize = 10.sp
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))

                Text(
                    "More FRIDAY controls coming soon.",
                    color = Color.Gray
                )

            } else {

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(messages) { message ->

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement =
                                if (message.isUser)
                                    Arrangement.End
                                else
                                    Arrangement.Start
                        ) {
                            Surface(
                                color =
                                    if (message.isUser)
                                        Color(0xFF075B78)
                                    else
                                        Color(0xFF172B42),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Text(
                                    message.text,
                                    color = Color.White,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }
                }

                if (isSending) {
                    Text(
                        "FRIDAY is thinking...",
                        color = Color(0xFF00D9FF)
                    )
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.weight(1f),
                        placeholder = {
                            Text("Message FRIDAY...")
                        },
                        singleLine = true,
                        enabled = !isSending
                    )

                    Spacer(Modifier.width(6.dp))

                    Button(
                        enabled = !isSending,
                        onClick = {
                            if (
                                ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                            ) {
                                startListening()
                            } else {
                                permissionLauncher.launch(
                                    Manifest.permission.RECORD_AUDIO
                                )
                            }
                        }
                    ) {
                        Text("🎙")
                    }

                    Spacer(Modifier.width(4.dp))

                    Button(
                        enabled = input.isNotBlank() && !isSending,
                        onClick = {
                            sendMessage(input)
                        }
                    ) {
                        Text("➤")
                    }
                }
            }
        }
    }
}
