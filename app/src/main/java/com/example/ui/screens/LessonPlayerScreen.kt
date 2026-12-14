package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.audio.AudioPlaybackState
import com.example.data.AcademyCurriculum
import com.example.data.LanguageOption
import com.example.data.LocalizedAcademyModule
import com.example.data.LocalizedUiStrings
import com.example.data.TrainingProgress
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.ImperialNavy
import com.example.ui.theme.MidnightObsidian
import com.example.ui.theme.ProsperityEmerald
import com.example.ui.theme.PureWhite
import com.example.ui.theme.WarmGoldGlow
import com.example.viewmodel.LessonTranslationState

private enum class StudioTab { AUDIO_LESSON, INTERACTIVE_QUIZ }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LessonPlayerScreen(
    moduleId: String,
    activeLanguage: LanguageOption,
    uiStrings: LocalizedUiStrings,
    lessonState: LessonTranslationState,
    existingProgress: TrainingProgress?,
    audioState: AudioPlaybackState,
    onLoadModule: (String) -> Unit,
    onPlayLesson: (String, List<String>, String, Int) -> Unit,
    onStopAudio: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSubmitQuizResult: (String, Int, Int) -> Unit,
    onOpenLanguagePicker: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler {
        onStopAudio()
        onBack()
    }

    LaunchedEffect(moduleId, activeLanguage.code) {
        onLoadModule(moduleId)
    }

    DisposableEffect(Unit) {
        onDispose { onStopAudio() }
    }

    var activeTab by remember(moduleId) { mutableStateOf(StudioTab.AUDIO_LESSON) }
    val baseModule = remember(moduleId) { AcademyCurriculum.findModule(moduleId) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = uiStrings.academyTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = PureWhite
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            onStopAudio()
                            onBack()
                        },
                        modifier = Modifier.testTag("lesson_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Academy",
                            tint = PureWhite
                        )
                    }
                },
                actions = {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = PureWhite.copy(alpha = 0.16f),
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .clickable {
                                onStopAudio()
                                onOpenLanguagePicker()
                            }
                            .testTag("lesson_language_switch")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Language,
                                contentDescription = uiStrings.switchLanguage,
                                tint = WarmGoldGlow,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = activeLanguage.nativeName,
                                style = MaterialTheme.typography.labelMedium,
                                color = PureWhite
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ImperialNavy)
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            when (lessonState) {
                is LessonTranslationState.Idle,
                is LessonTranslationState.Loading -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(color = ChampagneGold)
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = "${uiStrings.translatingLabel}\n${activeLanguage.displayLabel}",
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
                is LessonTranslationState.Error -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = lessonState.message,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = { onLoadModule(moduleId) }) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Retry")
                        }
                    }
                }
                is LessonTranslationState.Ready -> {
                    val localized = lessonState.localized
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 680.dp)
                    ) {
                        // Mode Tabs: Audio Lesson vs Interactive Quiz
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (activeTab == StudioTab.AUDIO_LESSON) ImperialNavy else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .clickable { activeTab = StudioTab.AUDIO_LESSON }
                                    .testTag("tab_audio_lesson")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Headphones,
                                        contentDescription = null,
                                        tint = if (activeTab == StudioTab.AUDIO_LESSON) ChampagneGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = uiStrings.listenAudio,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (activeTab == StudioTab.AUDIO_LESSON) PureWhite else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (activeTab == StudioTab.INTERACTIVE_QUIZ) ImperialNavy else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .clickable {
                                        onStopAudio()
                                        activeTab = StudioTab.INTERACTIVE_QUIZ
                                    }
                                    .testTag("tab_interactive_quiz")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Quiz,
                                        contentDescription = null,
                                        tint = if (activeTab == StudioTab.INTERACTIVE_QUIZ) ChampagneGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Quiz (${localized.quizQuestions.size})",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (activeTab == StudioTab.INTERACTIVE_QUIZ) PureWhite else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (activeTab == StudioTab.AUDIO_LESSON) {
                            AudioLessonPane(
                                localized = localized,
                                activeLanguage = activeLanguage,
                                uiStrings = uiStrings,
                                xpReward = baseModule?.xpReward ?: 150,
                                audioState = audioState,
                                savedAudioPercent = (existingProgress?.audioProgressPercent ?: 0L).toInt(),
                                onPlay = { startIdx ->
                                    onPlayLesson(
                                        moduleId,
                                        localized.audioScriptSentences,
                                        activeLanguage.ttsTag,
                                        startIdx
                                    )
                                },
                                onStop = onStopAudio,
                                onSetSpeed = onSetSpeed,
                                onStartQuiz = {
                                    onStopAudio()
                                    activeTab = StudioTab.INTERACTIVE_QUIZ
                                }
                            )
                        } else {
                            InteractiveQuizPane(
                                localized = localized,
                                uiStrings = uiStrings,
                                xpReward = baseModule?.xpReward ?: 150,
                                onQuizCompleted = { scorePercent ->
                                    val audioPct = maxOf(
                                        audioState.progressPercent,
                                        (existingProgress?.audioProgressPercent ?: 0L).toInt()
                                    )
                                    onSubmitQuizResult(moduleId, scorePercent, audioPct)
                                },
                                onBackToAcademy = onBack
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioLessonPane(
    localized: LocalizedAcademyModule,
    activeLanguage: LanguageOption,
    uiStrings: LocalizedUiStrings,
    xpReward: Int,
    audioState: AudioPlaybackState,
    savedAudioPercent: Int,
    onPlay: (Int) -> Unit,
    onStop: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    onStartQuiz: () -> Unit
) {
    val isPlayingThisModule = audioState.playing && audioState.activeModuleId == localized.moduleId
    val displayPercent = maxOf(
        if (audioState.activeModuleId == localized.moduleId) audioState.progressPercent else 0,
        savedAudioPercent
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Lesson Title & Audio Console
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = ImperialNavy)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(ImperialNavy, MidnightObsidian)))
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "${localized.categoryLabel.uppercase()} • ${activeLanguage.displayLabel} • +$xpReward XP",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarmGoldGlow
                    )
                    Text(
                        text = localized.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = PureWhite
                    )
                    Text(
                        text = localized.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD6E3F3)
                    )

                    // Audio Progress Bar
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(
                            progress = { (displayPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50)),
                            color = ChampagneGold,
                            trackColor = PureWhite.copy(alpha = 0.2f)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = uiStrings.audioLessonHeader,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFCBD5E1)
                            )
                            Text(
                                text = "$displayPercent%",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmGoldGlow
                            )
                        }
                    }

                    // Play / Stop + Speed Chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Button(
                            onClick = {
                                if (isPlayingThisModule) onStop()
                                else onPlay(0)
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ChampagneGold,
                                contentColor = MidnightObsidian
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("lesson_play_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (isPlayingThisModule) Icons.Default.Stop else Icons.Default.PlayArrow,
                                contentDescription = if (isPlayingThisModule) "Stop audio" else "Play audio"
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isPlayingThisModule) "Stop" else uiStrings.listenAudio,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(0.85f to "0.85x", 1.0f to "1.0x", 1.25f to "1.25x").forEach { (rate, label) ->
                                val selected = kotlin.math.abs(audioState.speechRate - rate) < 0.05f
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSetSpeed(rate) },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }

                    if (audioState.voiceStatusMessage != null) {
                        Text(
                            text = audioState.voiceStatusMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmGoldGlow
                        )
                    }
                }
            }
        }

        // Interactive Synchronized Transcript (tap any paragraph to play from there)
        item {
            Text(
                text = "${uiStrings.audioLessonHeader} (${activeLanguage.nativeName})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        itemsIndexed(localized.audioScriptSentences) { index, sentence ->
            val isHighlighted = isPlayingThisModule && audioState.currentSentenceIndex == index
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isHighlighted) {
                    ChampagneGold.copy(alpha = 0.20f)
                } else {
                    MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(
                    width = if (isHighlighted) 1.5.dp else 1.dp,
                    color = if (isHighlighted) ChampagneGold else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onPlay(index) }
                    .testTag("lesson_sentence_$index")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isHighlighted) ChampagneGold else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isHighlighted) MidnightObsidian else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = sentence,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (isHighlighted) FontWeight.SemiBold else FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Key Takeaways
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = uiStrings.keyTakeawaysHeader,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    localized.keyTakeaways.forEach { point ->
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = ProsperityEmerald,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = point,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }

        // CTA to Start Interactive Quiz
        item {
            Button(
                onClick = onStartQuiz,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ImperialNavy,
                    contentColor = PureWhite
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("start_quiz_cta_button")
            ) {
                Icon(Icons.Default.Quiz, contentDescription = null, tint = ChampagneGold)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = uiStrings.startQuizButton,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun InteractiveQuizPane(
    localized: LocalizedAcademyModule,
    uiStrings: LocalizedUiStrings,
    xpReward: Int,
    onQuizCompleted: (Int) -> Unit,
    onBackToAcademy: () -> Unit
) {
    val questions = localized.quizQuestions
    var currentIndex by remember(localized.moduleId) { mutableIntStateOf(0) }
    var selectedOption by remember(localized.moduleId, currentIndex) { mutableIntStateOf(-1) }
    var answerSubmitted by remember(localized.moduleId, currentIndex) { mutableStateOf(false) }
    var correctCount by remember(localized.moduleId) { mutableIntStateOf(0) }
    var finished by remember(localized.moduleId) { mutableStateOf(false) }

    if (questions.isEmpty()) return

    if (finished) {
        val scorePercent = ((correctCount.toFloat() / questions.size.toFloat()) * 100f).toInt()
        val passed = scorePercent >= 75

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = CircleShape,
                color = if (passed) EmeraldContainer else ChampagneGold.copy(alpha = 0.2f),
                modifier = Modifier.size(88.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.EmojiEvents,
                        contentDescription = null,
                        tint = if (passed) ProsperityEmerald else ChampagneGold,
                        modifier = Modifier.size(46.dp)
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = if (passed) uiStrings.quizPassedTitle else uiStrings.quizTryAgainTitle,
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "$scorePercent% ($correctCount / ${questions.size})",
                style = MaterialTheme.typography.displaySmall,
                color = if (passed) ProsperityEmerald else ChampagneGold
            )
            if (passed) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "+$xpReward ${uiStrings.xpLabel}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Spacer(Modifier.height(28.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        currentIndex = 0
                        selectedOption = -1
                        answerSubmitted = false
                        correctCount = 0
                        finished = false
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("quiz_retake_button")
                ) {
                    Text(uiStrings.retakeQuiz)
                }
                Button(
                    onClick = onBackToAcademy,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ImperialNavy, contentColor = PureWhite),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("quiz_done_button")
                ) {
                    Text(uiStrings.navAcademy)
                }
            }
        }
        return
    }

    val question = questions[currentIndex]

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Question ${currentIndex + 1} / ${questions.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
                LinearProgressIndicator(
                    progress = { (currentIndex + 1).toFloat() / questions.size.toFloat() },
                    modifier = Modifier
                        .width(140.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(50)),
                    color = ChampagneGold
                )
            }
        }

        item {
            Text(
                text = question.prompt,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        itemsIndexed(question.options) { idx, optionText ->
            val isSelected = selectedOption == idx
            val isCorrect = idx == question.correctIndex
            val bgColor = when {
                answerSubmitted && isCorrect -> EmeraldContainer
                answerSubmitted && isSelected && !isCorrect -> CoralContainer
                isSelected -> MaterialTheme.colorScheme.primaryContainer
                else -> MaterialTheme.colorScheme.surface
            }
            val borderColor = when {
                answerSubmitted && isCorrect -> ProsperityEmerald
                answerSubmitted && isSelected && !isCorrect -> CoralError
                isSelected -> ChampagneGold
                else -> MaterialTheme.colorScheme.outline
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = bgColor,
                border = BorderStroke(1.5.dp, borderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !answerSubmitted) { selectedOption = idx }
                    .testTag("quiz_option_$idx")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${('A' + idx)}.",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = optionText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    if (answerSubmitted && isCorrect) {
                        Icon(Icons.Default.CheckCircle, contentDescription = "Correct", tint = ProsperityEmerald)
                    } else if (answerSubmitted && isSelected && !isCorrect) {
                        Icon(Icons.Default.Close, contentDescription = "Incorrect", tint = CoralError)
                    }
                }
            }
        }

        if (answerSubmitted) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = question.explanation,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = {
                    if (!answerSubmitted) {
                        if (selectedOption == question.correctIndex) {
                            correctCount += 1
                        }
                        answerSubmitted = true
                    } else if (currentIndex < questions.lastIndex) {
                        currentIndex += 1
                        selectedOption = -1
                        answerSubmitted = false
                    } else {
                        val scorePercent = ((correctCount.toFloat() / questions.size.toFloat()) * 100f).toInt()
                        finished = true
                        onQuizCompleted(scorePercent)
                    }
                },
                enabled = selectedOption >= 0,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ImperialNavy, contentColor = PureWhite),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("quiz_primary_action_button")
            ) {
                Text(
                    text = when {
                        !answerSubmitted -> uiStrings.submitAnswerButton
                        currentIndex < questions.lastIndex -> uiStrings.nextQuestionButton
                        else -> uiStrings.finishQuizButton
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
