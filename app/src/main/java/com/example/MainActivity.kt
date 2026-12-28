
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
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.ai.FridayAiEngine
import kotlinx.coroutines.launch
import java.util.Locale

private val Background = Color(0xFF030916)
private val Panel = Color(0xFF0B172B)
private val PanelBlue = Color(0xFF102344)
private val Cyan = Color(0xFF00DFFF)
private val Blue = Color(0xFF167BFF)
private val Muted = Color(0xFF91A9C5)
private val White = Color(0xFFEAF4FF)

class MainActivity : ComponentActivity() {

    private var speaker: TextToSpeech? = null
    private var ttsReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        speaker = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
                speaker?.language = Locale.getDefault()
            }
        }

        setContent {
            FridayScreen(
                speak = { text, speed, pitch ->
                    if (ttsReady) {
                        speaker?.setSpeechRate(speed)
                        speaker?.setPitch(pitch)
                        speaker?.speak(
                            text,
                            TextToSpeech.QUEUE_FLUSH,
                            null,
                            "FRIDAY_REPLY"
                        )
                    }
                }
            )
        }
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
fun FridayScreen(
    speak: (String, Float, Float) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ai = remember { FridayAiEngine() }

    var currentTab by remember { mutableStateOf("FRIDAY") }
    var input by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }

    var voiceEnabled by remember { mutableStateOf(true) }
    var speechRate by remember { mutableFloatStateOf(1.19f) }
    var voicePitch by remember { mutableFloatStateOf(0.95f) }
    var personality by remember { mutableStateOf("Classic FRIDAY") }
    var address by remember { mutableStateOf("Sir") }
    var showHistory by remember { mutableStateOf(false) }

    var taskInput by remember { mutableStateOf("") }
    var memoryInput by remember { mutableStateOf("") }

    val tasks = remember { mutableStateListOf<String>() }
    val memories = remember { mutableStateListOf<String>() }
    val completedTasks = remember { mutableStateListOf<String>() }

    val messages = remember {
        mutableStateListOf(
            FridayMessage(
                "Good day. I am FRIDAY. All systems are ready. How may I assist you?",
                false
            )
        )
    }

    val chatState = rememberLazyListState()

    fun sendMessage(message: String) {
        val question = message.trim()
        if (question.isBlank() || sending) return

        input = ""
        messages.add(FridayMessage(question, true))
        sending = true

        scope.launch {
            try {
                val answer = ai.sendMessage(question)
                messages.add(FridayMessage(answer, false))

                if (voiceEnabled) {
                    speak(answer, speechRate, voicePitch)
                }
            } catch (e: Exception) {
                messages.add(
                    FridayMessage(
                        "Connection error: ${e.message ?: "Please try again."}",
                        false
                    )
                )
            } finally {
                sending = false
            }
        }
    }

    val speechLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val spoken = result.data
                    ?.getStringArrayListExtra(
                        RecognizerIntent.EXTRA_RESULTS
                    )?.firstOrNull()

                if (!spoken.isNullOrBlank()) {
                    sendMessage(spoken)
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
                } catch (_: Exception) {
                    messages.add(
                        FridayMessage(
                            "Speech recognition is unavailable.",
                            false
                        )
                    )
                }
            } else {
                messages.add(
                    FridayMessage(
                        "Microphone permission is required.",
                        false
                    )
                )
            }
        }

    fun listen() {
        if (
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        ) {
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
            } catch (_: Exception) {
                messages.add(
                    FridayMessage(
                        "Speech recognition is unavailable.",
                        false
                    )
                )
            }
        } else {
            permissionLauncher.launch(
                Manifest.permission.RECORD_AUDIO
            )
        }
    }

    LaunchedEffect(messages.size, currentTab) {
        if (currentTab == "FRIDAY" && messages.isNotEmpty()) {
            chatState.animateScrollToItem(messages.size - 1)
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Cyan,
            secondary = Blue,
            background = Background,
            surface = Panel
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Background)
                .imePadding()
        ) {

            // MAIN SCREEN CONTENT

            when (currentTab) {

                "FRIDAY" -> {

                    // FRIDAY HEADER

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = 17.dp,
                                end = 17.dp,
                                top = 16.dp,
                                bottom = 12.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(65.dp)
                                .border(
                                    2.dp,
                                    Cyan,
                                    CircleShape
                                )
                                .background(
                                    Panel,
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "✦",
                                color = Cyan,
                                fontSize = 35.sp
                            )
                        }

                        Spacer(Modifier.width(13.dp))

                        Column(
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                "F.R.I.D.A.Y.",
                                color = Cyan,
                                fontSize = 23.sp,
                                letterSpacing = 3.sp,
                                fontWeight = FontWeight.Light
                            )

                            Spacer(Modifier.height(5.dp))

                            Surface(
                                shape = RoundedCornerShape(30.dp),
                                color = PanelBlue,
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    Cyan.copy(alpha = 0.7f)
                                )
                            ) {
                                Text(
                                    if (sending)
                                        "●  PROCESSING RESPONSE"
                                    else
                                        "●  SYSTEMS NOMINAL",
                                    color = Cyan,
                                    fontSize = 10.sp,
                                    letterSpacing = 1.4.sp,
                                    modifier = Modifier.padding(
                                        horizontal = 12.dp,
                                        vertical = 7.dp
                                    )
                                )
                            }
                        }

                        TextButton(
                            onClick = {
                                messages.clear()
                                messages.add(
                                    FridayMessage(
                                        "New conversation initiated. How can I help?",
                                        false
                                    )
                                )
                            }
                        ) {
                            Text(
                                "＋",
                                color = White,
                                fontSize = 29.sp
                            )
                        }

                        TextButton(
                            onClick = { showHistory = true }
                        ) {
                            Text(
                                "◷",
                                color = White,
                                fontSize = 27.sp
                            )
                        }
                    }

                    // CHAT AREA

                    LazyColumn(
                        state = chatState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(13.dp),
                        contentPadding = PaddingValues(
                            top = 12.dp,
                            bottom = 16.dp
                        )
                    ) {
                        items(messages) { message ->

                            if (message.isUser) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.End
                                ) {
                                    Surface(
                                        color = Color(0xFF10284D),
                                        shape = RoundedCornerShape(
                                            topStart = 24.dp,
                                            topEnd = 24.dp,
                                            bottomStart = 24.dp,
                                            bottomEnd = 5.dp
                                        ),
                                        border = androidx.compose.foundation.BorderStroke(
                                            1.3.dp,
                                            Blue
                                        )
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(17.dp)
                                        ) {
                                            Text(
                                                "YOU",
                                                color = Muted,
                                                fontSize = 10.sp,
                                                letterSpacing = 2.sp
                                            )
                                            Spacer(Modifier.height(7.dp))
                                            Text(
                                                message.text,
                                                color = White,
                                                fontSize = 17.sp
                                            )
                                        }
                                    }
                                }
                            } else {
                                Surface(
                                    color = Panel,
                                    shape = RoundedCornerShape(
                                        topStart = 24.dp,
                                        topEnd = 24.dp,
                                        bottomStart = 5.dp,
                                        bottomEnd = 24.dp
                                    ),
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        Cyan.copy(alpha = 0.65f)
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(17.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                "F.R.I.D.A.Y.",
                                                color = Cyan,
                                                fontSize = 12.sp,
                                                letterSpacing = 3.sp,
                                                modifier = Modifier.weight(1f)
                                            )

                                            TextButton(
                                                onClick = {
                                                    if (voiceEnabled) {
                                                        speak(
                                                            message.text,
                                                            speechRate,
                                                            voicePitch
                                                        )
                                                    }
                                                }
                                            ) {
                                                Text(
                                                    "◖))",
                                                    color = Cyan,
                                                    fontSize = 18.sp
                                                )
                                            }
                                        }

                                        Text(
                                            message.text,
                                            color = White,
                                            fontSize = 17.sp,
                                            lineHeight = 25.sp
                                        )
                                    }
                                }
                            }
                        }

                        if (sending) {
                            item {
                                Text(
                                    "FRIDAY is synthesizing a response...",
                                    color = Cyan,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    // MESSAGE COMPOSER

                    Surface(
                        color = Panel,
                        shape = RoundedCornerShape(28.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            Blue.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 13.dp, vertical = 9.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            
Button(
    onClick = { listen() },
    modifier = Modifier.size(48.dp),
    shape = CircleShape,
    contentPadding = PaddingValues(0.dp),
    colors = ButtonDefaults.buttonColors(
        containerColor = PanelBlue
    )
) {
    Text("🎙", fontSize = 21.sp)
}

Spacer(Modifier.width(7.dp))

TextField(
    value = input,
    onValueChange = { input = it },
    modifier = Modifier.weight(1f),
    placeholder = {
        Text("Message FRIDAY...", color = Muted)
    },
    maxLines = 4,
    colors = TextFieldDefaults.colors(
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        focusedTextColor = White,
        unfocusedTextColor = White,
        cursorColor = Cyan,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent
    )
)

Spacer(Modifier.width(5.dp))

Button(
    onClick = { sendMessage(input) },
    enabled = input.isNotBlank() && !sending,
    modifier = Modifier.size(48.dp),
    shape = CircleShape,
    contentPadding = PaddingValues(0.dp),
    colors = ButtonDefaults.buttonColors(
        containerColor = Blue
    )
) {
    Text("➤", fontSize = 22.sp, color = White)
}
}
}
}

"Tasks" -> {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
    ) {
        Text("YOUR TASKS", color = Cyan, fontSize = 24.sp)
        Spacer(Modifier.height(16.dp))

        OutlinedTextField(
            value = taskInput,
            onValueChange = { taskInput = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Add a task") },
            singleLine = true
        )

        Button(
            onClick = {
                if (taskInput.isNotBlank()) {
                    tasks.add(taskInput.trim())
                    taskInput = ""
                }
            },
            modifier = Modifier.padding(top = 10.dp)
        ) {
            Text("ADD TASK")
        }

        LazyColumn(
            modifier = Modifier.padding(top = 16.dp)
        ) {
            items(tasks) { task ->
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = completedTasks.contains(task),
                        onCheckedChange = { checked ->
                            if (checked) completedTasks.add(task)
                            else completedTasks.remove(task)
                        }
                    )
                    Text(task, color = White)
                    Spacer(Modifier.weight(1f))
                    TextButton(
                        onClick = {
                            tasks.remove(task)
                            completedTasks.remove(task)
                        }
                    ) {
                        Text("DELETE", color = Cyan)
                    }
                }
            }
        }
    }
}

"Memory" -> {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
    ) {
        Text("FRIDAY MEMORY", color = Cyan, fontSize = 24.sp)
        Spacer(Modifier.height(16.dp))

        OutlinedTextField(
            value = memoryInput,
            onValueChange = { memoryInput = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("What should FRIDAY remember?") }
        )

        Button(
            onClick = {
                if (memoryInput.isNotBlank()) {
                    memories.add(memoryInput.trim())
                    memoryInput = ""
                }
            },
            modifier = Modifier.padding(top = 10.dp)
        ) {
            Text("SAVE MEMORY")
        }

        LazyColumn(
            modifier = Modifier.padding(top = 16.dp)
        ) {
            items(memories) { memory ->
                Surface(
                    color = Panel,
                    shape = RoundedCornerShape(15.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            memory,
                            color = White,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { memories.remove(memory) }
                        ) {
                            Text("DELETE", color = Cyan)
                        }
                    }
                }
            }
        }
    }
}

"System" -> {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
    ) {
        Text("SYSTEM SETTINGS", color = Cyan, fontSize = 24.sp)

        Spacer(Modifier.height(20.dp))

        Text("Voice replies", color = White)
        Switch(
            checked = voiceEnabled,
            onCheckedChange = { voiceEnabled = it }
        )

        Spacer(Modifier.height(15.dp))
        Text("Speech speed: ${"%.2f".format(speechRate)}", color = White)
        Slider(
            value = speechRate,
            onValueChange = { speechRate = it },
            valueRange = 0.5f..2.0f
        )

        Spacer(Modifier.height(15.dp))
        Text("Voice pitch: ${"%.2f".format(voicePitch)}", color = White)
        Slider(
            value = voicePitch,
            onValueChange = { voicePitch = it },
            valueRange = 0.5f..2.0f
        )

        Button(
            onClick = {
                speak(
                    "Hello. I am FRIDAY. Systems are ready.",
                    speechRate,
                    voicePitch
                )
            }
        ) {
            Text("TEST VOICE")
        }

        Spacer(Modifier.height(20.dp))
        Text("Personality", color = Cyan)

        listOf(
            "Classic FRIDAY",
            "Friendly",
            "Professional"
        ).forEach { option ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(
                    selected = personality == option,
                    onClick = { personality = option }
                )
                Text(option, color = White)
            }
        }

        Spacer(Modifier.height(15.dp))
        Text("How FRIDAY addresses you", color = Cyan)

        OutlinedTextField(
            value = address,
            onValueChange = { address = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
    }
}

else -> {
    Text("Welcome to FRIDAY", color = Cyan)
}
}

Row(
    modifier = Modifier
        .fillMaxWidth()
        .background(Panel)
        .padding(vertical = 8.dp),
    horizontalArrangement = Arrangement.SpaceEvenly
) {
    listOf("FRIDAY", "Tasks", "Memory", "System").forEach { tab ->
        TextButton(onClick = { currentTab = tab }) {
            Text(
                tab,
                color = if (currentTab == tab) Cyan else Muted,
                fontSize = 11.sp
            )
        }
    }
}
}

if (showHistory) {
    AlertDialog(
        onDismissRequest = { showHistory = false },
        title = { Text("Conversation history") },
        text = {
            Text("Conversation history is not saved permanently yet.")
        },
        confirmButton = {
            TextButton(onClick = { showHistory = false }) {
                Text("CLOSE")
            }
        }
    )
}
}
}

