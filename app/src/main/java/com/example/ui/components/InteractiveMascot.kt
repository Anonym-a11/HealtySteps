package com.example.ui.components

import android.util.Patterns
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MascotMotivations
import kotlinx.coroutines.delay

/**
 * Interactive floating mascot shown inside the app.
 * - Occasionally pops up a motivational speech bubble for 5 seconds.
 * - Tap mascot: immediately shows a fresh contextual motivational bubble and bounces.
 * - Long-press mascot: opens menu with "Ekrandan Kaldır" ("Remove from screen").
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun InteractiveMascotOverlay(
    steps: Int,
    goalSteps: Int,
    onRemoveMascot: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    var showBubble by remember { mutableStateOf(false) }
    var currentMessage by remember { mutableStateOf("") }
    var manualTriggerTick by remember { mutableIntStateOf(0) }
    var showMenu by remember { mutableStateOf(false) }
    var bounced by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (bounced) 1.14f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        finishedListener = { bounced = false },
        label = "mascot_tap_scale",
    )

    val infiniteTransition = rememberInfiniteTransition(label = "mascot_idle")
    val floatOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "mascot_bob",
    )

    val triggerMotivation: () -> Unit = {
        currentMessage = MascotMotivations.contextualQuote(
            steps = steps,
            goal = goalSteps,
            exclude = currentMessage.takeIf { it.isNotBlank() },
        )
        showBubble = true
        manualTriggerTick++
        bounced = true
    }

    // Auto-hide any visible speech bubble after 5 seconds
    LaunchedEffect(manualTriggerTick, showBubble) {
        if (showBubble) {
            delay(5_000L)
            showBubble = false
        }
    }

    // Occasionally show motivational bubbles automatically (initial welcome + periodic)
    LaunchedEffect(Unit) {
        delay(2_500L)
        if (!showBubble) {
            currentMessage = MascotMotivations.contextualQuote(steps, goalSteps)
            showBubble = true
            manualTriggerTick++
        }
        while (true) {
            delay(22_000L)
            if (!showBubble && !showMenu) {
                currentMessage = MascotMotivations.contextualQuote(
                    steps = steps,
                    goal = goalSteps,
                    exclude = currentMessage.takeIf { it.isNotBlank() },
                )
                showBubble = true
                manualTriggerTick++
            }
        }
    }

    Column(
        modifier = modifier.padding(end = 14.dp, bottom = 14.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AnimatedVisibility(
            visible = showBubble && currentMessage.isNotBlank(),
            enter = fadeIn(tween(220)) + scaleIn(
                initialScale = 0.85f,
                transformOrigin = TransformOrigin(0.9f, 1f),
            ),
            exit = fadeOut(tween(280)) + scaleOut(
                targetScale = 0.9f,
                transformOrigin = TransformOrigin(0.9f, 1f),
            ),
        ) {
            Surface(
                shape = RoundedCornerShape(
                    topStart = 18.dp,
                    topEnd = 18.dp,
                    bottomStart = 18.dp,
                    bottomEnd = 4.dp,
                ),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 6.dp,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .widthIn(max = 220.dp)
                    .border(
                        width = 1.5.dp,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(
                            topStart = 18.dp,
                            topEnd = 18.dp,
                            bottomStart = 18.dp,
                            bottomEnd = 4.dp,
                        ),
                    ),
            ) {
                Text(
                    text = currentMessage,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }

        Box(contentAlignment = Alignment.Center) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .offset(y = floatOffset.dp)
                    .scale(scale)
                    .size(62.dp)
                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                    .clip(CircleShape)
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = triggerMotivation,
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            showMenu = true
                        },
                        onClickLabel = stringResource(R.string.cd_mascot),
                    )
                    .testTag("interactive_mascot"),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_step_mascot_1797876660777),
                    contentDescription = stringResource(R.string.cd_mascot),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.mascot_menu_motivate)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    },
                    onClick = {
                        showMenu = false
                        triggerMotivation()
                    },
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(R.string.mascot_menu_remove),
                            color = MaterialTheme.colorScheme.error,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                        )
                    },
                    onClick = {
                        showMenu = false
                        onRemoveMascot()
                    },
                    modifier = Modifier.testTag("mascot_remove_menu_item"),
                )
            }
        }
    }
}

@Composable
fun LocalProfileDialog(
    initialName: String,
    initialEmail: String,
    isEditing: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var email by remember { mutableStateOf(initialEmail) }
    var nameError by remember { mutableStateOf(false) }
    var emailError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(
                text = stringResource(
                    if (isEditing) R.string.profile_edit_dialog_title else R.string.profile_dialog_title,
                ),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.profile_dialog_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.profile_local_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it.take(40)
                        nameError = false
                    },
                    label = { Text(stringResource(R.string.profile_name_label)) },
                    singleLine = true,
                    isError = nameError,
                    supportingText = if (nameError) {
                        { Text(stringResource(R.string.profile_name_error)) }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_name_input"),
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = {
                        email = it.take(80)
                        emailError = false
                    },
                    label = { Text(stringResource(R.string.profile_email_label)) },
                    singleLine = true,
                    isError = emailError,
                    supportingText = if (emailError) {
                        { Text(stringResource(R.string.profile_email_error)) }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_email_input"),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedName = name.trim()
                    val trimmedEmail = email.trim()
                    val isNameValid = trimmedName.length >= 2
                    val isEmailValid = trimmedEmail.isNotEmpty() &&
                        Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches()
                    nameError = !isNameValid
                    emailError = !isEmailValid
                    if (isNameValid && isEmailValid) {
                        onSave(trimmedName, trimmedEmail)
                        onDismiss()
                    }
                },
                modifier = Modifier.testTag("profile_save_button"),
            ) {
                Spacer(modifier = Modifier.width(2.dp))
                Text(stringResource(R.string.profile_save))
            }
        },
    )
}
