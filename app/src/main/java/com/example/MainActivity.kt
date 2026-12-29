
package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.ai.FridayAiEngine
import kotlinx.coroutines.launch
import java.util.Locale

private val Background = Color(0xFF030814)
private val Panel = Color(0xFF0A192D)
private val PanelBlue = Color(0xFF10294A)
private val Cyan = Color(0xFF00DFFF)
private val Blue = Color(0xFF167BFF)
private val Muted = Color(0xFF91A9C5)
private val White = Color(0xFFEAF4FF)
private val Green = Color(0xFF35E6A1)
private val Red = Color(0xFFFF647C)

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
    val chatState = rememberLazyListState()

    val preferences = remember {
        context.getSharedPreferences(
            "friday_local_data",
            Context.MODE_PRIVATE
        )
    }

    var currentTab by remember { mutableStateOf("FRIDAY") }
    var input by remember { mutableStateOf("") }
    var taskInput by remember { mutableStateOf("") }
    var memoryInput by remember { mutableStateOf("") }

    var sending by remember { mutableStateOf(false) }
    var voiceEnabled by remember { mutableStateOf(true) }
    var speechRate by remember { mutableFloatStateOf(1.19f) }
    var voicePitch by remember { mutableFloatStateOf(0.95f) }
    var personality by remember { mutableStateOf("Classic FRIDAY") }
    var address by remember { mutableStateOf("Sir") }
    var showHistory by remember { mutableStateOf(false) }

    val tasks = remember {
        mutableStateListOf<String>().apply {
            addAll(
                preferences.getString("tasks", "")
                    .orEmpty()
                    .split("\u001F")
                    .filter { it.isNotBlank() }
            )
        }
    }

    val memories = remember {
        mutableStateListOf<String>().apply {
            addAll(
                preferences.getString("memories", "")
                    .orEmpty()
                    .split("\u001F")
                    .filter { it.isNotBlank() }
            )
        }
    }

    val completedTasks = remember {
        mutableStateListOf<String>().apply {
            addAll(
                preferences.getString("completed", "")
                    .orEmpty()
                    .split("\u001F")
                    .filter { it.isNotBlank() }
            )
        }
    }

    val messages = remember {
        mutableStateListOf(
            FridayMessage(
                "Good day. I am FRIDAY. All systems are ready. How may I assist you?",
                false
            )
        )
    }

    // SAVE TASKS, MEMORIES AND COMPLETION STATUS

    LaunchedEffect(tasks.toList()) {
        preferences.edit()
            .putString("tasks", tasks.joinToString("\u001F"))
            .apply()
    }

    LaunchedEffect(memories.toList()) {
        preferences.edit()
            .putString("memories", memories.joinToString("\u001F"))
            .apply()
    }

    LaunchedEffect(completedTasks.toList()) {
        preferences.edit()
            .putString("completed", completedTasks.joinToString("\u001F"))
            .apply()
    }

    // SEND MESSAGE TO GEMINI

    fun sendMessage(message: String) {
        val question = message.trim()

        if (question.isBlank() || sending) return

        input = ""
        messages.add(FridayMessage(question, true))
        sending = true

        scope.launch {
            try {
                val instruction = when (personality) {
                    "Friendly" ->
                        "Be warm, friendly and conversational."
                    "Professional" ->
                        "Be professional, precise and concise."
                    else ->
                        "Act as FRIDAY, an intelligent personal AI assistant."
                }

                val prompt = """
                    $instruction
                    Address the user as "$address" when appropriate.
                    Give clear, useful and natural answers.

                    Remember these details:
                    ${memories.joinToString("\n")}

                    User message:
                    $question
                """.trimIndent()

                val answer = ai.sendMessage(prompt)

                messages.add(FridayMessage(answer, false))

                if (voiceEnabled) {
                    speak(answer, speechRate, voicePitch)
                }
            } catch (e: Exception) {
                messages.add(
                    FridayMessage(
                        "Connection error: ${e.localizedMessage ?: "Please try again."}",
                        false
                    )
                )
            } finally {
                sending = false
            }
        }
    }

    // VOICE RECOGNITION

    val speechLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val spoken = result.data
                    ?.getStringArrayListExtra(
                        RecognizerIntent.EXTRA_RESULTS
                    )
                    ?.firstOrNull()

                if (!spoken.isNullOrBlank()) {
                    sendMessage(spoken)
                }
            }
        }

    fun launchSpeechRecognition() {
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
                    "Speech recognition is unavailable on this device.",
                    false
                )
            )
        }
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) {
                launchSpeechRecognition()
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
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (granted) {
            launchSpeechRecognition()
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

    // MAIN INTERFACE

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

            // SCREEN CONTENT AREA

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (currentTab) {

                    // FRIDAY CHAT

                    "FRIDAY" -> {
                        Column(
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(15.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ReactorCore(60)

                                Spacer(Modifier.width(12.dp))

                                Column(
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        "F.R.I.D.A.Y.",
                                        color = Cyan,
                                        fontSize = 23.sp,
                                        letterSpacing = 3.sp
                                    )

                                    StatusChip(
                                        if (sending) "PROCESSING"
                                        else "ALL SYSTEMS NOMINAL",
                                        if (sending) Cyan else Green
                                    )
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
                                    Text("＋", color = White, fontSize = 25.sp)
                                }

                                TextButton(
                                    onClick = { showHistory = true }
                                ) {
                                    Text("◷", color = White, fontSize = 24.sp)
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp)
                                    .background(
                                        Panel,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .border(
                                        1.dp,
                                        Blue.copy(alpha = 0.4f),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                TelemetryItem("CORE", "ONLINE")
                                TelemetryItem(
                                    "VOICE",
                                    if (voiceEnabled) "ACTIVE" else "MUTED"
                                )
                                TelemetryItem(
                                    "AI LINK",
                                    if (sending) "BUSY" else "READY"
                                )
                            }

                            LazyColumn(
                                state = chatState,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(horizontal = 13.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = PaddingValues(vertical = 15.dp)
                            ) {
                                items(
                                    count = messages.size
                                ) { index ->
                                    val message = messages[index]

                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        color = if (message.isUser) PanelBlue else Panel,
                                        shape = RoundedCornerShape(17.dp),
                                        border = androidx.compose.foundation.BorderStroke(
                                            1.dp,
                                            if (message.isUser) Blue
                                            else Cyan.copy(alpha = 0.45f)
                                        )
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp)
                                        ) {
                                            Text(
                                                if (message.isUser) "YOU"
                                                else "F.R.I.D.A.Y.",
                                                color = if (message.isUser) Muted else Cyan,
                                                fontSize = 10.sp,
                                                letterSpacing = 2.sp
                                            )

                                            Spacer(Modifier.height(7.dp))

                                            Text(
                                                message.text,
                                                color = White,
                                                fontSize = 15.sp,
                                                lineHeight = 23.sp
                                            )

                                            if (!message.isUser) {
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
                                                    Text("◖)) PLAY RESPONSE", color = Cyan)
                                                }
                                            }
                                        }
                                    }
                                }

                                if (sending) {
                                    item {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                color = Cyan,
                                                strokeWidth = 2.dp
                                            )

                                            Spacer(Modifier.width(10.dp))

                                            Text(
                                                "FRIDAY is thinking...",
                                                color = Cyan,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Panel)
                                    .padding(9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { listen() }) {
                                    Text("🎙", fontSize = 22.sp)
                                }

                                OutlinedTextField(
                                    value = input,
                                    onValueChange = { input = it },
                                    modifier = Modifier.weight(1f),
                                    placeholder = {
                                        Text("Message FRIDAY...", color = Muted)
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        imeAction = ImeAction.Send
                                    ),
         
                                    shape = RoundedCornerShape(25.dp)
                                )

                                IconButton(
                                    onClick = { sendMessage(input) },
                                    enabled = !sending
                                ) {
                                    Text("➤", color = Cyan, fontSize = 25.sp)
                                }
                            }
                        }
                    }

                    // TASKS

                    "Tasks" -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(18.dp)
                        ) {
                            ScreenHeading(
                                "YOUR TASKS",
                                "Personal task management"
                            )

                            Spacer(Modifier.height(18.dp))

                            OutlinedTextField(
                                value = taskInput,
                                onValueChange = { taskInput = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("New task") },
                                singleLine = true
                            )

                            Button(
                                onClick = {
                                    if (taskInput.isNotBlank()) {
                                        tasks.add(taskInput.trim())
                                        taskInput = ""
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp)
                            ) {
                                Text("＋ ADD TASK")
                            }

                            Spacer(Modifier.height(12.dp))

                            Text(
                                "${tasks.count { it !in completedTasks }} tasks remaining",
                                color = Cyan
                            )

                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                items(tasks) { task ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 5.dp)
                                            .background(
                                                Panel,
                                                RoundedCornerShape(12.dp)
                                            )
                                            .padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = completedTasks.contains(task),
                                            onCheckedChange = { checked ->
                                                if (checked) {
                                                    if (!completedTasks.contains(task)) {
                                                        completedTasks.add(task)
                                                    }
                                                } else {
                                                    completedTasks.remove(task)
                                                }
                                            }
                                        )

                                        Text(
                                            task,
                                            color = if (completedTasks.contains(task)) Muted else White,
                                            modifier = Modifier.weight(1f)
                                        )

                                        TextButton(
                                            onClick = {
                                                tasks.remove(task)
                                                completedTasks.remove(task)
                                            }
                                        ) {
                                            Text("DELETE", color = Red)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // MEMORY

                    "Memory" -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(18.dp)
                        ) {
                            ScreenHeading(
                                "MEMORY CORE",
                                "Information saved on this device"
                            )

                            Spacer(Modifier.height(18.dp))

                            OutlinedTextField(
                                value = memoryInput,
                                onValueChange = { memoryInput = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = {
                                    Text("What should FRIDAY remember?")
                                }
                            )

                            Button(
                                onClick = {
                                    if (memoryInput.isNotBlank()) {
                                        memories.add(memoryInput.trim())
                                        memoryInput = ""
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp)
                            ) {
                                Text("＋ SAVE MEMORY")
                            }

                            Spacer(Modifier.height(15.dp))

                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                items(memories) { memory ->
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 5.dp),
                                        color = Panel,
                                        shape = RoundedCornerShape(12.dp),
                                        border = androidx.compose.foundation.BorderStroke(
                                            1.dp,
                                            Blue.copy(alpha = 0.4f)
                                        )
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
                                                onClick = {
                                                    memories.remove(memory)
                                                }
                                            ) {
                                                Text("DELETE", color = Red)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // SYSTEM SETTINGS

                    "System" -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(18.dp)
                        ) {
                            ScreenHeading(
                                "SYSTEM CONTROL",
                                "Configure your FRIDAY assistant"
                            )

                            Spacer(Modifier.height(18.dp))

                            SettingsCard("VOICE SYSTEM") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Voice responses",
                                        color = White,
                                        modifier = Modifier.weight(1f)
                                    )

                                    Switch(
                                        checked = voiceEnabled,
                                        onCheckedChange = {
                                            voiceEnabled = it
                                        }
                                    )
                                }

                                Text("Speech speed", color = White)

                                Slider(
                                    value = speechRate,
                                    onValueChange = {
                                        speechRate = it
                                    },
                                    valueRange = 0.6f..1.8f
                                )

                                Text(
                                    "Speed: ${"%.2f".format(speechRate)}",
                                    color = Muted
                                )

                                Spacer(Modifier.height(10.dp))

                                Text("Voice pitch", color = White)

                                Slider(
                                    value = voicePitch,
                                    onValueChange = {
                                        voicePitch = it
                                    },
                                    valueRange = 0.6f..1.5f
                                )

                                Button(
                                    onClick = {
                                        speak(
                                            "Hello. I am FRIDAY. Voice systems are operational.",
                                            speechRate,
                                            voicePitch
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("TEST VOICE")
                                }
                            }

                            Spacer(Modifier.height(14.dp))

                            SettingsCard("PERSONALITY") {
                                listOf(
                                    "Classic FRIDAY",
                                    "Friendly",
                                    "Professional"
                                ).forEach { option ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(
                                            selected = personality == option,
                                            onClick = {
                                                personality = option
                                            }
                                        )

                                        Text(option, color = White)
                                    }
                                }
                            }

                            Spacer(Modifier.height(14.dp))

                            SettingsCard("USER PREFERENCES") {
                                OutlinedTextField(
                                    value = address,
                                    onValueChange = {
                                        address = it
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = {
                                        Text("How should FRIDAY address you?")
                                    },
                                    singleLine = true
                                )
                            }

                            Spacer(Modifier.height(14.dp))

                            SettingsCard("ABOUT FRIDAY") {
                                Text(
                                    "F.R.I.D.A.Y.",
                                    color = Cyan,
                                    fontSize = 21.sp
                                )

                                Text(
                                    "Personal AI assistant",
                                    color = White
                                )

                                Text(
                                    "Gemini AI • Voice • Text • Tasks • Memory",
                                    color = Muted,
                                    fontSize = 12.sp
                                )
                            }

                            Spacer(Modifier.height(15.dp))
                        }
                    }

                    else -> {
                        Text(
                            "FRIDAY SYSTEM READY",
                            color = Cyan,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            }

            // PERMANENT BOTTOM NAVIGATION

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Panel)
                    .border(
                        1.dp,
                        Blue.copy(alpha = 0.35f)
                    )
                    .navigationBarsPadding()
                    .padding(vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                listOf(
                    "FRIDAY",
                    "Tasks",
                    "Memory",
                    "System"
                ).forEach { tab ->
                    TextButton(
                        onClick = { currentTab = tab }
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                when (tab) {
                                    "FRIDAY" -> "✦"
                                    "Tasks" -> "✓"
                                    "Memory" -> "◈"
                                    else -> "⚙"
                                },
                                color = if (currentTab == tab) Cyan else Muted,
                                fontSize = 19.sp
                            )

                            Text(
                                tab,
                                color = if (currentTab == tab) Cyan else Muted,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }
        }

        // HISTORY DIALOG

        if (showHistory) {
            AlertDialog(
                onDismissRequest = {
                    showHistory = false
                },
                title = {
                    Text("Conversation history")
                },
                text = {
                    Text(
                        "Messages in this conversation are currently held in memory. Permanent chat history has not been connected yet."
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showHistory = false
                        }
                    ) {
                        Text("CLOSE")
                    }
                }
            )
        }
    }
}

// REUSABLE UI COMPONENTS

@Composable
private fun ReactorCore(size: Int) {
    Box(
        modifier = Modifier.size(size.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Panel, CircleShape)
                .border(2.dp, Cyan, CircleShape)
        )

        Box(
            modifier = Modifier
                .size((size * 0.80f).dp)
                .border(1.5.dp, Blue, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size((size * 0.60f).dp)
                    .background(PanelBlue, CircleShape)
                    .border(1.dp, Cyan, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "✦",
                    color = Cyan,
                    fontSize = (size * 0.43f).sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun StatusChip(
    label: String,
    color: Color
) {
    Surface(
        shape = RoundedCornerShape(30.dp),
        color = PanelBlue,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            color.copy(alpha = 0.6f)
        )
    ) {
        Text(
            "● $label",
            color = color,
            fontSize = 9.sp,
            letterSpacing = 0.8.sp,
            modifier = Modifier.padding(
                horizontal = 10.dp,
                vertical = 6.dp
            )
        )
    }
}

@Composable
private fun ScreenHeading(
    title: String,
    subtitle: String
) {
    Column {
        Text(
            title,
            color = Cyan,
            fontSize = 23.sp,
            letterSpacing = 2.sp,
            fontWeight = FontWeight.Light
        )

        Spacer(Modifier.height(5.dp))

        Text(
            subtitle,
            color = Muted,
            fontSize = 12.sp
        )
    }
}
@Composable
private fun SettingsCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        color = Panel,
        shape = RoundedCornerShape(17.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            Blue.copy(alpha = 0.35f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(15.dp),
            content = content
        )
    }
}

@Composable
private fun TelemetryItem(
    title: String,
    value: String
) {
    Surface(
        color = Panel,
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            Blue.copy(alpha = 0.3f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(15.dp)
        ) {
            Text(
                title,
                color = Cyan,
                fontSize = 11.sp,
                letterSpacing = 1.5.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                value,
                color = White,
                fontSize = 14.sp
            )
        }
    }
}
