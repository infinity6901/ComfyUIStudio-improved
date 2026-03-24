package com.comfyui.studio.data.api

import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import okhttp3.*

private const val TAG = "WsManager"

sealed class WsEvent {
    data class Status(val queueRemaining: Int) : WsEvent()
    data class ExecutionStart(val promptId: String) : WsEvent()
    data class Executing(val promptId: String, val node: String?) : WsEvent()
    data class Progress(val promptId: String, val value: Int, val max: Int, val node: String) : WsEvent()
    data class ExecutionCached(val promptId: String) : WsEvent()
    data class ExecutionError(val promptId: String, val message: String) : WsEvent()
    object Connected : WsEvent()
    object Disconnected : WsEvent()
}

class WsManager(private val client: OkHttpClient) {

    private val gson = Gson()
    private var ws: WebSocket? = null

    // replay=128: late collectors (e.g. pollWs starting after queuePrompt returns)
    // still receive the most recent events — crucial for fast models that blaze
    // through the first steps before the coroutine begins collecting.
    private val _events = MutableSharedFlow<WsEvent>(replay = 128, extraBufferCapacity = 128)
    val events: SharedFlow<WsEvent> = _events

    var isConnected = false
        private set

    fun connect(baseUrl: String) {
        if (ws != null) return
        val wsUrl = baseUrl.replace(Regex("^http"), "ws") + "/ws?clientId=comfystudio"
        Log.d(TAG, "Connecting $wsUrl")
        val req = Request.Builder().url(wsUrl).build()
        ws = client.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                isConnected = true
                _events.tryEmit(WsEvent.Connected)
                Log.d(TAG, "WS open")
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                parseMessage(text)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                isConnected = false
                ws = null
                _events.tryEmit(WsEvent.Disconnected)
                Log.w(TAG, "WS failure: ${t.message}")
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                isConnected = false
                ws = null
                _events.tryEmit(WsEvent.Disconnected)
            }
        })
    }

    fun disconnect() {
        ws?.close(1000, "disconnect")
        ws = null
        isConnected = false
    }

    private fun parseMessage(raw: String) {
        try {
            val msg  = gson.fromJson(raw, JsonObject::class.java)
            val type = msg["type"]?.asString ?: return
            val data = msg["data"]?.asJsonObject ?: JsonObject()

            val event: WsEvent = when (type) {
                "status" -> {
                    val q = data["status"]?.asJsonObject
                        ?.get("exec_info")?.asJsonObject
                        ?.get("queue_remaining")?.asInt ?: 0
                    WsEvent.Status(q)
                }
                "execution_start" -> WsEvent.ExecutionStart(data["prompt_id"]?.asString ?: "")
                "executing" -> WsEvent.Executing(
                    data["prompt_id"]?.asString ?: "",
                    data["node"]?.let { if (it.isJsonNull) null else it.asString }
                )
                "progress" -> WsEvent.Progress(
                    data["prompt_id"]?.asString ?: "",
                    data["value"]?.asInt ?: 0,
                    data["max"]?.asInt ?: 0,
                    data["node"]?.asString ?: ""
                )
                "execution_cached" -> WsEvent.ExecutionCached(data["prompt_id"]?.asString ?: "")
                "execution_error"  -> WsEvent.ExecutionError(
                    data["prompt_id"]?.asString ?: "",
                    data["exception_message"]?.asString ?: "Unknown error"
                )
                else -> return
            }
            _events.tryEmit(event)
        } catch (e: Exception) {
            Log.w(TAG, "parse error: ${e.message}")
        }
    }
}
