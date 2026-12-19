package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.*
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun FloatingAiBubbleOverlay(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val messages by viewModel.bubbleMessages.collectAsStateWithLifecycle()
    val isLoading by viewModel.bubbleLoading.collectAsStateWithLifecycle()
    val errorMsg by viewModel.bubbleError.collectAsStateWithLifecycle()

    var expanded by remember { mutableStateOf(false) }
    var promptInput by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val maxWidthPx = with(density) { maxWidth.toPx() }
        val maxHeightPx = with(density) { maxHeight.toPx() }
        val bubbleSizeDp = 58.dp
        val bubbleSizePx = with(density) { bubbleSizeDp.toPx() }
        val edgeMarginPx = with(density) { 14.dp.toPx() }
        val topSafePx = with(density) { 80.dp.toPx() }
        val bottomSafePx = with(density) { 88.dp.toPx() }

        val offsetX = remember { Animatable((maxWidthPx - bubbleSizePx - edgeMarginPx).coerceAtLeast(edgeMarginPx)) }
        val offsetY = remember { Animatable((maxHeightPx * 0.62f).coerceIn(topSafePx, (maxHeightPx - bubbleSizePx - bottomSafePx).coerceAtLeast(topSafePx))) }

        // Keep bubble within bounds if orientation or padding changes
        LaunchedEffect(maxWidthPx, maxHeightPx) {
            val clampedX = offsetX.value.coerceIn(edgeMarginPx, (maxWidthPx - bubbleSizePx - edgeMarginPx).coerceAtLeast(edgeMarginPx))
            val clampedY = offsetY.value.coerceIn(topSafePx, (maxHeightPx - bubbleSizePx - bottomSafePx).coerceAtLeast(topSafePx))
            offsetX.snapTo(clampedX)
            offsetY.snapTo(clampedY)
        }

        val pulseTransition = rememberInfiniteTransition(label = "bubble_pulse")
        val pulseScale by pulseTransition.animateFloat(
            initialValue = 0.96f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "scale"
        )
        val haloRotation by pulseTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
            label = "rot"
        )

        // Expanded Floating Quick AI Chat Panel
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(180)) + scaleIn(
                initialScale = 0.85f,
                transformOrigin = TransformOrigin(0.9f, 0.9f),
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
            ),
            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.88f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .imePadding()
                .padding(horizontal = 14.dp, vertical = 14.dp)
                .widthIn(max = 520.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = SurfaceDark.copy(alpha = 0.98f),
                border = BorderStroke(1.5.dp, NeonEmber.copy(alpha = 0.75f)),
                tonalElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 320.dp, max = 440.dp)
                    .shadow(18.dp, RoundedCornerShape(22.dp), ambientColor = NeonEmber, spotColor = NeonEmber)
            ) {
                Column(Modifier.fillMaxWidth()) {
                    // Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(SurfaceElevated, BgObsidian)
                                )
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(NeonEmber),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = BgObsidian, modifier = Modifier.size(18.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("SUBJECT AI", style = MaterialTheme.typography.titleMedium, color = NeonEmber, maxLines = 1)
                                    Surface(color = EmeraldLive.copy(alpha = 0.2f), shape = RoundedCornerShape(50)) {
                                        Text(
                                            "FREE • FAST",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EmeraldLive,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    "Instant answers anywhere in the app",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                        Row {
                            if (messages.isNotEmpty()) {
                                IconButton(onClick = { viewModel.clearBubbleChat() }) {
                                    Icon(Icons.Default.DeleteSweep, contentDescription = "Clear AI Chat", tint = TextSecondary)
                                }
                            }
                            IconButton(
                                onClick = { expanded = false },
                                modifier = Modifier.testTag("close_floating_ai_button")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Minimize AI Bubble", tint = TextPrimary)
                            }
                        }
                    }

                    HorizontalDivider(color = BorderSlate)

                    // Messages Area
                    val listState = rememberLazyListState()
                    LaunchedEffect(messages.size, messages.lastOrNull()?.text) {
                        if (messages.isNotEmpty()) {
                            listState.animateScrollToItem(messages.lastIndex)
                        }
                    }

                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        contentPadding = PaddingValues(vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (messages.isEmpty()) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        "Tap a quick question or type anything below — 100% free & instant:",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary
                                    )
                                    val quickPrompts = listOf(
                                        "How to pay & join tournament?",
                                        "Where is my Team Room Chat?",
                                        "Daily Scrims schedule?",
                                        "Best Free Fire squad drop tips"
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(quickPrompts) { q ->
                                            SuggestionChip(
                                                onClick = { viewModel.sendBubblePrompt(q) },
                                                label = { Text(q, style = MaterialTheme.typography.labelMedium, color = NeonEmber) },
                                                border = BorderStroke(1.dp, NeonEmber.copy(alpha = 0.5f))
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            items(messages, key = { it.id }) { m ->
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = if (m.isUser) Alignment.CenterEnd else Alignment.CenterStart
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (m.isUser) NeonEmber else SurfaceElevated,
                                        border = if (m.isUser) null else BorderStroke(1.dp, BorderSlate),
                                        modifier = Modifier.widthIn(max = 280.dp)
                                    ) {
                                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = m.text.ifBlank { if (m.isStreaming) "Thinking..." else "" },
                                                color = if (m.isUser) BgObsidian else TextPrimary,
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                            if (m.isStreaming) {
                                                LinearProgressIndicator(
                                                    modifier = Modifier.fillMaxWidth().height(2.dp),
                                                    color = NeonEmber,
                                                    trackColor = SurfaceDark
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    errorMsg?.let { err ->
                        Text(
                            err,
                            color = CrimsonAlert,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }

                    // Input Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SurfaceElevated)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = promptInput,
                            onValueChange = { promptInput = it },
                            placeholder = { Text("Ask Subject AI...") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("floating_ai_input")
                        )
                        IconButton(
                            enabled = !isLoading && promptInput.isNotBlank(),
                            onClick = {
                                val txt = promptInput
                                promptInput = ""
                                viewModel.sendBubblePrompt(txt)
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(if (promptInput.isNotBlank() && !isLoading) NeonEmber else SurfaceDark)
                                .testTag("floating_ai_send_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send to Subject AI",
                                tint = if (promptInput.isNotBlank() && !isLoading) BgObsidian else TextMuted
                            )
                        }
                    }
                }
            }
        }

        // Draggable Floating AI Bubble Handle
        if (!expanded) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(offsetX.value.roundToInt(), offsetY.value.roundToInt()) }
                    .size(bubbleSizeDp)
                    .pointerInput(maxWidthPx, maxHeightPx) {
                        detectDragGestures(
                            onDragEnd = {
                                scope.launch {
                                    val targetX = if (offsetX.value + bubbleSizePx / 2f < maxWidthPx / 2f) {
                                        edgeMarginPx
                                    } else {
                                        (maxWidthPx - bubbleSizePx - edgeMarginPx).coerceAtLeast(edgeMarginPx)
                                    }
                                    offsetX.animateTo(
                                        targetValue = targetX,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                }
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                scope.launch {
                                    val newX = (offsetX.value + dragAmount.x).coerceIn(
                                        edgeMarginPx,
                                        (maxWidthPx - bubbleSizePx - edgeMarginPx).coerceAtLeast(edgeMarginPx)
                                    )
                                    val newY = (offsetY.value + dragAmount.y).coerceIn(
                                        topSafePx,
                                        (maxHeightPx - bubbleSizePx - bottomSafePx).coerceAtLeast(topSafePx)
                                    )
                                    offsetX.snapTo(newX)
                                    offsetY.snapTo(newY)
                                }
                            }
                        )
                    }
                    .testTag("floating_ai_bubble"),
                contentAlignment = Alignment.Center
            ) {
                // Pulsing outer fire ring
                Box(
                    modifier = Modifier
                        .size(bubbleSizeDp)
                        .graphicsLayer {
                            scaleX = pulseScale
                            scaleY = pulseScale
                            rotationZ = haloRotation
                        }
                        .clip(CircleShape)
                        .background(
                            Brush.sweepGradient(
                                listOf(NeonEmber, GoldAccent, CyberCyan, NeonEmber)
                            )
                        )
                )
                // Inner core button
                Surface(
                    shape = CircleShape,
                    color = BgObsidian,
                    border = BorderStroke(2.dp, NeonEmber),
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .clickable { expanded = true }
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "Open Free Floating Subject AI",
                            tint = NeonEmber,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "AI",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = NeonEmber
                        )
                    }
                }
            }
        }
    }
}
