package com.example.app

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.features.capture.CaptureScreen
import com.example.features.capture.CoverageScreen
import com.example.features.cases.CaseDetailScreen
import com.example.features.cases.CasesScreen
import com.example.features.cases.RequestedInfoCaptureScreen
import com.example.features.details.ReportDetailsScreen
import com.example.features.home.HomeScreen
import com.example.features.notifications.NotificationsScreen
import com.example.features.report.ReportScreen
import com.example.features.review.ReportReviewScreen
import com.example.features.review.ReportSubmittedScreen
import com.example.features.settings.DeveloperSettingsScreen
import com.example.features.settings.SettingsScreen
import com.example.features.vehicle.VehiclesScreen
import com.example.features.workshops.WorkshopFinderScreen
import com.example.domain.WorkshopDirectory
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.ui.TammatViewModel
import com.example.ui.components.ColdStartSplash
import com.example.ui.components.EmptyState
import com.example.ui.components.TammatNavRail
import com.example.ui.components.TammatTab
import com.example.ui.components.TammatTabBar
import com.example.ui.components.TammatToast
import com.example.ui.theme.TammatTheme
import com.example.voice.VoiceLayer
import com.example.voice.VoiceNav
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.lifecycle.repeatOnLifecycle

object TammatRoutes {
  const val HOME = "home"
  const val CASES = "cases"
  const val REPORT = "report"
  const val REPORT_CAPTURE = "report/capture/{caseId}"
  const val REPORT_DETAILS = "report/details/{caseId}"
  const val REPORT_REVIEW = "report/review/{caseId}"
  const val REPORT_SUBMITTED = "report/submitted/{caseId}/{reference}"
  const val CASE_DETAIL = "cases/{caseId}"
  const val CASE_COVERAGE = "cases/{caseId}/coverage"
  const val CASE_REQUESTED_CAPTURE = "cases/{caseId}/requested-capture"
  const val NOTIFICATIONS = "notifications"
  const val SETTINGS = "settings"
  const val SETTINGS_VEHICLES = "settings/vehicles"
  const val SETTINGS_DEVELOPER = "settings/developer"
  const val NOT_FOUND = "not_found"
  const val WORKSHOPS = "workshops?caseId={caseId}"
  const val NAJM_REPORT = "najm/{accidentId}"
  const val NAJM_HOW = "najm-how"

  fun reportCapture(caseId: String) = "report/capture/$caseId"
  fun reportDetails(caseId: String) = "report/details/$caseId"
  fun reportReview(caseId: String) = "report/review/$caseId"
  fun reportSubmitted(caseId: String, reference: String) = "report/submitted/$caseId/$reference"
  fun caseDetail(caseId: String) = "cases/$caseId"
  fun caseCoverage(caseId: String) = "cases/$caseId/coverage"
  fun caseRequestedCapture(caseId: String) = "cases/$caseId/requested-capture"
  fun najmReport(accidentId: String) = "najm/$accidentId"
  fun workshops(caseId: String? = null) = if (caseId == null) "workshops" else "workshops?caseId=$caseId"
}

@Composable
fun TammatApp(viewModel: TammatViewModel) {
  val appContext = LocalContext.current.applicationContext
  LaunchedEffect(Unit) {
    withContext(Dispatchers.IO) { runCatching { WorkshopDirectory.ensureLoaded(appContext) } }
  }
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val najmReports by viewModel.najmReports.collectAsStateWithLifecycle()
  val pendingNajm by viewModel.pendingNajm.collectAsStateWithLifecycle()
  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route ?: TammatRoutes.HOME

  val selectedTab =
    when {
      currentRoute == TammatRoutes.CASES -> TammatTab.CASES
      currentRoute == TammatRoutes.REPORT -> TammatTab.REPORT
      currentRoute.startsWith(TammatRoutes.SETTINGS) -> TammatTab.SETTINGS
      else -> TammatTab.HOME
    }

  val isReportFlow =
    currentRoute == TammatRoutes.REPORT ||
      currentRoute.startsWith("report/capture") ||
      currentRoute.startsWith("report/details") ||
      currentRoute.startsWith("report/review") ||
      currentRoute.startsWith("report/submitted") ||
      currentRoute.startsWith("cases/") ||
      currentRoute.startsWith("najm") ||
      currentRoute == TammatRoutes.NOTIFICATIONS
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val motion = TammatTheme.motion
  val layoutDirection = LocalLayoutDirection.current
  val density = LocalDensity.current
  val slidePx = with(density) { motion.pageSlideOffset.roundToPx() }
  val dirSign = if (layoutDirection == LayoutDirection.Rtl) -1 else 1

  // Najm reports: ask the server while the app is on screen, notify on a new one, open it from the notification.
  val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
  LaunchedEffect(lifecycleOwner) {
    lifecycleOwner.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
      while (true) {
        viewModel.pollNajm { fresh ->
          val ns = com.example.i18n.najmStringsFor(viewModel.preferences.value.language)
          fresh.forEach { com.example.features.najm.NajmNotifier.notify(appContext, it, ns) }
          viewModel.showToast(ns.notifTitle)
        }
        kotlinx.coroutines.delay(15_000L)
      }
    }
  }
  val notifPermission =
    androidx.activity.compose.rememberLauncherForActivityResult(
      androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) {}
  var askedNotif by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
  LaunchedEffect(uiState.showColdSplash) {
    if (!uiState.showColdSplash && !askedNotif && android.os.Build.VERSION.SDK_INT >= 33 &&
      androidx.core.content.ContextCompat.checkSelfPermission(appContext, android.Manifest.permission.POST_NOTIFICATIONS) !=
        android.content.pm.PackageManager.PERMISSION_GRANTED
    ) {
      askedNotif = true
      notifPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
    }
  }
  LaunchedEffect(pendingNajm) {
    pendingNajm?.let { id ->
      navController.navigate(TammatRoutes.najmReport(id)) { launchSingleTop = true }
      viewModel.consumePendingNajm()
    }
  }

  fun navigateTab(tab: TammatTab) {
    if (tab == TammatTab.REPORT && !Features.SELF_REPORT) {
      navController.navigate(TammatRoutes.NAJM_HOW) { launchSingleTop = true }
      return
    }
    if (tab == TammatTab.REPORT) {
      navController.navigate(TammatRoutes.REPORT) {
        launchSingleTop = true
      }
      return
    }
    navController.navigate(tab.route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize().background(c.canvas)) {
    val isCompact = maxWidth < 600.dp
    val isExpanded = maxWidth >= 840.dp
    val useRail = !isCompact && !isReportFlow
    val showBottomBar = isCompact && !isReportFlow

    Row(modifier = Modifier.fillMaxSize()) {
      if (useRail) {
        TammatNavRail(selectedTab = selectedTab, onSelect = ::navigateTab)
      }

      Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
        Box(
          modifier =
            Modifier.weight(1f)
              .fillMaxWidth()
              .then(if (!isReportFlow) Modifier.windowInsetsPadding(WindowInsets.statusBars) else Modifier),
          contentAlignment = Alignment.TopCenter,
        ) {
          val contentModifier =
            if (isReportFlow) Modifier.fillMaxSize()
            else Modifier.fillMaxSize().widthIn(max = TammatTheme.sizes.maxContentWidth)

          NavHost(
            navController = navController,
            startDestination = TammatRoutes.HOME,
            modifier = contentModifier,
            enterTransition = {
              if (motion.reducedMotion) fadeIn(tween(1))
              else fadeIn(tween(motion.pageTransitionMs)) +
                slideInHorizontally(tween(motion.pageTransitionMs)) { dirSign * slidePx }
            },
            exitTransition = {
              if (motion.reducedMotion) fadeOut(tween(1))
              else fadeOut(tween(motion.pageTransitionMs)) +
                slideOutHorizontally(tween(motion.pageTransitionMs)) { -dirSign * slidePx }
            },
            popEnterTransition = {
              if (motion.reducedMotion) fadeIn(tween(1))
              else fadeIn(tween(motion.pageTransitionMs)) +
                slideInHorizontally(tween(motion.pageTransitionMs)) { -dirSign * slidePx }
            },
            popExitTransition = {
              if (motion.reducedMotion) fadeOut(tween(1))
              else fadeOut(tween(motion.pageTransitionMs)) +
                slideOutHorizontally(tween(motion.pageTransitionMs)) { dirSign * slidePx }
            },
          ) {
            composable(TammatRoutes.HOME) {
              HomeScreen(
                state = uiState,
                isTwoColumn = isExpanded,
                useDialogForSheet = !isCompact,
                onStartReport = { navigateTab(TammatTab.REPORT) },
                onOpenCases = { navigateTab(TammatTab.CASES) },
                onOpenCaseDetail = { caseId ->
                  navController.navigate(TammatRoutes.caseDetail(caseId)) {
                    launchSingleTop = true
                  }
                },
                onOpenVehicles = { navController.navigate(TammatRoutes.SETTINGS_VEHICLES) },
                onOpenSettings = { navigateTab(TammatTab.SETTINGS) },
                onToggleLanguage = viewModel::toggleLanguage,
                onMarkAllRead = viewModel::markAllNotificationsRead,
                onOpenNotifications = { navController.navigate(TammatRoutes.NOTIFICATIONS) },
                onTowRequested = { viewModel.showToast(s.towRequestedToast) },
                onOpenWorkshops = { navController.navigate(TammatRoutes.workshops()) { launchSingleTop = true } },
                onRefresh = { viewModel.refresh(isInitial = false) },
                najmReports = najmReports,
                najmReadyCars = uiState.vehicles.count { com.example.data.NajmClient.vinOf(it.vin).length == 17 },
                onOpenNajm = { id -> navController.navigate(TammatRoutes.najmReport(id)) { launchSingleTop = true } },
              )
            }

            composable(TammatRoutes.NAJM_REPORT) { entry ->
              com.example.features.najm.NajmReportScreen(
                accidentId = entry.arguments?.getString("accidentId").orEmpty(),
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
              )
            }

            composable(TammatRoutes.NAJM_HOW) {
              com.example.features.najm.NajmHowItWorksScreen(
                onBack = { navController.popBackStack() },
                onOpenVehicles = { navController.navigate(TammatRoutes.SETTINGS_VEHICLES) { launchSingleTop = true } },
              )
            }

            composable(TammatRoutes.CASES) {
              CasesScreen(
                state = uiState,
                onSelectFilter = viewModel::setCasesFilter,
                onOpenCase = { caseId ->
                  navController.navigate(TammatRoutes.caseDetail(caseId)) {
                    launchSingleTop = true
                  }
                },
                onStartReport = { navigateTab(TammatTab.REPORT) },
                onRefresh = { viewModel.refresh(isInitial = false) },
              )
            }

            composable(TammatRoutes.CASE_DETAIL) { entry ->
              val caseId = entry.arguments?.getString("caseId") ?: "case-2026-0142"
              CaseDetailScreen(
                caseId = caseId,
                viewModel = viewModel,
                useDialogForSheet = !isCompact,
                onBack = { navController.popBackStack() },
                onOpenRequestedCamera = { targetId ->
                  navController.navigate(TammatRoutes.caseRequestedCapture(targetId)) {
                    launchSingleTop = true
                  }
                },
                onOpenWorkshops = { targetId ->
                  navController.navigate(TammatRoutes.workshops(targetId)) { launchSingleTop = true }
                },
              )
            }

            composable(
              TammatRoutes.WORKSHOPS,
              arguments = listOf(navArgument("caseId") { type = NavType.StringType; nullable = true; defaultValue = null }),
            ) { entry ->
              WorkshopFinderScreen(
                caseId = entry.arguments?.getString("caseId"),
                viewModel = viewModel,
                useDialogForSheet = !isCompact,
                onBack = { navController.popBackStack() },
              )
            }

            composable(TammatRoutes.CASE_REQUESTED_CAPTURE) { entry ->
              val caseId = entry.arguments?.getString("caseId") ?: "case-2026-0142"
              RequestedInfoCaptureScreen(
                caseId = caseId,
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onCompleted = { navController.popBackStack() },
              )
            }

            composable(TammatRoutes.NOTIFICATIONS) {
              NotificationsScreen(
                state = uiState,
                onBack = { navController.popBackStack() },
                onMarkAllRead = viewModel::markAllNotificationsRead,
                onOpenNotification = { notifId, caseId ->
                  viewModel.markNotificationRead(notifId)
                  if (!caseId.isNullOrBlank()) {
                    navController.navigate(TammatRoutes.caseDetail(caseId)) {
                      launchSingleTop = true
                    }
                  }
                },
              )
            }

            composable(TammatRoutes.REPORT) {
              ReportScreen(
                state = uiState,
                onExit = { navController.popBackStack() },
                onOpenCapture = { caseId ->
                  navController.navigate(TammatRoutes.reportCapture(caseId))
                },
                onOpenDetails = { caseId ->
                  navController.navigate(TammatRoutes.reportDetails(caseId))
                },
                onSaveTriageDraft = { answers, onSaved ->
                  viewModel.saveTriageDraft(triageAnswers = answers, onSaved = onSaved)
                },
                onSaveReport = { location, phone, plate, date, submit, existingCaseId ->
                  viewModel.saveReport(
                    location = location,
                    phone = phone,
                    plate = plate,
                    incidentDate = date,
                    submitAfterSave = submit,
                    savedToast = if (submit) s.reportSubmittedToast else s.reportDraftSavedToast,
                    errorToast = s.errorDataSafe,
                    existingCaseId = existingCaseId,
                    onDone = {
                      navController.navigate(TammatRoutes.CASES) {
                        popUpTo(TammatRoutes.HOME) { inclusive = false }
                        launchSingleTop = true
                      }
                    },
                  )
                },
              )
            }

            composable(TammatRoutes.REPORT_CAPTURE) { entry ->
              val caseId = entry.arguments?.getString("caseId") ?: "case-draft-active"
              CaptureScreen(
                caseId = caseId,
                viewModel = viewModel,
                onClose = { navController.popBackStack() },
                onOpenCoverage = { targetId ->
                  navController.navigate(TammatRoutes.caseCoverage(targetId))
                },
                onReview = { targetId ->
                  navController.navigate(TammatRoutes.reportDetails(targetId))
                },
              )
            }

            composable(TammatRoutes.REPORT_DETAILS) { entry ->
              val caseId = entry.arguments?.getString("caseId") ?: "case-draft-active"
              ReportDetailsScreen(
                caseId = caseId,
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onFinished = { targetId ->
                  navController.navigate(TammatRoutes.reportReview(targetId)) {
                    launchSingleTop = true
                  }
                },
              )
            }

            composable(TammatRoutes.REPORT_REVIEW) { entry ->
              val caseId = entry.arguments?.getString("caseId") ?: "case-draft-active"
              ReportReviewScreen(
                caseId = caseId,
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onContinuePhotos = { targetId ->
                  navController.navigate(TammatRoutes.reportCapture(targetId)) {
                    launchSingleTop = true
                  }
                },
                onEditDetails = { targetId ->
                  navController.navigate(TammatRoutes.reportDetails(targetId)) {
                    launchSingleTop = true
                  }
                },
                onSubmitted = { targetId, reference ->
                  navController.navigate(TammatRoutes.reportSubmitted(targetId, reference)) {
                    popUpTo(TammatRoutes.HOME) { inclusive = false }
                    launchSingleTop = true
                  }
                },
              )
            }

            composable(TammatRoutes.REPORT_SUBMITTED) { entry ->
              val caseId = entry.arguments?.getString("caseId") ?: "case-draft-active"
              val reference = entry.arguments?.getString("reference") ?: "TM-00000000"
              ReportSubmittedScreen(
                reference = reference,
                onCopyToast = { msg -> viewModel.showToast(msg) },
                shouldPromptPush = !uiState.preferences.pushPromptShown,
                onPushPromptDismissed = { viewModel.setPushPromptShown(true) },
                onDone = {
                  navController.navigate(TammatRoutes.caseDetail(caseId)) {
                    popUpTo(TammatRoutes.HOME) { inclusive = false }
                    launchSingleTop = true
                  }
                },
              )
            }

            composable(TammatRoutes.CASE_COVERAGE) { entry ->
              val caseId = entry.arguments?.getString("caseId") ?: "case-draft-active"
              CoverageScreen(
                caseId = caseId,
                viewModel = viewModel,
                onBack = { navController.popBackStack() },
                onOpenCamera = { targetId ->
                  navController.navigate(TammatRoutes.reportCapture(targetId)) {
                    launchSingleTop = true
                  }
                },
              )
            }

            composable(TammatRoutes.SETTINGS) {
              SettingsScreen(
                state = uiState,
                onLanguageChange = viewModel::setLanguage,
                onThemeModeChange = viewModel::setThemeMode,
                onOpenVehicles = { navController.navigate(TammatRoutes.SETTINGS_VEHICLES) },
                onOpenDeveloper = { navController.navigate(TammatRoutes.SETTINGS_DEVELOPER) },
              )
            }

            composable(TammatRoutes.SETTINGS_VEHICLES) {
              VehiclesScreen(
                state = uiState,
                useDialogForSheet = !isCompact,
                onBack = { navController.popBackStack() },
                onSelectVehicle = viewModel::selectVehicle,
                onAddVehicle = { make, model, year, colorKey, letters, digits, vin ->
                  viewModel.addVehicle(
                    make = make,
                    model = model,
                    year = year,
                    colorKey = colorKey,
                    plateLettersAr = letters,
                    plateDigits = digits,
                    vin = vin,
                    successToast = s.vehiclesAddedToast,
                  )
                },
              )
            }

            composable(TammatRoutes.SETTINGS_DEVELOPER) {
              DeveloperSettingsScreen(
                state = uiState,
                onBack = { navController.popBackStack() },
                onSimulateFailureChange = viewModel::setSimulateFailure,
                onResetLocalData = {
                  viewModel.resetLocalData(
                    doneToast = s.settingsClearToast,
                    errorToast = s.errorNetworkMessage,
                  )
                },
                onJumpCaseToState = { targetCaseId, targetState ->
                  viewModel.jumpCaseToState(
                    caseId = targetCaseId,
                    targetState = targetState,
                    toastMessage = s.devJumpStateToast(targetState.wireName),
                  )
                  navController.navigate(TammatRoutes.caseDetail(targetCaseId)) {
                    launchSingleTop = true
                  }
                },
              )
            }

            composable(TammatRoutes.NOT_FOUND) {
              Box(
                modifier = Modifier.fillMaxSize().padding(TammatTheme.spacing.lg),
                contentAlignment = Alignment.Center,
              ) {
                EmptyState(
                  title = s.notFoundTitle,
                  body = s.notFoundBody,
                  actionLabel = s.notFoundAction,
                  onAction = { navigateTab(TammatTab.HOME) },
                )
              }
            }
          }
        }

        if (showBottomBar) {
          TammatTabBar(selectedTab = selectedTab, onSelect = ::navigateTab)
        }
      }
    }

    TammatToast(
      message = uiState.toastMessage,
      modifier =
        Modifier.align(Alignment.BottomCenter)
          .navigationBarsPadding()
          .padding(bottom = if (showBottomBar) TammatTheme.sizes.tabBarHeight + 16.dp else 24.dp),
    )

    LaunchedEffect(Unit) {
      viewModel.voice.nav.collect { nav ->
        when (nav) {
          is VoiceNav.OpenCapture ->
            navController.navigate(TammatRoutes.reportCapture(nav.caseId)) { launchSingleTop = true }
          is VoiceNav.OpenReview ->
            navController.navigate(TammatRoutes.reportReview(nav.caseId)) { launchSingleTop = true }
        }
      }
    }
    VoiceLayer(agent = viewModel.voice, currentRoute = currentRoute)

    ColdStartSplash(visible = uiState.showColdSplash)
  }
}
