package com.termux.app.ui

import android.content.Context
import android.util.AttributeSet
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.termux.R
import com.termux.app.ui.theme.OysterTheme
import kotlinx.coroutines.delay

fun interface OnDialogTextSetListener {
    fun onTextSet(text: String)
}

fun interface OnHttpAuthSetListener {
    fun onSet(username: String, password: String)
}

private sealed interface DialogRequest

private data class TextInputDialogRequest(
    val titleText: Int,
    val initialText: String,
    val positiveButtonText: Int,
    val onPositive: OnDialogTextSetListener,
    val neutralButtonText: Int,
    val onNeutral: OnDialogTextSetListener?,
) : DialogRequest

private data class MessageDialogRequest(
    val titleText: Int,
    val messageText: Int,
    val positiveButtonText: Int,
    val onPositive: Runnable?,
    val negativeButtonText: Int,
    val onNegative: Runnable?,
    val warning: Boolean,
) : DialogRequest

private data class HttpAuthDialogRequest(
    val initialUsername: String,
    val onPositive: OnHttpAuthSetListener,
    val onCancel: Runnable,
) : DialogRequest

fun interface OnDialogItemListener {
    fun onItem(index: Int)
}

private data class ListDialogRequest(
    val titleText: Int,
    val items: Array<out CharSequence>,
    val onClick: OnDialogItemListener,
    val onLongClick: OnDialogItemListener?,
) : DialogRequest

private data class ProgressDialogRequest(val messageText: Int) : DialogRequest

private data object InlineProgressRequest : DialogRequest

/** Hosts Oyster dialogs so they use Compose Material 3 components end to end. */
class OysterDialogHostView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : AbstractComposeView(context, attrs, defStyleAttr) {

    private var request by mutableStateOf<DialogRequest?>(null)

    fun showTextInput(
        titleText: Int,
        initialText: String?,
        positiveButtonText: Int,
        onPositive: OnDialogTextSetListener,
        neutralButtonText: Int,
        onNeutral: OnDialogTextSetListener?,
    ) {
        request = TextInputDialogRequest(
            titleText = titleText,
            initialText = initialText.orEmpty(),
            positiveButtonText = positiveButtonText,
            onPositive = onPositive,
            neutralButtonText = neutralButtonText,
            onNeutral = onNeutral,
        )
    }

    fun showMessage(
        titleText: Int,
        messageText: Int,
        positiveButtonText: Int,
        onPositive: Runnable?,
        negativeButtonText: Int,
        onNegative: Runnable?,
        warning: Boolean,
    ) {
        request = MessageDialogRequest(
            titleText, messageText, positiveButtonText, onPositive,
            negativeButtonText, onNegative, warning,
        )
    }

    fun showHttpAuth(
        initialUsername: String,
        onPositive: OnHttpAuthSetListener,
        onCancel: Runnable,
    ) {
        request = HttpAuthDialogRequest(initialUsername, onPositive, onCancel)
    }

    fun showList(
        titleText: Int,
        items: Array<out CharSequence>,
        onClick: OnDialogItemListener,
        onLongClick: OnDialogItemListener?,
    ) {
        request = ListDialogRequest(titleText, items.copyOf(), onClick, onLongClick)
    }

    fun showProgress(messageText: Int) {
        request = ProgressDialogRequest(messageText)
    }

    fun dismissProgress() {
        if (request is ProgressDialogRequest) request = null
    }

    fun showInlineProgress() {
        request = InlineProgressRequest
    }

    @Composable
    override fun Content() {
        OysterTheme {
            when (val dialog = request) {
                is TextInputDialogRequest -> TextInputDialog(dialog)
                is MessageDialogRequest -> MessageDialog(dialog)
                is HttpAuthDialogRequest -> HttpAuthDialog(dialog)
                is ListDialogRequest -> ListDialog(dialog)
                is ProgressDialogRequest -> ProgressContent(dialog)
                InlineProgressRequest -> InlineProgressContent()
                null -> Unit
            }
        }
    }

    @Composable
    private fun InlineProgressContent() {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
    }

    @Composable
    private fun ProgressContent(dialog: ProgressDialogRequest) {
        AlertDialog(
            onDismissRequest = {},
            text = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(Modifier.size(40.dp))
                    Text(stringResource(dialog.messageText))
                }
            },
            confirmButton = {},
        )
    }

    @Composable
    private fun MessageDialog(dialog: MessageDialogRequest) {
        AlertDialog(
            onDismissRequest = { request = null },
            icon = if (dialog.warning) {
                {
                Icon(
                    Icons.Filled.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
                }
            } else null,
            title = if (dialog.titleText != -1) {
                { Text(stringResource(dialog.titleText)) }
            } else null,
            text = { Text(stringResource(dialog.messageText)) },
            confirmButton = {
                TextButton(onClick = {
                    request = null
                    dialog.onPositive?.run()
                }) {
                    Text(stringResource(dialog.positiveButtonText))
                }
            },
            dismissButton = if (dialog.negativeButtonText != -1) {
                {
                    TextButton(onClick = {
                        request = null
                        dialog.onNegative?.run()
                    }) {
                        Text(stringResource(dialog.negativeButtonText))
                    }
                }
            } else null,
        )
    }

    @Composable
    private fun HttpAuthDialog(dialog: HttpAuthDialogRequest) {
        var username by remember(dialog) { mutableStateOf(dialog.initialUsername) }
        var password by remember(dialog) { mutableStateOf("") }
        val focusRequester = remember(dialog) { FocusRequester() }
        val keyboardController = LocalSoftwareKeyboardController.current
        val cancel = {
            request = null
            dialog.onCancel.run()
        }
        val confirm = {
            if (username.isNotBlank()) {
                request = null
                dialog.onPositive.onSet(username.trim(), password)
            }
        }

        LaunchedEffect(dialog) {
            delay(150)
            focusRequester.requestFocus()
            keyboardController?.show()
        }

        AlertDialog(
            onDismissRequest = cancel,
            title = { Text(stringResource(R.string.oyster_opencode_sign_in)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.oyster_username)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                        label = { Text(stringResource(R.string.oyster_password)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { confirm() }),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = confirm, enabled = username.isNotBlank()) {
                    Text(stringResource(android.R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = cancel) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    private fun ListDialog(dialog: ListDialogRequest) {
        AlertDialog(
            onDismissRequest = { request = null },
            title = { Text(stringResource(dialog.titleText)) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    dialog.items.forEachIndexed { index, item ->
                        Text(
                            text = item.toString(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = {
                                        request = null
                                        dialog.onClick.onItem(index)
                                    },
                                    onLongClick = dialog.onLongClick?.let { listener ->
                                        {
                                            request = null
                                            listener.onItem(index)
                                        }
                                    },
                                )
                                .padding(vertical = 12.dp),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        if (index != dialog.items.lastIndex) HorizontalDivider()
                    }
                }
            },
            confirmButton = {},
        )
    }

    @Composable
    private fun TextInputDialog(dialog: TextInputDialogRequest) {
        var value by remember(dialog) {
            mutableStateOf(
                TextFieldValue(
                    text = dialog.initialText,
                    selection = TextRange(dialog.initialText.length),
                ),
            )
        }
        val focusRequester = remember(dialog) { FocusRequester() }
        val keyboardController = LocalSoftwareKeyboardController.current
        val confirm = {
            request = null
            dialog.onPositive.onTextSet(value.text)
        }

        LaunchedEffect(dialog) {
            delay(150)
            focusRequester.requestFocus()
            keyboardController?.show()
        }

        AlertDialog(
            onDismissRequest = { request = null },
            title = { Text(stringResource(dialog.titleText)) },
            text = {
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                    label = { Text(stringResource(R.string.label_session_name)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = androidx.compose.material3.MaterialTheme.colorScheme.outlineVariant,
                        focusedBorderColor = androidx.compose.material3.MaterialTheme.colorScheme.primary,
                        unfocusedContainerColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { confirm() }),
                )
            },
            confirmButton = {
                TextButton(onClick = confirm) {
                    Text(stringResource(dialog.positiveButtonText))
                }
            },
            dismissButton = {
                Row {
                    if (dialog.onNeutral != null) {
                        TextButton(onClick = {
                            request = null
                            dialog.onNeutral.onTextSet(value.text)
                        }) {
                            Text(stringResource(dialog.neutralButtonText))
                        }
                    }
                    TextButton(onClick = { request = null }) {
                        Text(stringResource(android.R.string.cancel))
                    }
                }
            },
        )
    }
}
