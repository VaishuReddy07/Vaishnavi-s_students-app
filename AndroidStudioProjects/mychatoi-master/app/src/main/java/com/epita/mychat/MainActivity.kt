package com.epita.mychat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

// ─── Data classes ─────────────────────────────────────────────────────────────

data class AuthResponse(val token: String, val userId: Int, val username: String)
data class Channel(val name: String, val description: String)
data class Message(val id: Int, val userId: Int, val username: String, val content: String)

// ─── HTTP helper ──────────────────────────────────────────────────────────────

data class HttpResult(val code: Int, val body: String)

suspend fun httpRequest(
    method: String,
    path: String,
    token: String = "",
    jsonBody: JSONObject? = null
): HttpResult = withContext(Dispatchers.IO) {
    val url = URL("http://mychat.fgontier.fr$path")
    val conn = url.openConnection() as HttpURLConnection
    conn.requestMethod = method
    conn.connectTimeout = 10_000
    conn.readTimeout = 10_000
    if (token.isNotEmpty()) conn.setRequestProperty("Authorization", "Bearer $token")
    if (jsonBody != null) {
        conn.setRequestProperty("Content-Type", "application/json")
        conn.doOutput = true
        conn.outputStream.write(jsonBody.toString().toByteArray())
    }
    val code = conn.responseCode
    val body = try { conn.inputStream.bufferedReader().readText() }
    catch (e: Exception) { conn.errorStream?.bufferedReader()?.readText() ?: "" }
    conn.disconnect()
    HttpResult(code, body)
}

// ─── API functions ────────────────────────────────────────────────────────────

suspend fun apiRegister(username: String, password: String): AuthResponse? {
    val res = httpRequest("POST", "/register", jsonBody = JSONObject().apply {
        put("username", username); put("password", password)
    })
    if (res.code != 201) return null
    val j = JSONObject(res.body)
    return AuthResponse(j.getString("token"), j.getInt("user_id"), j.getString("username"))
}

suspend fun apiLogin(username: String, password: String): AuthResponse? {
    val res = httpRequest("POST", "/login", jsonBody = JSONObject().apply {
        put("username", username); put("password", password)
    })
    if (res.code != 200) return null
    val j = JSONObject(res.body)
    return AuthResponse(j.getString("token"), j.getInt("user_id"), j.getString("username"))
}

suspend fun apiGetChannels(token: String): List<Channel> {
    val res = httpRequest("GET", "/channels", token = token)
    if (res.code != 200) return emptyList()
    val arr = JSONArray(res.body)
    return (0 until arr.length()).map {
        val o = arr.getJSONObject(it)
        Channel(o.getString("name"), o.optString("description", ""))
    }
}

suspend fun apiJoin(token: String, name: String) {
    httpRequest("POST", "/channels/$name/members", token = token)
}

suspend fun apiLeave(token: String, name: String) {
    httpRequest("DELETE", "/channels/$name/members/me", token = token)
}

suspend fun apiGetMessages(token: String, name: String): List<Message> {
    val res = httpRequest("GET", "/channels/$name/messages?limit=50", token = token)
    if (res.code != 200) return emptyList()
    val arr = JSONArray(res.body)
    return (0 until arr.length()).map {
        val o = arr.getJSONObject(it)
        Message(o.getInt("id"), o.getInt("user_id"), o.getString("username"), o.getString("content"))
    }.reversed()
}

suspend fun apiSend(token: String, name: String, content: String): Boolean {
    val res = httpRequest("POST", "/channels/$name/messages", token = token,
        jsonBody = JSONObject().apply { put("content", content) })
    return res.code == 201
}

// ─── Screens ──────────────────────────────────────────────────────────────────

enum class Screen { LOGIN, REGISTER, CHANNELS, CHAT }

// ─── Activity ─────────────────────────────────────────────────────────────────

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MyChatApp() }
    }
}

@Composable
fun MyChatApp() {
    var screen by remember { mutableStateOf(Screen.LOGIN) }
    var token by remember { mutableStateOf("") }
    var userId by remember { mutableStateOf(0) }
    var currentChannel by remember { mutableStateOf("") }

    // Handle Android system back button
    BackHandler(enabled = screen != Screen.LOGIN) {
        when (screen) {
            Screen.REGISTER -> screen = Screen.LOGIN
            Screen.CHANNELS -> screen = Screen.LOGIN
            Screen.CHAT -> screen = Screen.CHANNELS
            else -> {}
        }
    }

    MaterialTheme {
        when (screen) {
            Screen.LOGIN -> LoginScreen(
                onLogin = { t, id -> token = t; userId = id; screen = Screen.CHANNELS },
                onGoRegister = { screen = Screen.REGISTER }
            )
            Screen.REGISTER -> RegisterScreen(
                onRegistered = { t, id -> token = t; userId = id; screen = Screen.CHANNELS },
                onGoLogin = { screen = Screen.LOGIN }
            )
            Screen.CHANNELS -> ChannelsScreen(
                token = token,
                onOpenChannel = { name -> currentChannel = name; screen = Screen.CHAT },
                onLogout = { token = ""; screen = Screen.LOGIN }
            )
            Screen.CHAT -> ChatScreen(
                token = token,
                userId = userId,
                channelName = currentChannel,
                onBack = { screen = Screen.CHANNELS }
            )
        }
    }
}

// ─── Login ────────────────────────────────────────────────────────────────────

@Composable
fun LoginScreen(onLogin: (String, Int) -> Unit, onGoRegister: () -> Unit) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("MyChat", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Color(0xFF6650A4))
        Spacer(Modifier.height(32.dp))

        OutlinedTextField(value = username, onValueChange = { username = it },
            label = { Text("Username") }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(value = password, onValueChange = { password = it },
            label = { Text("Password") }, modifier = Modifier.fillMaxWidth(),
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
        Spacer(Modifier.height(8.dp))

        if (error.isNotEmpty()) Text(error, color = Color.Red, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))

        Button(
            onClick = {
                loading = true; error = ""
                scope.launch {
                    val result = apiLogin(username, password)
                    if (result != null) onLogin(result.token, result.userId)
                    else { error = "Wrong username or password"; loading = false }
                }
            },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            enabled = !loading
        ) { Text(if (loading) "Loading..." else "Login") }

        Spacer(Modifier.height(12.dp))
        TextButton(onClick = onGoRegister) { Text("No account? Register") }
    }
}

// ─── Register ─────────────────────────────────────────────────────────────────

@Composable
fun RegisterScreen(onRegistered: (String, Int) -> Unit, onGoLogin: () -> Unit) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Register", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Color(0xFF6650A4))
        Spacer(Modifier.height(32.dp))

        OutlinedTextField(value = username, onValueChange = { username = it },
            label = { Text("Username") }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(value = password, onValueChange = { password = it },
            label = { Text("Password (min 6 chars)") }, modifier = Modifier.fillMaxWidth(),
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
        Spacer(Modifier.height(8.dp))

        if (error.isNotEmpty()) Text(error, color = Color.Red, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))

        Button(
            onClick = {
                if (password.length < 6) { error = "Password too short"; return@Button }
                loading = true; error = ""
                scope.launch {
                    val result = apiRegister(username, password)
                    if (result != null) onRegistered(result.token, result.userId)
                    else { error = "Username already taken"; loading = false }
                }
            },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            enabled = !loading
        ) { Text(if (loading) "Loading..." else "Register") }

        Spacer(Modifier.height(12.dp))
        TextButton(onClick = onGoLogin) { Text("Already have an account? Login") }
    }
}

// ─── Channels ─────────────────────────────────────────────────────────────────

@Composable
fun ChannelsScreen(token: String, onOpenChannel: (String) -> Unit, onLogout: () -> Unit) {
    var channels by remember { mutableStateOf<List<Channel>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        channels = apiGetChannels(token)
        loading = false
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Channels", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            TextButton(onClick = onLogout) { Text("Logout") }
        }
        HorizontalDivider()

        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(channels) { channel ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                scope.launch {
                                    apiJoin(token, channel.name)
                                    onOpenChannel(channel.name)
                                }
                            }
                            .padding(16.dp)
                    ) {
                        Text("# ${channel.name}", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        if (channel.description.isNotBlank())
                            Text(channel.description, fontSize = 13.sp, color = Color.Gray)
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }
}

// ─── Chat ─────────────────────────────────────────────────────────────────────

@Composable
fun ChatScreen(token: String, userId: Int, channelName: String, onBack: () -> Unit) {
    var messages by remember { mutableStateOf<List<Message>>(emptyList()) }
    var input by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        messages = apiGetMessages(token, channelName)
        loading = false
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("← Back") }
            Text("#$channelName", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        HorizontalDivider()

        if (loading) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(8.dp)
            ) {
                items(messages) { message ->
                    val isMe = message.userId == userId
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalAlignment = if (isMe) Alignment.End else Alignment.Start
                    ) {
                        if (!isMe)
                            Text(message.username, fontSize = 12.sp, color = Color.Gray,
                                modifier = Modifier.padding(horizontal = 8.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isMe) Color(0xFF6650A4) else Color(0xFFE8E8E8)
                        ) {
                            Text(
                                text = message.content,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                color = if (isMe) Color.White else Color.Black,
                                fontSize = 15.sp
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider()

        Row(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Write a message...") },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(24.dp),
                maxLines = 3
            )
            Spacer(Modifier.width(8.dp))
            Button(onClick = {
                val text = input.trim()
                if (text.isEmpty()) return@Button
                input = ""
                scope.launch {
                    apiSend(token, channelName, text)
                    messages = apiGetMessages(token, channelName)
                }
            }) { Text("Send") }
        }
    }
}