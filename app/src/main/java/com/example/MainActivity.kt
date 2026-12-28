
package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.FridayAiEngine
import kotlinx.coroutines.launch

private val Navy = Color(0xFF050D1B)
private val Panel = Color(0xFF101E32)
private val Cyan = Color(0xFF00D9FF)
private val Blue = Color(0xFF087DAA)
private val Muted = Color(0xFF91A8BD)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(5, 13, 27)
        window.navigationBarColor = android.graphics.Color.rgb(5, 13, 27)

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
                "Hello. I'm FRIDAY. Your personal AI assistant. How can I help?",
                false
            )
        )
    }

    val listState = rememberLazyListState()

    val colors = darkColorScheme(
        primary = Cyan,
        secondary = Blue,
        background = Navy,
        surface = Panel,
        onBackground = Color.White,
        onSurface = Color.White
    )

    MaterialTheme(colorScheme = colors) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF09182C),
                            Navy,
                            Color(0xFF030812)
                        )
                    )
                )
                .imePadding()
                .padding(horizontal = 18.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 18.dp, bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .background(
                            Brush.linearGradient(
                                listOf(Cyan, Blue)
                            ),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.AutoAwesome,
                        contentDescription = "FRIDAY",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "FRIDAY",
                        color = Cyan,
                        fontSize = 27.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 3.sp
                    )
                    Text(
                        "PERSONAL AI ASSISTANT",
                        color = Muted,
                        fontSize = 10.sp,
                        letterSpacing = 2.sp
                    )
                }

                Surface(
                    color = Color(0xFF102C3B),
                    shape = RoundedCornerShape(30.dp)
                ) {
                    Text(
                        "AI",
                        color = Cyan,
                        modifier = Modifier.padding(
                            horizontal = 16.dp,
                            vertical = 8.dp
                        ),
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            HorizontalDivider(
                color = Cyan.copy(alpha = 0.18f)
            )

            // Conversation heading
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "CONVERSATION",
                    color = Muted,
                    fontSize = 11.sp,
                    letterSpacing = 2.sp
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "FRIDAY SYSTEM",
                    color = Cyan.copy(alpha = 0.8f),
                    fontSize = 10.sp
                )
            }

            // Messages
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(messages) { message ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (message.isUser)
                            Arrangement.End else Arrangement.Start,
                        verticalAlignment = Alignment.Top
                    ) {
                        if (!message.isUser) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .background(
                                        Blue.copy(alpha = 0.35f),
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = Cyan,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                        }

                        Surface(
                            color = if (message.isUser)
                                Color(0xFF075A78)
                            else Panel,
                            shape = RoundedCornerShape(
                                topStart = 18.dp,
                                topEnd = 18.dp,
                                bottomStart = if (message.isUser) 18.dp else 5.dp,
                                bottomEnd = if (message.isUser) 5.dp else 18.dp
                            ),
                            border = if (message.isUser) null
                                else androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    Cyan.copy(alpha = 0.12f)
                                ),
                            modifier = Modifier.widthIn(max = 300.dp)
                        ) {
                            Text(
                                text = message.text,
                                color = Color.White,
                                fontSize = 15.sp,
                                lineHeight = 23.sp,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }

                if (isSending) {
                    item {
                        Text(
                            "FRIDAY is thinking...",
                            color = Cyan,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(start = 38.dp)
                        )
                    }
                }
            }

            LaunchedEffect(messages.size, isSending) {
                val last = listState.layoutInfo.totalItemsCount - 1
                if (last >= 0) {
                    listState.animateScrollToItem(last)
                }
            }

            // Message composer
            Surface(
                color = Panel,
                shape = RoundedCornerShape(24.dp),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    Cyan.copy(alpha = 0.3f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp)
            ) {
                Row(
                    modifier = Modifier.padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.weight(1f),
                        placeholder = {
                            Text(
                                "Message FRIDAY...",
                                color = Muted
                            )
                        },
                        enabled = !isSending,
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(
                            imeAction = ImeAction.Send
                        ),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (input.isNotBlank() && !isSending) {
                                    val question = input.trim()
                                    input = ""
                                    messages.add(
                                        FridayMessage(question, true)
                                    )
                                    isSending = true
                                    scope.launch {
                                        try {
                                            val answer = ai.sendMessage(question)
                                            messages.add(
                                                FridayMessage(answer, false)
                                            )
                                        } finally {
                                            isSending = false
                                        }
                                    }
                                }
                            }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            cursorColor = Cyan
                        )
                    )

                    Spacer(Modifier.width(6.dp))

                    IconButton(
                        onClick = {
                            if (input.isNotBlank() && !isSending) {
                                val question = input.trim()
                                input = ""
                                messages.add(
                                    FridayMessage(question, true)
                                )
                                isSending = true
                                scope.launch {
                                    try {
                                        val answer = ai.sendMessage(question)
                                        messages.add(
                                            FridayMessage(answer, false)
                                        )
                                    } finally {
                                        isSending = false
                                    }
                                }
                            }
                        },
                        enabled = input.isNotBlank() && !isSending,
                        modifier = Modifier
                            .size(48.dp)
                            .background(
                                if (input.isNotBlank() && !isSending)
                                    Blue else Color(0xFF263548),
                                CircleShape
                            )
                    ) {
                        Icon(
                            Icons.Default.Send,
                            contentDescription = "Send",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}
