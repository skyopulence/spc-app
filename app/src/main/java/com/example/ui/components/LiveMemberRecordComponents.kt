package com.example.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CountryLanguageCatalog
import com.example.network.SpcLiveDashboardSnapshot
import com.example.network.SpcMemberRecordItem
import com.example.ui.theme.CeruleanSky
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ImperialNavy
import com.example.ui.theme.MidnightObsidian
import com.example.ui.theme.ProsperityEmerald
import com.example.ui.theme.PureWhite
import com.example.ui.theme.WarmGoldGlow

fun decodeMemberCardPhotoBitmap(dataUrl: String): ImageBitmap? {
    val clean = dataUrl.trim()
    if (clean.isEmpty()) return null
    return try {
        val base64Part = if (clean.contains(",")) clean.substringAfter(",") else clean
        val bytes = Base64.decode(base64Part, Base64.DEFAULT)
        if (bytes.isEmpty() || bytes.size > 5 * 1024 * 1024) return null
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}

@Composable
fun LiveDigitalMembershipCard(
    snapshot: SpcLiveDashboardSnapshot,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val country = remember(snapshot.member.countryCode) {
        CountryLanguageCatalog.findCountryByCode(snapshot.member.countryCode)
    }
    val photoBitmap = remember(snapshot.cardPhotoDataUrl) {
        decodeMemberCardPhotoBitmap(snapshot.cardPhotoDataUrl)
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 5.dp),
        border = BorderStroke(1.5.dp, ChampagneGold.copy(alpha = 0.75f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(ImperialNavy, MidnightObsidian)))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = PureWhite,
                        border = BorderStroke(1.2.dp, ChampagneGold),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_spc_official_logo),
                            contentDescription = "SKY Prosperity Club logo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(3.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = null,
                                tint = ProsperityEmerald,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "SKY COPILOT • SPC",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmGoldGlow,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "LIVE VERIFIED MEMBER",
                            style = MaterialTheme.typography.labelSmall,
                            color = ProsperityEmerald
                        )
                    }
                }

                OutlinedButton(
                    onClick = onRefresh,
                    enabled = !isRefreshing,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, ChampagneGold),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = WarmGoldGlow),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("live_dashboard_refresh_button")
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            color = WarmGoldGlow,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(15.dp))
                    }
                    Spacer(Modifier.width(5.dp))
                    Text("Refresh", style = MaterialTheme.typography.labelMedium)
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (photoBitmap != null) {
                    Image(
                        bitmap = photoBitmap,
                        contentDescription = "Member card photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(PureWhite)
                    )
                } else {
                    Surface(
                        shape = CircleShape,
                        color = ChampagneGold.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, ChampagneGold),
                        modifier = Modifier.size(56.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = country.flag,
                                style = MaterialTheme.typography.headlineMedium
                            )
                        }
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = snapshot.member.displayName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = PureWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (snapshot.email.isNotBlank()) {
                        Text(
                            text = snapshot.email,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCBD5E1),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${country.flag} ${country.name} • ${snapshot.member.membershipTier.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = WarmGoldGlow
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = PureWhite.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "MEMBERSHIP ID",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF9FB2CC)
                            )
                            Text(
                                text = snapshot.member.membershipId,
                                style = MaterialTheme.typography.titleMedium,
                                color = WarmGoldGlow,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "BALANCE",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF9FB2CC)
                            )
                            Text(
                                text = snapshot.balanceDisplay,
                                style = MaterialTheme.typography.titleMedium,
                                color = ProsperityEmerald,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    HorizontalDivider(color = PureWhite.copy(alpha = 0.14f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val cardNo = snapshot.member.membershipCard?.cardNumber?.takeIf { it.isNotBlank() }
                        Text(
                            text = if (cardNo != null) "Card #$cardNo" else "Status: ${snapshot.member.membershipStatus.uppercase()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = PureWhite
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = if (snapshot.member.authenticatorActive) ProsperityEmerald else WarmGoldGlow,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (snapshot.member.authenticatorActive) "2FA Active" else "2FA Off",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (snapshot.member.authenticatorActive) ProsperityEmerald else Color(0xFFCBD5E1)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LiveAccountSummaryGrid(
    snapshot: SpcLiveDashboardSnapshot,
    onSelectRecordTab: (String) -> Unit,
    onSelectNetworkTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalCommissionsCount = snapshot.commissions.size + snapshot.inrCommissions.size
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LiveMetricTile(
                icon = Icons.Default.AccountBalanceWallet,
                value = snapshot.balanceDisplay,
                label = "Balance",
                accent = ChampagneGold,
                onClick = { onSelectRecordTab("ledger") },
                modifier = Modifier.weight(1f)
            )
            LiveMetricTile(
                icon = Icons.Default.FlightTakeoff,
                value = "${snapshot.travelPayments.size}",
                label = "Travel Payments",
                accent = CeruleanSky,
                onClick = { onSelectRecordTab("travel") },
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LiveMetricTile(
                icon = Icons.Default.Savings,
                value = "${snapshot.deposits.size}",
                label = "Deposits",
                accent = ProsperityEmerald,
                onClick = { onSelectRecordTab("deposit") },
                modifier = Modifier.weight(1f)
            )
            LiveMetricTile(
                icon = Icons.Default.TrendingUp,
                value = "$totalCommissionsCount",
                label = "Commissions",
                accent = ChampagneGold,
                onClick = { onSelectRecordTab("commission") },
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LiveMetricTile(
                icon = Icons.Default.Payments,
                value = "${snapshot.withdrawals.size}",
                label = "Withdrawals",
                accent = CeruleanSky,
                onClick = { onSelectRecordTab("withdrawal") },
                modifier = Modifier.weight(1f)
            )
            LiveMetricTile(
                icon = Icons.Default.Groups,
                value = "${snapshot.teamMembers.size}",
                label = "Team / Tree",
                accent = ProsperityEmerald,
                onClick = onSelectNetworkTab,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun LiveMetricTile(
    icon: ImageVector,
    value: String,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        tonalElevation = 1.dp,
        modifier = modifier.clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accent.copy(alpha = 0.14f),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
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
}

@Composable
fun LiveKeyValueCard(
    title: String,
    entries: List<Pair<String, String>>,
    emptyMessage: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (entries.isEmpty()) {
                Text(
                    text = emptyMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                entries.forEachIndexed { index, (label, value) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(0.45f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = value,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(0.55f)
                        )
                    }
                    if (index < entries.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                    }
                }
            }
        }
    }
}

@Composable
fun LiveRecordsFilterBar(
    selectedFilter: String,
    snapshot: SpcLiveDashboardSnapshot,
    onSelectFilter: (String) -> Unit
) {
    val filters = listOf(
        "all" to "All (${snapshot.allFinancialRecords.size})",
        "travel" to "Travel (${snapshot.travelPayments.size})",
        "deposit" to "Deposits (${snapshot.deposits.size})",
        "commission" to "Commissions (${snapshot.commissions.size + snapshot.inrCommissions.size})",
        "withdrawal" to "Withdrawals (${snapshot.withdrawals.size})",
        "ledger" to "Ledger (${snapshot.ledger.size})"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        filters.forEach { (key, label) ->
            FilterChip(
                selected = selectedFilter == key,
                onClick = { onSelectFilter(key) },
                label = { Text(label) },
                modifier = Modifier.testTag("record_filter_$key")
            )
        }
    }
}

@Composable
fun LiveRecordItemCard(
    record: SpcMemberRecordItem,
    modifier: Modifier = Modifier
) {
    var expanded by remember(record.id) { mutableStateOf(false) }

    val badgeColor = when (record.statusText.uppercase()) {
        "CONFIRMED", "PAID", "APPROVED", "ACTIVE", "COMPLETED" -> ProsperityEmerald
        "PENDING", "SUBMITTED", "QUOTED" -> ChampagneGold
        "REJECTED", "FAILED", "CANCELLED", "INACTIVE" -> MaterialTheme.colorScheme.error
        else -> CeruleanSky
    }

    val categoryLabel = when (record.category) {
        "travel" -> "TRAVEL PAYMENT"
        "deposit" -> "DEPOSIT"
        "commission" -> "COMMISSION"
        "inr_commission" -> "INR COMMISSION"
        "withdrawal" -> "WITHDRAWAL"
        "ledger" -> "LEDGER"
        "upline" -> "UPLINE"
        "team" -> "TEAM MEMBER"
        "promo" -> "PROMO"
        else -> record.category.uppercase()
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = record.details.isNotEmpty()) { expanded = !expanded }
            .testTag("live_record_${record.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = categoryLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = CeruleanSky,
                    fontWeight = FontWeight.Bold
                )
                if (record.statusText.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = badgeColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, badgeColor)
                    ) {
                        Text(
                            text = record.statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = record.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                if (record.amountText.isNotBlank()) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = record.amountText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = ImperialNavy
                    )
                }
            }

            if (record.subtitle.isNotBlank() || record.dateText.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = listOf(record.subtitle, record.dateText)
                            .filter { it.isNotBlank() }
                            .joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    if (record.details.isNotEmpty()) {
                        Icon(
                            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (expanded) "Hide details" else "Show details",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = expanded && record.details.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                    record.details.forEach { (k, v) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = k,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(0.45f)
                            )
                            Text(
                                text = v,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(0.55f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LiveRecordsEmptyCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.ReceiptLong,
                contentDescription = null,
                tint = ChampagneGold,
                modifier = Modifier.size(28.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
