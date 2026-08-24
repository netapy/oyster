package com.termux.app.ui

import android.content.Context
import android.util.AttributeSet
import android.view.View
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.termux.R
import com.termux.app.ui.theme.OysterTheme
import com.termux.shared.termux.TermuxConstants
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun interface OnExplorerPathListener {
    fun onPath(path: String)
}

private data class GitInfo(val repository: String, val branch: String, val changes: Int)

private data class ExplorerEntry(val name: String, val path: String, val directory: Boolean)

private data class DirectoryContent(
    val entries: List<ExplorerEntry> = emptyList(),
    val git: GitInfo? = null,
    val error: Boolean = false,
)

private data class FilePreview(val text: String? = null, val truncated: Boolean = false)
private data class RemoteSession(val id: String, val executable: String, val arguments: List<String>)

/** Material 3 file browser hosted by the activity as an overlay. */
class OysterFileExplorerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AbstractComposeView(context, attrs, defStyleAttr) {

    private var sessionId = ""
    private var home by mutableStateOf(TermuxConstants.TERMUX_HOME_DIR_PATH)
    private var currentDirectory by mutableStateOf(home)
    private var remote by mutableStateOf<RemoteSession?>(null)
    private val remoteHomes = mutableMapOf<String, String>()
    private val lastDirectories = mutableMapOf<String, String>()
    private var shown by mutableStateOf(false)
    private var openPathListener: OnExplorerPathListener? = null
    private var insertPathListener: OnExplorerPathListener? = null

    init {
        visibility = View.GONE
    }

    fun showLocal(id: String, path: String?) {
        sessionId = id
        remote = null
        home = TermuxConstants.TERMUX_HOME_DIR_PATH
        currentDirectory = path?.let(::File)?.takeIf { it.isDirectory }?.absolutePath ?: home
        show()
    }

    fun showRemote(id: String, executable: String, arguments: Array<String>) {
        sessionId = id
        val connectionArguments = arguments.toMutableList()
        if (connectionArguments.lastOrNull()?.startsWith("cd -- ") == true) {
            connectionArguments.removeAt(connectionArguments.lastIndex)
            connectionArguments.remove("-t")
        }
        remote = RemoteSession(id, executable, connectionArguments)
        home = remoteHomes[id].orEmpty()
        currentDirectory = lastDirectories[id] ?: home
        show()
    }

    fun getLastDirectory(id: String): String? = lastDirectories[id]

    fun setOnOpenPathListener(listener: OnExplorerPathListener?) {
        openPathListener = listener
    }

    fun setOnInsertPathListener(listener: OnExplorerPathListener?) {
        insertPathListener = listener
    }

    private fun show() {
        visibility = View.VISIBLE
        shown = true
    }

    private fun navigate(path: String) {
        currentDirectory = path
        if (sessionId.isNotEmpty()) lastDirectories[sessionId] = path
    }

    fun dismiss() {
        shown = false
        visibility = View.GONE
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        OysterTheme {
            if (shown) {
                val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                ModalBottomSheet(
                    onDismissRequest = ::dismiss,
                    sheetState = sheetState,
                ) {
                    ExplorerContent()
                }
            }
        }
    }

    @Composable
    private fun ExplorerContent() {
        var content by remember(currentDirectory, remote) { mutableStateOf<DirectoryContent?>(null) }
        var previewFile by remember { mutableStateOf<ExplorerEntry?>(null) }
        val sheetHeight = LocalConfiguration.current.screenHeightDp.dp * 0.82f

        LaunchedEffect(currentDirectory, remote) {
            if (remote != null && currentDirectory.isEmpty()) {
                val resolvedHome = resolveRemoteHome()
                if (resolvedHome == null) content = DirectoryContent(error = true)
                else {
                    home = resolvedHome
                    remoteHomes[remote!!.id] = resolvedHome
                    navigate(lastDirectories[remote!!.id] ?: resolvedHome)
                }
                return@LaunchedEffect
            }
            content = loadDirectory(currentDirectory)
            if (remote == null && content?.error == false) {
                content = content?.copy(git = loadGitInfo(currentDirectory))
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(sheetHeight),
        ) {
            if (previewFile != null) {
                PreviewContent(previewFile!!) { previewFile = null }
                return@Column
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { parentOf(currentDirectory)?.let(::navigate) },
                    enabled = parentOf(currentDirectory) != null,
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.file_explorer_back),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.file_explorer_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        currentDirectory,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.MiddleEllipsis,
                    )
                }
                IconButton(
                    onClick = { navigate(home) },
                    enabled = home.isNotEmpty() && currentDirectory != home,
                ) {
                    Icon(Icons.Filled.Home, contentDescription = stringResource(R.string.file_explorer_home))
                }
            }

            content?.git?.let { git ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    ListItem(
                        headlineContent = { Text(git.repository) },
                        supportingContent = {
                            Text(
                                if (git.changes == 0) git.branch
                                else stringResource(R.string.file_explorer_git_changes, git.branch, git.changes),
                            )
                        },
                        leadingContent = { Icon(Icons.Filled.AccountTree, contentDescription = null) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                }
            }
            HorizontalDivider()

            when {
                content == null -> ExplorerState {
                    CircularProgressIndicator()
                }
                content?.error == true -> ExplorerState {
                    Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Text(stringResource(R.string.file_explorer_unreadable), color = MaterialTheme.colorScheme.error)
                }
                content?.entries?.isEmpty() == true -> ExplorerState {
                    Icon(
                        Icons.Filled.FolderOpen,
                        contentDescription = null,
                        modifier = Modifier.size(40.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        stringResource(R.string.file_explorer_empty),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                else -> LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 4.dp),
                ) {
                    items(content?.entries.orEmpty(), key = { it.path }) { file ->
                        FileRow(file) { previewFile = file }
                    }
                }
            }
        }
    }

    @Composable
    private fun ColumnScope.ExplorerState(content: @Composable ColumnScope.() -> Unit) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }

    @Composable
    private fun FileRow(file: ExplorerEntry, onPreview: () -> Unit) {
        ListItem(
            modifier = Modifier.clickable {
                if (file.directory) navigate(file.path)
                else onPreview()
            },
            headlineContent = {
                Text(file.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            leadingContent = {
                Icon(
                    if (file.directory) Icons.Filled.Folder else Icons.AutoMirrored.Filled.InsertDriveFile,
                    contentDescription = null,
                    tint = if (file.directory) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            trailingContent = {
                TextButton(onClick = {
                    insertPathListener?.onPath(file.path)
                    dismiss()
                }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardReturn, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.file_explorer_insert))
                }
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
    }

    @Composable
    private fun ColumnScope.PreviewContent(file: ExplorerEntry, onBack: () -> Unit) {
        var preview by remember(file) { mutableStateOf<FilePreview?>(null) }

        LaunchedEffect(file) {
            preview = loadPreview(file)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.file_explorer_back_to_list),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(file.name, style = MaterialTheme.typography.titleLarge, maxLines = 1)
                Text(
                    parentOf(file.path).orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.MiddleEllipsis,
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = {
                insertPathListener?.onPath(file.path)
                dismiss()
            }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardReturn, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.file_explorer_insert))
            }
            TextButton(onClick = {
                openPathListener?.onPath(file.path)
                dismiss()
            }) {
                Icon(Icons.Filled.Terminal, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.file_explorer_open_terminal))
            }
        }
        HorizontalDivider()

        when {
            preview == null -> ExplorerState { CircularProgressIndicator() }
            preview?.text == null -> ExplorerState {
                Icon(Icons.Filled.Warning, contentDescription = null)
                Text(
                    stringResource(R.string.file_explorer_preview_unavailable),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            else -> Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column {
                    if (preview?.truncated == true) {
                        Text(
                            stringResource(R.string.file_explorer_preview_truncated),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    SelectionContainer(modifier = Modifier.weight(1f)) {
                        Text(
                            preview?.text.orEmpty(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }
            }
        }
    }

    private suspend fun resolveRemoteHome(): String? = withContext(Dispatchers.IO) {
        remoteOutput("printf '%s\\n' \"\$HOME\"", 4096)
            ?.toString(Charsets.UTF_8)
            ?.lineSequence()
            ?.firstOrNull { it.startsWith('/') }
    }

    private suspend fun loadPreview(file: ExplorerEntry): FilePreview = withContext(Dispatchers.IO) {
        val bytes = if (remote == null) {
            val local = File(file.path)
            if (!local.isFile) return@withContext FilePreview()
            runCatching {
                local.inputStream().use { input ->
                    val buffer = ByteArray(PREVIEW_LIMIT + 1)
                    var size = 0
                    while (size < buffer.size) {
                        val read = input.read(buffer, size, buffer.size - size)
                        if (read < 0) break
                        size += read
                    }
                    buffer.copyOf(size)
                }
            }.getOrNull()
        } else {
            remoteOutput("head -c ${PREVIEW_LIMIT + 1} -- ${quote(file.path)}", PREVIEW_LIMIT + 1)
        } ?: return@withContext FilePreview()

        if (bytes.any { it == 0.toByte() }) return@withContext FilePreview()
        val shownSize = bytes.size.coerceAtMost(PREVIEW_LIMIT)
        FilePreview(String(bytes, 0, shownSize, Charsets.UTF_8), bytes.size > PREVIEW_LIMIT)
    }

    private suspend fun loadDirectory(directory: String): DirectoryContent = withContext(Dispatchers.IO) {
        if (remote != null) {
            val output = remoteOutput(
                "dir=${quote(directory)}; " +
                    "repo=\$(git -C \"\$dir\" rev-parse --show-toplevel 2>/dev/null) && { " +
                    "branch=\$(git -C \"\$repo\" branch --show-current 2>/dev/null); " +
                    "[ -n \"\$branch\" ] || branch=\$(git -C \"\$repo\" rev-parse --short HEAD 2>/dev/null); " +
                    "changes=\$(GIT_OPTIONAL_LOCKS=0 git -C \"\$repo\" status --porcelain --untracked-files=normal 2>/dev/null | wc -l); " +
                    "printf 'G\\t%s\\t%s\\t%s\\n' \"\${repo##*/}\" \"\$branch\" \"\$changes\"; }; " +
                    "LC_ALL=C find \"\$dir\" -mindepth 1 -maxdepth 1 -printf 'E\\t%Y\\t%f\\n' | head -n $MAX_REMOTE_ENTRIES",
                REMOTE_LIST_LIMIT,
            ) ?: return@withContext DirectoryContent(error = true)
            var git: GitInfo? = null
            val entries = output.toString(Charsets.UTF_8).lineSequence().mapNotNull { line ->
                val parts = line.split('\t', limit = 4)
                if (parts.size == 4 && parts[0] == "G") {
                    git = GitInfo(parts[1], parts[2], parts[3].trim().toIntOrNull() ?: 0)
                    null
                } else if (parts.size == 3 && parts[0] == "E" && parts[2].isNotEmpty()) {
                    ExplorerEntry(parts[2], childPath(directory, parts[2]), parts[1] == "d")
                } else null
            }.sortedWith(compareBy<ExplorerEntry>({ !it.directory }, { it.name.lowercase() })).toList()
            return@withContext DirectoryContent(entries, git)
        }

        runCatching {
            val files = File(directory).listFiles() ?: return@runCatching DirectoryContent(error = true)
            DirectoryContent(
                entries = files.asSequence()
                    .map { ExplorerEntry(it.name, it.absolutePath, it.isDirectory) }
                    .sortedWith(compareBy<ExplorerEntry>({ !it.directory }, { it.name.lowercase() }))
                    .toList(),
            )
        }.getOrDefault(DirectoryContent(error = true))
    }

    private suspend fun loadGitInfo(directory: String): GitInfo? = withContext(Dispatchers.IO) {
        val repository = generateSequence(File(directory).absoluteFile) { it.parentFile }
            .firstOrNull { File(it, ".git").exists() } ?: return@withContext null
        val git = File(TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH, "git")
        if (!git.canExecute()) return@withContext null

        runCatching {
            val process = ProcessBuilder(
                git.absolutePath, "-C", repository.absolutePath,
                "status", "--short", "--branch", "--untracked-files=normal",
            ).redirectErrorStream(true).apply {
                environment()["HOME"] = TermuxConstants.TERMUX_HOME_DIR_PATH
                environment()["PREFIX"] = TermuxConstants.TERMUX_PREFIX_DIR_PATH
                environment()["PATH"] = TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH
                environment()["GIT_OPTIONAL_LOCKS"] = "0"
            }.start()
            var branch: String? = null
            var changes = 0
            val reader = Thread {
                runCatching {
                    process.inputStream.bufferedReader().useLines { lines ->
                        lines.forEachIndexed { index, line ->
                            if (index == 0) branch = line
                            else changes++
                        }
                    }
                }
            }
            reader.start()
            reader.join(GIT_TIMEOUT_MS)
            if (reader.isAlive) {
                process.destroy()
                runCatching { process.inputStream.close() }
                reader.join(100)
                return@runCatching null
            }
            val exitCode = runCatching { process.exitValue() }.getOrNull()
            if (exitCode == null) process.destroy()
            if (exitCode != 0 || branch == null) return@runCatching null
            GitInfo(
                repository = repository.name,
                branch = branch!!.removePrefix("## ").substringBefore("..."),
                changes = changes,
            )
        }.getOrNull()
    }

    private fun remoteOutput(command: String, limit: Int): ByteArray? {
        val session = remote ?: return null
        return runCatching {
            val arguments = mutableListOf(
                session.executable,
                "-o", "BatchMode=yes",
                "-o", "ConnectTimeout=8",
            ).apply {
                addAll(session.arguments)
                add(command)
            }
            val process = ProcessBuilder(arguments).redirectError(File("/dev/null")).apply {
                environment()["HOME"] = TermuxConstants.TERMUX_HOME_DIR_PATH
                environment()["PREFIX"] = TermuxConstants.TERMUX_PREFIX_DIR_PATH
                environment()["PATH"] = TermuxConstants.TERMUX_BIN_PREFIX_DIR_PATH
            }.start()
            val output = ByteArrayOutputStream()
            val reader = Thread {
                runCatching {
                    process.inputStream.use { input ->
                        val buffer = ByteArray(8192)
                        var stored = 0
                        while (true) {
                            val size = input.read(buffer)
                            if (size < 0) break
                            val keep = (limit - stored).coerceIn(0, size)
                            if (keep > 0) output.write(buffer, 0, keep)
                            stored += keep
                        }
                    }
                }
            }
            reader.start()
            if (!process.waitFor(REMOTE_TIMEOUT_MS, TimeUnit.MILLISECONDS)) {
                process.destroy()
                runCatching { process.inputStream.close() }
                reader.join(100)
                return@runCatching null
            }
            reader.join(100)
            if (process.exitValue() != 0) return@runCatching null
            output.toByteArray()
        }.getOrNull()
    }

    private fun parentOf(path: String): String? = if (path == "/" || path.isEmpty()) null else File(path).parent

    private fun childPath(parent: String, child: String): String =
        if (parent == "/") "/$child" else "$parent/$child"

    private fun quote(value: String): String = "'" + value.replace("'", "'\"'\"'") + "'"

    private companion object {
        const val PREVIEW_LIMIT = 96 * 1024
        const val GIT_TIMEOUT_MS = 2_000L
        const val REMOTE_TIMEOUT_MS = 10_000L
        const val MAX_REMOTE_ENTRIES = 2_000
        const val REMOTE_LIST_LIMIT = 1024 * 1024
    }
}
