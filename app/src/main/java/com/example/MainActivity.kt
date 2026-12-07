package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ai.configureAppCheck
import com.example.data.CardSnapshot
import com.example.ui.components.CardPickerAndEditorSheet
import com.example.ui.components.EditProfileNameDialog
import com.example.ui.screens.PayoffPlanScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.theme.FoldCreditTheme
import com.example.viewmodel.FoldCreditViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
private object WelcomeRoute

@Serializable
private object MainShellRoute

private enum class AppDestination(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    WALLET(
        labelRes = R.string.nav_wallet,
        selectedIcon = Icons.Rounded.AccountBalanceWallet,
        unselectedIcon = Icons.Outlined.AccountBalanceWallet,
        testTag = "nav_tab_wallet"
    ),
    PAYOFF(
        labelRes = R.string.nav_payoff,
        selectedIcon = Icons.Rounded.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        testTag = "nav_tab_payoff"
    ),
    SETTINGS(
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_tab_settings"
    )
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE any UI,
        // ViewModels, or Firebase operations.
        configureAppCheck(this, intent)

        // STEP 2: Enable full edge-to-edge rendering
        enableEdgeToEdge()

        setContent {
            FoldCreditRootApp()
        }
    }
}

@Composable
private fun FoldCreditRootApp(
    viewModel: FoldCreditViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val donorAdviceState by viewModel.donorAdviceState.collectAsStateWithLifecycle()

    FoldCreditTheme(themeMode = uiState.preferences.themeMode) {
        val navController = rememberNavController()
        val snackbarHostState = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()

        val initialRoute: Any = remember {
            if (uiState.preferences.showWelcomeOnLaunch) WelcomeRoute else MainShellRoute
        }

        var showCardSheet by rememberSaveable { mutableStateOf(false) }
        var showProfileDialog by rememberSaveable { mutableStateOf(false) }
        var editingCardId by rememberSaveable { mutableStateOf<Long?>(null) }
        var currentDestination by rememberSaveable { mutableStateOf(AppDestination.WALLET) }

        val editingSnapshot: CardSnapshot? = remember(editingCardId, uiState.portfolio.cards) {
            editingCardId?.let { id -> uiState.portfolio.cards.firstOrNull { it.entity.id == id } }
        }

        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            NavHost(
                navController = navController,
                startDestination = initialRoute
            ) {
                composable<WelcomeRoute> {
                    WelcomeScreen(
                        cardCount = uiState.portfolio.cards.size,
                        onOpenWallet = {
                            currentDestination = AppDestination.WALLET
                            navController.navigate(MainShellRoute) {
                                popUpTo<WelcomeRoute> { inclusive = true }
                            }
                        },
                        onAddFirstCard = {
                            currentDestination = AppDestination.WALLET
                            editingCardId = null
                            showCardSheet = true
                            navController.navigate(MainShellRoute) {
                                popUpTo<WelcomeRoute> { inclusive = true }
                            }
                        }
                    )
                }

                composable<MainShellRoute> {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val useNavigationRail = maxWidth >= 600.dp

                        Scaffold(
                            contentWindowInsets = WindowInsets.safeDrawing,
                            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                            bottomBar = {
                                if (!useNavigationRail) {
                                    NavigationBar(
                                        containerColor = MaterialTheme.colorScheme.surface
                                    ) {
                                        AppDestination.entries.forEach { destination ->
                                            val selected = currentDestination == destination
                                            NavigationBarItem(
                                                selected = selected,
                                                onClick = { currentDestination = destination },
                                                icon = {
                                                    Icon(
                                                        imageVector = if (selected) {
                                                            destination.selectedIcon
                                                        } else {
                                                            destination.unselectedIcon
                                                        },
                                                        contentDescription = stringResource(destination.labelRes)
                                                    )
                                                },
                                                label = { Text(stringResource(destination.labelRes)) },
                                                modifier = Modifier.testTag(destination.testTag)
                                            )
                                        }
                                    }
                                }
                            },
                            floatingActionButton = {
                                if (currentDestination == AppDestination.WALLET) {
                                    ExtendedFloatingActionButton(
                                        onClick = {
                                            editingCardId = null
                                            showCardSheet = true
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Add,
                                                contentDescription = null
                                            )
                                        },
                                        text = { Text(stringResource(R.string.wallet_add_card)) },
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.testTag("wallet_add_card_fab")
                                    )
                                }
                            }
                        ) { innerPadding ->
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                            ) {
                                if (useNavigationRail) {
                                    NavigationRail(
                                        containerColor = MaterialTheme.colorScheme.surface
                                    ) {
                                        AppDestination.entries.forEach { destination ->
                                            val selected = currentDestination == destination
                                            NavigationRailItem(
                                                selected = selected,
                                                onClick = { currentDestination = destination },
                                                icon = {
                                                    Icon(
                                                        imageVector = if (selected) {
                                                            destination.selectedIcon
                                                        } else {
                                                            destination.unselectedIcon
                                                        },
                                                        contentDescription = stringResource(destination.labelRes)
                                                    )
                                                },
                                                label = { Text(stringResource(destination.labelRes)) },
                                                modifier = Modifier.testTag(destination.testTag)
                                            )
                                        }
                                    }
                                }

                                when (currentDestination) {
                                    AppDestination.WALLET -> WalletScreen(
                                        portfolio = uiState.portfolio,
                                        userDisplayName = uiState.preferences.userDisplayName,
                                        onEditProfileClick = { showProfileDialog = true },
                                        onAddCardClick = {
                                            editingCardId = null
                                            showCardSheet = true
                                        },
                                        onLoadSampleClick = {
                                            viewModel.loadSamplePortfolio()
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Added 4 sample cards to your Wallet.")
                                            }
                                        },
                                        onCardClick = { snapshot ->
                                            editingCardId = snapshot.entity.id
                                            showCardSheet = true
                                        },
                                        modifier = Modifier.weight(1f)
                                    )

                                    AppDestination.PAYOFF -> PayoffPlanScreen(
                                        portfolio = uiState.portfolio,
                                        userDisplayName = uiState.preferences.userDisplayName,
                                        selectedTargetCardId = uiState.selectedTargetCardId,
                                        plannedAmount = uiState.plannedAmount,
                                        localDonorPlan = uiState.localDonorPlan,
                                        aiUsage = uiState.preferences.aiUsage,
                                        donorAdviceState = donorAdviceState,
                                        onEditProfileClick = { showProfileDialog = true },
                                        onSelectTargetCard = { viewModel.selectTargetCard(it) },
                                        onUpdatePlannedAmount = { viewModel.updatePlannedAmount(it) },
                                        onAskGemini = { target, amount ->
                                            viewModel.askGeminiForDonor(target, amount)
                                        },
                                        onAddCardClick = {
                                            editingCardId = null
                                            showCardSheet = true
                                        },
                                        onLoadSampleClick = {
                                            viewModel.loadSamplePortfolio()
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Added 4 sample cards to your Wallet.")
                                            }
                                        },
                                        onOpenSettingsClick = {
                                            currentDestination = AppDestination.SETTINGS
                                        },
                                        modifier = Modifier.weight(1f)
                                    )

                                    AppDestination.SETTINGS -> SettingsScreen(
                                        preferences = uiState.preferences,
                                        cardCount = uiState.portfolio.cards.size,
                                        onEditProfileClick = { showProfileDialog = true },
                                        onSelectCapPct = { viewModel.setTargetCapPct(it) },
                                        onSelectMonthlyBudgetCap = { viewModel.setMonthlyBudgetCapUsd(it) },
                                        onSelectThemeMode = { viewModel.setThemeMode(it) },
                                        onToggleWelcomeOnLaunch = { viewModel.setShowWelcomeOnLaunch(it) },
                                        onPreviewWelcome = {
                                            navController.navigate(WelcomeRoute)
                                        },
                                        onLoadSamplePortfolio = {
                                            viewModel.loadSamplePortfolio()
                                            currentDestination = AppDestination.WALLET
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Added 4 sample cards alongside your saved cards.")
                                            }
                                        },
                                        onClearAllData = {
                                            viewModel.clearAllCards()
                                            scope.launch {
                                                snackbarHostState.showSnackbar("All saved cards and local caches cleared.")
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showCardSheet) {
                CardPickerAndEditorSheet(
                    editingCard = editingSnapshot,
                    onDismiss = {
                        showCardSheet = false
                        editingCardId = null
                    },
                    onSaveNew = { catalogId, limit, balance, statementBalance, dueDay, closeDay, isNpsl ->
                        viewModel.addCard(
                            catalogId = catalogId,
                            creditLimit = limit,
                            currentBalance = balance,
                            statementBalance = statementBalance,
                            dueDay = dueDay,
                            closeDay = closeDay,
                            isNpsl = isNpsl
                        )
                        scope.launch {
                            snackbarHostState.showSnackbar("Card added to your Wallet.")
                        }
                    },
                    onUpdateExisting = { existing, limit, balance, statementBalance, dueDay, closeDay, isNpsl ->
                        viewModel.updateCard(
                            existing = existing.entity,
                            creditLimit = limit,
                            currentBalance = balance,
                            statementBalance = statementBalance,
                            dueDay = dueDay,
                            closeDay = closeDay,
                            isNpsl = isNpsl
                        )
                        scope.launch {
                            snackbarHostState.showSnackbar("Card details updated.")
                        }
                    },
                    onDeleteExisting = { cardId ->
                        viewModel.deleteCard(cardId)
                        scope.launch {
                            snackbarHostState.showSnackbar("Card removed.")
                        }
                    }
                )
            }

            if (showProfileDialog) {
                EditProfileNameDialog(
                    currentName = uiState.preferences.userDisplayName,
                    onDismiss = { showProfileDialog = false },
                    onSave = { newName ->
                        viewModel.setUserDisplayName(newName)
                        showProfileDialog = false
                        scope.launch {
                            val trimmed = newName.trim()
                            snackbarHostState.showSnackbar(
                                if (trimmed.isNotEmpty()) "Profile updated to $trimmed." else "Profile name cleared."
                            )
                        }
                    }
                )
            }
        }
    }
}
