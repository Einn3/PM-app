package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.crypto.PasswordAnalysis
import com.example.crypto.TotpGenerator
import com.example.data.model.CipherType
import com.example.data.model.PasswordStrength
import com.example.data.model.VaultCipher
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CloverShape
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.M3Transitions
import com.example.ui.theme.MonoCodeStyle
import com.example.ui.theme.MonoTotpStyle
import com.example.ui.theme.ScallopShape
import com.example.ui.theme.bouncyPress
import com.example.ui.theme.rememberHapticController
import kotlinx.coroutines.delay
import kotlin.math.abs

@Composable
fun CipherAvatar(
    cipher: VaultCipher,
    serverUrl: String,
    showFavicons: Boolean,
    isDemoMode: Boolean,
    size: Dp = 50.dp,
    modifier: Modifier = Modifier
) {
    val domain = cipher.primaryDomain
    val badgeGradient = remember(cipher.name, cipher.type) {
        val palettes = listOf(
            listOf(Color(0xFF4F46E5), Color(0xFF818CF8)),
            listOf(Color(0xFFE05236), Color(0xFFFB923C)),
            listOf(Color(0xFF0D9488), Color(0xFF34D399)),
            listOf(Color(0xFF9333EA), Color(0xFFC084FC)),
            listOf(Color(0xFFDB2777), Color(0xFFF472B6)),
            listOf(Color(0xFF0284C7), Color(0xFF38BDF8))
        )
        val idx = abs(cipher.name.hashCode()) % palettes.size
        Brush.linearGradient(palettes[idx])
    }

    val shape = remember(cipher.type) {
        when (cipher.type) {
            CipherType.LOGIN -> RoundedCornerShape(18.dp)
            CipherType.CARD -> RoundedCornerShape(topStart = 20.dp, topEnd = 10.dp, bottomStart = 10.dp, bottomEnd = 20.dp)
            CipherType.SECURE_NOTE -> ScallopShape(lobes = 8, depthFraction = 0.08f)
            CipherType.IDENTITY -> CloverShape(depthFraction = 0.12f)
            CipherType.SSH_KEY -> RoundedCornerShape(14.dp)
            CipherType.WIFI -> CircleShape
            CipherType.API_KEY -> ScallopShape(lobes = 6, depthFraction = 0.09f)
            CipherType.DATABASE -> RoundedCornerShape(16.dp)
            CipherType.SOFTWARE_LICENSE -> CloverShape(depthFraction = 0.10f)
            CipherType.CRYPTO_WALLET -> ScallopShape(lobes = 10, depthFraction = 0.07f)
            CipherType.DOCUMENT -> RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        }
    }

    val iconUrl = if (showFavicons && !isDemoMode && cipher.type == CipherType.LOGIN && !domain.isNullOrBlank()) {
        "${serverUrl.trimEnd('/')}/icons/$domain/icon.png"
    } else null

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(badgeGradient),
        contentAlignment = Alignment.Center
    ) {
        if (iconUrl != null) {
            val sizePx = with(LocalDensity.current) { size.roundToPx().coerceAtLeast(48) }
            val context = LocalContext.current
            val imageRequest = remember(iconUrl, sizePx, context) {
                ImageRequest.Builder(context)
                    .data(iconUrl)
                    .size(sizePx)
                    .allowRgb565(true)
                    .crossfade(true)
                    .build()
            }
            SubcomposeAsyncImage(
                model = imageRequest,
                contentDescription = "Icono de ${cipher.name}",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = 0.94f)),
                loading = { FallbackCipherGlyph(cipher) },
                error = { FallbackCipherGlyph(cipher) }
            )
        } else {
            FallbackCipherGlyph(cipher)
        }
    }
}

@Composable
private fun FallbackCipherGlyph(cipher: VaultCipher) {
    when (cipher.type) {
        CipherType.LOGIN -> {
            val initials = cipher.name.trim()
                .split(" ")
                .filter { it.isNotBlank() }
                .take(2)
                .map { it.first().uppercaseChar() }
                .joinToString("")
                .ifBlank { "NW" }
            Text(
                text = initials,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
        CipherType.CARD -> Icon(
            imageVector = Icons.Rounded.CreditCard,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(22.dp)
        )
        CipherType.SECURE_NOTE -> Icon(
            imageVector = Icons.Rounded.Description,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(22.dp)
        )
        CipherType.IDENTITY -> Icon(
            imageVector = Icons.Rounded.Badge,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(22.dp)
        )
        CipherType.SSH_KEY -> Icon(
            imageVector = Icons.Rounded.Terminal,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(22.dp)
        )
        CipherType.WIFI -> Icon(
            imageVector = Icons.Rounded.Wifi,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(22.dp)
        )
        CipherType.API_KEY -> Icon(
            imageVector = Icons.Rounded.Code,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(22.dp)
        )
        CipherType.DATABASE -> Icon(
            imageVector = Icons.Rounded.Storage,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(22.dp)
        )
        CipherType.SOFTWARE_LICENSE -> Icon(
            imageVector = Icons.Rounded.WorkspacePremium,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(22.dp)
        )
        CipherType.CRYPTO_WALLET -> Icon(
            imageVector = Icons.Rounded.AccountBalanceWallet,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(22.dp)
        )
        CipherType.DOCUMENT -> Icon(
            imageVector = Icons.Rounded.Article,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(22.dp)
        )
    }
}

/**
 * Animated Copy IconButton that morphs smoothly into a green checkmark when tapped.
 */
@Composable
fun AnimatedCopyIconButton(
    onCopy: () -> Unit,
    contentDescription: String,
    tint: Color = MaterialTheme.colorScheme.primary,
    defaultIcon: ImageVector = Icons.Rounded.ContentCopy,
    modifier: Modifier = Modifier
) {
    val haptics = rememberHapticController()
    var justCopied by remember { mutableStateOf(false) }
    LaunchedEffect(justCopied) {
        if (justCopied) {
            delay(1300L)
            justCopied = false
        }
    }
    val iconTint by animateColorAsState(
        targetValue = if (justCopied) EmeraldSuccess else tint,
        animationSpec = ExpressiveMotion.effectsSpring(),
        label = "copyIconTint"
    )

    IconButton(
        onClick = {
            haptics.confirm()
            justCopied = true
            onCopy()
        },
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        AnimatedContent(
            targetState = justCopied,
            transitionSpec = {
                (scaleIn(initialScale = 0.6f, animationSpec = ExpressiveMotion.bouncySpring()) + fadeIn()) togetherWith
                    (scaleOut(targetScale = 0.6f) + fadeOut())
            },
            label = "copyIconMorph"
        ) { copied ->
            Icon(
                imageVector = if (copied) Icons.Rounded.Check else defaultIcon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Material 3 Expressive Split Button combining a primary action with a morphing menu trigger.
 */
data class SplitMenuAction(
    val label: String,
    val icon: ImageVector,
    val onClick: () -> Unit
)

@Composable
fun ExpressiveSplitButton(
    primaryLabel: String,
    primaryIcon: ImageVector,
    onPrimaryClick: () -> Unit,
    menuActions: List<SplitMenuAction>,
    modifier: Modifier = Modifier,
    primaryTestTag: String? = null
) {
    val haptics = rememberHapticController()
    var menuExpanded by remember { mutableStateOf(false) }
    var justTriggered by remember { mutableStateOf(false) }
    LaunchedEffect(justTriggered) {
        if (justTriggered) {
            delay(1400L)
            justTriggered = false
        }
    }

    val innerCorner by animateDpAsState(
        targetValue = if (menuExpanded) 18.dp else 6.dp,
        animationSpec = ExpressiveMotion.bouncySpring(),
        label = "splitInnerCorner"
    )
    val chevronRotation by animateFloatAsState(
        targetValue = if (menuExpanded) 180f else 0f,
        animationSpec = ExpressiveMotion.spatialSpring(),
        label = "splitChevron"
    )

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Button(
            onClick = {
                haptics.confirm()
                justTriggered = true
                onPrimaryClick()
            },
            shape = RoundedCornerShape(
                topStart = 24.dp,
                bottomStart = 24.dp,
                topEnd = innerCorner,
                bottomEnd = innerCorner
            ),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            modifier = Modifier
                .weight(1f)
                .height(52.dp)
                .then(if (primaryTestTag != null) Modifier.testTag(primaryTestTag) else Modifier)
        ) {
            AnimatedContent(
                targetState = justTriggered,
                transitionSpec = { M3Transitions.sharedAxisYTransform(forward = true) },
                label = "splitLabelAnim"
            ) { copied ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Rounded.Check else primaryIcon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (copied) "¡Copiada!" else primaryLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Box {
            Button(
                onClick = {
                    haptics.tap()
                    menuExpanded = true
                },
                shape = RoundedCornerShape(
                    topStart = innerCorner,
                    bottomStart = innerCorner,
                    topEnd = 24.dp,
                    bottomEnd = 24.dp
                ),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 14.dp),
                modifier = Modifier
                    .height(52.dp)
                    .minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = "Más opciones",
                    modifier = Modifier.rotate(chevronRotation)
                )
            }

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                shape = RoundedCornerShape(20.dp)
            ) {
                menuActions.forEach { action ->
                    DropdownMenuItem(
                        text = { Text(action.label) },
                        leadingIcon = { Icon(action.icon, contentDescription = null) },
                        onClick = {
                            haptics.tap()
                            menuExpanded = false
                            action.onClick()
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun ColorCodedPasswordText(
    password: String,
    revealed: Boolean,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE
) {
    val letterColor = MaterialTheme.colorScheme.onSurface
    val digitColor = MaterialTheme.colorScheme.primary
    val symbolColor = MaterialTheme.colorScheme.secondary

    AnimatedContent(
        targetState = revealed to password,
        transitionSpec = { M3Transitions.sharedAxisYTransform(forward = targetState.first) },
        label = "passwordRevealAxis",
        modifier = modifier
    ) { (isShown, pwd) ->
        if (!isShown) {
            val masked = "•".repeat(pwd.length.coerceIn(8, 18))
            Text(
                text = masked,
                style = MonoCodeStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            val annotated = remember(pwd, letterColor, digitColor, symbolColor) {
                buildAnnotatedString {
                    pwd.forEach { ch ->
                        val color = when {
                            ch.isDigit() -> digitColor
                            !ch.isLetterOrDigit() -> symbolColor
                            else -> letterColor
                        }
                        withStyle(SpanStyle(color = color)) {
                            append(ch)
                        }
                    }
                }
            }
            Text(
                text = annotated,
                style = MonoCodeStyle,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PasswordStrengthMeter(
    analysis: PasswordAnalysis,
    modifier: Modifier = Modifier
) {
    val activeColor by animateColorAsState(
        targetValue = when (analysis.strength) {
            PasswordStrength.WEAK -> MaterialTheme.colorScheme.error
            PasswordStrength.FAIR -> AmberWarning
            PasswordStrength.GOOD -> MaterialTheme.colorScheme.primary
            PasswordStrength.STRONG -> EmeraldSuccess
        },
        animationSpec = ExpressiveMotion.effectsSpring(),
        label = "strengthColor"
    )
    val friendlyLabel = when (analysis.strength) {
        PasswordStrength.WEAK -> "Algo corta o simple"
        PasswordStrength.FAIR -> "Aceptable"
        PasswordStrength.GOOD -> "Muy buena"
        PasswordStrength.STRONG -> "Súper segura"
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            for (step in 1..4) {
                val filled = step <= analysis.strength.score
                val segmentHeight by animateDpAsState(
                    targetValue = if (filled) 8.dp else 5.dp,
                    animationSpec = ExpressiveMotion.bouncySpring(),
                    label = "segHeight$step"
                )
                val segmentColor by animateColorAsState(
                    targetValue = if (filled) activeColor else MaterialTheme.colorScheme.surfaceContainerHigh,
                    animationSpec = ExpressiveMotion.effectsSpring(),
                    label = "segment$step"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(segmentHeight)
                        .align(Alignment.CenterVertically)
                        .clip(CircleShape)
                        .background(segmentColor)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimatedContent(
                targetState = friendlyLabel,
                transitionSpec = { M3Transitions.simpleFadeTransform() },
                label = "strengthLabel"
            ) { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = activeColor,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "Resistencia: ${analysis.crackTimeLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun TotpLiveCard(
    totpSecret: String,
    onCopyCode: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(totpSecret, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val current = System.currentTimeMillis()
                nowMs = current
                val msUntilNextSecond = (1000L - (current % 1000L)).coerceAtLeast(50L) + 15L
                delay(msUntilNextSecond)
            }
        }
    }

    val snapshot = remember(totpSecret, nowMs / 1000L) {
        TotpGenerator.generate(totpSecret, nowMs)
    }

    if (snapshot == null) {
        Surface(
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
            shape = RoundedCornerShape(22.dp),
            modifier = modifier.fillMaxWidth()
        ) {
            Text(
                text = "El código de verificación no es válido",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(16.dp)
            )
        }
        return
    }

    val isUrgent = snapshot.remainingSeconds <= 5
    val ringColor by animateColorAsState(
        targetValue = if (isUrgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
        animationSpec = ExpressiveMotion.effectsSpring(),
        label = "totpColor"
    )
    val animatedProgress by animateFloatAsState(
        targetValue = snapshot.progress,
        animationSpec = ExpressiveMotion.spatialSpring(),
        label = "totpProgress"
    )
    val haptics = rememberHapticController()
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
        shape = RoundedCornerShape(26.dp),
        modifier = modifier
            .fillMaxWidth()
            .bouncyPress(interactionSource)
            .border(
                width = 1.dp,
                color = ringColor.copy(alpha = 0.28f),
                shape = RoundedCornerShape(26.dp)
            )
            .clip(RoundedCornerShape(26.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple()
            ) {
                haptics.confirm()
                onCopyCode(snapshot.code)
            }
            .testTag("totp_live_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier.size(52.dp),
                    contentAlignment = Alignment.Center
                ) {
                    ExpressiveWavyProgressRing(
                        progress = animatedProgress,
                        activeColor = ringColor,
                        trackColor = trackColor,
                        strokeWidth = 4.dp,
                        waveAmplitude = 1.6.dp,
                        waves = 8,
                        modifier = Modifier.fillMaxSize()
                    )
                    Text(
                        text = "${snapshot.remainingSeconds}s",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = ringColor
                    )
                }

                Column {
                    Text(
                        text = "Código temporal (2FA)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AnimatedContent(
                        targetState = snapshot.formattedCode,
                        transitionSpec = { M3Transitions.sharedAxisYTransform(forward = true) },
                        label = "totpDigitFlip"
                    ) { codeText ->
                        Text(
                            text = codeText,
                            style = MonoTotpStyle,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Surface(
                color = ringColor,
                contentColor = Color.White,
                shape = CircleShape,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable {
                        haptics.confirm()
                        onCopyCode(snapshot.code)
                    }
                    .testTag("copy_totp_button")
            ) {
                Box(
                    modifier = Modifier.padding(10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copiar código temporal",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ClipboardCountdownBanner(
    secondsLeft: Int,
    onClearNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = secondsLeft > 0,
        enter = slideInVertically(animationSpec = ExpressiveMotion.bouncySpring()) { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = modifier
    ) {
        Surface(
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            shape = CircleShape,
            shadowElevation = 6.dp
        ) {
            Row(
                modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Timer,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Se borra del portapapeles en ${secondsLeft}s",
                    style = MaterialTheme.typography.labelMedium
                )
                val haptics = rememberHapticController()
                Surface(
                    color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.16f),
                    shape = CircleShape,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            haptics.confirm()
                            onClearNow()
                        }
                        .testTag("clear_clipboard_now_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CleaningServices,
                            contentDescription = "Limpiar ahora",
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Borrar ya",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun WorkerBadgePill(
    host: String,
    isDemoMode: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (isDemoMode) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.tertiaryContainer
        },
        shape = CircleShape,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (isDemoMode) MaterialTheme.colorScheme.secondary else EmeraldSuccess)
            )
            Text(
                text = if (isDemoMode) "Vista previa" else host,
                style = MaterialTheme.typography.labelSmall,
                color = if (isDemoMode) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onTertiaryContainer
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun EmptyVaultState(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = CloverShape(depthFraction = 0.14f),
            modifier = Modifier.size(86.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Key,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(36.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Material 3 Expressive wavy circular progress indicator drawn cleanly on Canvas.
 */
@Composable
fun ExpressiveWavyProgressRing(
    progress: Float,
    activeColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 5.dp,
    waveAmplitude: Dp = 2.dp,
    waves: Int = 10
) {
    val clamped = progress.coerceIn(0f, 1f)
    val path = remember { Path() }
    Canvas(modifier = modifier) {
        val strokePx = strokeWidth.toPx()
        val ampPx = waveAmplitude.toPx()
        val inset = strokePx / 2f + ampPx
        val radius = (size.minDimension / 2f - inset).coerceAtLeast(4f)
        val cx = size.width / 2f
        val cy = size.height / 2f

        drawCircle(
            color = trackColor,
            radius = radius,
            style = Stroke(width = strokePx, cap = StrokeCap.Round)
        )

        if (clamped > 0.01f) {
            val totalSteps = (waves * 10 * clamped).toInt().coerceAtLeast(12)
            val maxSweep = 2.0 * PI * clamped
            path.reset()
            for (i in 0..totalSteps) {
                val frac = i.toDouble() / totalSteps.toDouble()
                val angle = -PI / 2.0 + maxSweep * frac
                val wave = sin(waves * (angle + PI / 2.0)).toFloat() * ampPx
                val r = radius + wave
                val x = cx + r * cos(angle).toFloat()
                val y = cy + r * sin(angle).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = activeColor,
                style = Stroke(
                    width = strokePx,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}
