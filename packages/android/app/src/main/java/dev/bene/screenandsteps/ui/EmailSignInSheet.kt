@file:OptIn(ExperimentalMaterial3Api::class)

package dev.bene.screenandsteps.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.bene.screenandsteps.core.ApiError
import dev.bene.screenandsteps.core.AuthResponse
import dev.bene.screenandsteps.ui.theme.AppColors
import dev.bene.screenandsteps.ui.theme.AppTheme
import dev.bene.screenandsteps.ui.theme.PlateButton
import dev.bene.screenandsteps.ui.theme.QuietButton
import dev.bene.screenandsteps.ui.theme.Type
import dev.bene.screenandsteps.ui.theme.stamp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val CODE_LENGTH = 6

/** The server sends nothing new within 30 seconds of a code, so the button waits as long. */
private const val RESEND_DELAY_MS = 30_000L

/** Keeps the digits of a typed or pasted code, six at most. */
private object CodeDigits : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        val typed = asCharSequence().toString()
        val digits = typed.filter { it in '0'..'9' }.take(CODE_LENGTH)
        if (digits != typed) replace(0, length, digits)
    }
}

/** Enough to enable the button; the server checks properly. */
private fun looksLikeEmail(value: String): Boolean {
    val parts = value.trim().split("@")
    return parts.size == 2 && parts[0].isNotEmpty() && "." in parts[1] && !parts[1].endsWith(".")
}

/**
 * Sign in with a code sent by email: no password, and the same account on any phone.
 * [onSignedIn] gets the answer while the sheet slides away; [onDismiss] runs once it's gone.
 */
@Composable
fun EmailSignInSheet(model: AppModel, onSignedIn: (AuthResponse?) -> Unit, onDismiss: () -> Unit) {
    val c = AppTheme.colors
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val startOnCode = model.launch.sheet == "emailCode"
    val emailField = rememberTextFieldState(if (startOnCode) "robin@example.com" else "")
    val codeField = rememberTextFieldState()
    var sentTo by rememberSaveable { mutableStateOf(if (startOnCode) "robin@example.com" else "") }
    var onCode by rememberSaveable { mutableStateOf(startOnCode) }
    var error by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }
    var resendAt by rememberSaveable { mutableLongStateOf(System.currentTimeMillis() + RESEND_DELAY_MS) }
    val emailFocus = remember { FocusRequester() }
    val codeFocus = remember { FocusRequester() }

    AppSheet(onDismiss, action = "Cancel") { close ->
        fun send() {
            val email = emailField.text.toString()
            if (working || !looksLikeEmail(email)) return
            scope.launch {
                working = true
                error = null
                try {
                    sentTo = model.sendEmailCode(email)
                    resendAt = System.currentTimeMillis() + RESEND_DELAY_MS
                    codeField.clearText()
                    onCode = true
                } catch (e: ApiError) {
                    error = e.message
                } finally {
                    working = false
                }
            }
        }

        fun verify() {
            val code = codeField.text.toString()
            if (working || code.length != CODE_LENGTH) return
            scope.launch {
                working = true
                error = null
                try {
                    val response = model.verifyEmailCode(sentTo, code)
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    onSignedIn(response)
                    close()
                } catch (e: ApiError) {
                    error = e.message
                    codeField.clearText()
                } finally {
                    working = false
                }
            }
        }

        // Six digits is the whole code, so sign in without another tap.
        val code = codeField.text.toString()
        LaunchedEffect(code) {
            if (code.isNotEmpty()) error = null
            if (code.length == CODE_LENGTH) verify()
        }
        LaunchedEffect(onCode) {
            if (onCode) codeFocus.requestFocus() else emailFocus.requestFocus()
        }

        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp).imePadding(),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            AnimatedContent(onCode, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "step") { codeStep ->
                Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(if (codeStep) "Check your email" else "Sign in with email", style = Type.title, color = c.ink)
                        if (codeStep) {
                            Text(
                                buildAnnotatedString {
                                    append("Enter the code we sent to ")
                                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = c.ink)) { append(sentTo) }
                                    append(".")
                                },
                                style = Type.body,
                                color = c.inkSoft,
                            )
                        } else {
                            Text(
                                "We'll email you a $CODE_LENGTH-digit code. No password, and it works on any phone.",
                                style = Type.body,
                                color = c.inkSoft,
                            )
                        }
                    }
                    if (codeStep) {
                        CodeField(codeField, codeFocus)
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            EmailField(emailField, emailFocus, onSend = ::send)
                            Text("Your email is only used to sign you in. Friends never see it.", style = Type.footnote, color = c.inkFaint)
                        }
                    }
                }
            }

            AnimatedVisibility(error != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.ErrorOutline, null, tint = c.down, modifier = Modifier.size(20.dp))
                    Text(error.orEmpty(), style = Type.subheadline, color = c.down)
                }
            }

            if (onCode) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlateButton("Sign in", ::verify, enabled = code.length == CODE_LENGTH, loading = working)
                    Row {
                        var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
                        LaunchedEffect(resendAt) {
                            while (true) {
                                now = System.currentTimeMillis()
                                if (now >= resendAt) break
                                delay(1000)
                            }
                        }
                        val wait = ((resendAt - now + 999) / 1000).coerceAtLeast(0)
                        QuietButton(
                            if (wait > 0) "New code in ${wait}s" else "Send a new code",
                            ::send,
                            Modifier.weight(1f),
                            enabled = wait == 0L && !working,
                        )
                        QuietButton(
                            "Change email",
                            {
                                codeField.clearText()
                                error = null
                                onCode = false
                            },
                            Modifier.weight(1f),
                            enabled = !working,
                        )
                    }
                }
            } else {
                PlateButton("Send code", ::send, enabled = looksLikeEmail(emailField.text.toString()), loading = working)
            }
        }
    }
}

/** The add-friend sheet's field: a surface card with an ink edge while typing. */
private fun Modifier.field(focused: Boolean, colors: AppColors): Modifier {
    val shape = RoundedCornerShape(18.dp)
    return clip(shape).background(colors.surface).border(if (focused) 2.dp else 1.dp, if (focused) colors.ink else colors.line, shape)
}

@Composable
private fun EmailField(state: TextFieldState, focus: FocusRequester, onSend: () -> Unit) {
    val c = AppTheme.colors
    var focused by remember { mutableStateOf(false) }
    val style = Type.headline.copy(fontSize = 19.sp, color = c.ink)
    Box(Modifier.fillMaxWidth().height(64.dp).field(focused, c).padding(horizontal = 18.dp), contentAlignment = Alignment.CenterStart) {
        if (state.text.isEmpty()) Text("you@example.com", style = style.copy(color = c.inkFaint))
        BasicTextField(
            state = state,
            textStyle = style,
            lineLimits = TextFieldLineLimits.SingleLine,
            cursorBrush = SolidColor(c.ink),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Send,
            ),
            onKeyboardAction = { onSend() },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focus)
                .onFocusChanged { focused = it.isFocused }
                .semantics {
                    contentDescription = "Email address"
                    contentType = ContentType.EmailAddress
                },
        )
    }
}

@Composable
private fun CodeField(state: TextFieldState, focus: FocusRequester) {
    val c = AppTheme.colors
    var focused by remember { mutableStateOf(false) }
    val style = stamp(34.sp).copy(color = c.ink, textAlign = TextAlign.Center, letterSpacing = 10.sp)
    Box(Modifier.fillMaxWidth().height(68.dp).field(focused, c), contentAlignment = Alignment.Center) {
        if (state.text.isEmpty()) Text("0".repeat(CODE_LENGTH), style = style.copy(color = c.inkFaint))
        BasicTextField(
            state = state,
            inputTransformation = CodeDigits,
            textStyle = style,
            lineLimits = TextFieldLineLimits.SingleLine,
            cursorBrush = SolidColor(c.ink),
            // The number pad, without the dots and dashes of a plain number keyboard.
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .focusRequester(focus)
                .onFocusChanged { focused = it.isFocused }
                .semantics {
                    contentDescription = "Code from the email"
                    contentType = ContentType.SmsOtpCode
                },
        )
    }
}
