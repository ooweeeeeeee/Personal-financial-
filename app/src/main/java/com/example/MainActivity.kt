package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.TrendingDown
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.BiometricLockPreferences
import com.example.data.DailySpend
import com.example.data.ExtraIncomeItem
import com.example.data.FinanceRepository
import com.example.data.MonthlyBill
import com.example.data.PayStream
import com.example.data.SavingsGoal
import com.example.data.currentDateKey
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.BiometricAvailability
import com.example.ui.auth.BiometricLockScreen
import com.example.ui.auth.checkBiometricAvailability
import com.example.ui.auth.findFragmentActivity
import com.example.ui.auth.openBiometricEnrollSettings
import com.example.ui.auth.showBiometricPrompt
import com.example.ui.auth.signOutUser
import com.example.ui.components.AuraCard
import com.example.ui.components.DailyPayAdvanceSheet
import com.example.ui.components.GeminiAuraBackground
import com.example.ui.components.rememberHapticPerformer
import kotlinx.coroutines.launch
import com.example.ui.screens.AddDebtAccountSheet
import com.example.ui.screens.AdjustSavingsAmountSheet
import com.example.ui.screens.BillsScreen
import com.example.ui.screens.ConfirmActionDialog
import com.example.ui.screens.DailySpendHistorySheet
import com.example.ui.screens.DebtScreen
import com.example.ui.screens.EditBillSheet
import com.example.ui.screens.EditCurrentCalcSheet
import com.example.ui.screens.EditExtraIncomeSheet
import com.example.ui.screens.EditPayStreamSheet
import com.example.ui.screens.EditSavingsGoalSheet
import com.example.ui.screens.HouseholdSyncSheet
import com.example.ui.screens.HouseholdSyncTab
import com.example.ui.screens.IncomePlanScreen
import com.example.ui.screens.LogDailySpendSheet
import com.example.ui.screens.LogDebtPaymentDialog
import com.example.ui.screens.MonthlyHistorySheet
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.QuickBankCheckInSheet
import com.example.ui.screens.QuickDebtAccountSheet
import com.example.ui.screens.SavingsQuickTemplate
import com.example.ui.screens.SavingsScreen
import com.example.ui.screens.WipeNewMonthSheet
import java.util.Calendar
import com.example.ui.theme.AuraLedgerTheme
import com.example.ui.theme.DeficitCoral
import com.example.ui.theme.DeficitCoralContainer
import com.example.ui.theme.FrostedSurfaceStrong
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SurplusEmerald
import com.example.ui.theme.SurplusEmeraldContainer
import com.example.ui.viewmodel.FinanceUiState
import com.example.ui.viewmodel.FinanceViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class LedgerTab(
    val routeId: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    OVERVIEW("overview", R.string.nav_overview, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    BILLS("bills", R.string.nav_bills, Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong),
    DEBT("debt", R.string.nav_debt, Icons.Rounded.TrendingDown, Icons.Outlined.TrendingDown),
    SAVINGS("savings", R.string.nav_savings, Icons.Rounded.Savings, Icons.Outlined.Savings),
    INCOME("income", R.string.nav_income, Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet)
}

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT
            )
        )
        setContent {
            AuraLedgerTheme {
                AppRoot()
            }
        }
    }
}

@Composable
private fun AppRoot() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val biometricPrefs = remember(context) { BiometricLockPreferences(context) }

    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }
    val biometricLockEnabledState by biometricPrefs.isBiometricLockEnabled
        .collectAsStateWithLifecycle(initialValue = null)
    var biometricAvailability by remember(context) {
        mutableStateOf(checkBiometricAvailability(context))
    }
    var isAppUnlocked by rememberSaveable { mutableStateOf(false) }
    var isBiometricPromptInProgress by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser == null) {
                isAppUnlocked = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    // Re-lock whenever the app moves to background (if biometric lock is enabled) and
    // refresh device biometric availability when returning from system settings.
    DisposableEffect(lifecycleOwner, biometricLockEnabledState, context) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    biometricAvailability = checkBiometricAvailability(context)
                }
                Lifecycle.Event.ON_STOP -> {
                    val isConfigChange = context.findFragmentActivity()?.isChangingConfigurations == true
                    if (biometricLockEnabledState == true && !isBiometricPromptInProgress && !isConfigChange) {
                        isAppUnlocked = false
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = {
                isAppUnlocked = true
                currentUser = Firebase.auth.currentUser
            }
        )
    } else {
        val uid = user.uid
        val lockPref = biometricLockEnabledState
        val needsBiometricGate = lockPref == true &&
            biometricAvailability == BiometricAvailability.AVAILABLE &&
            !isAppUnlocked

        when {
            // Wait briefly for local security preference before exposing financial data
            lockPref == null -> {
                GeminiAuraBackground(isPositiveCashFlow = true, intensity = 1.15f) {
                    LoadingWorkspaceView()
                }
            }
            needsBiometricGate -> {
                BiometricLockScreen(
                    userDisplayName = user.displayName?.substringBefore(" "),
                    onPromptVisibilityChanged = { visible ->
                        isBiometricPromptInProgress = visible
                    },
                    onUnlocked = { isAppUnlocked = true },
                    onSignOut = {
                        isAppUnlocked = false
                        signOutUser(
                            credentialManager = credentialManager,
                            scope = scope
                        )
                    }
                )
            }
            else -> {
                key(uid) {
                    AuthenticatedLedgerShell(
                        currentUserId = uid,
                        userDisplayName = user.displayName?.substringBefore(" "),
                        userEmail = user.email,
                        biometricLockEnabled = lockPref,
                        biometricAvailability = biometricAvailability,
                        onSetBiometricLockEnabled = { enabled ->
                            scope.launch {
                                biometricPrefs.setBiometricLockEnabled(enabled)
                            }
                            if (enabled) {
                                isAppUnlocked = true
                            }
                        },
                        onPromptVisibilityChanged = { visible ->
                            isBiometricPromptInProgress = visible
                        },
                        onLockAppNow = {
                            isAppUnlocked = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedLedgerShell(
    currentUserId: String,
    userDisplayName: String?,
    userEmail: String?,
    biometricLockEnabled: Boolean,
    biometricAvailability: BiometricAvailability,
    onSetBiometricLockEnabled: (Boolean) -> Unit,
    onPromptVisibilityChanged: (Boolean) -> Unit,
    onLockAppNow: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberHapticPerformer()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val enablePromptTitle = stringResource(R.string.biometric_prompt_enable_title)
    val enablePromptSubtitle = stringResource(R.string.biometric_prompt_enable_subtitle)
    val disablePromptTitle = stringResource(R.string.biometric_prompt_disable_title)
    val disablePromptSubtitle = stringResource(R.string.biometric_prompt_disable_subtitle)
    val cancelLabel = stringResource(R.string.action_cancel)

    val viewModel: FinanceViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                FinanceViewModel(
                    repository = FinanceRepository(db),
                    currentUserId = currentUserId,
                    defaultUserDisplayName = userDisplayName.orEmpty(),
                    userEmail = userEmail.orEmpty()
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val billFilter by viewModel.billFilter.collectAsStateWithLifecycle()
    val billSort by viewModel.billSort.collectAsStateWithLifecycle()
    val isSyncActionRunning by viewModel.isSyncActionRunning.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    var selectedTab by rememberSaveable { mutableStateOf(LedgerTab.OVERVIEW) }

    // Back gesture from secondary tabs returns smoothly to Overview
    BackHandler(enabled = selectedTab != LedgerTab.OVERVIEW) {
        haptics.tick()
        selectedTab = LedgerTab.OVERVIEW
    }

    // Reactive Aurora Borealis mood based on the active screen's live cash-flow numbers
    val isPositiveCashFlow = when (val state = uiState) {
        is FinanceUiState.Success -> when (selectedTab) {
            LedgerTab.OVERVIEW, LedgerTab.BILLS, LedgerTab.SAVINGS -> state.summary.currentCalcLeft >= 0.0
            LedgerTab.DEBT -> state.summary.totalDebt <= 0.0
            LedgerTab.INCOME -> state.summary.monthlyDiff >= 0.0
        }
        is FinanceUiState.Error -> false
        is FinanceUiState.Loading -> true
    }

    val navActiveColor = if (isPositiveCashFlow) SurplusEmerald else DeficitCoral
    val navIndicatorColor = if (isPositiveCashFlow) SurplusEmeraldContainer else DeficitCoralContainer

    // Modal editors & dialogs
    var showQuickBankCheckIn by remember { mutableStateOf(false) }
    var showDailyPaySheet by remember { mutableStateOf(false) }
    var dailyPayStartInEditMode by remember { mutableStateOf(false) }
    var quickDebtTarget by remember { mutableStateOf<MonthlyBill?>(null) }
    var showEditCurrentCalc by remember { mutableStateOf(false) }
    var editingBill by remember { mutableStateOf<MonthlyBill?>(null) }
    var showAddBill by remember { mutableStateOf(false) }
    var showAddDebtAccount by remember { mutableStateOf(false) }
    var payingDebtBill by remember { mutableStateOf<MonthlyBill?>(null) }
    var editingPayStream by remember { mutableStateOf<PayStream?>(null) }
    var showAddPayStream by remember { mutableStateOf(false) }
    var showAddExtraIncome by remember { mutableStateOf(false) }
    var editingExtraIncome by remember { mutableStateOf<ExtraIncomeItem?>(null) }
    var convertingLegacyExtra by remember { mutableStateOf(false) }
    var showAddSavingsGoal by remember { mutableStateOf(false) }
    var savingsGoalTemplate by remember { mutableStateOf<SavingsQuickTemplate?>(null) }
    var editingSavingsGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var adjustingSavingsGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var showWipeNewMonthSheet by remember { mutableStateOf(false) }
    var showMonthlyHistorySheet by remember { mutableStateOf(false) }
    var showLogDailySpend by remember { mutableStateOf(false) }
    var editingDailySpend by remember { mutableStateOf<DailySpend?>(null) }
    var showDailySpendHistory by remember { mutableStateOf(false) }
    var showHouseholdSyncSheet by remember { mutableStateOf(false) }
    var householdSyncInitialTab by remember { mutableStateOf(HouseholdSyncTab.SHARE_MY_LEDGER) }
    var showResetBaselineDialog by remember { mutableStateOf(false) }

    GeminiAuraBackground(
        isPositiveCashFlow = isPositiveCashFlow,
        intensity = 1.0f
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar(
                            containerColor = FrostedSurfaceStrong,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            LedgerTab.entries.forEach { tab ->
                                val selected = selectedTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        if (!selected) {
                                            haptics.tick()
                                            selectedTab = tab
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(tab.labelRes),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = navActiveColor,
                                        selectedTextColor = navActiveColor,
                                        indicatorColor = navIndicatorColor,
                                        unselectedIconColor = InkSecondary,
                                        unselectedTextColor = InkSecondary
                                    ),
                                    modifier = Modifier.testTag("nav_tab_${tab.routeId}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavRail) {
                        NavigationRail(
                            containerColor = FrostedSurfaceStrong,
                            modifier = Modifier
                                .fillMaxHeight()
                                .statusBarsPadding()
                        ) {
                            Spacer(modifier = Modifier.height(16.dp))
                            LedgerTab.entries.forEach { tab ->
                                val selected = selectedTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        if (!selected) {
                                            haptics.tick()
                                            selectedTab = tab
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(tab.labelRes),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = navActiveColor,
                                        selectedTextColor = navActiveColor,
                                        indicatorColor = navIndicatorColor,
                                        unselectedIconColor = InkSecondary,
                                        unselectedTextColor = InkSecondary
                                    ),
                                    modifier = Modifier.testTag("rail_tab_${tab.routeId}")
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 840.dp)
                                .fillMaxSize()
                        ) {
                            when (val state = uiState) {
                                is FinanceUiState.Loading -> {
                                    LoadingWorkspaceView()
                                }
                                is FinanceUiState.Error -> {
                                    ErrorWorkspaceView(
                                        message = state.message,
                                        onRetry = {
                                            haptics.click()
                                            viewModel.ensureBaselineSeeded()
                                        }
                                    )
                                }
                                is FinanceUiState.Success -> {
                                    val summary = state.summary
                                    when (selectedTab) {
                                        LedgerTab.OVERVIEW -> OverviewScreen(
                                            summary = summary,
                                            userDisplayName = userDisplayName,
                                            onQuickUpdateBank = { showQuickBankCheckIn = true },
                                            onEditCurrentCalc = { showEditCurrentCalc = true },
                                            onOpenDailyPay = { startEdit ->
                                                dailyPayStartInEditMode = startEdit
                                                showDailyPaySheet = true
                                            },
                                            onClearDailyPay = { viewModel.clearDailyPayAdvances() },
                                            onQuickUpdateDebt = { quickDebtTarget = it },
                                            onToggleBillPaid = viewModel::toggleBillPaid,
                                            onEditBill = { editingBill = it },
                                            onNavigateToBills = { selectedTab = LedgerTab.BILLS },
                                            onNavigateToDebt = { selectedTab = LedgerTab.DEBT },
                                            onNavigateToIncome = { selectedTab = LedgerTab.INCOME },
                                            onOpenWipeNewMonth = { showWipeNewMonthSheet = true },
                                            onOpenMonthlyHistory = { showMonthlyHistorySheet = true },
                                            onLogDailySpend = {
                                                editingDailySpend = null
                                                showLogDailySpend = true
                                            },
                                            onEditDailySpend = { spend ->
                                                editingDailySpend = spend
                                                showLogDailySpend = true
                                            },
                                            onOpenDailySpendHistory = { showDailySpendHistory = true },
                                            onOpenHouseholdSync = {
                                                householdSyncInitialTab = HouseholdSyncTab.SHARE_MY_LEDGER
                                                showHouseholdSyncSheet = true
                                            }
                                        )

                                        LedgerTab.BILLS -> BillsScreen(
                                            summary = summary,
                                            activeFilter = billFilter,
                                            activeSort = billSort,
                                            onSelectFilter = viewModel::setBillFilter,
                                            onSelectSort = viewModel::setBillSort,
                                            onToggleBillPaid = viewModel::toggleBillPaid,
                                            onEditBill = { editingBill = it },
                                            onAddBill = { showAddBill = true },
                                            onRequestNewMonthReset = { showWipeNewMonthSheet = true }
                                        )

                                        LedgerTab.DEBT -> DebtScreen(
                                            summary = summary,
                                            onAddDebtAccount = { showAddDebtAccount = true },
                                            onLogDebtPayment = { payingDebtBill = it },
                                            onQuickUpdateDebt = { quickDebtTarget = it },
                                            onEditBill = { editingBill = it }
                                        )

                                        LedgerTab.SAVINGS -> SavingsScreen(
                                            summary = summary,
                                            onAddGoal = { template ->
                                                savingsGoalTemplate = template
                                                editingSavingsGoal = null
                                                showAddSavingsGoal = true
                                            },
                                            onEditGoal = { goal ->
                                                savingsGoalTemplate = null
                                                editingSavingsGoal = goal
                                                showAddSavingsGoal = true
                                            },
                                            onAdjustGoalBalance = { goal ->
                                                adjustingSavingsGoal = goal
                                            }
                                        )

                                        LedgerTab.INCOME -> IncomePlanScreen(
                                            summary = summary,
                                            userEmail = userEmail,
                                            biometricLockEnabled = biometricLockEnabled,
                                            biometricAvailability = biometricAvailability,
                                            onToggleBiometricLock = { desiredEnabled ->
                                                val activity = context.findFragmentActivity()
                                                if (activity == null) {
                                                    scope.launch {
                                                        snackbarHostState.showSnackbar("Unable to launch biometric verification.")
                                                    }
                                                } else if (!desiredEnabled && biometricAvailability != BiometricAvailability.AVAILABLE) {
                                                    onSetBiometricLockEnabled(false)
                                                    scope.launch {
                                                        snackbarHostState.showSnackbar("Biometric app lock disabled")
                                                    }
                                                } else {
                                                    showBiometricPrompt(
                                                        activity = activity,
                                                        title = if (desiredEnabled) enablePromptTitle else disablePromptTitle,
                                                        subtitle = if (desiredEnabled) enablePromptSubtitle else disablePromptSubtitle,
                                                        cancelLabel = cancelLabel,
                                                        onPromptVisibilityChanged = onPromptVisibilityChanged,
                                                        onSuccess = {
                                                            haptics.confirm()
                                                            onSetBiometricLockEnabled(desiredEnabled)
                                                            scope.launch {
                                                                snackbarHostState.showSnackbar(
                                                                    if (desiredEnabled) {
                                                                        "Biometric app lock enabled"
                                                                    } else {
                                                                        "Biometric app lock disabled"
                                                                    }
                                                                )
                                                            }
                                                        },
                                                        onError = { errMsg ->
                                                            scope.launch {
                                                                snackbarHostState.showSnackbar(errMsg)
                                                            }
                                                        }
                                                    )
                                                }
                                            },
                                            onOpenBiometricSettings = {
                                                val opened = openBiometricEnrollSettings(context)
                                                if (!opened) {
                                                    scope.launch {
                                                        snackbarHostState.showSnackbar("Open device Security settings to set up fingerprint or face unlock.")
                                                    }
                                                }
                                            },
                                            onLockAppNow = onLockAppNow,
                                            onAddPayStream = { showAddPayStream = true },
                                            onEditPayStream = { editingPayStream = it },
                                            onAddExtraIncome = {
                                                convertingLegacyExtra = false
                                                editingExtraIncome = null
                                                showAddExtraIncome = true
                                            },
                                            onEditExtraIncome = { item ->
                                                convertingLegacyExtra = false
                                                editingExtraIncome = item
                                                showAddExtraIncome = true
                                            },
                                            onConvertLegacyExtra = {
                                                convertingLegacyExtra = true
                                                editingExtraIncome = null
                                                showAddExtraIncome = true
                                            },
                                            onRequestResetBaseline = { showResetBaselineDialog = true },
                                            onSignOut = {
                                                signOutUser(
                                                    credentialManager = credentialManager,
                                                    scope = scope
                                                )
                                            },
                                            onOpenHouseholdSync = { tab ->
                                                householdSyncInitialTab = tab
                                                showHouseholdSyncSheet = true
                                            }
                                        )
                                    }

                                    // --- Modal Editors & Dialogs ---
                                    if (showQuickBankCheckIn) {
                                        QuickBankCheckInSheet(
                                            profile = summary.profile,
                                            billsToGoTotal = summary.billsToGoTotal,
                                            onDismiss = { showQuickBankCheckIn = false },
                                            onOpenFullCurrentCalc = {
                                                showQuickBankCheckIn = false
                                                showEditCurrentCalc = true
                                            },
                                            onSaveBankBalance = { newBank ->
                                                showQuickBankCheckIn = false
                                                viewModel.quickUpdateBankBalance(newBank)
                                            }
                                        )
                                    }

                                    if (showDailyPaySheet) {
                                        DailyPayAdvanceSheet(
                                            profile = summary.profile,
                                            startInEditMode = dailyPayStartInEditMode,
                                            onDismiss = { showDailyPaySheet = false },
                                            onLogAdvance = { advanceAmount, feeAmount, saveDefault ->
                                                showDailyPaySheet = false
                                                viewModel.logDailyPayAdvance(
                                                    currentProfile = summary.profile,
                                                    advanceAmount = advanceAmount,
                                                    feeAmount = feeAmount,
                                                    saveAsDefaultFee = saveDefault
                                                )
                                            },
                                            onUpdateTotals = { advTotal, feesTotal, count, defaultFee ->
                                                showDailyPaySheet = false
                                                viewModel.updateDailyPayTotals(
                                                    advanceTotal = advTotal,
                                                    feesTotal = feesTotal,
                                                    transferCount = count,
                                                    defaultFee = defaultFee
                                                )
                                            },
                                            onClearAdvances = {
                                                showDailyPaySheet = false
                                                viewModel.clearDailyPayAdvances()
                                            }
                                        )
                                    }

                                    val activeQuickDebt = quickDebtTarget
                                    if (activeQuickDebt != null) {
                                        QuickDebtAccountSheet(
                                            bill = activeQuickDebt,
                                            onDismiss = { quickDebtTarget = null },
                                            onSave = { newBal, newApr, newPay, autoUpd ->
                                                quickDebtTarget = null
                                                viewModel.quickUpdateDebtAccount(
                                                    bill = activeQuickDebt,
                                                    debtBalance = newBal,
                                                    apr = newApr,
                                                    monthlyPayment = newPay,
                                                    autoUpdateDebt = autoUpd
                                                )
                                            }
                                        )
                                    }

                                    if (showEditCurrentCalc) {
                                        EditCurrentCalcSheet(
                                            profile = summary.profile,
                                            billsToGoTotal = summary.billsToGoTotal,
                                            onDismiss = { showEditCurrentCalc = false },
                                            onSave = { bank, expected, extra ->
                                                showEditCurrentCalc = false
                                                viewModel.updateCurrentCalc(bank, expected, extra)
                                            }
                                        )
                                    }

                                    if (showAddDebtAccount) {
                                        val nextOrder = (summary.bills.maxOfOrNull { it.sortOrder } ?: -1L) + 1L
                                        AddDebtAccountSheet(
                                            onDismiss = { showAddDebtAccount = false },
                                            onSave = { name, debtBalance, debtType, monthlyPayment, apr, dueDay, autoUpdateDebt ->
                                                showAddDebtAccount = false
                                                viewModel.saveBill(
                                                    existingBill = null,
                                                    name = name,
                                                    amount = monthlyPayment,
                                                    dueDay = dueDay,
                                                    paid = false,
                                                    debtBalance = debtBalance,
                                                    debtType = debtType,
                                                    apr = apr,
                                                    autoUpdateDebt = autoUpdateDebt,
                                                    nextSortOrder = nextOrder
                                                )
                                            }
                                        )
                                    }

                                    if (showAddExtraIncome || editingExtraIncome != null) {
                                        val targetExtra = editingExtraIncome
                                        val nextOrder = (summary.extraIncomes.maxOfOrNull { it.sortOrder } ?: -1L) + 1L
                                        val shouldClearLegacy = convertingLegacyExtra ||
                                            (summary.extraIncomes.isEmpty() && summary.profile.monthlyExtra > 0.004)
                                        EditExtraIncomeSheet(
                                            existingItem = targetExtra,
                                            initialTitle = if (convertingLegacyExtra) {
                                                summary.profile.monthlyExtraDescription.ifBlank { "Monthly Extra" }
                                            } else "",
                                            initialAmount = if (convertingLegacyExtra) summary.profile.monthlyExtra else 0.0,
                                            initialSourceNote = if (convertingLegacyExtra) summary.profile.monthlyExtraDescription else "",
                                            onDismiss = {
                                                showAddExtraIncome = false
                                                editingExtraIncome = null
                                                convertingLegacyExtra = false
                                            },
                                            onSave = { title, amount, sourceNote ->
                                                showAddExtraIncome = false
                                                editingExtraIncome = null
                                                convertingLegacyExtra = false
                                                viewModel.saveExtraIncome(
                                                    existingItem = targetExtra,
                                                    title = title,
                                                    amount = amount,
                                                    sourceNote = sourceNote,
                                                    nextSortOrder = nextOrder,
                                                    clearLegacyProfileExtra = shouldClearLegacy
                                                )
                                            },
                                            onDelete = if (targetExtra != null) {
                                                { id ->
                                                    showAddExtraIncome = false
                                                    editingExtraIncome = null
                                                    convertingLegacyExtra = false
                                                    val isLastItem = summary.extraIncomes.size <= 1
                                                    viewModel.deleteExtraIncome(
                                                        itemId = id,
                                                        alsoClearLegacyProfileExtra = isLastItem
                                                    )
                                                }
                                            } else null
                                        )
                                    }

                                    if (showAddSavingsGoal || editingSavingsGoal != null) {
                                        val targetGoal = editingSavingsGoal
                                        val nextOrder = (summary.savingsGoals.maxOfOrNull { it.sortOrder } ?: -1L) + 1L
                                        EditSavingsGoalSheet(
                                            existingGoal = targetGoal,
                                            template = savingsGoalTemplate,
                                            onDismiss = {
                                                showAddSavingsGoal = false
                                                editingSavingsGoal = null
                                                savingsGoalTemplate = null
                                            },
                                            onSave = { name, category, note, currentAmount, targetAmount, monthlyContribution ->
                                                showAddSavingsGoal = false
                                                editingSavingsGoal = null
                                                savingsGoalTemplate = null
                                                viewModel.saveSavingsGoal(
                                                    existingGoal = targetGoal,
                                                    name = name,
                                                    category = category,
                                                    note = note,
                                                    currentAmount = currentAmount,
                                                    targetAmount = targetAmount,
                                                    monthlyContribution = monthlyContribution,
                                                    nextSortOrder = nextOrder
                                                )
                                            },
                                            onDelete = if (targetGoal != null) {
                                                { id ->
                                                    showAddSavingsGoal = false
                                                    editingSavingsGoal = null
                                                    savingsGoalTemplate = null
                                                    viewModel.deleteSavingsGoal(id)
                                                }
                                            } else null
                                        )
                                    }

                                    val activeSavingsAdjust = adjustingSavingsGoal
                                    if (activeSavingsAdjust != null) {
                                        AdjustSavingsAmountSheet(
                                            goal = activeSavingsAdjust,
                                            onDismiss = { adjustingSavingsGoal = null },
                                            onApplyDelta = { delta ->
                                                adjustingSavingsGoal = null
                                                viewModel.adjustSavingsGoalAmount(activeSavingsAdjust, delta)
                                            }
                                        )
                                    }

                                    if (showAddBill || editingBill != null) {
                                        val targetBill = editingBill
                                        val nextOrder = (summary.bills.maxOfOrNull { it.sortOrder } ?: -1L) + 1L
                                        EditBillSheet(
                                            existingBill = targetBill,
                                            onDismiss = {
                                                showAddBill = false
                                                editingBill = null
                                            },
                                            onSave = { name, amount, dueDay, paid, debtBalance, debtType, apr, autoUpdateDebt ->
                                                showAddBill = false
                                                editingBill = null
                                                viewModel.saveBill(
                                                    existingBill = targetBill,
                                                    name = name,
                                                    amount = amount,
                                                    dueDay = dueDay,
                                                    paid = paid,
                                                    debtBalance = debtBalance,
                                                    debtType = debtType,
                                                    apr = apr,
                                                    autoUpdateDebt = autoUpdateDebt,
                                                    nextSortOrder = nextOrder
                                                )
                                            },
                                            onDelete = if (targetBill != null) {
                                                { id ->
                                                    showAddBill = false
                                                    editingBill = null
                                                    viewModel.deleteBill(id)
                                                }
                                            } else null
                                        )
                                    }

                                    val debtTarget = payingDebtBill
                                    if (debtTarget != null) {
                                        LogDebtPaymentDialog(
                                            bill = debtTarget,
                                            onDismiss = { payingDebtBill = null },
                                            onConfirm = { amount, markPaid ->
                                                payingDebtBill = null
                                                viewModel.logDebtPayment(debtTarget, amount, markPaid)
                                            }
                                        )
                                    }

                                    if (showAddPayStream || editingPayStream != null) {
                                        val targetStream = editingPayStream
                                        val nextOrder = (summary.payStreams.maxOfOrNull { it.sortOrder } ?: -1L) + 1L
                                        EditPayStreamSheet(
                                            existingStream = targetStream,
                                            onDismiss = {
                                                showAddPayStream = false
                                                editingPayStream = null
                                            },
                                            onSave = { personName, payAmount, frequency ->
                                                showAddPayStream = false
                                                editingPayStream = null
                                                viewModel.savePayStream(
                                                    existingStream = targetStream,
                                                    personName = personName,
                                                    payAmount = payAmount,
                                                    frequency = frequency,
                                                    nextSortOrder = nextOrder
                                                )
                                            },
                                            onDelete = if (targetStream != null) {
                                                { id ->
                                                    showAddPayStream = false
                                                    editingPayStream = null
                                                    viewModel.deletePayStream(id)
                                                }
                                            } else null
                                        )
                                    }

                                    if (showWipeNewMonthSheet) {
                                        WipeNewMonthSheet(
                                            summary = summary,
                                            onDismiss = { showWipeNewMonthSheet = false },
                                            onConfirmWipe = { options ->
                                                showWipeNewMonthSheet = false
                                                viewModel.archiveAndWipeMonth(summary, options)
                                            }
                                        )
                                    }

                                    if (showMonthlyHistorySheet) {
                                        MonthlyHistorySheet(
                                            snapshots = summary.monthlySnapshots,
                                            onDismiss = { showMonthlyHistorySheet = false },
                                            onOpenWipeMonth = {
                                                showMonthlyHistorySheet = false
                                                showWipeNewMonthSheet = true
                                            },
                                            onDeleteSnapshot = { snap ->
                                                viewModel.deleteMonthlySnapshot(snap.id)
                                            }
                                        )
                                    }

                                    if (showLogDailySpend || editingDailySpend != null) {
                                        val targetSpend = editingDailySpend
                                        val todayKey = remember { currentDateKey() }
                                        val daysRemaining = remember {
                                            val cal = Calendar.getInstance()
                                            val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                                            val today = cal.get(Calendar.DAY_OF_MONTH)
                                            (maxDay - today + 1).coerceAtLeast(1)
                                        }
                                        val dailySafeBudget = if (summary.currentCalcLeft >= 0.0) {
                                            summary.currentCalcLeft / daysRemaining
                                        } else 0.0
                                        LogDailySpendSheet(
                                            existingSpend = targetSpend,
                                            dailySafeBudgetPerDay = dailySafeBudget,
                                            todayAlreadyDeducted = summary.deductedSpentOnDate(todayKey),
                                            onDismiss = {
                                                showLogDailySpend = false
                                                editingDailySpend = null
                                            },
                                            onSave = { amount, itemName, importance, spendDate, deductFromDailySafe ->
                                                showLogDailySpend = false
                                                editingDailySpend = null
                                                viewModel.saveDailySpend(
                                                    existingSpend = targetSpend,
                                                    amount = amount,
                                                    itemName = itemName,
                                                    importance = importance,
                                                    spendDate = spendDate,
                                                    deductFromDailySafe = deductFromDailySafe
                                                )
                                            },
                                            onDelete = if (targetSpend != null) {
                                                { id ->
                                                    showLogDailySpend = false
                                                    editingDailySpend = null
                                                    viewModel.deleteDailySpend(id)
                                                }
                                            } else null
                                        )
                                    }

                                    if (showDailySpendHistory) {
                                        DailySpendHistorySheet(
                                            spends = summary.dailySpends,
                                            onDismiss = { showDailySpendHistory = false },
                                            onAddSpend = {
                                                showDailySpendHistory = false
                                                editingDailySpend = null
                                                showLogDailySpend = true
                                            },
                                            onEditSpend = { spend ->
                                                showDailySpendHistory = false
                                                editingDailySpend = spend
                                                showLogDailySpend = true
                                            }
                                        )
                                    }

                                    if (showHouseholdSyncSheet) {
                                        HouseholdSyncSheet(
                                            syncStatus = summary.householdSync,
                                            initialTab = householdSyncInitialTab,
                                            isBusy = isSyncActionRunning,
                                            onDismiss = { showHouseholdSyncSheet = false },
                                            onGenerateCode = { hostName ->
                                                viewModel.generatePartnerInviteCode(customHostName = hostName)
                                            },
                                            onRevokeCode = {
                                                viewModel.revokePartnerInviteCode()
                                            },
                                            onJoinWithCode = { code, myName, onErr ->
                                                viewModel.joinHouseholdWithCode(
                                                    rawCode = code,
                                                    partnerDisplayName = myName,
                                                    onSuccess = { showHouseholdSyncSheet = false },
                                                    onError = onErr
                                                )
                                            },
                                            onUnlinkPartner = { uidToRemove ->
                                                viewModel.unlinkPartner(uidToRemove)
                                                if (uidToRemove == currentUserId) {
                                                    showHouseholdSyncSheet = false
                                                }
                                            },
                                            onSaveDisplayName = { newName ->
                                                viewModel.updateMyHouseholdDisplayName(newName)
                                            }
                                        )
                                    }

                                    if (showResetBaselineDialog) {
                                        ConfirmActionDialog(
                                            title = "Restore Spreadsheet Defaults?",
                                            message = "This resets your pay schedules, monthly bills, debt balances, and Current Calc back to your original spreadsheet baseline.",
                                            confirmLabel = "Restore Defaults",
                                            onDismiss = { showResetBaselineDialog = false },
                                            onConfirm = {
                                                showResetBaselineDialog = false
                                                viewModel.resetToSpreadsheetBaseline()
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingWorkspaceView() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        AuraCard(strong = true) {
            Column(
                modifier = Modifier.padding(horizontal = 32.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CircularProgressIndicator(
                    color = SurplusEmerald,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(34.dp)
                )
                Text(
                    text = "Syncing your ledger…",
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary
                )
            }
        }
    }
}

@Composable
private fun ErrorWorkspaceView(
    message: String,
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        AuraCard(strong = true, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Couldn't Sync Ledger",
                    style = MaterialTheme.typography.titleLarge,
                    color = InkPrimary
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary
                )
                Button(
                    onClick = onRetry,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = InkPrimary,
                        contentColor = PureWhite
                    ),
                    modifier = Modifier.testTag("retry_sync_button")
                ) {
                    Text(stringResource(R.string.action_retry))
                }
            }
        }
    }
}
