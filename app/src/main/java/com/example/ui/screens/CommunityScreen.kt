package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CommunityMessage
import com.example.data.CountryLanguageCatalog
import com.example.data.LanguageOption
import com.example.data.LocalizedUiStrings
import com.example.data.SpcChannel
import com.example.ui.components.LanguagePickerSheet
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ImperialNavy
import com.example.ui.theme.MidnightObsidian
import com.example.ui.theme.PureWhite
import com.example.ui.theme.WarmGoldGlow
import com.example.viewmodel.InterpreterUiState
import com.example.viewmodel.UiState
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun CommunityScreen(
    currentUserId: String,
    selectedChannel: SpcChannel,
    messagesState: UiState<List<CommunityMessage>>,
    translatedMessages: Map<String, String>,
    isTranslatingChat: Boolean,
    activeLanguage: LanguageOption,
    uiStrings: LocalizedUiStrings,
    interpreterState: InterpreterUiState,
    onSelectChannel: (SpcChannel) -> Unit,
    onSendMessage: (String) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onSpeakText: (String, String) -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onTranslatePhrase: (String, LanguageOption) -> Unit,
    onResetInterpreter: () -> Unit
) {
    var draftMessage by remember { mutableStateOf("") }
    var showInterpreterSheet by remember { mutableStateOf(false) }
    val showOriginalByMsgId = remember { mutableStateMapOf<String, Boolean>() }
    val listState = rememberLazyListState()

    val messages = (messagesState as? UiState.Success)?.data.orEmpty()

    LaunchedEffect(messages.size, selectedChannel) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    fun channelTitle(channel: SpcChannel): String = when (channel) {
        SpcChannel.GLOBAL_LOUNGE -> uiStrings.channelGlobal
        SpcChannel.HOSPITALITY_TRAVEL -> uiStrings.channelHospitality
        SpcChannel.BUSINESS_ACADEMY -> uiStrings.channelAcademy
        SpcChannel.WELLNESS_RETREATS -> uiStrings.channelWellness
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            // Top Header with Live Translation Controls
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.linearGradient(listOf(ImperialNavy, MidnightObsidian)))
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = uiStrings.navCommunity,
                                style = MaterialTheme.typography.headlineSmall,
                                color = PureWhite
                            )
                            Text(
                                text = uiStrings.communitySubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFCBD5E1),
                                maxLines = 2
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ChampagneGold,
                            modifier = Modifier
                                .clickable { showInterpreterSheet = true }
                                .testTag("open_live_interpreter_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.RecordVoiceOver,
                                    contentDescription = uiStrings.liveInterpreterTitle,
                                    tint = MidnightObsidian,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "AI",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MidnightObsidian,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Active Translation Indicator Bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = PureWhite.copy(alpha = 0.14f),
                            modifier = Modifier
                                .clickable { onOpenLanguagePicker() }
                                .testTag("chat_language_switcher")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Translate,
                                    contentDescription = null,
                                    tint = WarmGoldGlow,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Auto-translate → ${activeLanguage.displayLabel}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PureWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (isTranslatingChat) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    color = WarmGoldGlow,
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = uiStrings.translatingLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarmGoldGlow
                                )
                            }
                        }
                    }

                    // Channel Selector Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SpcChannel.entries.forEach { channel ->
                            val selected = channel == selectedChannel
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectChannel(channel) },
                                label = {
                                    Text(
                                        text = channelTitle(channel),
                                        maxLines = 1
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = PureWhite.copy(alpha = 0.10f),
                                    labelColor = PureWhite.copy(alpha = 0.85f),
                                    selectedContainerColor = ChampagneGold,
                                    selectedLabelColor = MidnightObsidian
                                ),
                                border = null,
                                modifier = Modifier.testTag("channel_chip_${channel.id}")
                            )
                        }
                    }
                }
            }

            // Messages Body
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (messagesState) {
                    is UiState.Loading -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = ChampagneGold)
                        }
                    }
                    is UiState.Error -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = messagesState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                    is UiState.Success -> {
                        if (messages.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = ChampagneGold.copy(alpha = 0.16f),
                                    modifier = Modifier.size(64.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Forum,
                                            contentDescription = null,
                                            tint = ChampagneGold,
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    text = channelTitle(selectedChannel),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = uiStrings.emptyChatPrompt,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(messages, key = { it.id.ifBlank { "${it.senderId}_${it.originalText.hashCode()}" } }) { msg ->
                                    val isOwn = msg.senderId == currentUserId
                                    val translationKey = "${msg.id}_${activeLanguage.code}"
                                    val translatedText = translatedMessages[translationKey]
                                    val isDifferentLanguage = !msg.sourceLanguageCode.equals(activeLanguage.code, ignoreCase = true)
                                    val showingOriginal = showOriginalByMsgId[msg.id] == true
                                    val displayedText = if (isDifferentLanguage && !showingOriginal && !translatedText.isNullOrBlank()) {
                                        translatedText
                                    } else {
                                        msg.originalText
                                    }
                                    val speakLangTag = if (isDifferentLanguage && !showingOriginal && !translatedText.isNullOrBlank()) {
                                        activeLanguage.ttsTag
                                    } else {
                                        CountryLanguageCatalog.findLanguageByCode(msg.sourceLanguageCode).ttsTag
                                    }

                                    CommunityMessageBubble(
                                        message = msg,
                                        isOwn = isOwn,
                                        displayedText = displayedText,
                                        hasTranslation = isDifferentLanguage && !translatedText.isNullOrBlank(),
                                        isPendingTranslation = isDifferentLanguage && translatedText.isNullOrBlank(),
                                        showingOriginal = showingOriginal,
                                        activeLanguage = activeLanguage,
                                        uiStrings = uiStrings,
                                        onToggleOriginal = {
                                            showOriginalByMsgId[msg.id] = !showingOriginal
                                        },
                                        onListen = { onSpeakText(displayedText, speakLangTag) },
                                        onDelete = { onDeleteMessage(msg.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Composer Bar
            Surface(
                tonalElevation = 4.dp,
                shadowElevation = 6.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = draftMessage,
                        onValueChange = { if (it.length <= 1500) draftMessage = it },
                        placeholder = {
                            Text(
                                text = "${uiStrings.chatInputPlaceholder} (${activeLanguage.nativeName})",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        maxLines = 3,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input")
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = CircleShape,
                        color = if (draftMessage.isNotBlank()) ImperialNavy else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(48.dp)
                    ) {
                        IconButton(
                            onClick = {
                                val text = draftMessage.trim()
                                if (text.isNotEmpty()) {
                                    onSendMessage(text)
                                    draftMessage = ""
                                }
                            },
                            enabled = draftMessage.isNotBlank(),
                            modifier = Modifier.testTag("chat_send_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = uiStrings.sendButton,
                                tint = if (draftMessage.isNotBlank()) ChampagneGold else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showInterpreterSheet) {
        LivePhraseInterpreterSheet(
            uiStrings = uiStrings,
            defaultTargetLanguage = activeLanguage,
            interpreterState = interpreterState,
            onTranslate = onTranslatePhrase,
            onSpeak = onSpeakText,
            onDismiss = {
                showInterpreterSheet = false
                onResetInterpreter()
            }
        )
    }
}

@Composable
private fun CommunityMessageBubble(
    message: CommunityMessage,
    isOwn: Boolean,
    displayedText: String,
    hasTranslation: Boolean,
    isPendingTranslation: Boolean,
    showingOriginal: Boolean,
    activeLanguage: LanguageOption,
    uiStrings: LocalizedUiStrings,
    onToggleOriginal: () -> Unit,
    onListen: () -> Unit,
    onDelete: () -> Unit
) {
    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val timeLabel = remember(message.createdAt) {
        message.createdAt?.toDate()?.let { timeFormatter.format(it) } ?: ""
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isOwn) Alignment.End else Alignment.Start
    ) {
        // Sender Identity & Country Flag
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            Text(
                text = "${message.senderCountryFlag} ${message.senderName}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "• ${message.senderCountry}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (timeLabel.isNotBlank()) {
                Text(
                    text = timeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isOwn) 18.dp else 4.dp,
                bottomEnd = if (isOwn) 4.dp else 18.dp
            ),
            color = if (isOwn) ImperialNavy else MaterialTheme.colorScheme.surface,
            border = if (isOwn) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
            tonalElevation = if (isOwn) 0.dp else 1.dp,
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                // Language Translation Badge
                if (hasTranslation || isPendingTranslation) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Translate,
                            contentDescription = null,
                            tint = if (isOwn) WarmGoldGlow else MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (isPendingTranslation) {
                                "${message.sourceLanguageName} → ${uiStrings.translatingLabel}"
                            } else if (showingOriginal) {
                                message.sourceLanguageName
                            } else {
                                "${message.sourceLanguageName} → ${activeLanguage.nativeName}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOwn) WarmGoldGlow else MaterialTheme.colorScheme.secondary
                        )
                    }
                }

                Text(
                    text = displayedText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isOwn) PureWhite else MaterialTheme.colorScheme.onSurface
                )

                Spacer(Modifier.height(6.dp))

                // Footer actions: Listen in local audio, toggle original, delete own
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isOwn) PureWhite.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .clickable { onListen() }
                            .testTag("chat_listen_${message.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = uiStrings.listenAudio,
                                tint = if (isOwn) WarmGoldGlow else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = uiStrings.listenAudio,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isOwn) PureWhite else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    if (hasTranslation) {
                        Text(
                            text = if (showingOriginal) uiStrings.showTranslated else uiStrings.showOriginal,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOwn) WarmGoldGlow else MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier
                                .clickable { onToggleOriginal() }
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                        )
                    }

                    if (isOwn && message.id.isNotBlank()) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete message",
                            tint = PureWhite.copy(alpha = 0.65f),
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { onDelete() }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LivePhraseInterpreterSheet(
    uiStrings: LocalizedUiStrings,
    defaultTargetLanguage: LanguageOption,
    interpreterState: InterpreterUiState,
    onTranslate: (String, LanguageOption) -> Unit,
    onSpeak: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var inputPhrase by remember { mutableStateOf("") }
    var targetLanguage by remember {
        mutableStateOf(
            if (defaultTargetLanguage.code == "en") CountryLanguageCatalog.findLanguageByCode("vi")
            else CountryLanguageCatalog.findLanguageByCode("en")
        )
    }
    var showTargetPicker by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.RecordVoiceOver,
                    contentDescription = null,
                    tint = ChampagneGold,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = uiStrings.liveInterpreterTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = uiStrings.liveInterpreterSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showTargetPicker = true }
                    .testTag("interpreter_target_lang_picker")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Language, contentDescription = null, tint = ChampagneGold)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Translate to: ${targetLanguage.displayLabel}",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                    Text(
                        text = uiStrings.switchLanguage,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            OutlinedTextField(
                value = inputPhrase,
                onValueChange = { if (it.length <= 400) inputPhrase = it },
                placeholder = { Text("Type any greeting, travel question, or club introduction...") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("interpreter_phrase_input")
            )

            Button(
                onClick = { onTranslate(inputPhrase, targetLanguage) },
                enabled = inputPhrase.isNotBlank() && interpreterState !is InterpreterUiState.Loading,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ImperialNavy, contentColor = PureWhite),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("interpreter_translate_button")
            ) {
                if (interpreterState is InterpreterUiState.Loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = ChampagneGold,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(Icons.Default.Translate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Translate Now")
                }
            }

            when (interpreterState) {
                is InterpreterUiState.Success -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, ChampagneGold)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = interpreterState.result.translatedText,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            if (interpreterState.result.pronunciationHint.isNotBlank()) {
                                Text(
                                    text = interpreterState.result.pronunciationHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(
                                onClick = {
                                    onSpeak(
                                        interpreterState.result.translatedText,
                                        interpreterState.result.targetLanguage.ttsTag
                                    )
                                },
                                modifier = Modifier.testTag("interpreter_speak_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("${uiStrings.listenAudio} (${interpreterState.result.targetLanguage.nativeName})")
                            }
                        }
                    }
                }
                is InterpreterUiState.Error -> {
                    Text(
                        text = interpreterState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                else -> Unit
            }
        }
    }

    if (showTargetPicker) {
        LanguagePickerSheet(
            selectedLanguage = targetLanguage,
            title = "Interpreter Target Language",
            onSelect = { targetLanguage = it },
            onDismiss = { showTargetPicker = false }
        )
    }
}
