package com.example.ui.components

import android.content.ClipboardManager
import android.content.Context
import android.view.KeyEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.HighCardSurface
import com.example.ui.theme.MutedText
import com.example.ui.theme.NetflixCrimson
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverText
import com.example.ui.theme.SubtleBorder
import kotlinx.coroutines.delay

/**
 * Payload describing a field currently being edited inside [TvTextInputModalDialog].
 */
data class TvInputFieldModalRequest(
    val label: String,
    val placeholder: String,
    val initialValue: String,
    val singleLine: Boolean = true,
    val uppercase: Boolean = false,
    val helperText: String = "",
    val onConfirm: (String) -> Unit
)

/**
 * TV-remote-friendly selectable input box.
 *
 * Moving D-pad focus onto this field ONLY highlights it (never auto-opens the keyboard or traps
 * D-pad Up/Down/Left/Right navigation). Pressing OK / Center / Enter on the TV remote (or tapping
 * on phone/tablet) opens [TvTextInputModalDialog] to enter or paste text cleanly.
 */
@Composable
fun TvSelectableInputField(
    label: String,
    value: String,
    placeholder: String,
    onOpenModal: () -> Unit,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    testTagName: String = ""
) {
    var focused by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (focused) HighCardSurface else ObsidianBlack,
        border = BorderStroke(
            width = if (focused) 2.5.dp else 1.dp,
            color = if (focused) PureWhite else SubtleBorder
        ),
        modifier = modifier
            .defaultMinSize(minHeight = if (singleLine) 60.dp else 88.dp)
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.nativeKeyEvent.isConfirmKey()) {
                    when (keyEvent.nativeKeyEvent.action) {
                        KeyEvent.ACTION_DOWN -> true
                        KeyEvent.ACTION_UP -> {
                            onOpenModal()
                            true
                        }
                        else -> false
                    }
                } else {
                    false
                }
            }
            .clickable(onClick = onOpenModal)
            .focusable()
            .then(if (testTagName.isNotBlank()) Modifier.testTag(testTagName) else Modifier)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (focused) PureWhite else SilverText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(8.dp))

                if (focused) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = NetflixCrimson
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = null,
                                tint = PureWhite,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "Press OK to edit",
                                style = MaterialTheme.typography.labelSmall,
                                color = PureWhite
                            )
                        }
                    }
                } else {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Edit $label",
                        tint = MutedText,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Text(
                text = value.ifBlank { placeholder },
                style = MaterialTheme.typography.bodyMedium,
                color = if (value.isNotBlank()) PureWhite else MutedText,
                maxLines = if (singleLine) 1 else 4,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Dedicated modal dialog that opens ONLY after the user presses OK (or taps) on a
 * [TvSelectableInputField]. Includes one-click Paste, Clear, Cancel, and Save controls so
 * entering URLs, MAC addresses, or credentials is effortless on Android TV, Fire TV, and phones.
 */
@Composable
fun TvTextInputModalDialog(
    request: TvInputFieldModalRequest,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val inputFocusRequester = remember { FocusRequester() }

    var draft by remember(request) { mutableStateOf(request.initialValue) }

    val commitAndClose: () -> Unit = {
        val finalValue = if (request.uppercase) draft.uppercase() else draft
        keyboardController?.hide()
        request.onConfirm(finalValue)
        onDismiss()
    }

    val cancelAndClose: () -> Unit = {
        keyboardController?.hide()
        onDismiss()
    }

    LaunchedEffect(request) {
        delay(120L)
        runCatching {
            inputFocusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    Dialog(
        onDismissRequest = cancelAndClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = CharcoalSurface,
            border = BorderStroke(1.5.dp, SubtleBorder),
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 560.dp)
                .testTag("tv_text_input_modal")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = NetflixCrimson.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, NetflixCrimson.copy(alpha = 0.6f))
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = null,
                            tint = NetflixCrimson,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = request.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = PureWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = request.helperText.ifBlank {
                                "Type or paste content below, then select Save."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Quick clipboard & clear row (reachable via D-pad Up from text input)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    var pasteFocused by remember { mutableStateOf(false) }
                    OutlinedButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            val clipText = clipboard?.primaryClip?.getItemAt(0)
                                ?.coerceToText(context)?.toString().orEmpty()
                            if (clipText.isNotBlank()) {
                                draft = if (request.uppercase) clipText.uppercase() else clipText
                            }
                        },
                        border = BorderStroke(
                            width = if (pasteFocused) 2.dp else 1.dp,
                            color = if (pasteFocused) PureWhite else SubtleBorder
                        ),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (pasteFocused) HighCardSurface else ElevatedCardSurface,
                            contentColor = PureWhite
                        ),
                        modifier = Modifier
                            .height(44.dp)
                            .onFocusChanged { pasteFocused = it.isFocused }
                            .testTag("tv_text_input_modal_paste")
                    ) {
                        Icon(
                            imageVector = StreamFlixIcons.ContentPaste,
                            contentDescription = "Paste from clipboard",
                            tint = NetflixCrimson,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Paste Clipboard", style = MaterialTheme.typography.labelMedium)
                    }

                    if (draft.isNotEmpty()) {
                        var clearFocused by remember { mutableStateOf(false) }
                        OutlinedButton(
                            onClick = { draft = "" },
                            border = BorderStroke(
                                width = if (clearFocused) 2.dp else 1.dp,
                                color = if (clearFocused) PureWhite else SubtleBorder
                            ),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (clearFocused) HighCardSurface else ElevatedCardSurface,
                                contentColor = SilverText
                            ),
                            modifier = Modifier
                                .height(44.dp)
                                .onFocusChanged { clearFocused = it.isFocused }
                                .testTag("tv_text_input_modal_clear")
                        ) {
                            Text("Clear", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                OutlinedTextField(
                    value = draft,
                    onValueChange = { next ->
                        draft = if (request.uppercase) next.uppercase() else next
                    },
                    placeholder = { Text(request.placeholder, color = MutedText) },
                    singleLine = request.singleLine,
                    minLines = if (request.singleLine) 1 else 4,
                    maxLines = if (request.singleLine) 1 else 7,
                    keyboardOptions = KeyboardOptions(
                        imeAction = if (request.singleLine) ImeAction.Done else ImeAction.Default
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { commitAndClose() }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ObsidianBlack,
                        unfocusedContainerColor = ObsidianBlack,
                        focusedBorderColor = PureWhite,
                        unfocusedBorderColor = SubtleBorder,
                        focusedTextColor = PureWhite,
                        unfocusedTextColor = PureWhite,
                        focusedLabelColor = SilverText,
                        unfocusedLabelColor = MutedText,
                        cursorColor = NetflixCrimson
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(inputFocusRequester)
                        .onPreviewKeyEvent { keyEvent ->
                            if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                                when (keyEvent.nativeKeyEvent.keyCode) {
                                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                                        focusManager.moveFocus(FocusDirection.Down)
                                        true
                                    }

                                    KeyEvent.KEYCODE_DPAD_UP -> {
                                        focusManager.moveFocus(FocusDirection.Up)
                                        true
                                    }

                                    else -> false
                                }
                            } else {
                                false
                            }
                        }
                        .testTag("tv_text_input_modal_field")
                )

                // Bottom Save / Cancel actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    var cancelFocused by remember { mutableStateOf(false) }
                    OutlinedButton(
                        onClick = cancelAndClose,
                        border = BorderStroke(
                            width = if (cancelFocused) 2.5.dp else 1.dp,
                            color = if (cancelFocused) PureWhite else SubtleBorder
                        ),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (cancelFocused) HighCardSurface else ObsidianBlack,
                            contentColor = PureWhite
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .onFocusChanged { cancelFocused = it.isFocused }
                            .testTag("tv_text_input_modal_cancel")
                    ) {
                        Text("Cancel", style = MaterialTheme.typography.labelLarge)
                    }

                    var saveFocused by remember { mutableStateOf(false) }
                    Button(
                        onClick = commitAndClose,
                        border = if (saveFocused) BorderStroke(2.5.dp, PureWhite) else null,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NetflixCrimson,
                            contentColor = PureWhite
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .onFocusChanged { saveFocused = it.isFocused }
                            .testTag("tv_text_input_modal_save")
                    ) {
                        Text("Save", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
