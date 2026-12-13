package com.nishant.cleanerpro.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nishant.cleanerpro.domain.model.IndexedFileItem
import com.nishant.cleanerpro.engine.AiChatTurn
import com.nishant.cleanerpro.engine.FormatUtils
import com.nishant.cleanerpro.ui.CleanerUiState
import com.nishant.cleanerpro.ui.components.FileThumbnailTile
import com.nishant.cleanerpro.ui.components.GlassActionButton
import com.nishant.cleanerpro.ui.components.GlassCard
import com.nishant.cleanerpro.ui.theme.LocalGlassTokens

private val QuickPrompts = listOf(
  "What can I safely delete right now?",
  "Find large videos over 50 MB",
  "Find WhatsApp files from last month",
  "Which APK installers can I remove?"
)

@Composable
fun AiAssistantScreen(
  state: CleanerUiState,
  isExpandedWidth: Boolean,
  onSendMessage: (String) -> Unit,
  onRetryLast: () -> Unit,
  onClearChat: () -> Unit,
  onQuickCleanSafe: () -> Unit,
  onStartDeepScan: () -> Unit,
  onOpenCleanCategory: (String) -> Unit,
  onPreviewItem: (IndexedFileItem) -> Unit,
  modifier: Modifier = Modifier
) {
  val glass = LocalGlassTokens.current
  val haptics = state.settings.hapticsEnabled
  val reduceMotion = state.settings.reduceMotion

  var inputText by rememberSaveable { mutableStateOf("") }
  val listState = rememberLazyListState()

  LaunchedEffect(state.aiMessages.size, state.aiStreamingText) {
    val totalItems = state.aiMessages.size + if (state.aiIsStreaming) 1 else 0
    if (totalItems > 0) {
      listState.animateScrollToItem((totalItems).coerceAtLeast(0))
    }
  }

  val safeBytes = state.safeCandidates.sumOf { it.sizeBytes }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = if (isExpandedWidth) 1040.dp else 620.dp)
        .fillMaxSize()
        .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.weight(1f)
        ) {
          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(CircleShape)
              .background(
                Brush.linearGradient(listOf(glass.accentMint, glass.accentSky, glass.accentLavender))
              ),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Rounded.AutoAwesome,
              contentDescription = "AI Assistant",
              tint = Color.White,
              modifier = Modifier.size(20.dp)
            )
          }
          Column {
            Text(
              text = "AI Storage Assistant",
              style = MaterialTheme.typography.titleLarge,
              color = glass.textPrimary
            )
            Text(
              text = "${FormatUtils.formatStorageBytes(state.freeStorageBytes)} free of ${FormatUtils.formatStorageBytes(state.totalStorageBytes)}",
              style = MaterialTheme.typography.bodySmall,
              color = glass.accentBlue,
              fontWeight = FontWeight.Medium
            )
          }
        }
        if (state.aiMessages.isNotEmpty()) {
          IconButton(onClick = onClearChat) {
            Icon(
              imageVector = Icons.Outlined.DeleteSweep,
              contentDescription = "Reset chat",
              tint = glass.textSecondary
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Quick in-app action strip grounded in real scan telemetry
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.safeCandidates.isNotEmpty()) {
          item {
            FilterChip(
              selected = true,
              onClick = onQuickCleanSafe,
              leadingIcon = { Icon(Icons.Outlined.Bolt, contentDescription = null, modifier = Modifier.size(16.dp)) },
              label = { Text("Quick Clean ${FormatUtils.formatBytes(safeBytes)}") }
            )
          }
        }
        item {
          FilterChip(
            selected = false,
            onClick = onStartDeepScan,
            leadingIcon = { Icon(Icons.Outlined.SdStorage, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = { Text(if (state.latestSession == null) "Run Deep Scan" else "Re-scan Device") }
          )
        }
        item {
          FilterChip(
            selected = false,
            onClick = { onOpenCleanCategory("TOP_PICKS") },
            label = { Text("Top Picks (${state.topPriorityPicks.size})") }
          )
        }
        item {
          FilterChip(
            selected = false,
            onClick = { onOpenCleanCategory("LARGE_FILES") },
            label = { Text("Large (${state.largeFiles.size})") }
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      if (state.nlSearchResults.isNotEmpty()) {
        Text(
          text = "Matching Files on Device (${state.nlSearchResults.size})",
          style = MaterialTheme.typography.labelLarge,
          color = glass.accentBlue
        )
        Spacer(modifier = Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(state.nlSearchResults.take(12), key = { "nl_${it.uniqueKey}" }) { item ->
            GlassCard(
              onClick = { onPreviewItem(item) },
              hapticsEnabled = haptics,
              reduceMotion = reduceMotion,
              contentPadding = PaddingValues(10.dp),
              modifier = Modifier.widthIn(max = 200.dp)
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                FileThumbnailTile(item = item, size = 38.dp)
                Column {
                  Text(
                    text = item.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  Text(
                    text = FormatUtils.formatBytes(item.sizeBytes),
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.accentMint
                  )
                }
              }
            }
          }
        }
        Spacer(modifier = Modifier.height(10.dp))
      }

      // Chat Messages
      LazyColumn(
        state = listState,
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 4.dp)
      ) {
        if (state.aiMessages.isEmpty() && !state.aiIsStreaming) {
          item {
            GlassCard(
              elevated = true,
              hapticsEnabled = haptics,
              reduceMotion = reduceMotion,
              modifier = Modifier.fillMaxWidth()
            ) {
              val displayName = state.settings.profileName.ifBlank { "there" }
              Text(
                text = "Hi $displayName! Ask me anything about your storage.",
                style = MaterialTheme.typography.titleMedium,
                color = glass.textPrimary
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = "I analyze your real device storage, temp clutter, screenshots, duplicates, and heavy apps to recommend safe cleanup steps.",
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
              )
              Spacer(modifier = Modifier.height(12.dp))
              QuickPrompts.forEach { prompt ->
                GlassActionButton(
                  text = prompt,
                  isPrimary = false,
                  hapticsEnabled = haptics,
                  reduceMotion = reduceMotion,
                  onClick = { onSendMessage(prompt) },
                  modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                )
              }
            }
          }
        }

        items(state.aiMessages, key = { it.id }) { turn ->
          AiChatBubble(
            turn = turn,
            onRetry = if (turn.isError) onRetryLast else null
          )
        }

        if (state.aiIsStreaming) {
          item {
            GlassCard(
              hapticsEnabled = false,
              reduceMotion = reduceMotion,
              modifier = Modifier.fillMaxWidth(0.92f)
            ) {
              if (state.aiStreamingText.isBlank()) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = glass.accentBlue
                  )
                  Text(
                    text = "Analyzing your device storage…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.textSecondary
                  )
                }
              } else {
                Text(
                  text = state.aiStreamingText,
                  style = MaterialTheme.typography.bodyMedium,
                  color = glass.textPrimary
                )
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Composer Row (with space above floating nav on compact screens)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = if (isExpandedWidth) 8.dp else 84.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        OutlinedTextField(
          value = inputText,
          onValueChange = { inputText = it },
          placeholder = { Text("Ask about storage, temp junk, big files…") },
          maxLines = 3,
          shape = RoundedCornerShape(24.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = glass.glassCard,
            unfocusedContainerColor = glass.glassCard,
            focusedBorderColor = glass.accentBlue,
            unfocusedBorderColor = glass.hairline
          ),
          modifier = Modifier.weight(1f).testTag("ai_chat_input")
        )
        Box(
          modifier = Modifier
            .size(50.dp)
            .clip(CircleShape)
            .background(
              if (inputText.isNotBlank() && !state.aiIsStreaming) glass.accentBlue else glass.surfaceSoft
            ),
          contentAlignment = Alignment.Center
        ) {
          IconButton(
            enabled = inputText.isNotBlank() && !state.aiIsStreaming,
            onClick = {
              val msg = inputText.trim()
              if (msg.isNotEmpty()) {
                inputText = ""
                onSendMessage(msg)
              }
            },
            modifier = Modifier.testTag("ai_send_button")
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.Send,
              contentDescription = "Send question",
              tint = if (inputText.isNotBlank() && !state.aiIsStreaming) Color.White else glass.textTertiary
            )
          }
        }
      }
    }
  }
}

@Composable
private fun AiChatBubble(
  turn: AiChatTurn,
  onRetry: (() -> Unit)?
) {
  val glass = LocalGlassTokens.current
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = if (turn.isUser) Arrangement.End else Arrangement.Start
  ) {
    GlassCard(
      elevated = !turn.isUser && !turn.isError,
      selected = turn.isUser,
      contentPadding = PaddingValues(14.dp),
      modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(if (turn.isUser) 0.84f else 0.94f)
    ) {
      Text(
        text = if (turn.isUser) "You" else if (turn.isError) "Connection Notice" else "Cleaner AI",
        style = MaterialTheme.typography.labelMedium,
        color = when {
          turn.isError -> glass.dangerRed
          turn.isUser -> glass.accentBlue
          else -> glass.accentMint
        },
        fontWeight = FontWeight.SemiBold
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = turn.text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (turn.isError) glass.dangerRed else glass.textPrimary
      )
      if (onRetry != null) {
        Spacer(modifier = Modifier.height(8.dp))
        GlassActionButton(
          text = "Retry",
          icon = Icons.Outlined.Refresh,
          isPrimary = false,
          onClick = onRetry
        )
      }
    }
  }
}
