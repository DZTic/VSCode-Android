package com.example.data.remote

import android.util.Log
import com.example.data.remote.models.WsAgentMessage
import com.example.data.remote.models.WsDiffActionRequest
import com.example.data.remote.models.WsPromptRequest
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

sealed class ConnectionState {
    object Disconnected : ConnectionState()
    object Connecting : ConnectionState()
    object Connected : ConnectionState()
    data class Reconnecting(val attempt: Int) : ConnectionState()
    data class Error(val message: String) : ConnectionState()
}

class WebSocketManager {

    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .connectTimeout(10, TimeUnit.SECONDS)
        .pingInterval(15, TimeUnit.SECONDS)
        .build()

    private var webSocket: WebSocket? = null

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _incomingMessages = MutableSharedFlow<WsAgentMessage>()
    val incomingMessages: SharedFlow<WsAgentMessage> = _incomingMessages.asSharedFlow()

    private var currentUrl: String = ""
    private var isAutoReconnectEnabled: Boolean = true
    private var isDemoMode: Boolean = true
    private var reconnectAttempt = 0
    private var isUserDisconnected = false

    fun connect(serverIp: String, port: Int, token: String = "", autoReconnect: Boolean = true, demoMode: Boolean = true) {
        isUserDisconnected = false
        isAutoReconnectEnabled = autoReconnect
        isDemoMode = demoMode
        currentUrl = "ws://$serverIp:$port/ws${if (token.isNotBlank()) "?token=$token" else ""}"

        if (demoMode) {
            _connectionState.value = ConnectionState.Connected
            Log.d("WebSocketManager", "Running in Demo VPS Mode")
            return
        }

        startRealConnection()
    }

    private fun startRealConnection() {
        if (_connectionState.value == ConnectionState.Connecting) return

        _connectionState.value = if (reconnectAttempt > 0) {
            ConnectionState.Reconnecting(reconnectAttempt)
        } else {
            ConnectionState.Connecting
        }

        try {
            val request = Request.Builder().url(currentUrl).build()
            webSocket = client.newWebSocket(request, createListener())
        } catch (e: Exception) {
            handleConnectionFailure(e.localizedMessage ?: "Connection error")
        }
    }

    private fun createListener() = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            reconnectAttempt = 0
            _connectionState.value = ConnectionState.Connected
            Log.d("WebSocketManager", "WebSocket connected to $currentUrl")
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            try {
                val adapter = moshi.adapter(WsAgentMessage::class.java)
                val message = adapter.fromJson(text)
                if (message != null) {
                    scope.launch {
                        _incomingMessages.emit(message)
                    }
                }
            } catch (e: Exception) {
                Log.e("WebSocketManager", "Error parsing json message: $text", e)
            }
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            Log.e("WebSocketManager", "WebSocket failure", t)
            handleConnectionFailure(t.localizedMessage ?: "WebSocket error")
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            Log.d("WebSocketManager", "WebSocket closed: $reason")
            _connectionState.value = ConnectionState.Disconnected
            if (!isUserDisconnected && isAutoReconnectEnabled) {
                scheduleReconnect()
            }
        }
    }

    private fun handleConnectionFailure(reason: String) {
        _connectionState.value = ConnectionState.Error(reason)
        if (!isUserDisconnected && isAutoReconnectEnabled && !isDemoMode) {
            scheduleReconnect()
        }
    }

    private fun scheduleReconnect() {
        scope.launch {
            reconnectAttempt++
            val backoffMs = (minOf(reconnectAttempt * 3000L, 15000L))
            _connectionState.value = ConnectionState.Reconnecting(reconnectAttempt)
            delay(backoffMs)
            if (!isUserDisconnected) {
                startRealConnection()
            }
        }
    }

    fun sendPrompt(promptText: String) {
        if (isDemoMode) {
            simulateDemoAgentResponse(promptText)
            return
        }

        val request = WsPromptRequest(text = promptText)
        val json = moshi.adapter(WsPromptRequest::class.java).toJson(request)
        webSocket?.send(json)
    }

    fun sendDiffAction(diffId: String, action: String) {
        if (isDemoMode) {
            scope.launch {
                _incomingMessages.emit(
                    WsAgentMessage(
                        type = "log",
                        message = "VPS Tailscale: Action '$action' appliquée pour le diff #$diffId",
                        level = "success"
                    )
                )
            }
            return
        }

        val request = WsDiffActionRequest(diffId = diffId, action = action)
        val json = moshi.adapter(WsDiffActionRequest::class.java).toJson(request)
        webSocket?.send(json)
    }

    fun disconnect() {
        isUserDisconnected = true
        webSocket?.close(1000, "User requested disconnect")
        webSocket = null
        _connectionState.value = ConnectionState.Disconnected
    }

    /**
     * Demo Mode simulation for immediate offline testing.
     * Simulates agent analysis, execution logs, code diffs, and project updates.
     */
    private fun simulateDemoAgentResponse(prompt: String) {
        scope.launch {
            // Step 1: Thinking status & Ack
            _incomingMessages.emit(
                WsAgentMessage(
                    type = "status",
                    agentState = "thinking",
                    message = "L'agent analyse l'instruction: \"$prompt\"..."
                )
            )

            delay(1200)

            // Step 2: VPS Terminal Execution Logs
            _incomingMessages.emit(
                WsAgentMessage(
                    type = "log",
                    level = "exec",
                    message = "VPS-Agent [Tailscale]: $> git checkout -b feature/agent-route"
                )
            )

            delay(1000)

            _incomingMessages.emit(
                WsAgentMessage(
                    type = "log",
                    level = "info",
                    message = "VPS-Agent: Analyse AST du projet et vérification des dépendances..."
                )
            )

            delay(1500)

            // Step 3: Generate Code Diff
            val diffId = "diff_${System.currentTimeMillis()}"
            val filePath = if (prompt.lowercase().contains("auth")) {
                "server/src/routes/authController.ts"
            } else if (prompt.lowercase().contains("db") || prompt.lowercase().contains("database")) {
                "server/src/database/dbClient.kt"
            } else {
                "app/src/main/java/com/example/services/ApiService.kt"
            }

            val oldCode = """
// Code existant sur le serveur VPS
class ApiService {
    fun fetchUserData(userId: String): UserData {
        // TODO: Implémenter l'appel sécurisé
        return UserData(id = userId, name = "Guest")
    }
}
            """.trimIndent()

            val newCode = """
// Code généré par l'Agent VPS
class ApiService(private val tokenManager: TokenManager) {

    suspend fun fetchUserData(userId: String): Result<UserData> = withContext(Dispatchers.IO) {
        return try {
            val token = tokenManager.getValidToken()
            val response = httpClient.get("/users/${'$'}userId") {
                header("Authorization", "Bearer ${'$'}token")
            }
            Result.success(response.body())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
            """.trimIndent()

            _incomingMessages.emit(
                WsAgentMessage(
                    type = "diff",
                    diffId = diffId,
                    filePath = filePath,
                    oldContent = oldCode,
                    newContent = newCode,
                    additions = 12,
                    deletions = 4,
                    message = "Nouveau diff disponible pour revue !"
                )
            )

            delay(1000)

            // Step 4: Finish Execution
            _incomingMessages.emit(
                WsAgentMessage(
                    type = "log",
                    level = "success",
                    message = "VPS-Agent: Modifications terminées avec succès. 1 diff en attente de revue."
                )
            )

            _incomingMessages.emit(
                WsAgentMessage(
                    type = "status",
                    agentState = "idle",
                    message = "Prêt"
                )
            )
        }
    }
}
