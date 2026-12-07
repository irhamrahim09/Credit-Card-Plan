package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CreditMath
import com.example.data.ThemeMode
import com.example.data.UserPreferences
import com.example.ui.components.TopRightProfileChip
import com.example.ui.theme.LocalFoldCreditColors
import com.example.ui.theme.TabularNumberMedium

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    cardCount: Int,
    onEditProfileClick: () -> Unit,
    onSelectCapPct: (Double) -> Unit,
    onSelectMonthlyBudgetCap: (Double) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleWelcomeOnLaunch: (Boolean) -> Unit,
    onPreviewWelcome: () -> Unit,
    onLoadSamplePortfolio: () -> Unit,
    onClearAllData: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalFoldCreditColors.current
    val uriHandler = LocalUriHandler.current
    var showClearDialog by remember { mutableStateOf(false) }

    val aiUsage = preferences.aiUsage
    val budgetColor = when {
        aiUsage.isCapReached -> ext.danger
        aiUsage.usageFraction >= 0.75f -> ext.warning
        else -> ext.safe
    }

    val profileCard: @Composable () -> Unit = {
        SettingsSectionCard(
            title = stringResource(R.string.profile_section_title),
            subtitle = stringResource(R.string.profile_section_desc)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Display Name",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = preferences.userDisplayName.ifBlank { "Not set yet" },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                OutlinedButton(
                    onClick = onEditProfileClick,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ext.subtleBorder),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("settings_edit_profile_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.profile_edit_button))
                }
            }
        }
    }

    val aiBudgetCard: @Composable () -> Unit = {
        SettingsSectionCard(
            title = "Monthly AI Budget Guardrail",
            subtitle = "Automatically pauses outbound Gemini calls once this device's estimated monthly spend reaches your cap (${aiUsage.monthKey}). Resets on the 1st of every month."
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = "Estimated Spend (${aiUsage.monthKey})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${CreditMath.formatUsdPrecise(aiUsage.estimatedSpendUsd)} / ${CreditMath.formatUsdPrecise(aiUsage.monthlyBudgetCapUsd)}",
                        style = TabularNumberMedium,
                        color = budgetColor
                    )
                }
                Text(
                    text = "${aiUsage.requestCount} calls • ${aiUsage.totalTokens} tokens",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(aiUsage.usageFraction)
                        .height(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(budgetColor)
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val caps = listOf(1.0 to "$1 / mo", 2.0 to "$2 / mo", 5.0 to "$5 / mo")
                caps.forEach { (capUsd, label) ->
                    FilterChip(
                        selected = preferences.aiUsage.monthlyBudgetCapUsd == capUsd,
                        onClick = { onSelectMonthlyBudgetCap(capUsd) },
                        label = { Text(label) },
                        modifier = Modifier.testTag("settings_ai_cap_${capUsd.toInt()}")
                    )
                }
            }

            Text(
                text = "Tip: Also set a $5/month server-side budget alert on Firebase project study1-416622 in AI Studio or Google Cloud Billing.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = { uriHandler.openUri("https://ai.studio/projects") },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ext.subtleBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("settings_ai_studio_billing_button")
                ) {
                    Text("AI Studio")
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                }
                OutlinedButton(
                    onClick = { uriHandler.openUri("https://console.cloud.google.com/billing") },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ext.subtleBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("settings_cloud_billing_button")
                ) {
                    Text("Cloud Billing")
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }

    val capCard: @Composable () -> Unit = {
        SettingsSectionCard(
            title = stringResource(R.string.settings_cap_title),
            subtitle = "Strictly enforced across multi-donor splits (including the fixed 3.5% processing fee)."
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val presets = listOf(25.0 to "25% Standard", 15.0 to "15% Careful", 9.0 to "9% Prime")
                presets.forEach { (cap, label) ->
                    FilterChip(
                        selected = preferences.targetCapPct == cap,
                        onClick = { onSelectCapPct(cap) },
                        label = { Text(label) },
                        modifier = Modifier.testTag("settings_cap_${cap.toInt()}")
                    )
                }
            }
        }
    }

    val appearanceCard: @Composable () -> Unit = {
        SettingsSectionCard(
            title = stringResource(R.string.settings_appearance_title),
            subtitle = "Choose how FoldCredit adapts to light and dark surfaces."
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val options = listOf(
                    ThemeMode.SYSTEM to stringResource(R.string.settings_theme_system),
                    ThemeMode.DARK to stringResource(R.string.settings_theme_dark),
                    ThemeMode.LIGHT to stringResource(R.string.settings_theme_light)
                )
                options.forEach { (mode, label) ->
                    FilterChip(
                        selected = preferences.themeMode == mode,
                        onClick = { onSelectThemeMode(mode) },
                        label = { Text(label) },
                        modifier = Modifier.testTag("settings_theme_${mode.key}")
                    )
                }
            }
        }
    }

    val welcomeCard: @Composable () -> Unit = {
        SettingsSectionCard(
            title = stringResource(R.string.settings_welcome_title),
            subtitle = stringResource(R.string.settings_welcome_desc)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onPreviewWelcome,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ext.subtleBorder),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("settings_preview_welcome_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.settings_view_welcome))
                }

                Switch(
                    checked = preferences.showWelcomeOnLaunch,
                    onCheckedChange = onToggleWelcomeOnLaunch,
                    modifier = Modifier.testTag("settings_welcome_switch")
                )
            }
        }
    }

    val dataCard: @Composable () -> Unit = {
        SettingsSectionCard(
            title = "Local Storage & Clean Uninstall Privacy",
            subtitle = "All cards and preferences stay private on-device ($0/month Room database) with cloud backups disabled—uninstalling FoldCredit permanently deletes all local data and caches."
        ) {
            OutlinedButton(
                onClick = onLoadSamplePortfolio,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ext.aiAccent.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("settings_load_sample_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = ext.aiAccent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Load Sample Portfolio (4 Cards)",
                    color = ext.aiAccent
                )
            }

            OutlinedButton(
                onClick = { showClearDialog = true },
                enabled = cardCount > 0,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    1.dp,
                    if (cardCount > 0) ext.danger.copy(alpha = 0.5f) else ext.subtleBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("settings_clear_data_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = if (cardCount > 0) ext.danger else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (cardCount > 0) {
                        "${stringResource(R.string.settings_clear_data)} ($cardCount)"
                    } else {
                        stringResource(R.string.settings_clear_data)
                    },
                    color = if (cardCount > 0) ext.danger else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isExpandedTablet = maxWidth >= 840.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = if (isExpandedTablet) 1120.dp else 720.dp),
            contentPadding = PaddingValues(
                start = if (isExpandedTablet) 24.dp else 20.dp,
                end = if (isExpandedTablet) 24.dp else 20.dp,
                top = 20.dp,
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item(key = "settings_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TopRightProfileChip(
                        displayName = preferences.userDisplayName,
                        onClick = onEditProfileClick
                    )
                }
            }

            if (isExpandedTablet) {
                item(key = "tablet_settings_grid") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            profileCard()
                            capCard()
                            appearanceCard()
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            aiBudgetCard()
                            welcomeCard()
                            dataCard()
                        }
                    }
                }
            } else {
                item(key = "settings_profile") { profileCard() }
                item(key = "settings_ai_budget") { aiBudgetCard() }
                item(key = "settings_cap") { capCard() }
                item(key = "settings_appearance") { appearanceCard() }
                item(key = "settings_welcome") { welcomeCard() }
                item(key = "settings_data") { dataCard() }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(stringResource(R.string.settings_clear_confirm_title)) },
            text = { Text(stringResource(R.string.settings_clear_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearAllData()
                    },
                    modifier = Modifier.testTag("confirm_clear_all_button")
                ) {
                    Text(
                        text = stringResource(R.string.settings_clear_confirm_action),
                        color = ext.danger
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    val ext = LocalFoldCreditColors.current
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.subtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            content()
        }
    }
}
