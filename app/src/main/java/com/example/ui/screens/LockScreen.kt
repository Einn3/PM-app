package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.crypto.BiometricHelper
import com.example.data.model.ServerSession
import com.example.ui.components.WorkerBadgePill
import com.example.ui.theme.CloverShape
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.M3Transitions
import com.example.ui.theme.bouncyPress
import com.example.ui.theme.rememberHapticController
import com.example.ui.theme.staggeredEntrance
import java.net.URI

@Composable
fun LockScreen(
    session: ServerSession,
    isUnlocking: Boolean,
    errorMessage: String?,
    onUnlock: (String) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    biometricEnabled: Boolean = false,
    onBiometricUnlock: () -> Unit = {}
) {
    val context = LocalContext.current
    val haptics = rememberHapticController()
    var masterPassword by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var bioError by remember { mutableStateOf<String?>(null) }
    val host = remember(session.serverUrl) {
        runCatching { URI(session.serverUrl).host ?: session.serverUrl }.getOrDefault(session.serverUrl)
    }
    val biometricReady = remember(biometricEnabled, context) {
        biometricEnabled &&
            BiometricHelper.canAuthenticate(context) &&
            BiometricHelper.findFragmentActivity(context) != null
    }

    fun triggerBiometrics() {
        val activity = BiometricHelper.findFragmentActivity(context) ?: return
        bioError = null
        BiometricHelper.authenticate(
            activity = activity,
            onSuccess = {
                haptics.confirm()
                onBiometricUnlock()
            },
            onError = { msg ->
                bioError = msg
            }
        )
    }

    LaunchedEffect(biometricReady) {
        if (biometricReady) {
            triggerBiometrics()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            val pulseTransition = rememberInfiniteTransition(label = "lockCloverPulse")
            val cloverScale by pulseTransition.animateFloat(
                initialValue = 1f,
                targetValue = 1.055f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 2100, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "cloverScale"
            )
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = CloverShape(depthFraction = 0.14f),
                modifier = Modifier
                    .staggeredEntrance(0)
                    .size(88.dp)
                    .graphicsLayer {
                        scaleX = cloverScale
                        scaleY = cloverScale
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }

            Text(
                text = stringResource(R.string.vault_locked_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.staggeredEntrance(1)
            )

            Box(modifier = Modifier.staggeredEntrance(1)) {
                WorkerBadgePill(host = host, isDemoMode = session.isDemoMode)
            }

            Text(
                text = session.email,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.staggeredEntrance(2)
            )

            if (session.isDemoMode) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    shape = CircleShape,
                    modifier = Modifier.staggeredEntrance(2)
                ) {
                    Text(
                        text = "Pista vista previa: escribe \"demo\"",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(30.dp),
                modifier = Modifier
                    .staggeredEntrance(3)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = masterPassword,
                        onValueChange = { masterPassword = it },
                        label = { Text(stringResource(R.string.master_password_label)) },
                        leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    haptics.tap()
                                    visible = !visible
                                }
                            ) {
                                Icon(
                                    imageVector = if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (visible) "Ocultar" else "Mostrar"
                                )
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        shape = RoundedCornerShape(20.dp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { onUnlock(masterPassword) }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("unlock_password_input")
                    )

                    val displayedError = errorMessage ?: bioError
                    AnimatedVisibility(
                        visible = !displayedError.isNullOrBlank(),
                        enter = expandVertically(ExpressiveMotion.bouncySpring()) + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = displayedError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    val unlockInteraction = remember { MutableInteractionSource() }
                    Button(
                        onClick = {
                            haptics.confirm()
                            onUnlock(masterPassword)
                        },
                        enabled = !isUnlocking && masterPassword.isNotEmpty(),
                        shape = CircleShape,
                        interactionSource = unlockInteraction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .bouncyPress(unlockInteraction)
                            .testTag("unlock_vault_button")
                    ) {
                        AnimatedContent(
                            targetState = isUnlocking,
                            transitionSpec = { M3Transitions.simpleFadeTransform() },
                            label = "unlockButtonContent"
                        ) { unlocking ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                if (unlocking) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.4.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.unlock_button))
                                }
                            }
                        }
                    }

                    if (biometricReady) {
                        val bioInteraction = remember { MutableInteractionSource() }
                        FilledTonalButton(
                            onClick = {
                                haptics.tap()
                                triggerBiometrics()
                            },
                            enabled = !isUnlocking,
                            shape = CircleShape,
                            interactionSource = bioInteraction,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .bouncyPress(bioInteraction)
                                .testTag("unlock_biometric_button")
                        ) {
                            Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Usar huella o rostro")
                        }
                    }
                }
            }

            val signOutInteraction = remember { MutableInteractionSource() }
            TextButton(
                onClick = {
                    haptics.tap()
                    onSignOut()
                },
                interactionSource = signOutInteraction,
                modifier = Modifier
                    .staggeredEntrance(4)
                    .bouncyPress(signOutInteraction)
                    .testTag("lock_sign_out_button")
            ) {
                Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Usar otra cuenta")
            }
        }
    }
}
