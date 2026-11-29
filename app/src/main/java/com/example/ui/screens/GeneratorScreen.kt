package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumTopAppBar
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.GeneratorUiState
import com.example.ui.components.AnimatedCopyIconButton
import com.example.ui.components.ColorCodedPasswordText
import com.example.ui.components.PasswordStrengthMeter
import com.example.ui.theme.ExpressiveMotion
import com.example.ui.theme.LocalBottomNavInset
import com.example.ui.theme.M3Transitions
import com.example.ui.theme.bouncyPress
import com.example.ui.theme.rememberHapticController
import com.example.ui.theme.staggeredEntrance
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun GeneratorScreen(
    state: GeneratorUiState,
    onUpdate: ((GeneratorUiState) -> GeneratorUiState) -> Unit,
    onRegenerate: () -> Unit,
    onCopy: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberHapticController()
    var spinTarget by remember { mutableFloatStateOf(0f) }
    val spinRotation by animateFloatAsState(
        targetValue = spinTarget,
        animationSpec = ExpressiveMotion.bouncySpring(),
        label = "regenSpin"
    )
    var justCopiedMain by remember { mutableStateOf(false) }
    LaunchedEffect(justCopiedMain) {
        if (justCopiedMain) {
            delay(1300L)
            justCopiedMain = false
        }
    }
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
                    text = "Crear clave",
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
                    .widthIn(max = 620.dp)
                    .fillMaxSize()
            ) {
                item {
                    Text(
                        text = "Elige un estilo o ajústalo a tu gusto en un toque",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.staggeredEntrance(0)
                    )
                }

            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.staggeredEntrance(1)
                ) {
                    item {
                        AssistChip(
                            onClick = {
                                haptics.tap()
                                onUpdate {
                                    it.copy(
                                        isPassphrase = false,
                                        length = 20,
                                        includeUpper = true,
                                        includeLower = true,
                                        includeDigits = true,
                                        includeSymbols = true,
                                        avoidAmbiguous = true
                                    )
                                }
                            },
                            label = { Text("Súper segura") },
                            leadingIcon = { Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            shape = CircleShape
                        )
                    }
                    item {
                        AssistChip(
                            onClick = {
                                haptics.tap()
                                onUpdate {
                                    it.copy(
                                        isPassphrase = true,
                                        wordCount = 4,
                                        separator = "-",
                                        capitalize = true,
                                        includeNumberInPhrase = true
                                    )
                                }
                            },
                            label = { Text("Fácil de recordar") },
                            leadingIcon = { Icon(Icons.Rounded.TextFields, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            shape = CircleShape
                        )
                    }
                    item {
                        AssistChip(
                            onClick = {
                                haptics.tap()
                                onUpdate {
                                    it.copy(
                                        isPassphrase = false,
                                        length = 12,
                                        includeUpper = true,
                                        includeLower = true,
                                        includeDigits = true,
                                        includeSymbols = false,
                                        avoidAmbiguous = true
                                    )
                                }
                            },
                            label = { Text("Sin símbolos") },
                            leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            shape = CircleShape
                        )
                    }
                }
            }

            item {
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .staggeredEntrance(2)
                ) {
                    SegmentedButton(
                        selected = !state.isPassphrase,
                        onClick = {
                            haptics.tap()
                            onUpdate { it.copy(isPassphrase = false) }
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("gen_mode_password")
                    ) {
                        Text("Caracteres")
                    }
                    SegmentedButton(
                        selected = state.isPassphrase,
                        onClick = {
                            haptics.tap()
                            onUpdate { it.copy(isPassphrase = true) }
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("gen_mode_passphrase")
                    ) {
                        Text("Palabras")
                    }
                }
            }

            item {
                val previewInteraction = remember { MutableInteractionSource() }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(30.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .staggeredEntrance(3)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .bouncyPress(previewInteraction, pressedScale = 0.98f)
                                .clip(RoundedCornerShape(22.dp))
                                .clickable(
                                    interactionSource = previewInteraction,
                                    indication = ripple()
                                ) {
                                    haptics.confirm()
                                    justCopiedMain = true
                                    onCopy(state.generated)
                                }
                        ) {
                            Box(modifier = Modifier.padding(18.dp)) {
                                ColorCodedPasswordText(
                                    password = state.generated,
                                    revealed = true
                                )
                            }
                        }

                        PasswordStrengthMeter(analysis = state.analysis)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    haptics.tap()
                                    spinTarget += 360f
                                    onRegenerate()
                                },
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("gen_regenerate_button")
                            ) {
                                Icon(
                                    Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .rotate(spinRotation)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Otra idea")
                            }
                            Button(
                                onClick = {
                                    haptics.confirm()
                                    justCopiedMain = true
                                    onCopy(state.generated)
                                },
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("gen_copy_button")
                            ) {
                                AnimatedContent(
                                    targetState = justCopiedMain,
                                    transitionSpec = { M3Transitions.sharedAxisYTransform(forward = true) },
                                    label = "genCopyMorph"
                                ) { copied ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (copied) "¡Copiada!" else "Copiar")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Shared Axis X between Character vs Passphrase options!
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .staggeredEntrance(4)
                ) {
                    AnimatedContent(
                        targetState = state.isPassphrase,
                        transitionSpec = { M3Transitions.sharedAxisXTransform(forward = targetState) },
                        label = "generatorOptionsAxis"
                    ) { isPhrase ->
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (!isPhrase) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Largo de la clave", style = MaterialTheme.typography.titleMedium)
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = CircleShape
                                    ) {
                                        Text(
                                            text = "${state.length} letras",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                                Slider(
                                    value = state.length.toFloat(),
                                    onValueChange = { newVal ->
                                        val rounded = newVal.toInt()
                                        if (rounded != state.length) haptics.tap()
                                        onUpdate { it.copy(length = rounded) }
                                    },
                                    valueRange = 8f..48f,
                                    steps = 39
                                )

                                GeneratorSwitchRow(
                                    title = "Letras mayúsculas (A-Z)",
                                    checked = state.includeUpper,
                                    onCheckedChange = { checked ->
                                        if (checked || state.includeLower || state.includeDigits || state.includeSymbols) {
                                            haptics.tap()
                                            onUpdate { it.copy(includeUpper = checked) }
                                        }
                                    }
                                )
                                GeneratorSwitchRow(
                                    title = "Letras minúsculas (a-z)",
                                    checked = state.includeLower,
                                    onCheckedChange = { checked ->
                                        if (checked || state.includeUpper || state.includeDigits || state.includeSymbols) {
                                            haptics.tap()
                                            onUpdate { it.copy(includeLower = checked) }
                                        }
                                    }
                                )
                                GeneratorSwitchRow(
                                    title = "Números (0-9)",
                                    checked = state.includeDigits,
                                    onCheckedChange = { checked ->
                                        if (checked || state.includeUpper || state.includeLower || state.includeSymbols) {
                                            haptics.tap()
                                            onUpdate { it.copy(includeDigits = checked) }
                                        }
                                    }
                                )
                                GeneratorSwitchRow(
                                    title = "Símbolos (!@#\$…)",
                                    checked = state.includeSymbols,
                                    onCheckedChange = { checked ->
                                        if (checked || state.includeUpper || state.includeLower || state.includeDigits) {
                                            haptics.tap()
                                            onUpdate { it.copy(includeSymbols = checked) }
                                        }
                                    }
                                )
                                GeneratorSwitchRow(
                                    title = "Evitar letras confusas (como O y 0)",
                                    checked = state.avoidAmbiguous,
                                    onCheckedChange = { checked ->
                                        haptics.tap()
                                        onUpdate { it.copy(avoidAmbiguous = checked) }
                                    }
                                )
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Cantidad de palabras", style = MaterialTheme.typography.titleMedium)
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = CircleShape
                                    ) {
                                        Text(
                                            text = "${state.wordCount} palabras",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                                Slider(
                                    value = state.wordCount.toFloat(),
                                    onValueChange = { newVal ->
                                        val rounded = newVal.toInt()
                                        if (rounded != state.wordCount) haptics.tap()
                                        onUpdate { it.copy(wordCount = rounded) }
                                    },
                                    valueRange = 3f..10f,
                                    steps = 6
                                )

                                Text("Separador", style = MaterialTheme.typography.labelMedium)
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf("-" to "Guion (-)", "." to "Punto (.)", "_" to "Guion bajo (_)").forEach { (sep, label) ->
                                        FilterChip(
                                            selected = state.separator == sep,
                                            onClick = {
                                                haptics.tap()
                                                onUpdate { it.copy(separator = sep) }
                                            },
                                            label = {
                                                Text(
                                                    text = label,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            },
                                            shape = CircleShape
                                        )
                                    }
                                }

                                GeneratorSwitchRow(
                                    title = "Primera letra en mayúscula",
                                    checked = state.capitalize,
                                    onCheckedChange = { checked ->
                                        haptics.tap()
                                        onUpdate { it.copy(capitalize = checked) }
                                    }
                                )
                                GeneratorSwitchRow(
                                    title = "Añadir un número",
                                    checked = state.includeNumberInPhrase,
                                    onCheckedChange = { checked ->
                                        haptics.tap()
                                        onUpdate { it.copy(includeNumberInPhrase = checked) }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (state.history.isNotEmpty()) {
                item {
                    Text(
                        text = "Ideas recientes",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(state.history, key = { it }) { oldPwd ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable {
                                haptics.confirm()
                                onCopy(oldPwd)
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                ColorCodedPasswordText(password = oldPwd, revealed = true, maxLines = 1)
                            }
                            AnimatedCopyIconButton(
                                onCopy = { onCopy(oldPwd) },
                                contentDescription = "Copiar"
                            )
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun GeneratorSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
