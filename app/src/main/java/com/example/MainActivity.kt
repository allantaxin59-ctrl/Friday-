package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.FridayAiEngine
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            FridayScreen()
        }
    }
}

data class FridayMessage(
    val text: String,
    val isUser: Boolean
)

@Composable
fun FridayScreen() {
    var input by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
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
            Text(
                "FRIDAY",
                color = Color(0xFF00D9FF),
                fontSize = 30.sp
            )

            Text(
                "PERSONAL AI ASSISTANT",
                color = Color.LightGray,
                fontSize = 11.sp
            )

            Spacer(Modifier.height(20.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(messages) { message ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement =
                            if (message.isUser) Arrangement.End
                            else Arrangement.Start
                    ) {
                        Surface(
                            color = if (message.isUser)
                                Color(0xFF075B78)
                            else Color(0xFF172B42),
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

            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Message FRIDAY...") },
                    singleLine = true,
                    enabled = !isSending
                )

                Spacer(Modifier.width(8.dp))

                Button(
                    enabled = input.isNotBlank() && !isSending,
                    onClick = {
                        val question = input.trim()
                        input = ""
                        messages.add(FridayMessage(question, true))
                        isSending = true

                        scope.launch {
                            val answer = ai.sendMessage(question)
                            messages.add(FridayMessage(answer, false))
                            isSending = false
                        }
                    }
                ) {
                    Text("SEND")
                }
            }
        }
    }
}

