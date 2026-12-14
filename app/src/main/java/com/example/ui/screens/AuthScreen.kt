package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.firebase.attemptAutoSignIn
import com.example.firebase.onGoogleSignInClicked
import com.example.network.SpcPendingWebsiteSession
import com.example.network.SpcSyncException
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ImperialNavy
import com.example.ui.theme.MidnightObsidian
import com.example.ui.theme.ProsperityEmerald
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SkyGlow
import com.example.ui.theme.WarmGoldGlow
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(
    onWebsiteMemberLogin: suspend (email: String, password: String) -> Result<Unit>,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isGoogleLoading by remember { mutableStateOf(false) }
    var isWebsiteLoading by remember { mutableStateOf(false) }
    var showWebsiteLoginForm by remember { mutableStateOf(false) }
    var memberEmail by remember { mutableStateOf("") }
    var memberPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var verifiedBannerMessage by remember {
        mutableStateOf(
            SpcPendingWebsiteSession.peek()?.let { m ->
                "Verified SPC Member ${m.displayName} (ID: ${m.membershipId}). Tap 'Sign in with Google' to finish syncing."
            }
        )
    }

    val isBusy = isGoogleLoading || isWebsiteLoading

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = { /* Show interactive sign-in screen */ },
            scope = scope
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightObsidian)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_hero_spc_1796965086262),
            contentDescription = "SKY Prosperity Club coastal resort horizon",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to ImperialNavy.copy(alpha = 0.25f),
                            0.28f to ImperialNavy.copy(alpha = 0.72f),
                            0.46f to MidnightObsidian,
                            1.0f to MidnightObsidian
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(16.dp))

            Surface(
                shape = RoundedCornerShape(28.dp),
                color = PureWhite,
                border = BorderStroke(2.5.dp, ChampagneGold),
                shadowElevation = 14.dp,
                modifier = Modifier.size(124.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_spc_official_logo),
                    contentDescription = "SKY Prosperity Club official gold crown logo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp)
                )
            }

            Spacer(Modifier.height(18.dp))

            Surface(
                shape = RoundedCornerShape(50),
                color = ChampagneGold.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.5f))
            ) {
                Text(
                    text = "SKYPROSPERITYCLUB.COM • LIVE SYNC",
                    style = MaterialTheme.typography.labelSmall,
                    color = WarmGoldGlow,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }

            Spacer(Modifier.height(12.dp))

            Text(
                text = "SKY Prosperity Club",
                style = MaterialTheme.typography.displaySmall,
                color = PureWhite,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = "Connect directly to your live skyprosperityclub.com membership to sync your Membership ID, digital card, travel payments, and native language.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFCBD5E1),
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 520.dp)
            )

            Spacer(Modifier.height(22.dp))

            if (verifiedBannerMessage != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ProsperityEmerald.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, ProsperityEmerald),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = null,
                            tint = ProsperityEmerald,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = verifiedBannerMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = PureWhite
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
            }

            if (errorMessage != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF450A0A),
                    border = BorderStroke(1.dp, Color(0xFFF87171)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                ) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFECACA),
                        modifier = Modifier.padding(14.dp)
                    )
                }
                Spacer(Modifier.height(14.dp))
            }

            // Primary Google Sign-In
            Button(
                onClick = {
                    errorMessage = null
                    isGoogleLoading = true
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = {
                            isGoogleLoading = false
                            onAuthSuccess()
                        },
                        onAuthError = { msg ->
                            isGoogleLoading = false
                            errorMessage = msg
                        },
                        scope = scope,
                        onAuthCancelled = {
                            isGoogleLoading = false
                        }
                    )
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ChampagneGold,
                    contentColor = MidnightObsidian
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .height(56.dp)
                    .testTag("google_sign_in_button")
            ) {
                if (isGoogleLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MidnightObsidian,
                        strokeWidth = 2.5.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.School,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = if (verifiedBannerMessage != null) {
                            "Continue with Google to Finish Sync"
                        } else {
                            "Sign in with Google"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            OutlinedButton(
                onClick = {
                    errorMessage = null
                    showWebsiteLoginForm = !showWebsiteLoginForm
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.7f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = WarmGoldGlow),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .height(52.dp)
                    .testTag("toggle_website_member_login_button")
            ) {
                Icon(
                    imageVector = Icons.Default.VerifiedUser,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (showWebsiteLoginForm) {
                        "Hide SPC Website Login"
                    } else {
                        "Verify Existing skyprosperityclub.com Login"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (showWebsiteLoginForm) {
                Spacer(Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ImperialNavy.copy(alpha = 0.9f),
                    border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Existing skyprosperityclub.com Member Login",
                            style = MaterialTheme.typography.titleSmall,
                            color = WarmGoldGlow
                        )
                        Text(
                            text = "Verifies directly against skyprosperityclub.com (/api/account/login & /api/member) to retrieve your existing Membership ID, digital card, and travel payments.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCBD5E1)
                        )

                        val darkFieldColors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ChampagneGold,
                            unfocusedBorderColor = Color(0xFF476289),
                            focusedTextColor = PureWhite,
                            unfocusedTextColor = PureWhite,
                            focusedLabelColor = WarmGoldGlow,
                            unfocusedLabelColor = Color(0xFF9FB2CC),
                            cursorColor = ChampagneGold
                        )

                        OutlinedTextField(
                            value = memberEmail,
                            onValueChange = { if (it.length <= 120) memberEmail = it },
                            label = { Text("SPC Registered Email") },
                            leadingIcon = {
                                Icon(Icons.Default.Email, contentDescription = null, tint = ChampagneGold)
                            },
                            singleLine = true,
                            colors = darkFieldColors,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("website_login_identifier_input")
                        )

                        OutlinedTextField(
                            value = memberPassword,
                            onValueChange = { if (it.length <= 128) memberPassword = it },
                            label = { Text("SPC Website Password") },
                            leadingIcon = {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = ChampagneGold)
                            },
                            trailingIcon = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(
                                        imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                        tint = Color(0xFF9FB2CC)
                                    )
                                }
                            },
                            visualTransformation = if (passwordVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            singleLine = true,
                            colors = darkFieldColors,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("website_login_password_input")
                        )

                        Button(
                            onClick = {
                                errorMessage = null
                                verifiedBannerMessage = null
                                isWebsiteLoading = true
                                scope.launch {
                                    val result = onWebsiteMemberLogin(
                                        memberEmail.trim(),
                                        memberPassword
                                    )
                                    isWebsiteLoading = false
                                    result.fold(
                                        onSuccess = {
                                            memberPassword = ""
                                            onAuthSuccess()
                                        },
                                        onFailure = { err ->
                                            if (err is SpcSyncException.WebsiteVerifiedNeedsGoogleSignIn) {
                                                memberPassword = ""
                                                showWebsiteLoginForm = false
                                                verifiedBannerMessage = err.message
                                            } else {
                                                errorMessage = err.localizedMessage
                                                    ?: "Could not verify skyprosperityclub.com credentials."
                                            }
                                        }
                                    )
                                }
                            },
                            enabled = !isBusy && memberEmail.trim().contains("@") && memberPassword.length >= 3,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ChampagneGold,
                                contentColor = MidnightObsidian
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("website_login_submit_button")
                        ) {
                            if (isWebsiteLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MidnightObsidian,
                                    strokeWidth = 2.5.dp
                                )
                            } else {
                                Text(
                                    text = "Verify SPC Website Account",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(22.dp))
            HorizontalDivider(
                color = Color(0xFF284169),
                modifier = Modifier.widthIn(max = 520.dp)
            )
            Spacer(Modifier.height(18.dp))

            Column(
                modifier = Modifier.widthIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AuthFeatureRow(
                    icon = Icons.Default.VerifiedUser,
                    title = "Single Authoritative SPC Membership ID",
                    subtitle = "Syncs your existing digital card, travel payments & standing — zero duplicates."
                )
                AuthFeatureRow(
                    icon = Icons.Default.Public,
                    title = "Country-Matched Native Languages",
                    subtitle = "Choose your country at signup — switch across 40+ languages anytime."
                )
                AuthFeatureRow(
                    icon = Icons.Default.Translate,
                    title = "Real-Time Global Chat Translation",
                    subtitle = "Talk freely with members worldwide; every message converts instantly."
                )
                AuthFeatureRow(
                    icon = Icons.Default.Headphones,
                    title = "Local-Language Audio Academy & Quizzes",
                    subtitle = "Listen to business training in your mother tongue and track XP."
                )
            }

            Spacer(Modifier.height(18.dp))

            Text(
                text = "🇮🇳 हिन्दी  •  🇻🇳 Tiếng Việt  •  🇦🇪 العربية  •  🇪🇸 Español  •  🇯🇵 日本語  •  🇫🇷 Français",
                style = MaterialTheme.typography.labelSmall,
                color = SkyGlow.copy(alpha = 0.85f),
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun AuthFeatureRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ImperialNavy.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, Color(0xFF284169))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ChampagneGold.copy(alpha = 0.16f),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = ChampagneGold,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = PureWhite
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF9FB2CC)
                )
            }
        }
    }
}
