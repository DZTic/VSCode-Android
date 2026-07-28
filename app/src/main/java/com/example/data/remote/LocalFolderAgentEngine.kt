package com.example.data.remote

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import com.example.data.remote.models.WsAgentMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Alternative to [WebSocketManager]: instead of talking to a remote VPS over a websocket, this
 * engine reads/writes files directly in a folder on the device (picked via the Storage Access
 * Framework) and calls the Gemini API directly to propose edits.
 *
 * It emits the same [WsAgentMessage] shape as [WebSocketManager] so the rest of the app (chat
 * screen, diff review screen, Room-backed repository) doesn't need to know which mode is active.
 */
class LocalFolderAgentEngine(private val context: Context) {

    private val scope = CoroutineScope(Dispatchers.IO + Job())

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .build()

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _incomingMessages = MutableSharedFlow<WsAgentMessage>()
    val incomingMessages: SharedFlow<WsAgentMessage> = _incomingMessages.asSharedFlow()

    private var rootTreeUri: Uri? = null

    /** Restores or sets the working folder. Does not (re)request permission: the persistable
     * grant must already have been taken at pick-time (see VpsSettingsScreen's folder picker). */
    fun setRootFolder(treeUriString: String) {
        rootTreeUri = treeUriString.toUri()
        _connectionState.value = ConnectionState.Connected
    }

    fun disconnect() {
        rootTreeUri = null
        _connectionState.value = ConnectionState.Disconnected
    }

    fun sendPrompt(promptText: String, apiKey: String, model: String) {
        val treeUri = rootTreeUri
        if (treeUri == null) {
            emitLog("Aucun dossier local sélectionné. Choisis un dossier dans l'onglet Serveur VPS d'abord.", level = "error")
            return
        }
        if (apiKey.isBlank()) {
            emitLog("Aucune clé API Gemini configurée. Ajoute-la dans l'onglet Comptes IA & Clés API.", level = "error")
            return
        }

        scope.launch {
            _incomingMessages.emit(WsAgentMessage(type = "status", agentState = "thinking", message = "L'agent analyse l'instruction: \"$promptText\"..."))

            try {
                val root = DocumentFile.fromTreeUri(context, treeUri)
                    ?: throw IOException("Impossible d'ouvrir le dossier sélectionné (permission perdue ?).")

                _incomingMessages.emit(WsAgentMessage(type = "log", level = "exec", message = "Lecture des fichiers du dossier local..."))
                val (allPaths, snapshots) = collectFiles(root)

                _incomingMessages.emit(WsAgentMessage(type = "log", level = "info", message = "Appel du modèle $model avec ${snapshots.size} fichier(s) en contexte..."))
                val prompt = buildPrompt(promptText, allPaths, snapshots)
                val rawModelOutput = withContext(Dispatchers.IO) { callGemini(apiKey, model, prompt) }

                val result = JSONObject(extractJsonObject(rawModelOutput))
                val filePath = result.getString("file_path").trim().removePrefix("/").removePrefix("./")
                val newContent = result.getString("new_content")
                val summary = result.optString("summary", "Modification proposée par l'agent")

                if (filePath.isBlank()) throw IOException("Le modèle n'a pas renvoyé de chemin de fichier valide.")

                val oldContent = snapshots.find { it.relativePath == filePath }?.content
                    ?: readExistingFile(root, filePath)
                    ?: ""

                val (additions, deletions) = computeLineStats(oldContent, newContent)
                val diffId = "local_diff_${System.currentTimeMillis()}"

                _incomingMessages.emit(
                    WsAgentMessage(
                        type = "diff",
                        diffId = diffId,
                        filePath = filePath,
                        oldContent = oldContent,
                        newContent = newContent,
                        additions = additions,
                        deletions = deletions,
                        message = summary
                    )
                )

                _incomingMessages.emit(WsAgentMessage(type = "log", level = "success", message = "Modification proposée pour: $filePath. 1 diff en attente de revue."))
                _incomingMessages.emit(WsAgentMessage(type = "status", agentState = "idle", message = "Prêt"))
            } catch (e: Exception) {
                emitLog("Erreur: ${e.localizedMessage ?: e.toString()}", level = "error")
                _incomingMessages.emit(WsAgentMessage(type = "status", agentState = "idle", message = "Prêt"))
            }
        }
    }

    /** No server-side action needed for reject; approval is written by [writeFileToTree]
     * (called from the repository, which already has the diff's file path/content from Room). */
    fun sendDiffAction(diffId: String, action: String) {
        scope.launch {
            _incomingMessages.emit(
                WsAgentMessage(type = "log", message = "Action '$action' enregistrée pour le diff #$diffId", level = "success")
            )
        }
    }

    suspend fun writeFileToTree(relativePath: String, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val treeUri = rootTreeUri
                ?: return@withContext Result.failure(IllegalStateException("Aucun dossier local sélectionné."))
            var current = DocumentFile.fromTreeUri(context, treeUri)
                ?: return@withContext Result.failure(IllegalStateException("Dossier local introuvable (permission perdue ?)."))

            val segments = relativePath.split("/").filter { it.isNotBlank() }
            if (segments.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Chemin de fichier invalide: '$relativePath'"))
            }

            for (dirName in segments.dropLast(1)) {
                current = current.findFile(dirName)?.takeIf { it.isDirectory }
                    ?: current.createDirectory(dirName)
                    ?: return@withContext Result.failure(IOException("Impossible de créer le dossier '$dirName'."))
            }

            val fileName = segments.last()
            val fileDoc = current.findFile(fileName)
                ?: current.createFile(guessMimeType(fileName), fileName)
                ?: return@withContext Result.failure(IOException("Impossible de créer le fichier '$fileName'."))

            val stream = context.contentResolver.openOutputStream(fileDoc.uri, "wt")
                ?: return@withContext Result.failure(IOException("Impossible d'ouvrir '$fileName' en écriture."))
            stream.use { it.write(content.toByteArray(Charsets.UTF_8)) }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun emitLog(message: String, level: String) {
        scope.launch { _incomingMessages.emit(WsAgentMessage(type = "log", message = message, level = level)) }
    }

    // --- File collection -----------------------------------------------------------------

    private data class LocalFileSnapshot(val relativePath: String, val content: String)

    private val textExtensions = setOf(
        "kt", "kts", "java", "xml", "gradle", "json", "md", "txt", "py", "js", "jsx", "ts", "tsx",
        "html", "htm", "css", "yml", "yaml", "properties", "toml", "sh", "c", "cpp", "h", "hpp",
        "cs", "go", "rs", "rb", "php", "sql", "swift", "gitignore"
    )

    private val ignoredDirNames = setOf(".git", ".gradle", "build", "node_modules", ".idea", "out", ".venv", "venv", "dist")

    /** Walks the tree (breadth-limited) collecting every file path plus the text content of a
     * budget-limited subset of them, so the prompt sent to Gemini stays a reasonable size. */
    private fun collectFiles(
        root: DocumentFile,
        maxTotalContentChars: Int = 60_000,
        maxFileChars: Int = 8_000,
        maxFilesWalked: Int = 800
    ): Pair<List<String>, List<LocalFileSnapshot>> {
        val allPaths = mutableListOf<String>()
        val snapshots = mutableListOf<LocalFileSnapshot>()
        var remainingBudget = maxTotalContentChars
        var visited = 0

        fun walk(dir: DocumentFile, prefix: String) {
            if (visited >= maxFilesWalked) return
            val children = dir.listFiles()
            for (child in children) {
                if (visited >= maxFilesWalked) return
                val name = child.name ?: continue
                if (child.isDirectory) {
                    if (name in ignoredDirNames) continue
                    walk(child, if (prefix.isEmpty()) name else "$prefix/$name")
                } else {
                    visited++
                    val relPath = if (prefix.isEmpty()) name else "$prefix/$name"
                    allPaths.add(relPath)
                    val ext = name.substringAfterLast('.', "").lowercase()
                    if (remainingBudget > 0 && ext in textExtensions && child.length() in 1..200_000) {
                        try {
                            val text = context.contentResolver.openInputStream(child.uri)
                                ?.bufferedReader()?.use { it.readText() }
                            if (text != null) {
                                val trimmed = if (text.length > maxFileChars) {
                                    text.take(maxFileChars) + "\n... [fichier tronqué]"
                                } else text
                                if (trimmed.length <= remainingBudget) {
                                    snapshots.add(LocalFileSnapshot(relPath, trimmed))
                                    remainingBudget -= trimmed.length
                                }
                            }
                        } catch (_: Exception) {
                            // Unreadable file (binary, permission issue): skip its content, keep the path.
                        }
                    }
                }
            }
        }

        walk(root, "")
        return allPaths to snapshots
    }

    private fun readExistingFile(root: DocumentFile, relativePath: String): String? {
        var current: DocumentFile = root
        val segments = relativePath.split("/").filter { it.isNotBlank() }
        for ((index, seg) in segments.withIndex()) {
            val next = current.findFile(seg) ?: return null
            if (index == segments.lastIndex) {
                return try {
                    context.contentResolver.openInputStream(next.uri)?.bufferedReader()?.use { it.readText() }
                } catch (_: Exception) {
                    null
                }
            }
            current = next
        }
        return null
    }

    private fun guessMimeType(fileName: String): String {
        return when (fileName.substringAfterLast('.', "").lowercase()) {
            "json" -> "application/json"
            "xml" -> "text/xml"
            "html", "htm" -> "text/html"
            else -> "text/plain"
        }
    }

    private fun computeLineStats(old: String, new: String): Pair<Int, Int> {
        val oldLines = old.lines()
        val newLines = new.lines()
        val oldSet = oldLines.toHashSet()
        val newSet = newLines.toHashSet()
        val additions = newLines.count { it !in oldSet }
        val deletions = oldLines.count { it !in newSet }
        return additions to deletions
    }

    // --- Gemini call -----------------------------------------------------------------------

    private fun buildPrompt(userInstruction: String, allPaths: List<String>, snapshots: List<LocalFileSnapshot>): String {
        return buildString {
            appendLine("Tu es un agent de programmation qui édite des fichiers dans un projet situé sur l'appareil de l'utilisateur.")
            appendLine("Voici la liste des fichiers du projet :")
            allPaths.forEach { appendLine("- $it") }
            appendLine()
            appendLine("Contenu des fichiers les plus pertinents (certains fichiers binaires/volumineux ne sont pas inclus) :")
            snapshots.forEach {
                appendLine()
                appendLine("--- ${it.relativePath} ---")
                appendLine(it.content)
            }
            appendLine()
            appendLine("Instruction de l'utilisateur : \"$userInstruction\"")
            appendLine()
            appendLine("Réponds UNIQUEMENT avec un objet JSON de cette forme exacte, sans aucun texte autour :")
            appendLine("""{"file_path": "chemin/relatif/du/fichier.ext", "new_content": "contenu COMPLET du fichier après modification", "summary": "résumé du changement en une phrase"}""")
            appendLine()
            appendLine("Règles : si le fichier existe déjà dans la liste ci-dessus, réutilise exactement le même chemin. Si tu crées un nouveau fichier, choisis un chemin cohérent avec la structure existante. \"new_content\" doit contenir le fichier ENTIER, pas seulement les lignes modifiées.")
        }
    }

    private fun callGemini(apiKey: String, model: String, promptText: String): String {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"

        val requestJson = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().apply {
                        put("role", "user")
                        put("parts", JSONArray().put(JSONObject().put("text", promptText)))
                    }
                )
            )
            put("generationConfig", JSONObject().apply { put("responseMimeType", "application/json") })
        }

        val body = requestJson.toString().toRequestBody("application/json".toMediaType())
        val request = Request.Builder().url(url).post(body).build()

        httpClient.newCall(request).execute().use { response ->
            val bodyStr = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("Erreur API Gemini (${response.code}): ${bodyStr.take(300)}")
            }
            val json = JSONObject(bodyStr)
            val candidates = json.optJSONArray("candidates")
                ?: throw IOException("Réponse Gemini invalide (pas de candidat renvoyé).")
            if (candidates.length() == 0) throw IOException("Le modèle n'a renvoyé aucune réponse exploitable.")
            return candidates.getJSONObject(0)
                .getJSONObject("content")
                .getJSONArray("parts")
                .getJSONObject(0)
                .getString("text")
        }
    }

    /** Defensive extraction in case the model wraps the JSON in a code fence despite instructions. */
    private fun extractJsonObject(raw: String): String {
        val trimmed = raw.trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start == -1 || end == -1 || end < start) {
            throw IOException("Réponse du modèle non exploitable (JSON introuvable).")
        }
        return trimmed.substring(start, end + 1)
    }
}
