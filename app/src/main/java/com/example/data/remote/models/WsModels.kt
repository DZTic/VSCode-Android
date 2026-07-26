package com.example.data.remote.models

/**
 * Data model for client messages sent over WebSocket to remote VPS agent.
 */
data class WsPromptRequest(
    val type: String = "prompt",
    val text: String,
    val workspace: String = "default",
    val timestamp: Long = System.currentTimeMillis()
)

data class WsDiffActionRequest(
    val type: String = "review_action",
    val diffId: String,
    val action: String, // "approve" or "reject"
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Data models received from remote VPS agent.
 */
data class WsAgentMessage(
    val type: String, // "log", "diff", "file_tree", "status", "ack"
    val message: String? = null,
    val level: String? = "info", // "info", "exec", "error", "success"
    val diffId: String? = null,
    val filePath: String? = null,
    val oldContent: String? = null,
    val newContent: String? = null,
    val additions: Int = 0,
    val deletions: Int = 0,
    val agentState: String? = "idle", // "idle", "thinking", "executing"
    val files: List<RemoteFileNode>? = null
)

data class RemoteFileNode(
    val path: String,
    val name: String,
    val isDirectory: Boolean = false,
    val content: String? = null,
    val children: List<RemoteFileNode>? = null
)
