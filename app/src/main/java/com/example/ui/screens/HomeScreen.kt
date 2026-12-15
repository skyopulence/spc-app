package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AcademyCurriculum
import com.example.data.LanguageOption
import com.example.data.LocalizedUiStrings
import com.example.data.MemberProfile
import com.example.data.TrainingProgress
import com.example.data.TravelBooking
import com.example.network.SpcLiveDashboardSnapshot
import com.example.ui.components.LiveAccountSummaryGrid
import com.example.ui.theme.CeruleanSky
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.GuardianRoyalGold
import com.example.ui.theme.GuardianRoyalNavy
import com.example.ui.theme.ImperialNavy
import com.example.ui.theme.MidnightObsidian
import com.example.ui.theme.ProsperityEmerald
import com.example.ui.theme.PureWhite
import com.example.ui.theme.WarmGoldGlow

@Composable
fun HomeScreen(
    profile: MemberProfile,
    uiStrings: LocalizedUiStrings,
    activeLanguage: LanguageOption,
    isTranslatingUi: Boolean,
    progressList: List<TrainingProgress>,
    travelBookings: List<TravelBooking>,
    liveDashboard: SpcLiveDashboardSnapshot? = null,
    onOpenLanguagePicker: () -> Unit,
    onNavigateToGuardian: () -> Unit = {},
    onNavigateToCommunity: () -> Unit,
    onNavigateToAcademy: () -> Unit,
    onNavigateToPassport: () -> Unit,
    onOpenModule: (String) -> Unit
) {
    val totalModules = AcademyCurriculum.modules.size
    val completedIds = progressList.filter { it.completed }.map { it.moduleId }.toSet()
    val nextModule = AcademyCurriculum.modules.firstOrNull { !completedIds.contains(it.id) }
        ?: AcademyCurriculum.modules.first()
    val completionRatio = (completedIds.size.toFloat() / totalModules.coerceAtLeast(1)).coerceIn(0f, 1f)

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 1. Editorial Hero Banner
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_spc_1796965086262),
                        contentDescription = "SKY Prosperity Club luxury coastal retreat",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        ImperialNavy.copy(alpha = 0.45f),
                                        MidnightObsidian.copy(alpha = 0.92f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = CircleShape,
                                    color = PureWhite,
                                    border = BorderStroke(1.5.dp, ChampagneGold),
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_spc_official_logo),
                                        contentDescription = "SKY Prosperity Club official logo",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(3.dp)
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = uiStrings.clubTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = WarmGoldGlow
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(50),
                                color = PureWhite.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .clickable { onOpenLanguagePicker() }
                                    .testTag("home_language_pill")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isTranslatingUi) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            color = WarmGoldGlow,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Language,
                                            contentDescription = uiStrings.switchLanguage,
                                            tint = WarmGoldGlow,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "${profile.countryFlag} ${activeLanguage.nativeName}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = PureWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            // Verified Membership ID or Link Prompt Chip
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (profile.membershipVerified) {
                                    ProsperityEmerald.copy(alpha = 0.22f)
                                } else {
                                    ChampagneGold.copy(alpha = 0.22f)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (profile.membershipVerified) ProsperityEmerald else ChampagneGold
                                ),
                                modifier = Modifier
                                    .clickable { onNavigateToPassport() }
                                    .testTag("home_membership_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (profile.membershipVerified) Icons.Default.Verified else Icons.Default.Link,
                                        contentDescription = null,
                                        tint = if (profile.membershipVerified) ProsperityEmerald else WarmGoldGlow,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (profile.membershipVerified) {
                                            "SPC ID: ${profile.membershipId} • ${profile.membershipStatus.uppercase()}"
                                        } else {
                                            "Link existing skyprosperityclub.com Membership ID →"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PureWhite
                                    )
                                }
                            }

                            Text(
                                text = "${uiStrings.welcomeBack}, ${profile.displayName}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = PureWhite,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = uiStrings.clubTagline,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFD6E3F3)
                            )
                        }
                    }
                }
            }

            // SKY Travel Guardian Quick-Launch Banner
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = GuardianRoyalNavy,
                    border = BorderStroke(1.5.dp, GuardianRoyalGold),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clickable { onNavigateToGuardian() }
                        .testTag("home_travel_guardian_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = "SKY Travel Guardian",
                                tint = GuardianRoyalGold,
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "SKY Travel Guardian",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = PureWhite
                                )
                                Text(
                                    text = "SOS • GPS & Maps • Voice Translator • Offline Kit",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WarmGoldGlow
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Open SKY Travel Guardian",
                            tint = GuardianRoyalGold
                        )
                    }
                }
            }

            // 2. Active Native Language Dynamic Banner
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clickable { onOpenLanguagePicker() }
                        .testTag("home_language_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isTranslatingUi) uiStrings.translatingLabel else uiStrings.activeLanguageBanner,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${profile.countryFlag} ${profile.countryName} • ${activeLanguage.displayLabel}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Text(
                            text = uiStrings.switchLanguage,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // 2a. Live skyprosperityclub.com Member Financial & Network Summary
            if (liveDashboard != null) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "My skyprosperityclub.com Dashboard",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "All Records →",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable { onNavigateToPassport() }
                            )
                        }
                        LiveAccountSummaryGrid(
                            snapshot = liveDashboard,
                            onSelectRecordTab = { onNavigateToPassport() },
                            onSelectNetworkTab = { onNavigateToPassport() }
                        )
                    }
                }
            }

            // 2b. Synced Travel Booking Preview (when member has active bookings from skyprosperityclub.com)
            if (travelBookings.isNotEmpty()) {
                item {
                    val nextBooking = travelBookings.first()
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, CeruleanSky.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .clickable { onNavigateToPassport() }
                            .testTag("home_travel_booking_preview")
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = CeruleanSky.copy(alpha = 0.16f),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.FlightTakeoff,
                                        contentDescription = "Travel Booking",
                                        tint = CeruleanSky
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Synced Travel Booking (${nextBooking.status.uppercase()})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CeruleanSky,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${nextBooking.destination} • ${nextBooking.resortName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${nextBooking.checkInDate} → ${nextBooking.checkOutDate} • Ref ${nextBooking.bookingCode}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "View all bookings",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 3. Member Stats Trio (XP, Completed Courses, Tier)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatKpiCard(
                        icon = Icons.Default.EmojiEvents,
                        value = "${profile.totalXp}",
                        label = uiStrings.xpLabel,
                        accent = ChampagneGold,
                        modifier = Modifier.weight(1f)
                    )
                    StatKpiCard(
                        icon = Icons.Default.School,
                        value = "${completedIds.size}/$totalModules",
                        label = uiStrings.coursesDoneLabel,
                        accent = ProsperityEmerald,
                        modifier = Modifier.weight(1f)
                    )
                    StatKpiCard(
                        icon = Icons.Default.WorkspacePremium,
                        value = profile.membershipTier.replaceFirstChar { it.uppercase() },
                        label = uiStrings.memberTierLabel,
                        accent = CeruleanSky,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 4. Continue Local-Language Academy Card
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ImperialNavy,
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Headphones,
                                        contentDescription = null,
                                        tint = ChampagneGold
                                    )
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = uiStrings.continueLearning,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${nextModule.durationMinutes} min • +${nextModule.xpReward} XP • ${activeLanguage.nativeName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        Text(
                            text = nextModule.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Spacer(Modifier.height(10.dp))

                        LinearProgressIndicator(
                            progress = { completionRatio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50)),
                            color = ChampagneGold,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )

                        Spacer(Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onOpenModule(nextModule.id) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ImperialNavy,
                                    contentColor = PureWhite
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("home_start_lesson_button")
                            ) {
                                Icon(Icons.Default.Headphones, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(uiStrings.startLesson, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = onNavigateToAcademy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("home_all_courses_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = uiStrings.navAcademy)
                            }
                        }
                    }
                }
            }

            // 5. Global Multilingual Community Quick Card
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = ImperialNavy),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clickable { onNavigateToCommunity() }
                        .testTag("home_join_chat_card")
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_community_banner_1796965089105),
                            contentDescription = "Global community network",
                            contentScale = ContentScale.Crop,
                            alpha = 0.32f,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(152.dp)
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Forum,
                                    contentDescription = null,
                                    tint = WarmGoldGlow
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = uiStrings.joinGlobalChat,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PureWhite
                                )
                            }
                            Text(
                                text = uiStrings.communitySubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFD6E3F3)
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = ChampagneGold
                            ) {
                                Text(
                                    text = "${uiStrings.channelGlobal} →",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MidnightObsidian,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 6. SPC Global Ecosystem Pillars
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = uiStrings.globalHighlightsTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    PillarCard(
                        icon = Icons.Default.FlightTakeoff,
                        title = uiStrings.highlight1Title,
                        subtitle = uiStrings.highlight1Subtitle,
                        tag = "🇮🇳 India ↔ 🇻🇳 Vietnam • UAE",
                        accent = CeruleanSky
                    )
                    PillarCard(
                        icon = Icons.Default.School,
                        title = uiStrings.highlight2Title,
                        subtitle = uiStrings.highlight2Subtitle,
                        tag = "${AcademyCurriculum.modules.size} Interactive Audio Courses",
                        accent = ChampagneGold
                    )
                    PillarCard(
                        icon = Icons.Default.Spa,
                        title = uiStrings.highlight3Title,
                        subtitle = uiStrings.highlight3Subtitle,
                        tag = "Wellness • Retreats • Families",
                        accent = ProsperityEmerald
                    )
                }
            }
        }
    }
}

@Composable
private fun StatKpiCard(
    icon: ImageVector,
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        tonalElevation = 1.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PillarCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tag: String,
    accent: Color
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accent.copy(alpha = 0.14f),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = tag,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }
        }
    }
}
