package com.termux.app.ui

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.termux.R
import com.termux.app.ui.theme.OysterTheme
import com.termux.shared.logger.Logger
import com.termux.shared.termux.settings.preferences.TermuxAPIAppSharedPreferences
import com.termux.shared.termux.settings.preferences.TermuxAppSharedPreferences
import com.termux.shared.termux.settings.preferences.TermuxFloatAppSharedPreferences
import com.termux.shared.termux.settings.preferences.TermuxTaskerAppSharedPreferences
import com.termux.shared.termux.settings.preferences.TermuxWidgetAppSharedPreferences
import com.termux.app.ssh.SshProfile
import com.termux.app.ssh.SshProfileStore
import java.util.concurrent.atomic.AtomicInteger

private enum class SettingsScreen { Root, Debugging, TerminalIo, TerminalView, Ssh, Api, Float, Tasker, Widget }
private enum class LogTarget { Oyster, Api, Float, Tasker, Widget }

class OysterSettingsView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AbstractComposeView(context, attrs, defStyleAttr) {

    private val preferences = TermuxAppSharedPreferences.build(context, true)
    private val apiPreferences = TermuxAPIAppSharedPreferences.build(context, false)
    private val floatPreferences = TermuxFloatAppSharedPreferences.build(context, false)
    private val taskerPreferences = TermuxTaskerAppSharedPreferences.build(context, false)
    private val widgetPreferences = TermuxWidgetAppSharedPreferences.build(context, false)
    private var screen by mutableStateOf(SettingsScreen.Root)
    private var logLevel by mutableIntStateOf(preferences?.logLevel ?: Logger.DEFAULT_LOG_LEVEL)
    private var keyLogging by mutableStateOf(preferences?.isTerminalViewKeyLoggingEnabled ?: false)
    private var pluginErrors by mutableStateOf(preferences?.arePluginErrorNotificationsEnabled(false) ?: false)
    private var crashReports by mutableStateOf(preferences?.areCrashReportNotificationsEnabled(false) ?: false)
    private var softKeyboard by mutableStateOf(preferences?.isSoftKeyboardEnabled ?: false)
    private var softKeyboardWithoutHardware by mutableStateOf(preferences?.isSoftKeyboardEnabledOnlyIfNoHardware ?: false)
    private var showExtraKeys by mutableStateOf(preferences?.shouldShowTerminalToolbar() ?: true)
    private var keepScreenOnSetting by mutableStateOf(preferences?.shouldKeepScreenOn() ?: false)
    private var fontSize by mutableIntStateOf(preferences?.getFontSize() ?: 0)
    private var terminalMargins by mutableStateOf(preferences?.isTerminalMarginAdjustmentEnabled ?: false)
    private var pinchToZoom by mutableStateOf(preferences?.isPinchToZoomEnabled ?: true)
    private var swipeSessions by mutableStateOf(preferences?.isSwipeToSwitchSessionEnabled ?: false)
    private var floatKeyLogging by mutableStateOf(floatPreferences?.isTerminalViewKeyLoggingEnabled(true) ?: false)
    private var logTarget by mutableStateOf<LogTarget?>(null)
    private val sshStore = SshProfileStore(context)
    private var sshProfiles by mutableStateOf(sshStore.listProfiles())
    private var sshIdentities by mutableStateOf(sshStore.listIdentities())
    private var editingSsh by mutableStateOf<SshProfile?>(null)
    private var sshEditorVisible by mutableStateOf(false)
    private var sshName by mutableStateOf("")
    private var sshHost by mutableStateOf("")
    private var sshPort by mutableStateOf("22")
    private var sshIdentityId by mutableStateOf<String?>(null)
    private var editingIdentity by mutableStateOf<SshProfileStore.SshIdentity?>(null)
    private var identityEditorVisible by mutableStateOf(false)
    private var identityName by mutableStateOf("")
    private var identityUser by mutableStateOf("")
    private var identityAuthType by mutableStateOf(SshProfileStore.AUTH_PRIVATE_KEY)
    private var identityKeyPath by mutableStateOf<String?>(null)
    private var identityKeyText by mutableStateOf("")
    private var pasteKeyVisible by mutableStateOf(false)
    private var sshError by mutableStateOf<String?>(null)
    private var sshDeleteConfirmationVisible by mutableStateOf(false)
    private var identityDeleteConfirmationVisible by mutableStateOf(false)
    private var removeCommittedIdentityKeyOnSave = false
    private var pendingSshKeyPath: String? = null
    private var sshImporting by mutableStateOf(false)
    private val sshImportGeneration = AtomicInteger()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var closeListener: Runnable? = null
    private var aboutListener: Runnable? = null
    private var donateListener: Runnable? = null
    private var importSshKeyListener: Runnable? = null

    fun setOnCloseListener(listener: Runnable) { closeListener = listener }
    fun setOnAboutListener(listener: Runnable) { aboutListener = listener }
    fun setOnDonateListener(listener: Runnable) { donateListener = listener }
    fun setOnImportSshKeyListener(listener: Runnable) { importSshKeyListener = listener }
    fun openSshSettings() {
        sshProfiles = sshStore.listProfiles()
        sshIdentities = sshStore.listIdentities()
        screen = SettingsScreen.Ssh
    }

    fun onSshKeySelected(uri: Uri?) {
        if (uri == null) return
        beginSshKeyImport {
            context.contentResolver.openInputStream(uri)?.use(sshStore::importPrivateKey)
                ?: error("Unable to read key")
        }
    }

    private fun beginSshKeyImport(import: () -> String) {
        val generation = sshImportGeneration.incrementAndGet()
        sshImporting = true
        Thread {
            runCatching(import).onSuccess { path -> mainHandler.post {
                if (generation != sshImportGeneration.get() || !isAttachedToWindow || !identityEditorVisible) {
                    sshStore.deleteImportedKey(path)
                } else {
                    pendingSshKeyPath?.let(sshStore::deleteImportedKey)
                    pendingSshKeyPath = path
                    identityKeyPath = path
                    sshError = null
                    sshImporting = false
                }
            } }.onFailure { error -> mainHandler.post {
                if (generation == sshImportGeneration.get() && isAttachedToWindow && identityEditorVisible) {
                    sshError = error.message
                    sshImporting = false
                }
            } }
        }.start()
    }

    private fun importPastedSshKey() {
        val text = identityKeyText
        identityKeyText = ""
        pasteKeyVisible = false
        beginSshKeyImport { text.byteInputStream().use(sshStore::importPrivateKey) }
    }

    override fun onDetachedFromWindow() {
        sshImportGeneration.incrementAndGet()
        cleanupPendingSshKey()
        super.onDetachedFromWindow()
    }

    fun navigateBack(): Boolean {
        screen = when (screen) {
            SettingsScreen.Root -> return false
            else -> SettingsScreen.Root
        }
        return true
    }

    @Composable
    override fun Content() {
        OysterTheme { SettingsContent() }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun SettingsContent() {
        val title = when (screen) {
            SettingsScreen.Root -> stringResource(R.string.title_activity_termux_settings)
            SettingsScreen.Debugging -> stringResource(R.string.termux_debugging_preferences_title)
            SettingsScreen.TerminalIo -> stringResource(R.string.termux_terminal_io_preferences_title)
            SettingsScreen.TerminalView -> stringResource(R.string.termux_terminal_view_preferences_title)
            SettingsScreen.Ssh -> stringResource(R.string.oyster_ssh_profiles_title)
            SettingsScreen.Api -> stringResource(R.string.termux_api_preferences_title)
            SettingsScreen.Float -> stringResource(R.string.termux_float_preferences_title)
            SettingsScreen.Tasker -> stringResource(R.string.termux_tasker_preferences_title)
            SettingsScreen.Widget -> stringResource(R.string.termux_widget_preferences_title)
        }
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            topBar = {
                TopAppBar(
                    title = { Text(title) },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                    navigationIcon = {
                        IconButton(onClick = {
                            if (!navigateBack()) closeListener?.run()
                        }) {
                            Icon(
                                if (screen == SettingsScreen.Root) Icons.Filled.Close
                                else Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(
                                    if (screen == SettingsScreen.Root) R.string.action_close_session
                                    else R.string.action_back,
                                ),
                            )
                        }
                    },
                )
            },
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState()),
            ) {
                when (screen) {
                    SettingsScreen.Root -> RootSettings()
                    SettingsScreen.Debugging -> DebuggingSettings()
                    SettingsScreen.TerminalIo -> TerminalIoSettings()
                    SettingsScreen.TerminalView -> TerminalViewSettings()
                    SettingsScreen.Ssh -> SshSettings()
                    SettingsScreen.Api -> PluginSettings(LogTarget.Api)
                    SettingsScreen.Float -> PluginSettings(LogTarget.Float)
                    SettingsScreen.Tasker -> PluginSettings(LogTarget.Tasker)
                    SettingsScreen.Widget -> PluginSettings(LogTarget.Widget)
                }
            }
        }
        logTarget?.let { LogLevelDialog(it) }
        when {
            sshDeleteConfirmationVisible -> SshDeleteConfirmationDialog()
            identityDeleteConfirmationVisible -> IdentityDeleteConfirmationDialog()
            identityEditorVisible -> IdentityEditorDialog()
            sshEditorVisible -> SshEditorDialog()
        }
    }

    @Composable
    private fun RootSettings() {
        OysterSettings()
        if (apiPreferences != null) SettingsRow(
            stringResource(R.string.termux_api_preferences_title),
            stringResource(R.string.termux_api_preferences_summary),
            navigates = true,
        ) { screen = SettingsScreen.Api }
        if (floatPreferences != null) SettingsRow(
            stringResource(R.string.termux_float_preferences_title),
            stringResource(R.string.termux_float_preferences_summary),
            navigates = true,
        ) { screen = SettingsScreen.Float }
        if (taskerPreferences != null) SettingsRow(
            stringResource(R.string.termux_tasker_preferences_title),
            stringResource(R.string.termux_tasker_preferences_summary),
            navigates = true,
        ) { screen = SettingsScreen.Tasker }
        if (widgetPreferences != null) SettingsRow(
            stringResource(R.string.termux_widget_preferences_title),
            stringResource(R.string.termux_widget_preferences_summary),
            navigates = true,
        ) { screen = SettingsScreen.Widget }
        HorizontalDivider()
        SettingsRow(stringResource(R.string.about_preference_title)) { aboutListener?.run() }
        SettingsRow(stringResource(R.string.donate_preference_title)) { donateListener?.run() }
    }

    @Composable
    private fun OysterSettings() {
        SettingsRow(
            stringResource(R.string.termux_debugging_preferences_title),
            stringResource(R.string.termux_debugging_preferences_summary),
            navigates = true,
        ) { screen = SettingsScreen.Debugging }
        SettingsRow(
            stringResource(R.string.termux_terminal_io_preferences_title),
            stringResource(R.string.termux_terminal_io_preferences_summary),
            navigates = true,
        ) { screen = SettingsScreen.TerminalIo }
        SettingsRow(
            stringResource(R.string.termux_terminal_view_preferences_title),
            stringResource(R.string.termux_terminal_view_preferences_summary),
            navigates = true,
        ) { screen = SettingsScreen.TerminalView }
        SettingsRow(
            stringResource(R.string.oyster_ssh_profiles_title),
            stringResource(R.string.oyster_ssh_profiles_summary),
            navigates = true,
        ) { screen = SettingsScreen.Ssh }
    }

    @Composable
    private fun DebuggingSettings() {
        Category(stringResource(R.string.termux_logging_header))
        val levels = Logger.getLogLevelsArray()
        val labels = Logger.getLogLevelLabelsArray(context, levels, true)
        val selected = levels.indexOfFirst { it.toString() == logLevel.toString() }.coerceAtLeast(0)
        SettingsRow(stringResource(R.string.termux_log_level_title), labels[selected].toString()) {
            logTarget = LogTarget.Oyster
        }
        SwitchSetting(
            stringResource(R.string.termux_terminal_view_key_logging_enabled_title),
            if (keyLogging) stringResource(R.string.termux_terminal_view_key_logging_enabled_on)
            else stringResource(R.string.termux_terminal_view_key_logging_enabled_off),
            keyLogging,
        ) {
            keyLogging = it
            preferences?.setTerminalViewKeyLoggingEnabled(it)
        }
        SwitchSetting(
            stringResource(R.string.termux_plugin_error_notifications_enabled_title),
            if (pluginErrors) stringResource(R.string.termux_plugin_error_notifications_enabled_on)
            else stringResource(R.string.termux_plugin_error_notifications_enabled_off),
            pluginErrors,
        ) {
            pluginErrors = it
            preferences?.setPluginErrorNotificationsEnabled(it)
        }
        SwitchSetting(
            stringResource(R.string.termux_crash_report_notifications_enabled_title),
            if (crashReports) stringResource(R.string.termux_crash_report_notifications_enabled_on)
            else stringResource(R.string.termux_crash_report_notifications_enabled_off),
            crashReports,
        ) {
            crashReports = it
            preferences?.setCrashReportNotificationsEnabled(it)
        }
    }

    @Composable
    private fun PluginSettings(target: LogTarget) {
        Category(stringResource(R.string.termux_logging_header))
        val level = pluginLogLevel(target)
        val levels = Logger.getLogLevelsArray()
        val labels = Logger.getLogLevelLabelsArray(context, levels, true)
        val selected = levels.indexOfFirst { it.toString().toInt() == level }.coerceAtLeast(0)
        SettingsRow(stringResource(R.string.termux_log_level_title), labels[selected].toString()) {
            logTarget = target
        }
        if (target == LogTarget.Float) SwitchSetting(
            stringResource(R.string.termux_terminal_view_key_logging_enabled_title),
            if (floatKeyLogging) stringResource(R.string.termux_terminal_view_key_logging_enabled_on)
            else stringResource(R.string.termux_terminal_view_key_logging_enabled_off),
            floatKeyLogging,
        ) {
            floatKeyLogging = it
            floatPreferences?.setTerminalViewKeyLoggingEnabled(it, true)
        }
    }

    @Composable
    private fun TerminalIoSettings() {
        Category(stringResource(R.string.termux_keyboard_header))
        SwitchSetting(
            stringResource(R.string.termux_soft_keyboard_enabled_title),
            if (softKeyboard) stringResource(R.string.termux_soft_keyboard_enabled_on)
            else stringResource(R.string.termux_soft_keyboard_enabled_off),
            softKeyboard,
        ) {
            softKeyboard = it
            preferences?.setSoftKeyboardEnabled(it)
        }
        SwitchSetting(
            stringResource(R.string.termux_soft_keyboard_enabled_only_if_no_hardware_title),
            if (softKeyboardWithoutHardware) stringResource(R.string.termux_soft_keyboard_enabled_only_if_no_hardware_on)
            else stringResource(R.string.termux_soft_keyboard_enabled_only_if_no_hardware_off),
            softKeyboardWithoutHardware,
        ) {
            softKeyboardWithoutHardware = it
            preferences?.setSoftKeyboardEnabledOnlyIfNoHardware(it)
        }
        SwitchSetting(
            stringResource(R.string.oyster_extra_keys_title),
            stringResource(
                if (showExtraKeys) R.string.oyster_extra_keys_on else R.string.oyster_extra_keys_off,
            ),
            showExtraKeys,
        ) {
            showExtraKeys = it
            preferences?.setShowTerminalToolbar(it)
        }
    }

    @Composable
    private fun TerminalViewSettings() {
        Category(stringResource(R.string.termux_terminal_view_view_header))
        FontSizeSetting(fontSize) { increase ->
            preferences?.changeFontSize(increase)
            fontSize = preferences?.getFontSize() ?: fontSize
        }
        SwitchSetting(
            stringResource(R.string.oyster_keep_screen_on_title),
            stringResource(
                if (keepScreenOnSetting) R.string.oyster_keep_screen_on_on else R.string.oyster_keep_screen_on_off,
            ),
            keepScreenOnSetting,
        ) {
            keepScreenOnSetting = it
            preferences?.setKeepScreenOn(it)
        }
        SwitchSetting(
            stringResource(R.string.oyster_pinch_zoom_title),
            stringResource(R.string.oyster_pinch_zoom_summary),
            pinchToZoom,
        ) {
            pinchToZoom = it
            preferences?.setPinchToZoomEnabled(it)
        }
        SwitchSetting(
            stringResource(R.string.oyster_swipe_sessions_title),
            stringResource(R.string.oyster_swipe_sessions_summary),
            swipeSessions,
        ) {
            swipeSessions = it
            preferences?.setSwipeToSwitchSessionEnabled(it)
        }
        SwitchSetting(
            stringResource(R.string.termux_terminal_view_terminal_margin_adjustment_title),
            if (terminalMargins) stringResource(R.string.termux_terminal_view_terminal_margin_adjustment_on)
            else stringResource(R.string.termux_terminal_view_terminal_margin_adjustment_off),
            terminalMargins,
        ) {
            terminalMargins = it
            preferences?.setTerminalMarginAdjustment(it)
        }
    }

    @Composable
    private fun SshSettings() {
        Category(stringResource(R.string.oyster_ssh_identities))
        sshIdentities.forEach { identity ->
            SshItem(
                title = identity.displayName,
                summary = "${identity.user} • " + stringResource(authLabel(identity.authType)),
                icon = authIcon(identity.authType),
            ) { openIdentityEditor(identity) }
        }
        SettingsRow(stringResource(R.string.oyster_add_ssh_identity)) { openIdentityEditor(null) }

        Category(stringResource(R.string.oyster_ssh_servers))
        sshProfiles.forEach { profile ->
            val identity = profile.identityId?.let(sshStore::getIdentity)
            SshItem(
                profile.displayName,
                "${identity?.displayName ?: stringResource(R.string.oyster_ssh_missing_identity)} • ${profile.host}:${profile.port}",
                identity?.let { authIcon(it.authType) } ?: Icons.Filled.Cloud,
            ) {
                openSshEditor(profile)
            }
        }
        if (sshIdentities.isNotEmpty()) {
            SettingsRow(stringResource(R.string.oyster_add_ssh_profile)) { openSshEditor(null) }
        } else {
            Text(
                stringResource(R.string.oyster_ssh_add_identity_first),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    private fun openSshEditor(profile: SshProfile?) {
        sshImportGeneration.incrementAndGet()
        cleanupPendingSshKey()
        editingSsh = profile
        sshName = profile?.name.orEmpty()
        sshHost = profile?.host.orEmpty()
        sshPort = (profile?.port ?: 22).toString()
        sshIdentityId = profile?.identityId ?: sshIdentities.firstOrNull()?.id
        sshError = null
        sshDeleteConfirmationVisible = false
        sshEditorVisible = true
    }

    private fun openIdentityEditor(identity: SshProfileStore.SshIdentity?) {
        sshImportGeneration.incrementAndGet()
        cleanupPendingSshKey()
        editingIdentity = identity
        identityName = identity?.name.orEmpty()
        identityUser = identity?.user.orEmpty()
        identityAuthType = identity?.authType ?: SshProfileStore.AUTH_PRIVATE_KEY
        identityKeyPath = identity?.keyPath
        identityKeyText = ""
        pasteKeyVisible = false
        sshError = null
        removeCommittedIdentityKeyOnSave = false
        identityDeleteConfirmationVisible = false
        identityEditorVisible = true
    }

    private fun cleanupPendingSshKey() {
        pendingSshKeyPath?.let(sshStore::deleteImportedKey)
        pendingSshKeyPath = null
        sshImporting = false
    }

    private fun dismissSshEditor() {
        sshEditorVisible = false
    }

    private fun dismissIdentityEditor() {
        sshImportGeneration.incrementAndGet()
        cleanupPendingSshKey()
        removeCommittedIdentityKeyOnSave = false
        identityKeyText = ""
        pasteKeyVisible = false
        identityEditorVisible = false
    }

    private fun removeIdentityKey() {
        sshImportGeneration.incrementAndGet()
        cleanupPendingSshKey()
        identityKeyPath = null
        removeCommittedIdentityKeyOnSave = editingIdentity?.keyPath != null
        sshError = null
    }

    private fun selectIdentityAuthType(authType: String) {
        identityAuthType = authType
        if (authType == SshProfileStore.AUTH_PRIVATE_KEY) return
        identityKeyText = ""
        pasteKeyVisible = false
        pendingSshKeyPath?.let(sshStore::deleteImportedKey)
        pendingSshKeyPath = null
    }

    private fun deleteSshProfile() {
        val profile = editingSsh ?: return
        runCatching {
            sshStore.deleteProfile(profile.id!!)
        }.onSuccess {
            sshProfiles = sshStore.listProfiles()
            sshDeleteConfirmationVisible = false
            sshEditorVisible = false
        }.onFailure {
            sshDeleteConfirmationVisible = false
            sshError = it.message
        }
    }

    private fun deleteIdentity() {
        val identity = editingIdentity ?: return
        sshImportGeneration.incrementAndGet()
        cleanupPendingSshKey()
        runCatching { sshStore.deleteIdentity(identity.id!!) }.onSuccess {
            sshIdentities = sshStore.listIdentities()
            identityDeleteConfirmationVisible = false
            identityEditorVisible = false
        }.onFailure {
            identityDeleteConfirmationVisible = false
            sshError = it.message
        }
    }

    @Composable
    private fun SshEditorDialog() {
        AlertDialog(
            onDismissRequest = ::dismissSshEditor,
            title = { Text(stringResource(R.string.oyster_ssh_profile)) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    val fieldModifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    val fieldShape = RoundedCornerShape(12.dp)
                    OutlinedTextField(sshName, { sshName = it }, modifier = fieldModifier, shape = fieldShape,
                        singleLine = true, label = { Text(stringResource(R.string.oyster_ssh_name)) })
                    OutlinedTextField(sshHost, { sshHost = it }, modifier = fieldModifier, shape = fieldShape,
                        singleLine = true, label = { Text(stringResource(R.string.oyster_ssh_host)) })
                    val tailscale = sshIdentityId?.let(sshStore::getIdentity)?.authType ==
                        SshProfileStore.AUTH_TAILSCALE
                    OutlinedTextField(sshPort, { sshPort = it.filter(Char::isDigit) }, modifier = fieldModifier,
                        enabled = !tailscale, shape = fieldShape, singleLine = true,
                        label = { Text(stringResource(R.string.oyster_ssh_port)) })
                    Text(
                        stringResource(R.string.oyster_ssh_identity),
                        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    sshIdentities.forEach { identity ->
                        val selected = sshIdentityId == identity.id
                        Surface(
                            onClick = {
                                sshIdentityId = identity.id
                                if (identity.authType == SshProfileStore.AUTH_TAILSCALE) sshPort = "22"
                            },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) MaterialTheme.colorScheme.secondaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(
                                if (selected) 2.dp else 1.dp,
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant,
                            ),
                        ) {
                            ListItem(
                                headlineContent = { Text(identity.displayName) },
                                supportingContent = {
                                    Text("${identity.user} • " + stringResource(authLabel(identity.authType)))
                                },
                                leadingContent = { RadioButton(selected = selected, onClick = null) },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            )
                        }
                    }
                    sshError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(enabled = !sshImporting, onClick = {
                    runCatching {
                        val port = sshPort.toIntOrNull()
                            ?: throw IllegalArgumentException(context.getString(R.string.oyster_ssh_invalid_port))
                        val identityId = sshIdentityId
                            ?: throw IllegalArgumentException(context.getString(R.string.oyster_ssh_select_identity))
                        sshStore.saveProfile(SshProfile(editingSsh?.id, sshName, sshHost, port, identityId))
                    }.onSuccess {
                        sshProfiles = sshStore.listProfiles()
                        sshEditorVisible = false
                    }.onFailure { sshError = it.message }
                }) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = {
                if (editingSsh != null) TextButton(onClick = { sshDeleteConfirmationVisible = true }) {
                    Text(stringResource(R.string.action_delete))
                }
                else TextButton(onClick = ::dismissSshEditor) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    @Composable
    private fun IdentityEditorDialog() {
        AlertDialog(
            onDismissRequest = ::dismissIdentityEditor,
            title = { Text(stringResource(R.string.oyster_ssh_identity)) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    val fieldModifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    val fieldShape = RoundedCornerShape(12.dp)
                    OutlinedTextField(identityName, { identityName = it }, modifier = fieldModifier, shape = fieldShape,
                        singleLine = true, label = { Text(stringResource(R.string.oyster_ssh_identity_name)) })
                    OutlinedTextField(identityUser, { identityUser = it }, modifier = fieldModifier, shape = fieldShape,
                        singleLine = true, label = { Text(stringResource(R.string.oyster_ssh_user)) })
                    Text(
                        stringResource(R.string.oyster_ssh_authentication),
                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AuthMethodChip(
                            title = stringResource(R.string.oyster_ssh_tailscale),
                            selected = identityAuthType == SshProfileStore.AUTH_TAILSCALE,
                            icon = Icons.Filled.VpnKey,
                            modifier = Modifier.weight(1f),
                        ) { selectIdentityAuthType(SshProfileStore.AUTH_TAILSCALE) }
                        AuthMethodChip(
                            title = stringResource(R.string.oyster_ssh_private_key),
                            selected = identityAuthType == SshProfileStore.AUTH_PRIVATE_KEY,
                            icon = Icons.Filled.Key,
                            modifier = Modifier.weight(1f),
                        ) { selectIdentityAuthType(SshProfileStore.AUTH_PRIVATE_KEY) }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AuthMethodChip(
                            title = stringResource(R.string.oyster_ssh_password),
                            selected = identityAuthType == SshProfileStore.AUTH_PASSWORD,
                            icon = Icons.Filled.Password,
                            modifier = Modifier.weight(1f),
                        ) { selectIdentityAuthType(SshProfileStore.AUTH_PASSWORD) }
                        AuthMethodChip(
                            title = stringResource(R.string.oyster_ssh_openssh),
                            selected = identityAuthType == SshProfileStore.AUTH_OPENSSH,
                            icon = Icons.Filled.Terminal,
                            modifier = Modifier.weight(1f),
                        ) { selectIdentityAuthType(SshProfileStore.AUTH_OPENSSH) }
                    }
                    Text(
                        stringResource(authSummary(identityAuthType)),
                        modifier = Modifier.padding(top = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (identityAuthType == SshProfileStore.AUTH_PRIVATE_KEY) {
                        Row {
                            TextButton(onClick = { importSshKeyListener?.run() }, enabled = !sshImporting) {
                                Text(when {
                                    sshImporting -> stringResource(R.string.oyster_importing_ssh_key)
                                    identityKeyPath == null -> stringResource(R.string.oyster_import_ssh_key)
                                    else -> stringResource(R.string.oyster_replace_ssh_key)
                                })
                            }
                            TextButton(onClick = {
                                if (pasteKeyVisible) identityKeyText = ""
                                pasteKeyVisible = !pasteKeyVisible
                            }, enabled = !sshImporting) {
                                Text(stringResource(R.string.oyster_paste_ssh_key))
                            }
                        }
                        if (pasteKeyVisible) {
                            OutlinedTextField(
                                value = identityKeyText,
                                onValueChange = { identityKeyText = it },
                                modifier = Modifier.fillMaxWidth(),
                                shape = fieldShape,
                                minLines = 4,
                                maxLines = 8,
                                label = { Text(stringResource(R.string.oyster_ssh_key_text)) },
                            )
                            Row(modifier = Modifier.align(Alignment.End)) {
                                TextButton(
                                    enabled = identityKeyText.isNotBlank(),
                                    onClick = ::importPastedSshKey,
                                ) { Text(stringResource(R.string.oyster_use_ssh_key)) }
                            }
                        }
                        if (identityKeyPath != null) TextButton(onClick = ::removeIdentityKey) {
                            Text(stringResource(R.string.oyster_remove_ssh_key))
                        }
                    }
                    sshError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(enabled = !sshImporting, onClick = {
                    runCatching {
                        sshStore.saveIdentity(SshProfileStore.SshIdentity(
                            editingIdentity?.id, identityName, identityUser, identityAuthType, identityKeyPath,
                        ))
                    }.onSuccess {
                        val oldKeyPath = editingIdentity?.keyPath
                        val committedKeyPath = pendingSshKeyPath
                        pendingSshKeyPath = null
                        if ((committedKeyPath != null || removeCommittedIdentityKeyOnSave ||
                                identityAuthType != SshProfileStore.AUTH_PRIVATE_KEY) &&
                            oldKeyPath != null && oldKeyPath != committedKeyPath &&
                            !sshStore.deleteImportedKey(oldKeyPath)) {
                            removeCommittedIdentityKeyOnSave = true
                            sshError = context.getString(R.string.oyster_delete_ssh_key_failed)
                            return@onSuccess
                        }
                        removeCommittedIdentityKeyOnSave = false
                        sshIdentities = sshStore.listIdentities()
                        sshProfiles = sshStore.listProfiles()
                        identityEditorVisible = false
                    }.onFailure { sshError = it.message }
                }) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = {
                if (editingIdentity != null) TextButton(onClick = { identityDeleteConfirmationVisible = true }) {
                    Text(stringResource(R.string.action_delete))
                } else TextButton(onClick = ::dismissIdentityEditor) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    @Composable
    private fun SshDeleteConfirmationDialog() {
        val profile = editingSsh ?: return
        AlertDialog(
            onDismissRequest = { sshDeleteConfirmationVisible = false },
            title = { Text(stringResource(R.string.oyster_delete_ssh_profile_title)) },
            text = { Text(stringResource(R.string.oyster_delete_ssh_profile_message, profile.displayName)) },
            confirmButton = {
                TextButton(onClick = ::deleteSshProfile) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { sshDeleteConfirmationVisible = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    @Composable
    private fun IdentityDeleteConfirmationDialog() {
        val identity = editingIdentity ?: return
        AlertDialog(
            onDismissRequest = { identityDeleteConfirmationVisible = false },
            title = { Text(stringResource(R.string.oyster_delete_ssh_identity_title)) },
            text = { Text(stringResource(R.string.oyster_delete_ssh_identity_message, identity.displayName)) },
            confirmButton = { TextButton(onClick = ::deleteIdentity) { Text(stringResource(R.string.action_delete)) } },
            dismissButton = {
                TextButton(onClick = { identityDeleteConfirmationVisible = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    @Composable
    private fun LogLevelDialog(target: LogTarget) {
        val levels = Logger.getLogLevelsArray()
        val labels = Logger.getLogLevelLabelsArray(context, levels, true)
        val selectedLevel = if (target == LogTarget.Oyster) logLevel else pluginLogLevel(target)
        AlertDialog(
            onDismissRequest = { logTarget = null },
            title = { Text(stringResource(R.string.termux_log_level_title)) },
            text = {
                Column {
                    levels.forEachIndexed { index, level ->
                        ListItem(
                            headlineContent = { Text(labels[index].toString()) },
                            leadingContent = {
                                RadioButton(
                                    selected = level.toString().toInt() == selectedLevel,
                                    onClick = null,
                                )
                            },
                            modifier = Modifier.clickable {
                                setLogLevel(target, level.toString().toInt())
                                logTarget = null
                            },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { logTarget = null }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    private fun pluginLogLevel(target: LogTarget) = when (target) {
        LogTarget.Oyster -> logLevel
        LogTarget.Api -> apiPreferences?.getLogLevel(true)
        LogTarget.Float -> floatPreferences?.getLogLevel(true)
        LogTarget.Tasker -> taskerPreferences?.getLogLevel(true)
        LogTarget.Widget -> widgetPreferences?.getLogLevel(true)
    } ?: Logger.DEFAULT_LOG_LEVEL

    private fun setLogLevel(target: LogTarget, value: Int) {
        when (target) {
            LogTarget.Oyster -> {
                logLevel = value
                preferences?.setLogLevel(context, value)
            }
            LogTarget.Api -> apiPreferences?.setLogLevel(context, value, true)
            LogTarget.Float -> floatPreferences?.setLogLevel(context, value, true)
            LogTarget.Tasker -> taskerPreferences?.setLogLevel(context, value, true)
            LogTarget.Widget -> widgetPreferences?.setLogLevel(context, value, true)
        }
    }
}

@Composable
private fun SshItem(title: String, summary: String, icon: ImageVector, onClick: () -> Unit) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        onClick = onClick,
    ) {
        ListItem(
            headlineContent = { Text(title) },
            supportingContent = { Text(summary) },
            leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        )
    }
}

@Composable
private fun AuthMethodChip(
    title: String,
    selected: Boolean,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.padding(1.dp)) },
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
    )
}

private fun authSummary(authType: String) = when (authType) {
    SshProfileStore.AUTH_PRIVATE_KEY -> R.string.oyster_ssh_private_key_summary
    SshProfileStore.AUTH_PASSWORD -> R.string.oyster_ssh_password_summary
    SshProfileStore.AUTH_TAILSCALE -> R.string.oyster_ssh_tailscale_summary
    else -> R.string.oyster_ssh_openssh_summary
}

private fun authLabel(authType: String) = when (authType) {
    SshProfileStore.AUTH_PRIVATE_KEY -> R.string.oyster_ssh_private_key
    SshProfileStore.AUTH_PASSWORD -> R.string.oyster_ssh_password_each_time
    SshProfileStore.AUTH_TAILSCALE -> R.string.oyster_ssh_tailscale
    else -> R.string.oyster_ssh_openssh
}

private fun authIcon(authType: String) = when (authType) {
    SshProfileStore.AUTH_PRIVATE_KEY -> Icons.Filled.Key
    SshProfileStore.AUTH_PASSWORD -> Icons.Filled.Password
    SshProfileStore.AUTH_TAILSCALE -> Icons.Filled.VpnKey
    else -> Icons.Filled.Terminal
}

@Composable
private fun Category(title: String) {
    Text(
        text = title,
        modifier = Modifier.padding(start = 16.dp, top = 20.dp, end = 16.dp, bottom = 8.dp),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun SettingsRow(
    title: String,
    summary: String? = null,
    navigates: Boolean = false,
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = summary?.let { text -> { Text(text) } },
        trailingContent = if (navigates) {
            {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                )
            }
        } else null,
        modifier = Modifier.clickable(onClick = onClick),
        colors = ListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    )
}

@Composable
private fun SwitchSetting(
    title: String,
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(summary) },
        trailingContent = { Switch(checked = checked, onCheckedChange = onCheckedChange) },
        modifier = Modifier.clickable { onCheckedChange(!checked) },
        colors = ListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    )
}

@Composable
private fun FontSizeSetting(fontSize: Int, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(stringResource(R.string.oyster_font_size_title)) },
        supportingContent = { Text(stringResource(R.string.oyster_font_size_summary, fontSize)) },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onChange(false) }) {
                    Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.oyster_font_size_decrease))
                }
                IconButton(onClick = { onChange(true) }) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.oyster_font_size_increase))
                }
            }
        },
        colors = ListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    )
}
