package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CountryLanguageCatalog
import com.example.data.CountryOption
import com.example.data.InterestTrack
import com.example.data.LanguageOption
import com.example.network.SpcMembershipSyncManager
import com.example.ui.components.CountryPickerSheet
import com.example.ui.components.LanguagePickerSheet
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ImperialNavy
import com.example.ui.theme.MidnightObsidian
import com.example.ui.theme.PureWhite
import com.example.ui.theme.WarmGoldGlow

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingCountryScreen(
    initialDisplayName: String,
    initialEmail: String,
    isSaving: Boolean,
    errorMessage: String?,
    onLinkExistingMember: (email: String, password: String) -> Unit,
    onRegisterNewAuthoritativeMember: (
        displayName: String,
        email: String,
        password: String,
        mobileWithCountryCode: String,
        sponsorCode: String?,
        country: CountryOption,
        language: LanguageOption,
        track: InterestTrack
    ) -> Unit,
    onContinueUnlinked: (String, CountryOption, LanguageOption, InterestTrack) -> Unit
) {
    // 0 = Existing SPC Website Member (Verify & Link), 1 = New Member Registration
    var selectedTab by remember { mutableIntStateOf(0) }

    // Existing member fields (/api/account/login)
    var existingEmail by remember(initialEmail) { mutableStateOf(initialEmail) }
    var existingPassword by remember { mutableStateOf("") }
    var existingPasswordVisible by remember { mutableStateOf(false) }

    // New member registration fields (/api/account/register)
    var displayName by remember(initialDisplayName) {
        mutableStateOf(initialDisplayName.ifBlank { "" })
    }
    var newEmail by remember(initialEmail) { mutableStateOf(initialEmail) }
    var newMobile by remember { mutableStateOf("+91") }
    var newPassword by remember { mutableStateOf("") }
    var newPasswordVisible by remember { mutableStateOf(false) }
    var sponsorCode by remember { mutableStateOf("") }

    var selectedCountry by remember {
        mutableStateOf(CountryLanguageCatalog.findCountryByCode("IN"))
    }
    var selectedLanguage by remember {
        mutableStateOf(CountryLanguageCatalog.findLanguageByCode("hi"))
    }
    var selectedTrack by remember { mutableStateOf(InterestTrack.HOSPITALITY) }

    var showCountrySheet by remember { mutableStateOf(false) }
    var showLanguageSheet by remember { mutableStateOf(false) }

    val countryLocalLanguages = remember(selectedCountry) {
        selectedCountry.regionalLanguageCodes.map { CountryLanguageCatalog.findLanguageByCode(it) }
    }
    val newPasswordValidationError = remember(newPassword) {
        if (newPassword.isEmpty()) null else SpcMembershipSyncManager.validateV90Password(newPassword)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(listOf(ImperialNavy, MidnightObsidian))
                    )
                    .padding(horizontal = 24.dp, vertical = 26.dp)
            ) {
                Column(modifier = Modifier.widthIn(max = 560.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = PureWhite,
                            border = BorderStroke(1.5.dp, ChampagneGold),
                            modifier = Modifier.size(54.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_spc_official_logo),
                                contentDescription = "SKY Prosperity Club official logo",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(4.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "SKYPROSPERITYCLUB.COM • LIVE SYNC",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmGoldGlow
                            )
                            Text(
                                text = "Connect Your SPC Membership",
                                style = MaterialTheme.typography.headlineSmall,
                                color = PureWhite
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Existing skyprosperityclub.com members keep their original Membership ID, digital card, and travel payments with zero duplicate accounts.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PureWhite.copy(alpha = 0.84f)
                    )
                }
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.widthIn(max = 560.dp)
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Existing SPC Member") },
                    modifier = Modifier.testTag("onboarding_tab_existing")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("New Member Signup") },
                    modifier = Modifier.testTag("onboarding_tab_new")
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (selectedTab == 0) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = ChampagneGold,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Enter the email and password you registered on skyprosperityclub.com. We verify directly with /api/account/login and import your existing Membership ID, card, and travel payments without creating a duplicate.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }

                    OutlinedTextField(
                        value = existingEmail,
                        onValueChange = { if (it.length <= 120) existingEmail = it },
                        label = { Text("SPC Registered Email") },
                        leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("link_member_identifier_input")
                    )

                    OutlinedTextField(
                        value = existingPassword,
                        onValueChange = { if (it.length <= 128) existingPassword = it },
                        label = { Text("SPC Website Password") },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { existingPasswordVisible = !existingPasswordVisible }) {
                                Icon(
                                    imageVector = if (existingPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (existingPasswordVisible) "Hide password" else "Show password"
                                )
                            }
                        },
                        visualTransformation = if (existingPasswordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("link_member_password_input")
                    )

                    if (errorMessage != null) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Button(
                        onClick = {
                            onLinkExistingMember(existingEmail.trim(), existingPassword)
                        },
                        enabled = !isSaving && existingEmail.trim().contains("@") && existingPassword.length >= 3,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ImperialNavy,
                            contentColor = PureWhite
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("verify_link_member_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = ChampagneGold,
                                strokeWidth = 2.5.dp
                            )
                        } else {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Verify & Sync Existing SPC Account",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { selectedTab = 1 },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("switch_to_new_member_button")
                    ) {
                        Text("New to SKY Prosperity Club? Register Here")
                    }
                } else {
                    // NEW MEMBER REGISTRATION VIA LIVE /api/account/register
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { if (it.length <= 60) displayName = it },
                        label = { Text("Full Name") },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_name_input")
                    )

                    OutlinedTextField(
                        value = newEmail,
                        onValueChange = { if (it.length <= 120) newEmail = it },
                        label = { Text("Email Address") },
                        leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_email_input")
                    )

                    OutlinedTextField(
                        value = newMobile,
                        onValueChange = { if (it.length <= 24) newMobile = it },
                        label = { Text("Mobile (with Country Code, e.g. +919876543210)") },
                        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_mobile_input")
                    )

                    OutlinedTextField(
                        value = newPassword,
                        onValueChange = { if (it.length <= 7) newPassword = it },
                        label = { Text("Create SPC Password (3–7 letters & digits)") },
                        supportingText = {
                            Text(
                                text = newPasswordValidationError
                                    ?: "3–7 alphanumeric chars with 1 uppercase, 1 lowercase, and 1 digit (e.g. Sky2026)"
                            )
                        },
                        isError = newPasswordValidationError != null,
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { newPasswordVisible = !newPasswordVisible }) {
                                Icon(
                                    imageVector = if (newPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (newPasswordVisible) "Hide password" else "Show password"
                                )
                            }
                        },
                        visualTransformation = if (newPasswordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_password_input")
                    )

                    OutlinedTextField(
                        value = sponsorCode,
                        onValueChange = { if (it.length <= 40) sponsorCode = it },
                        label = { Text("Sponsor / Referral Code (Optional)") },
                        leadingIcon = { Icon(Icons.Default.CardGiftcard, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_sponsor_input")
                    )

                    // Country selector
                    Column {
                        Text(
                            text = "Your Country",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showCountrySheet = true }
                                .testTag("onboarding_country_picker")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = selectedCountry.flag, style = MaterialTheme.typography.headlineSmall)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = selectedCountry.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = selectedCountry.region,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(Icons.Default.Public, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                            }
                        }
                    }

                    // Native language selector
                    Column {
                        Text(
                            text = "Native Language for Live Translation & Audio",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            countryLocalLanguages.take(6).forEach { lang ->
                                val isSelected = lang.code == selectedLanguage.code
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { selectedLanguage = lang },
                                    label = { Text("${lang.nativeName} (${lang.englishName})") },
                                    leadingIcon = if (isSelected) {
                                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    } else null,
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ChampagneGold.copy(alpha = 0.25f)
                                    ),
                                    modifier = Modifier.testTag("quick_lang_${lang.code}")
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            border = BorderStroke(1.2.dp, ChampagneGold),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showLanguageSheet = true }
                                .testTag("onboarding_language_picker")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Language, contentDescription = null, tint = ChampagneGold)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = selectedLanguage.displayLabel, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Tap to browse all 40+ global languages",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                            }
                        }
                    }

                    // Interest track
                    Column {
                        Text(
                            text = "Primary Club Interest",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            InterestTrack.entries.forEach { track ->
                                val isSelected = track == selectedTrack
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { selectedTrack = track },
                                    label = { Text(track.defaultLabel) },
                                    leadingIcon = if (isSelected) {
                                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    } else null,
                                    modifier = Modifier.testTag("interest_track_${track.key}")
                                )
                            }
                        }
                    }

                    if (errorMessage != null) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    val canSubmitRegistration = !isSaving &&
                        displayName.trim().length >= 2 &&
                        newEmail.trim().contains("@") &&
                        newMobile.trim().length >= 7 &&
                        newPassword.isNotEmpty() &&
                        newPasswordValidationError == null

                    Button(
                        onClick = {
                            onRegisterNewAuthoritativeMember(
                                displayName.trim(),
                                newEmail.trim(),
                                newPassword,
                                newMobile.trim(),
                                sponsorCode.trim().takeIf { it.isNotEmpty() },
                                selectedCountry,
                                selectedLanguage,
                                selectedTrack
                            )
                        },
                        enabled = canSubmitRegistration,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ImperialNavy,
                            contentColor = PureWhite
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("complete_signup_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = ChampagneGold,
                                strokeWidth = 2.5.dp
                            )
                        } else {
                            Text(
                                text = "Register on skyprosperityclub.com",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            onContinueUnlinked(
                                displayName.trim(),
                                selectedCountry,
                                selectedLanguage,
                                selectedTrack
                            )
                        },
                        enabled = !isSaving && displayName.trim().length >= 2,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("continue_unlinked_button")
                    ) {
                        Text("Continue & Link SPC Account Later")
                    }
                }
            }
        }
    }

    if (showCountrySheet) {
        CountryPickerSheet(
            selectedCountry = selectedCountry,
            onSelect = { country ->
                selectedCountry = country
                selectedLanguage = CountryLanguageCatalog.findLanguageByCode(country.defaultLanguageCode)
            },
            onDismiss = { showCountrySheet = false }
        )
    }

    if (showLanguageSheet) {
        LanguagePickerSheet(
            selectedLanguage = selectedLanguage,
            prioritizedCountry = selectedCountry,
            onSelect = { selectedLanguage = it },
            onDismiss = { showLanguageSheet = false }
        )
    }
}
