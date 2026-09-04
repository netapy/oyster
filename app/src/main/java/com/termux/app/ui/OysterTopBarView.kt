package com.termux.app.ui

import android.content.Context
import android.content.res.Configuration
import android.util.AttributeSet
import android.view.View
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Laptop
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TabletAndroid
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.termux.R
import com.termux.app.ui.theme.OysterTheme

data class OysterSessionItem(
    val label: String,
    val title: String,
    val running: Boolean,
    val failed: Boolean,
    val ssh: Boolean,
    val web: Boolean,
)

data class OysterRecentSession(
    val title: String,
    val summary: String,
    val kind: String,
)

data class OysterHerdrWorkspaceItem(
    val id: String,
    val label: String,
    val status: String,
    val activeTabId: String,
)

data class OysterHerdrTabItem(
    val id: String,
    val workspaceId: String,
    val label: String,
    val status: String,
)

@Composable
internal fun localDeviceIcon() = LocalConfiguration.current.let { configuration ->
    when {
        configuration.uiMode and Configuration.UI_MODE_TYPE_MASK == Configuration.UI_MODE_TYPE_DESK ->
            Icons.Filled.Laptop
        configuration.smallestScreenWidthDp >= 600 -> Icons.Filled.TabletAndroid
        else -> Icons.Filled.PhoneAndroid
    }
}

fun interface OnSessionSelectedListener {
    fun onSessionSelected(index: Int)
}

fun interface OnSessionRenameListener {
    fun onRenameSession(index: Int)
}

fun interface OnSessionActionListener {
    fun onSessionAction(index: Int)
}

fun interface OnNewSessionListener {
    fun onNewSession()
}

fun interface OnSettingsClickListener {
    fun onSettingsClick()
}

fun interface OnRecentSessionListener {
    fun onRecentSession(index: Int)
}

fun interface OnHerdrItemSelectedListener {
    fun onHerdrItemSelected(id: String)
}

/**
 * Ultra-compact Material You chrome: one slim row with the drawer toggle,
 * settings, scrollable session tabs and the new-session button.
 * Tap a tab to switch, long-press it for session actions.
 */
class OysterTopBarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AbstractComposeView(context, attrs, defStyleAttr) {

    private val sessionItems = mutableStateListOf<OysterSessionItem>()
    private var selectedIndex by mutableIntStateOf(0)
    private var actionMenuIndex by mutableIntStateOf(-1)
    private var sessionSelectedListener: OnSessionSelectedListener? = null
    private var sessionRenameListener: OnSessionRenameListener? = null
    private var sessionMoveLeftListener: OnSessionActionListener? = null
    private var sessionMoveRightListener: OnSessionActionListener? = null
    private var sessionCloseListener: OnSessionActionListener? = null
    private var newSessionListener: OnNewSessionListener? = null
    private var settingsClickListener: OnSettingsClickListener? = null

    fun setSessions(items: List<OysterSessionItem>, selected: Int) {
        actionMenuIndex = -1
        sessionItems.clear()
        sessionItems.addAll(items)
        selectedIndex = selected.coerceIn(-1, items.size - 1)
    }

    fun setOnSessionSelectedListener(listener: OnSessionSelectedListener) {
        sessionSelectedListener = listener
    }

    fun setOnSessionRenameListener(listener: OnSessionRenameListener) {
        sessionRenameListener = listener
    }

    fun setOnSessionMoveLeftListener(listener: OnSessionActionListener) {
        sessionMoveLeftListener = listener
    }

    fun setOnSessionMoveRightListener(listener: OnSessionActionListener) {
        sessionMoveRightListener = listener
    }

    fun setOnSessionCloseListener(listener: OnSessionActionListener) {
        sessionCloseListener = listener
    }

    fun setOnNewSessionListener(listener: OnNewSessionListener) {
        newSessionListener = listener
    }

    fun setOnSettingsClickListener(listener: OnSettingsClickListener) {
        settingsClickListener = listener
    }

    @OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
    @Composable
    override fun Content() {
        OysterTheme {
            val tabScrollState = rememberScrollState()
            val edgeColor = if (isSystemInDarkTheme()) MaterialTheme.colorScheme.surfaceContainerLowest
                else MaterialTheme.colorScheme.surfaceContainer
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = edgeColor,
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(start = 4.dp, end = 4.dp, top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { settingsClickListener?.onSettingsClick() }) {
                        Icon(
                            Icons.Filled.Settings,
                            contentDescription = stringResource(R.string.action_open_settings),
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (sessionItems.isEmpty()) {
                        Box(Modifier.weight(1f))
                    } else {
                        Box(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        ) {
                            PrimaryScrollableTabRow(
                                selectedTabIndex = selectedIndex.coerceIn(0, sessionItems.lastIndex),
                                scrollState = tabScrollState,
                                modifier = Modifier.fillMaxSize(),
                                containerColor = edgeColor,
                                edgePadding = 0.dp,
                                minTabWidth = 56.dp,
                                indicator = {},
                                divider = {},
                            ) {
                                sessionItems.forEachIndexed { index, item ->
                                    val statusColor = when {
                                        item.failed -> MaterialTheme.colorScheme.error
                                        item.running -> MaterialTheme.colorScheme.secondary
                                        else -> MaterialTheme.colorScheme.outlineVariant
                                    }
                                    Box {
                                        SessionTab(
                                            label = item.label,
                                            ssh = item.ssh,
                                            web = item.web,
                                            selected = selectedIndex == index,
                                            statusColor = statusColor,
                                            onClick = { sessionSelectedListener?.onSessionSelected(index) },
                                            onLongClick = { actionMenuIndex = index },
                                        )
                                        SessionActionsMenu(
                                            expanded = actionMenuIndex == index,
                                            canMoveLeft = index > 0,
                                            canMoveRight = index < sessionItems.lastIndex,
                                            onDismiss = { actionMenuIndex = -1 },
                                            onRename = { sessionRenameListener?.onRenameSession(index) },
                                            onMoveLeft = { sessionMoveLeftListener?.onSessionAction(index) },
                                            onMoveRight = { sessionMoveRightListener?.onSessionAction(index) },
                                            onClose = { sessionCloseListener?.onSessionAction(index) },
                                        )
                                    }
                                }
                            }
                            ScrollEdgeFade(
                                start = true,
                                visible = tabScrollState.canScrollBackward,
                                color = edgeColor,
                                modifier = Modifier.align(Alignment.CenterStart),
                            )
                            ScrollEdgeFade(
                                start = false,
                                visible = tabScrollState.canScrollForward,
                                color = edgeColor,
                                modifier = Modifier.align(Alignment.CenterEnd),
                            )
                        }
                    }

                    FilledTonalIconButton(onClick = { newSessionListener?.onNewSession() }) {
                        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.terminal_tab_new))
                    }
                }
            }
        }
    }
}

/** Compact Herdr navigation shown only while the current target exposes a running session. */
class OysterHerdrBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AbstractComposeView(context, attrs, defStyleAttr) {

    private val workspaces = mutableStateListOf<OysterHerdrWorkspaceItem>()
    private val tabs = mutableStateListOf<OysterHerdrTabItem>()
    private var selectedWorkspaceId by mutableStateOf("")
    private var selectedTabId by mutableStateOf("")
    private var workspaceMenuExpanded by mutableStateOf(false)
    private var workspaceSelectedListener: OnHerdrItemSelectedListener? = null
    private var tabSelectedListener: OnHerdrItemSelectedListener? = null

    init { visibility = View.GONE }

    fun setOnWorkspaceSelectedListener(listener: OnHerdrItemSelectedListener) {
        workspaceSelectedListener = listener
    }

    fun setOnTabSelectedListener(listener: OnHerdrItemSelectedListener) {
        tabSelectedListener = listener
    }

    fun show(
        workspaceItems: List<OysterHerdrWorkspaceItem>,
        tabItems: List<OysterHerdrTabItem>,
        workspaceId: String,
        tabId: String,
    ) {
        workspaces.clear()
        workspaces.addAll(workspaceItems)
        tabs.clear()
        tabs.addAll(tabItems)
        selectedWorkspaceId = workspaceId
        selectedTabId = tabId
        visibility = if (workspaces.isEmpty()) View.GONE else View.VISIBLE
    }

    fun hide() {
        workspaceMenuExpanded = false
        visibility = View.GONE
    }

    /** Apply a focus event without a full reload. Returns false when the ids are unknown. */
    fun updateFocus(workspaceId: String, tabId: String): Boolean {
        if (workspaces.none { it.id == workspaceId }) return false
        selectedWorkspaceId = workspaceId
        if (tabId.isNotEmpty() && tabs.any { it.id == tabId }) selectedTabId = tabId
        return true
    }

    /** Apply an agent-status event to one tab. Returns false when the tab is unknown. */
    fun updateTabStatus(tabId: String, status: String): Boolean {
        val index = tabs.indexOfFirst { it.id == tabId }
        if (index < 0) return false
        tabs[index] = tabs[index].copy(status = status)
        return true
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        OysterTheme {
            val tabScrollState = rememberScrollState()
            val edgeColor = if (isSystemInDarkTheme()) MaterialTheme.colorScheme.surfaceContainerLowest
                else MaterialTheme.colorScheme.surfaceContainer
            val currentWorkspace = workspaces.firstOrNull { it.id == selectedWorkspaceId }
                ?: workspaces.firstOrNull()
            val visibleTabs = tabs.filter { it.workspaceId == currentWorkspace?.id }
            val selectedTabIndex = visibleTabs.indexOfFirst { it.id == selectedTabId }.coerceAtLeast(0)

            Surface(modifier = Modifier.fillMaxSize(), color = edgeColor) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(start = 10.dp, end = 10.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box {
                        Surface(
                            modifier = Modifier.height(32.dp).widthIn(max = 116.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Row(
                                modifier = Modifier.clickable { workspaceMenuExpanded = true }
                                    .padding(start = 9.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                HerdrStatusDot(currentWorkspace?.status ?: "unknown")
                                Text(
                                    currentWorkspace?.label ?: "Herdr",
                                    modifier = Modifier.padding(start = 6.dp).weight(1f),
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Icon(Icons.Filled.ArrowDropDown, contentDescription = null,
                                    modifier = Modifier.size(18.dp))
                            }
                        }
                        DropdownMenu(
                            expanded = workspaceMenuExpanded,
                            onDismissRequest = { workspaceMenuExpanded = false },
                            shape = RoundedCornerShape(20.dp),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            workspaces.forEach { workspace ->
                                DropdownMenuItem(
                                    text = {
                                        Text(workspace.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    },
                                    leadingIcon = { HerdrStatusDot(workspace.status) },
                                    onClick = {
                                        workspaceMenuExpanded = false
                                        selectedWorkspaceId = workspace.id
                                        selectedTabId = workspace.activeTabId
                                        workspaceSelectedListener?.onHerdrItemSelected(workspace.id)
                                    },
                                )
                            }
                        }
                    }

                    if (visibleTabs.isNotEmpty()) {
                        Box(modifier = Modifier.weight(1f).fillMaxHeight().padding(start = 4.dp)) {
                            PrimaryScrollableTabRow(
                                selectedTabIndex = selectedTabIndex.coerceAtMost(visibleTabs.lastIndex),
                                scrollState = tabScrollState,
                                modifier = Modifier.fillMaxSize(),
                                containerColor = edgeColor,
                                edgePadding = 0.dp,
                                minTabWidth = 44.dp,
                                indicator = {},
                                divider = {},
                            ) {
                                visibleTabs.forEach { tab ->
                                    HerdrTab(
                                        tab = tab,
                                        selected = tab.id == selectedTabId,
                                        onClick = {
                                            selectedTabId = tab.id
                                            tabSelectedListener?.onHerdrItemSelected(tab.id)
                                        },
                                    )
                                }
                            }
                            ScrollEdgeFade(
                                start = true,
                                visible = tabScrollState.canScrollBackward,
                                color = edgeColor,
                                modifier = Modifier.align(Alignment.CenterStart),
                            )
                            ScrollEdgeFade(
                                start = false,
                                visible = tabScrollState.canScrollForward,
                                color = edgeColor,
                                modifier = Modifier.align(Alignment.CenterEnd),
                            )
                        }
                    } else {
                        Box(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun HerdrTab(tab: OysterHerdrTabItem, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Tab(selected = selected, onClick = onClick, modifier = Modifier.height(32.dp)) {
        Surface(
            modifier = Modifier.height(32.dp)
                .alpha(if (selected) 1f else .72f)
                .border(
                    1.dp,
                    if (selected) MaterialTheme.colorScheme.outlineVariant else Color.Transparent,
                    shape,
                ),
            shape = shape,
            color = if (selected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = .72f)
                else Color.Transparent,
        ) {
            Row(
                modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HerdrStatusDot(tab.status)
                Text(
                    tab.label,
                    modifier = Modifier.padding(start = 5.dp).widthIn(max = 100.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun HerdrStatusDot(status: String) {
    val color = when (status) {
        "blocked" -> MaterialTheme.colorScheme.error
        "working" -> MaterialTheme.colorScheme.primary
        "done" -> MaterialTheme.colorScheme.tertiary
        "idle" -> MaterialTheme.colorScheme.outline
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    Box(Modifier.size(7.dp).background(color, CircleShape))
}

/** Full-body new-session state; it deliberately does not create a tab until a choice is made. */
class OysterSessionPickerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AbstractComposeView(context, attrs, defStyleAttr) {

    private val recentSessions = mutableStateListOf<OysterRecentSession>()
    private var shown by mutableStateOf(false)
    private var onLocal: Runnable? = null
    private var onSsh: Runnable? = null
    private var onUrl: Runnable? = null
    private var onRecent: OnRecentSessionListener? = null
    private var onRemoveRecent: OnRecentSessionListener? = null

    init { visibility = View.GONE }

    fun show(
        recent: List<OysterRecentSession>,
        local: Runnable,
        ssh: Runnable,
        url: Runnable,
        recentClick: OnRecentSessionListener,
        recentRemove: OnRecentSessionListener,
    ) {
        recentSessions.clear()
        recentSessions.addAll(recent)
        onLocal = local
        onSsh = ssh
        onUrl = url
        onRecent = recentClick
        onRemoveRecent = recentRemove
        visibility = View.VISIBLE
        shown = true
    }

    fun dismiss() {
        shown = false
        visibility = View.GONE
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    override fun Content() {
        OysterTheme {
            if (!shown) return@OysterTheme
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        stringResource(R.string.action_new_session),
                        modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 4.dp),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    SessionChoiceCard(
                        modifier = Modifier.fillMaxWidth(),
                        icon = { Icon(localDeviceIcon(), contentDescription = null) },
                        title = stringResource(R.string.oyster_new_local_session),
                        summary = stringResource(R.string.oyster_new_local_session_summary),
                        onClick = { onLocal?.run() },
                    )
                    SessionChoiceCard(
                        modifier = Modifier.fillMaxWidth(),
                        icon = { Icon(Icons.Filled.Cloud, contentDescription = null) },
                        title = stringResource(R.string.oyster_ssh_profile),
                        summary = stringResource(R.string.oyster_new_ssh_session_summary),
                        onClick = { onSsh?.run() },
                    )
                    SessionChoiceCard(
                        modifier = Modifier.fillMaxWidth(),
                        icon = { Icon(Icons.Filled.Language, contentDescription = null) },
                        title = stringResource(R.string.oyster_open_url),
                        summary = stringResource(R.string.oyster_open_url_summary),
                        onClick = { onUrl?.run() },
                    )
                    if (recentSessions.isNotEmpty()) {
                        Text(
                            stringResource(R.string.oyster_recent_folders),
                            modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LazyColumn(modifier = Modifier.weight(1f)) {
                            items(recentSessions.size, key = { recentSessions[it].kind + recentSessions[it].summary }) { index ->
                                val item = recentSessions[index]
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(start = 8.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        when (item.kind) {
                                            "web" -> Icons.Filled.Language
                                            "ssh" -> Icons.Filled.Cloud
                                            else -> Icons.Filled.Folder
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f).combinedClickable(
                                            onClick = { onRecent?.onRecentSession(index) },
                                            onLongClick = { onRemoveRecent?.onRecentSession(index) },
                                        ).padding(horizontal = 10.dp, vertical = 4.dp),
                                    ) {
                                        Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1,
                                            overflow = TextOverflow.Ellipsis)
                                        Text(item.summary, style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                                            overflow = TextOverflow.Ellipsis)
                                    }
                                    IconButton(onClick = {
                                        onRemoveRecent?.onRecentSession(index)
                                        recentSessions.removeAt(index)
                                    }, modifier = Modifier.size(40.dp)) {
                                        Icon(Icons.Filled.Close,
                                            contentDescription = stringResource(R.string.oyster_remove_recent_folder),
                                            modifier = Modifier.size(18.dp))
                                    }
                                }
                                if (index != recentSessions.lastIndex)
                                    HorizontalDivider(modifier = Modifier.padding(start = 44.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionChoiceCard(
    modifier: Modifier,
    icon: @Composable () -> Unit,
    title: String,
    summary: String,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) { Box(contentAlignment = Alignment.Center) { icon() } }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(summary, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            }
        }
    }
}

@Composable
internal fun SessionActionsMenu(
    expanded: Boolean,
    canMoveLeft: Boolean,
    canMoveRight: Boolean,
    onDismiss: () -> Unit,
    onRename: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onClose: () -> Unit,
) {
    fun run(action: () -> Unit) {
        onDismiss()
        action()
    }
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_rename_session)) },
            onClick = { run(onRename) },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_move_session_left)) },
            enabled = canMoveLeft,
            onClick = { run(onMoveLeft) },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_move_session_right)) },
            enabled = canMoveRight,
            onClick = { run(onMoveRight) },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.action_close_session)) },
            onClick = { run(onClose) },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SessionTab(
    label: String,
    ssh: Boolean,
    web: Boolean,
    selected: Boolean,
    statusColor: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Tab(
        selected = selected,
        onClick = onClick,
        modifier = Modifier.height(48.dp),
    ) {
        Surface(
            modifier = Modifier.height(40.dp).alpha(if (selected) 1f else .68f),
            shape = RoundedCornerShape(16.dp),
            color = if (selected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = .72f)
                    else Color.Transparent,
        ) {
            Row(
                modifier = Modifier
                    .combinedClickable(
                        onClick = onClick,
                        onLongClickLabel = stringResource(R.string.action_session_options),
                        onLongClick = onLongClick,
                    )
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (web) Icons.Filled.Language
                        else if (ssh) Icons.Filled.Cloud else localDeviceIcon(),
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = label,
                    modifier = Modifier.padding(start = 4.dp).widthIn(max = 112.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
