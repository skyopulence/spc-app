package com.example.ui.guardian

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.CountryLanguageCatalog
import com.example.data.LanguageOption
import com.example.data.QuickTranslationResult
import com.example.guardian.GuardianAiUiState
import com.example.guardian.GuardianCommunityPost
import com.example.guardian.GuardianConsentSettings
import com.example.guardian.GuardianSpeechRecognizer
import com.example.guardian.VerifiedEmergencyCatalog
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.GuardianRoyalGold
import com.example.ui.theme.GuardianRoyalNavy
import com.example.ui.theme.ProsperityEmerald
import com.example.ui.theme.PureWhite
import com.example.ui.theme.WarmGoldGlow

@Composable
fun GuardianTranslatorSection(
    activeLanguage: LanguageOption,
    isOnline: Boolean,
    translatorState: GuardianAiUiState<QuickTranslationResult>,
    onTranslate: (text: String, targetLang: LanguageOption) -> Unit,
    onSpeakText: (text: String, ttsTag: String) -> Unit,
    onSavePhraseOffline: (QuickTranslationResult) -> Unit
) {
    val context = LocalContext.current
    val speechRecognizer = remember(context) { GuardianSpeechRecognizer(context) }
    val speechState by speechRecognizer.state.collectAsStateWithLifecycle()

    DisposableEffect(speechRecognizer) {
        onDispose { speechRecognizer.stopListening() }
    }

    var inputText by rememberSaveable { mutableStateOf("") }
    var targetCode by rememberSaveable { mutableStateOf("vi") }
    var showOriginal by rememberSaveable { mutableStateOf(true) }

    val priorityLanguages = remember {
        VerifiedEmergencyCatalog.priorityLanguageCodes.map { CountryLanguageCatalog.findLanguageByCode(it) }
    }
    val selectedTarget = remember(targetCode) { CountryLanguageCatalog.findLanguageByCode(targetCode) }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            speechRecognizer.startListening(activeLanguage.ttsTag) { recognized ->
                inputText = recognized
                onTranslate(recognized, selectedTarget)
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = GuardianRoyalNavy,
            border = BorderStroke(1.5.dp, GuardianRoyalGold),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Translate, contentDescription = null, tint = GuardianRoyalGold)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Global AI Voice & Text Translator",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = PureWhite
                        )
                        Text(
                            text = "Hindi, English, Vietnamese, Thai, Filipino, Indonesian, Chinese, Korean, Japanese, Malay & 30+ more",
                            style = MaterialTheme.typography.bodySmall,
                            color = WarmGoldGlow
                        )
                    }
                }

                // Target Language Quick Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    priorityLanguages.forEach { lang ->
                        FilterChip(
                            selected = lang.code == targetCode,
                            onClick = { targetCode = lang.code },
                            label = { Text(lang.englishName) }
                        )
                    }
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    label = { Text("Type or speak in ${activeLanguage.englishName}", color = WarmGoldGlow) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("guardian_translator_input")
                )

                if (speechState.errorMessage != null) {
                    Text(
                        text = speechState.errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = WarmGoldGlow
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (speechState.listening) {
                                speechRecognizer.stopListening()
                            } else {
                                val hasMic = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasMic) {
                                    speechRecognizer.startListening(activeLanguage.ttsTag) { recognized ->
                                        inputText = recognized
                                        onTranslate(recognized, selectedTarget)
                                    }
                                } else {
                                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        border = BorderStroke(1.dp, GuardianRoyalGold),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = WarmGoldGlow),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("guardian_voice_input_button")
                    ) {
                        Icon(
                            imageVector = if (speechState.listening) Icons.Default.MicOff else Icons.Default.Mic,
                            contentDescription = "Voice input"
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (speechState.listening) "Listening..." else "Speak")
                    }

                    Button(
                        onClick = { onTranslate(inputText, selectedTarget) },
                        enabled = inputText.isNotBlank() && translatorState !is GuardianAiUiState.Loading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GuardianRoyalGold,
                            contentColor = GuardianRoyalNavy
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("guardian_translate_button")
                    ) {
                        Icon(Icons.Default.Translate, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Translate", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        when (translatorState) {
            is GuardianAiUiState.Loading -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = GuardianRoyalGold)
                    Spacer(Modifier.width(10.dp))
                    Text("Translating into ${selectedTarget.displayLabel}...")
                }
            }
            is GuardianAiUiState.Error -> {
                GuardianWarningBanner(
                    icon = Icons.Default.Translate,
                    title = if (!isOnline) "Offline Translation Notice" else "Translation Error",
                    body = translatorState.message
                )
            }
            is GuardianAiUiState.Success -> {
                val res = translatorState.data
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.5.dp, GuardianRoyalGold),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = res.targetLanguage.displayLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = GuardianRoyalNavy
                            )
                            TextButton(onClick = { showOriginal = !showOriginal }) {
                                Text(if (showOriginal) "Hide Original" else "View Original")
                            }
                        }

                        Text(
                            text = res.translatedText,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )

                        if (res.pronunciationHint.isNotBlank()) {
                            Text(
                                text = "Pronunciation: ${res.pronunciationHint}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (showOriginal) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Original: ${res.originalText}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onSpeakText(res.translatedText, res.targetLanguage.ttsTag) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GuardianRoyalNavy,
                                    contentColor = WarmGoldGlow
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("guardian_speak_translation_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Speak Aloud")
                            }

                            OutlinedButton(
                                onClick = { onSavePhraseOffline(res) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Default.BookmarkAdd, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Save Offline")
                            }
                        }
                    }
                }
            }
            GuardianAiUiState.Idle -> {
                Text(
                    text = "Tip: Speak or type any travel, hotel, medical, or taxi phrase to translate and play aloud instantly.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun GuardianCommunitySection(
    countryCode: String,
    activeLanguage: LanguageOption,
    consent: GuardianConsentSettings,
    posts: List<GuardianCommunityPost>,
    translatedMap: Map<String, String>,
    isTranslating: Boolean,
    onUpdateConsent: (GuardianConsentSettings) -> Unit,
    onTranslateAll: () -> Unit,
    onPostMessage: (category: String, text: String) -> Unit,
    onReportPost: (GuardianCommunityPost, String) -> Unit,
    onBlockUser: (String, String) -> Unit,
    onSpeakText: (String, String) -> Unit
) {
    var draftText by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf("travel_info") }
    val showingOriginalIds = remember { mutableStateMapOf<String, Boolean>() }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Privacy & Child-Safety Safeguards Card
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = EmeraldContainer,
            border = BorderStroke(1.dp, ProsperityEmerald),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Shield, contentDescription = null, tint = ProsperityEmerald)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Moderated $countryCode Travel Community",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = GuardianRoyalNavy
                    )
                }
                Text(
                    text = "Zero stranger GPS discovery. Verified SPC Support posts carry a Verified badge. Report or block any unsafe user anytime.",
                    style = MaterialTheme.typography.bodySmall,
                    color = GuardianRoyalNavy
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Age-Appropriate / Minor Safety Filter",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = GuardianRoyalNavy
                    )
                    Switch(
                        checked = consent.minorSafetyRestricted,
                        onCheckedChange = { onUpdateConsent(consent.copy(minorSafetyRestricted = it)) }
                    )
                }
            }
        }

        // Auto-translate toolbar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Feed (${posts.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            OutlinedButton(
                onClick = onTranslateAll,
                enabled = !isTranslating,
                shape = RoundedCornerShape(50)
            ) {
                Icon(Icons.Default.Translate, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isTranslating) "Translating..." else "Translate to ${activeLanguage.englishName}")
            }
        }

        // Composer
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, GuardianRoyalGold.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "travel_info" to "Travel Info",
                        "itinerary_announcement" to "Itinerary",
                        "assistance" to "Assistance",
                        "safety_update" to "Safety Tip"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = selectedCategory == key,
                            onClick = { selectedCategory = key },
                            label = { Text(label) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = draftText,
                        onValueChange = { draftText = it.take(1000) },
                        placeholder = { Text("Share travel info or ask for assistance...") },
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            if (draftText.isNotBlank()) {
                                onPostMessage(selectedCategory, draftText)
                                draftText = ""
                            }
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Post to community", tint = GuardianRoyalNavy)
                    }
                }
            }
        }

        // Community Posts List with Auto-Translation + View Original + Report + Block
        posts.forEach { post ->
            val key = post.postId.ifBlank { post.id }
            val translated = translatedMap[key]
            val showOrig = showingOriginalIds[key] == true || translated.isNullOrBlank()

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (post.senderRole == "verified_support") ProsperityEmerald else GuardianRoyalGold.copy(alpha = 0.35f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = post.senderName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            if (post.senderRole == "verified_support") {
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Default.Verified,
                                    contentDescription = "Verified SPC Support",
                                    tint = ProsperityEmerald,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Text(
                            text = post.category.replace("_", " ").uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Text(
                        text = if (showOrig) post.originalText else translated!!,
                        style = MaterialTheme.typography.bodyMedium
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (!translated.isNullOrBlank()) {
                                TextButton(onClick = { showingOriginalIds[key] = !showOrig }) {
                                    Text(if (showOrig) "Show Translation" else "View Original")
                                }
                            }
                            IconButton(
                                onClick = {
                                    val spoken = if (showOrig) post.originalText else translated!!
                                    val tag = if (showOrig) post.sourceLanguageCode else activeLanguage.ttsTag
                                    onSpeakText(spoken, tag)
                                }
                            ) {
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Listen to message")
                            }
                        }

                        if (post.senderRole != "verified_support") {
                            Row {
                                IconButton(
                                    onClick = { onReportPost(post, "harassment") },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Default.Flag, contentDescription = "Report post", tint = CoralError)
                                }
                                IconButton(
                                    onClick = { onBlockUser(post.senderId, post.senderName) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Default.Block, contentDescription = "Block ${post.senderName}", tint = CoralError)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
