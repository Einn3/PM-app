package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.PhonelinkLock
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumTopAppBar
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.HealthIssue
import com.example.data.model.HealthIssueType
import com.example.data.model.VaultCipher
import com.example.data.model.VaultHealthReport
import com.example.ui.components.ExpressiveWavyProgressRing
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CloverShape
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.LocalBottomNavInset
import com.example.ui.theme.M3Transitions
import com.example.ui.theme.bouncyPress
import com.example.ui.theme.rememberHapticController
import com.example.ui.theme.staggeredEntrance

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HealthScreen(
    report: VaultHealthReport,
    onOpenCipher: (VaultCipher) -> Unit,
    modifier: Modifier = Modifier
) {
    var targetScore by remember { mutableIntStateOf(0) }
    LaunchedEffect(report.score) {
        targetScore = report.score
    }
    val animatedScore by animateIntAsState(
        targetValue = targetScore,
        animationSpec = tween(durationMillis = 650, easing = M3Transitions.EmphasizedDecelerate),
        label = "healthScoreCounter"
    )

    val scoreColor by animateColorAsState(
        targetValue = when {
            report.score >= 85 -> EmeraldSuccess
            report.score >= 60 -> AmberWarning
            else -> MaterialTheme.colorScheme.error
        },
        animationSpec = ExpressiveMotion.effectsSpring(),
        label = "healthScoreColor"
    )
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val bottomInset = LocalBottomNavInset.current +
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .nestedScroll(scrollBehavior.nestedScrollConnection)
    ) {
        MediumTopAppBar(
            title = {
                Text(
                    text = "Chequeo de seguridad",
                    style = MaterialTheme.typography.headlineMedium
                )
            },
            scrollBehavior = scrollBehavior,
            windowInsets = WindowInsets.statusBars,
            colors = TopAppBarDefaults.mediumTopAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
            )
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = bottomInset + 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
            ) {
                item {
                    Text(
                        text = "Revisamos tus ${report.totalLogins} claves y redes para mantenerlas a salvo",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.staggeredEntrance(0)
                    )
                }

                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(32.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .staggeredEntrance(1)
                    ) {
                        Row(
                            modifier = Modifier.padding(22.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(112.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                ExpressiveWavyProgressRing(
                                    progress = animatedScore / 100f,
                                    activeColor = scoreColor,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    strokeWidth = 5.5.dp,
                                    waveAmplitude = 2.2.dp,
                                    waves = 12,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = CloverShape(depthFraction = 0.12f),
                                    tonalElevation = 2.dp,
                                    modifier = Modifier.size(86.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = "$animatedScore%",
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = scoreColor
                                        )
                                        Text(
                                            text = "Salud",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = when {
                                    report.score >= 85 -> "¡Tus cuentas están geniales!"
                                    report.score >= 60 -> "Vas bien, pero puedes mejorar"
                                    else -> "Vale la pena reforzar algunas"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (report.issues.isEmpty()) {
                                    "Todas tus contraseñas se ven fuertes y únicas."
                                } else {
                                    "Toca cualquier sugerencia de abajo para actualizarla en segundos."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.staggeredEntrance(2)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricMiniCard(
                            title = "Claves cortas",
                            count = report.weakCount,
                            icon = Icons.Rounded.Password,
                            accent = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                        MetricMiniCard(
                            title = "Repetidas",
                            count = report.reusedCount,
                            icon = Icons.Rounded.ContentCopy,
                            accent = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricMiniCard(
                            title = "Sin código 2FA",
                            count = report.missingTotpCount,
                            icon = Icons.Rounded.PhonelinkLock,
                            accent = AmberWarning,
                            modifier = Modifier.weight(1f)
                        )
                        MetricMiniCard(
                            title = "Sin HTTPS",
                            count = report.insecureUrlCount,
                            icon = Icons.Rounded.Http,
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (report.issues.isEmpty()) {
                item {
                    Surface(
                        color = EmeraldSuccess.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .staggeredEntrance(3)
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldSuccess)
                            Text(
                                text = "¡Todo está bajo control!",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            } else {
                item {
                    Text(
                        text = "Sugerencias para mejorar (${report.issues.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .staggeredEntrance(3)
                    )
                }

                itemsIndexed(report.issues) { idx, issue ->
                    HealthIssueCard(
                        issue = issue,
                        onClick = { onOpenCipher(issue.cipher) },
                        modifier = Modifier.staggeredEntrance(4 + idx)
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun MetricMiniCard(
    title: String,
    count: Int,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                color = accent.copy(alpha = 0.16f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                }
            }
            Column {
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun HealthIssueCard(
    issue: HealthIssue,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (label, accent) = when (issue.type) {
        HealthIssueType.WEAK_PASSWORD -> "Contraseña algo corta" to MaterialTheme.colorScheme.error
        HealthIssueType.REUSED_PASSWORD -> "Misma clave en otro sitio" to MaterialTheme.colorScheme.secondary
        HealthIssueType.MISSING_TOTP -> "Puedes añadir código 2FA" to AmberWarning
        HealthIssueType.INSECURE_HTTP -> "Enlace sin candado HTTPS" to MaterialTheme.colorScheme.primary
    }
    val interactionSource = remember { MutableInteractionSource() }
    val haptics = rememberHapticController()

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(22.dp),
        modifier = modifier
            .fillMaxWidth()
            .bouncyPress(interactionSource, pressedScale = 0.97f)
            .clip(RoundedCornerShape(22.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple()
            ) {
                haptics.tap()
                onClick()
            }
            .testTag("health_issue_${issue.cipher.id}_${issue.type.name}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = accent.copy(alpha = 0.16f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = issue.cipher.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "$label · ${issue.cipher.primarySubtitle}",
                    style = MaterialTheme.typography.bodySmall,
                    color = accent
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Abrir cuenta",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
