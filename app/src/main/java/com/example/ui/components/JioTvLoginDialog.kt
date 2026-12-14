package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.jiotv.JioTvLoginStep
import com.example.data.jiotv.JioTvSession
import com.example.ui.theme.AmberBadge
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CrimsonBright
import com.example.ui.theme.ElevatedCardSurface
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.KidsBlue
import com.example.ui.theme.MatchGreen
import com.example.ui.theme.MutedText
import com.example.ui.theme.NetflixCrimson
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SilverText
import com.example.ui.theme.SubtleBorder

private val JioAccentBlue = Color(0xFF0A66FF)
private val JioAccentCyan = Color(0xFF28B5F6)

@Composable
fun JioTvLoginDialog(
    session: JioTvSession,
    step: JioTvLoginStep,
    pendingMobile: String,
    jioChannelCount: Int,
    isBusy: Boolean,
    errorMessage: String?,
    onSendOtp: (String) -> Unit,
    onVerifyOtp: (String) -> Unit,
    onChangeNumber: () -> Unit,
    onSyncChannels: () -> Unit,
    onLogout: () -> Unit,
    onDismiss: () -> Unit
) {
    var mobileInput by remember(pendingMobile, step) { mutableStateOf(pendingMobile) }
    var otpInput by remember(step) { mutableStateOf("") }

    Dialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = CharcoalSurface,
            border = BorderStroke(1.dp, GlassBorder),
            shadowElevation = 24.dp,
            modifier = Modifier
                .padding(20.dp)
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .testTag("jiotv_login_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                JioAccentBlue.copy(alpha = 0.16f),
                                CharcoalSurface
                            )
                        )
                    )
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.linearGradient(listOf(JioAccentBlue, JioAccentCyan))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = StreamFlixIcons.LiveTv,
                                contentDescription = null,
                                tint = PureWhite,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "JioTV Live Access",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = PureWhite
                            )
                            Text(
                                text = when (step) {
                                    JioTvLoginStep.PHONE_ENTRY -> "Sign in with your Jio mobile number"
                                    JioTvLoginStep.OTP_VERIFICATION -> "Enter the 6-digit SMS verification code"
                                    JioTvLoginStep.DEVICE_LIMIT_REACHED -> "Active device limit reached"
                                    JioTvLoginStep.SIGNED_IN -> "Connected · ${session.maskedMobileNumber}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverText
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        enabled = !isBusy,
                        modifier = Modifier.testTag("jiotv_dialog_close")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close JioTV dialog",
                            tint = SilverText
                        )
                    }
                }

                HorizontalDivider(color = SubtleBorder)

                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = NetflixCrimson.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, CrimsonBright.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = StreamFlixIcons.ErrorOutline,
                                contentDescription = null,
                                tint = CrimsonBright,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = PureWhite,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                when (step) {
                    JioTvLoginStep.PHONE_ENTRY -> {
                        Text(
                            text = "Enter your 10-digit Jio mobile number to receive a one-time SMS passcode and load live channels included with your Jio plan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverText
                        )

                        OutlinedTextField(
                            value = mobileInput,
                            onValueChange = { next ->
                                val filtered = next.filter { it.isDigit() }.take(10)
                                mobileInput = filtered
                            },
                            label = { Text("Jio Mobile Number") },
                            placeholder = { Text("9876543210") },
                            prefix = {
                                Text(
                                    text = "+91 ",
                                    color = JioAccentCyan,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            singleLine = true,
                            enabled = !isBusy,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Phone,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (!isBusy && mobileInput.length == 10) {
                                        onSendOtp(mobileInput)
                                    }
                                }
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = ObsidianBlack,
                                unfocusedContainerColor = ObsidianBlack,
                                focusedBorderColor = JioAccentCyan,
                                unfocusedBorderColor = SubtleBorder,
                                focusedTextColor = PureWhite,
                                unfocusedTextColor = PureWhite,
                                focusedLabelColor = JioAccentCyan,
                                unfocusedLabelColor = SilverText,
                                cursorColor = JioAccentCyan
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("jiotv_mobile_input")
                        )

                        Button(
                            onClick = { onSendOtp(mobileInput) },
                            enabled = !isBusy && mobileInput.length == 10,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = JioAccentBlue,
                                contentColor = PureWhite
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("jiotv_send_otp_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    color = PureWhite,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Sending OTP…")
                            } else {
                                Text("Send OTP", style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        Text(
                            text = "Your session tokens stay privately on this device and are never included in settings backups.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedText
                        )
                    }

                    JioTvLoginStep.OTP_VERIFICATION -> {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ElevatedCardSurface,
                            border = BorderStroke(1.dp, SubtleBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = "OTP sent to +91 $pendingMobile",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = PureWhite
                                    )
                                    Text(
                                        text = "Check SMS on your Jio mobile",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SilverText
                                    )
                                }
                                TextButton(
                                    onClick = onChangeNumber,
                                    enabled = !isBusy,
                                    modifier = Modifier.testTag("jiotv_change_number_button")
                                ) {
                                    Text("Change", color = JioAccentCyan)
                                }
                            }
                        }

                        OutlinedTextField(
                            value = otpInput,
                            onValueChange = { next ->
                                otpInput = next.filter { it.isDigit() }.take(6)
                            },
                            label = { Text("6-Digit OTP") },
                            placeholder = { Text("Enter 6-digit code") },
                            singleLine = true,
                            enabled = !isBusy,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (!isBusy && otpInput.length == 6) {
                                        onVerifyOtp(otpInput)
                                    }
                                }
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = ObsidianBlack,
                                unfocusedContainerColor = ObsidianBlack,
                                focusedBorderColor = JioAccentCyan,
                                unfocusedBorderColor = SubtleBorder,
                                focusedTextColor = PureWhite,
                                unfocusedTextColor = PureWhite,
                                focusedLabelColor = JioAccentCyan,
                                unfocusedLabelColor = SilverText,
                                cursorColor = JioAccentCyan
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("jiotv_otp_input")
                        )

                        Button(
                            onClick = { onVerifyOtp(otpInput) },
                            enabled = !isBusy && otpInput.length == 6,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = JioAccentBlue,
                                contentColor = PureWhite
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("jiotv_verify_otp_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    color = PureWhite,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Verifying & Loading Channels…")
                            } else {
                                Text("Verify & Load Live TV", style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        OutlinedButton(
                            onClick = { onSendOtp(pendingMobile) },
                            enabled = !isBusy,
                            border = BorderStroke(1.dp, SubtleBorder),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("jiotv_resend_otp_button")
                        ) {
                            Text("Resend OTP", color = PureWhite)
                        }
                    }

                    JioTvLoginStep.DEVICE_LIMIT_REACHED -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = AmberBadge.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, AmberBadge.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Too Many Connected Devices",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = AmberBadge
                                )
                                Text(
                                    text = "Jio limits simultaneous logins per number. Open JioTV on an unused phone or TV, sign out there, then request a fresh OTP below.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PureWhite
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onChangeNumber,
                                enabled = !isBusy,
                                border = BorderStroke(1.dp, SubtleBorder),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text("Change Number", color = PureWhite)
                            }
                            Button(
                                onClick = { onSendOtp(pendingMobile) },
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = JioAccentBlue, contentColor = PureWhite),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text("Retry OTP")
                            }
                        }
                    }

                    JioTvLoginStep.SIGNED_IN -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MatchGreen.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, MatchGreen.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(MatchGreen.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = MatchGreen,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = session.userName.ifBlank { "JioTV Connected" },
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = PureWhite
                                    )
                                    Text(
                                        text = "${session.maskedMobileNumber} · $jioChannelCount live channels synced",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SilverText
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = onSyncChannels,
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = JioAccentBlue,
                                contentColor = PureWhite
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("jiotv_sync_now_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    color = PureWhite,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Refreshing JioTV Guide…")
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Refresh JioTV Channels")
                            }
                        }

                        OutlinedButton(
                            onClick = onLogout,
                            enabled = !isBusy,
                            border = BorderStroke(1.dp, CrimsonBright.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("jiotv_logout_button")
                        ) {
                            Text("Sign Out of JioTV", color = CrimsonBright)
                        }
                    }
                }
            }
        }
    }
}
