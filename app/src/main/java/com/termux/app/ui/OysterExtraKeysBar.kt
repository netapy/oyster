package com.termux.app.ui

import android.content.Context
import android.util.AttributeSet
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.termux.R
import com.termux.app.ui.theme.OysterTheme
import com.termux.shared.termux.extrakeys.ExtraKeyButton
import com.termux.shared.termux.extrakeys.ExtraKeysConstants
import com.termux.shared.termux.extrakeys.ExtraKeysInfo
import com.termux.shared.termux.extrakeys.ExtraKeysView
import com.termux.shared.termux.extrakeys.SpecialButton
import kotlinx.coroutines.delay
import org.json.JSONArray

fun interface OnExtraKeyClickListener {
    fun onExtraKey(button: ExtraKeyButton)
}

fun interface OnKeyboardToggleListener {
    fun onKeyboardToggle()
}

fun interface OnFilesClickListener {
    fun onFilesClick()
}

fun interface OnWebClickListener {
    fun onWebClick()
}

fun interface OnOpenWebListener {
    fun onOpenWeb(url: String?)
}

data class OysterWebOption(val title: String, val url: String)

/**
 * Minimalist single-row, scrollable Material 3 replacement for the stock
 * ExtraKeysView grid. All configured rows are flattened into one strip,
 * CTRL/ALT/SHIFT/FN latch locally exactly like the stock view, and a
 * keyboard toggle is pinned at the right edge.
 */
class OysterExtraKeysBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AbstractComposeView(context, attrs, defStyleAttr) {

    private val buttons = mutableStateListOf<ExtraKeyButton>()
    private val defaultButtons = mutableListOf<ExtraKeyButton>()
    private val activeToggles = mutableStateMapOf<String, Boolean>()
    private var menuIndex by mutableIntStateOf(-1)

    private var extraKeyListener: OnExtraKeyClickListener? = null
    private var filesClickListener: OnFilesClickListener? = null
    private var webClickListener: OnWebClickListener? = null
    private var openWebListener: OnOpenWebListener? = null
    private var keyboardToggleListener: OnKeyboardToggleListener? = null
    private var webAvailable by mutableStateOf(false)
    private var webSelected by mutableStateOf(false)
    private var webLabel by mutableStateOf<String?>(null)
    private val webOptions = mutableStateListOf<OysterWebOption>()
    private var webMenuExpanded by mutableStateOf(false)

    fun reloadButtons(info: ExtraKeysInfo?) {
        buttons.clear()
        defaultButtons.clear()
        activeToggles.clear()
        if (info != null) {
            for (row in info.matrix) defaultButtons.addAll(row)
            val saved = context.getSharedPreferences("oyster_ui", Context.MODE_PRIVATE)
                .getString("extra_keys_order", null)
            if (saved != null) {
                try {
                    val order = JSONArray(saved)
                    val remaining = defaultButtons.toMutableList()
                    repeat(order.length()) {
                        val savedButton = order.opt(it)
                        val button = if (savedButton is Number) {
                            defaultButtons.getOrNull(savedButton.toInt())?.takeIf(remaining::contains)
                        } else {
                            remaining.firstOrNull { candidate -> candidate.key == savedButton }
                        }
                        button?.let {
                            buttons.add(button)
                            remaining.remove(button)
                        }
                    }
                    buttons.addAll(remaining)
                } catch (_: Exception) {
                    buttons.addAll(defaultButtons)
                    context.getSharedPreferences("oyster_ui", Context.MODE_PRIVATE).edit()
                        .remove("extra_keys_order").apply()
                }
            } else {
                buttons.addAll(defaultButtons)
            }
        }
    }

    fun setOnExtraKeyListener(listener: OnExtraKeyClickListener) { extraKeyListener = listener }
    fun setOnFilesClickListener(listener: OnFilesClickListener) { filesClickListener = listener }
    fun setOnWebClickListener(listener: OnWebClickListener) { webClickListener = listener }
    fun setOnOpenWebListener(listener: OnOpenWebListener) { openWebListener = listener }
    fun setOnKeyboardToggleListener(listener: OnKeyboardToggleListener) { keyboardToggleListener = listener }
    fun setWebState(available: Boolean, selected: Boolean, label: String?, options: List<OysterWebOption>) {
        webAvailable = available
        webSelected = available && selected
        webLabel = label
        webOptions.clear()
        webOptions.addAll(options)
        if (webSelected) webMenuExpanded = false
    }

    /** Same contract as ExtraKeysView.readSpecialButton(), consumed by TermuxTerminalViewClient. */
    fun readSpecialButton(button: SpecialButton, autoDeactivate: Boolean): Boolean {
        val active = activeToggles[button.key] == true
        if (active && autoDeactivate) activeToggles[button.key] = false
        return active
    }

    private fun isToggle(button: ExtraKeyButton): Boolean =
        !button.isMacro && SpecialButton.valueOf(button.key) != null

    private fun onButtonClick(button: ExtraKeyButton) {
        if (isToggle(button)) {
            activeToggles[button.key] = !(activeToggles[button.key] == true)
            return
        }
        extraKeyListener?.onExtraKey(button)
    }

    private fun moveButton(from: Int, to: Int) {
        if (from !in buttons.indices || to !in buttons.indices) return
        buttons.add(to, buttons.removeAt(from))
        val order = JSONArray()
        buttons.forEach { order.put(it.key) }
        context.getSharedPreferences("oyster_ui", Context.MODE_PRIVATE).edit()
            .putString("extra_keys_order", order.toString()).apply()
        menuIndex = -1
    }

    private fun resetOrder() {
        buttons.clear()
        buttons.addAll(defaultButtons)
        context.getSharedPreferences("oyster_ui", Context.MODE_PRIVATE).edit()
            .remove("extra_keys_order").apply()
        menuIndex = -1
    }

    @Composable
    override fun Content() {
        OysterTheme {
            val listState = rememberLazyListState()
            val edgeColor = if (isSystemInDarkTheme()) MaterialTheme.colorScheme.surfaceContainerLowest
                else MaterialTheme.colorScheme.surfaceContainer
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = edgeColor,
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalIconButton(onClick = { filesClickListener?.onFilesClick() }) {
                        Icon(
                            Icons.Filled.FolderOpen,
                            contentDescription = stringResource(R.string.file_explorer_title),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Box {
                        FilledTonalIconButton(onClick = {
                            if (webSelected) webClickListener?.onWebClick()
                            else webMenuExpanded = true
                        }) {
                            Icon(
                                if (webSelected) Icons.Filled.Terminal else Icons.Filled.Language,
                                contentDescription = stringResource(
                                    if (webSelected) R.string.oyster_return_to_terminal else R.string.oyster_web,
                                ),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        DropdownMenu(
                            expanded = webMenuExpanded,
                            onDismissRequest = { webMenuExpanded = false },
                            offset = DpOffset(x = (-40).dp, y = 4.dp),
                            modifier = Modifier.widthIn(min = 220.dp, max = 300.dp),
                            shape = RoundedCornerShape(20.dp),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            tonalElevation = 2.dp,
                            shadowElevation = 4.dp,
                        ) {
                            if (webAvailable) {
                                DropdownMenuItem(
                                    text = { Text(webLabel ?: stringResource(R.string.oyster_web),
                                        maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    leadingIcon = { Icon(Icons.Filled.Language, contentDescription = null) },
                                    onClick = {
                                        webMenuExpanded = false
                                        webClickListener?.onWebClick()
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.oyster_open_url)) },
                                leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null) },
                                onClick = {
                                    webMenuExpanded = false
                                    openWebListener?.onOpenWeb(null)
                                },
                            )
                            webOptions.take(3).forEach { option ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(option.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(option.url, style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    },
                                    leadingIcon = { Icon(Icons.Filled.Language, contentDescription = null) },
                                    onClick = {
                                        webMenuExpanded = false
                                        openWebListener?.onOpenWeb(option.url)
                                    },
                                )
                            }
                        }
                    }
                    if (webSelected) {
                        Spacer(Modifier.weight(1f))
                    } else {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        ) {
                            LazyRow(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                items(buttons.size, key = { defaultButtons.indexOf(buttons[it]) }) { index ->
                                    val button = buttons[index]
                                    ExtraKeyChip(
                                        text = button.display,
                                        icon = directionIcon(button.key),
                                        iconRotation = directionRotation(button.key),
                                        active = isToggle(button) && activeToggles[button.key] == true,
                                        repetitive = ExtraKeysConstants.PRIMARY_REPETITIVE_KEYS.contains(button.key),
                                        onClick = { onButtonClick(button) },
                                        onSwipeUp = button.popup?.let { popup -> { onButtonClick(popup) } },
                                        onLongClick = { menuIndex = index },
                                        menuExpanded = menuIndex == index,
                                        canMoveLeft = index > 0,
                                        canMoveRight = index < buttons.lastIndex,
                                        onDismissMenu = { menuIndex = -1 },
                                        onMoveLeft = { moveButton(index, index - 1) },
                                        onMoveRight = { moveButton(index, index + 1) },
                                        onReset = ::resetOrder,
                                    )
                                }
                            }
                            ScrollEdgeFade(
                                start = true,
                                visible = listState.canScrollBackward,
                                color = edgeColor,
                                modifier = Modifier.align(Alignment.CenterStart),
                            )
                            ScrollEdgeFade(
                                start = false,
                                visible = listState.canScrollForward,
                                color = edgeColor,
                                modifier = Modifier.align(Alignment.CenterEnd),
                            )
                        }
                    }

                    if (!webSelected) {
                        IconButton(onClick = { keyboardToggleListener?.onKeyboardToggle() }) {
                            Icon(
                                Icons.Filled.Keyboard,
                                contentDescription = stringResource(R.string.action_toggle_soft_keyboard),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun ExtraKeyChip(
    text: String,
    icon: ImageVector?,
    iconRotation: Float,
    active: Boolean,
    repetitive: Boolean,
    onClick: () -> Unit,
    onSwipeUp: (() -> Unit)?,
    onLongClick: () -> Unit,
    menuExpanded: Boolean,
    canMoveLeft: Boolean,
    canMoveRight: Boolean,
    onDismissMenu: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onReset: () -> Unit,
) {
    var repeating by remember { mutableStateOf(false) }
    val repeatClick by rememberUpdatedState(onClick)
    val popupClick by rememberUpdatedState(onSwipeUp)
    val menuClick by rememberUpdatedState(onLongClick)
    val keyOptionsLabel = stringResource(R.string.oyster_key_options)
    LaunchedEffect(repeating) {
        if (repeating) {
            repeatClick()
            while (true) {
                delay(ExtraKeysView.DEFAULT_LONG_PRESS_REPEAT_DELAY.toLong())
                repeatClick()
            }
        }
    }

    val containerColor =
        if (active) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerHigh
    val contentColor =
        if (active) MaterialTheme.colorScheme.onPrimaryContainer
        else MaterialTheme.colorScheme.onSurface

    Surface(
        modifier = Modifier.height(36.dp)
            .pointerInput(repetitive) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        val vertical = down.position.y - change.position.y
                        val horizontal = kotlin.math.abs(down.position.x - change.position.x)
                        if (kotlin.math.abs(vertical) > viewConfiguration.touchSlop &&
                            kotlin.math.abs(vertical) > horizontal) {
                            repeating = false
                            if (vertical > 0 && popupClick != null) {
                                change.consume()
                                popupClick?.invoke()
                            } else if (vertical < 0) {
                                change.consume()
                                menuClick()
                            }
                            break
                        }
                        if (horizontal > viewConfiguration.touchSlop || !change.pressed) {
                            repeating = false
                            break
                        }
                    }
                }
            }
            .then(if (!repetitive) Modifier else Modifier.semantics {
                customActions = listOf(CustomAccessibilityAction(keyOptionsLabel) {
                    menuClick()
                    true
                })
            }),
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .combinedClickable(
                    onClick = onClick,
                    onLongClickLabel = if (repetitive) null else keyOptionsLabel,
                    onLongClick = { if (repetitive) repeating = true else onLongClick() },
                )
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (icon != null) Icon(
                icon,
                contentDescription = text,
                tint = contentColor,
                modifier = Modifier.size(24.dp).graphicsLayer(rotationZ = iconRotation),
            )
            else Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            DropdownMenu(expanded = menuExpanded, onDismissRequest = onDismissMenu) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.oyster_move_left)) },
                    enabled = canMoveLeft,
                    onClick = onMoveLeft,
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.oyster_move_right)) },
                    enabled = canMoveRight,
                    onClick = onMoveRight,
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.oyster_reset_key_order)) },
                    onClick = onReset,
                )
            }
        }
    }
}

@Composable
internal fun ScrollEdgeFade(start: Boolean, visible: Boolean, color: Color, modifier: Modifier = Modifier) {
    val alpha by androidx.compose.animation.core.animateFloatAsState(if (visible) 1f else 0f, label = "edge fade")
    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(20.dp)
            .graphicsLayer(alpha = alpha)
            .background(
                Brush.horizontalGradient(
                    if (start) listOf(color, Color.Transparent) else listOf(Color.Transparent, color),
                ),
            ),
    )
}

private fun directionIcon(key: String): ImageVector? = when (key) {
    "LEFT", "RIGHT", "UP", "DOWN" -> Icons.Filled.ArrowForward
    else -> null
}

private fun directionRotation(key: String): Float = when (key) {
    "LEFT" -> 180f
    "UP" -> 270f
    "DOWN" -> 90f
    else -> 0f
}
