package com.example.features.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.ripple
import com.example.data.DriverProfile
import com.example.data.TammatCase
import com.example.data.Vehicle
import com.example.domain.TruthLevel
import com.example.domain.caseProgressStep
import com.example.features.vehicle.Car3D
import com.example.features.vehicle.CarView
import com.example.features.vehicle.carColorLabel
import com.example.i18n.AppLanguage
import com.example.features.workshops.NetworkWorkshopsCard
import com.example.ui.DataLoadState
import com.example.ui.TammatUiState
import com.example.ui.components.CircleButton
import com.example.ui.components.PartnerStrip
import com.example.ui.components.PrimaryButton
import com.example.ui.components.QuickAction
import com.example.ui.components.Skeleton
import com.example.ui.components.StatusPin
import com.example.ui.components.StepBar
import com.example.ui.components.Tag
import com.example.ui.components.TagTone
import com.example.ui.components.TammatCard
import com.example.ui.components.TextAction
import com.example.ui.components.TruthTag
import com.example.ui.components.pressScale
import com.example.ui.theme.CarPaintToken
import com.example.ui.theme.TammatTheme
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
  state: TammatUiState,
  isTwoColumn: Boolean,
  useDialogForSheet: Boolean,
  onStartReport: () -> Unit,
  onOpenCases: () -> Unit,
  onOpenCaseDetail: (String) -> Unit,
  onOpenVehicles: () -> Unit,
  onOpenSettings: () -> Unit,
  onToggleLanguage: () -> Unit,
  onMarkAllRead: () -> Unit,
  onOpenNotifications: (() -> Unit)? = null,
  onTowRequested: () -> Unit,
  onRefresh: () -> Unit,
  onOpenWorkshops: () -> Unit = {},
  najmReports: List<com.example.data.NajmReport> = emptyList(),
  najmReadyCars: Int = 1,
  onOpenNajm: (String) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val isArabic = TammatTheme.language == AppLanguage.AR
  val reducedMotion = TammatTheme.motion.reducedMotion

  var showMenuSheet by remember { mutableStateOf(false) }
  var showNotifsSheet by remember { mutableStateOf(false) }
  var showEmergencySheet by remember { mutableStateOf(false) }
  var showTowSheet by remember { mutableStateOf(false) }
  var showDocsSheet by remember { mutableStateOf(false) }

  // 40ms staggered card reveal once cold splash finishes
  var revealStep by remember { mutableStateOf(if (reducedMotion) 6 else 0) }
  LaunchedEffect(state.showColdSplash) {
    if (!state.showColdSplash && !reducedMotion && revealStep < 6) {
      for (i in 1..6) {
        revealStep = i
        delay(40L)
      }
    } else if (!state.showColdSplash && reducedMotion) {
      revealStep = 6
    }
  }

  val vehicle = state.selectedVehicle
  val vehicleTitle =
    when {
      vehicle == null -> if (isArabic) "كامري 2024" else "Camry 2024"
      isArabic -> "${vehicle.modelAr} ${vehicle.year}"
      else -> "${vehicle.modelEn} ${vehicle.year}"
    }
  val plateSubtitle = vehicle?.plateEn ?: state.driver?.plateEn ?: "ABJ 1234"
  val colorKey = vehicle?.colorKey ?: CarPaintToken.BLACK.wireName
  val isCardError = state.loadState is DataLoadState.Error
  val isInitialLoading = state.loadState is DataLoadState.Loading && state.cases.isEmpty()

  Box(modifier = modifier.fillMaxSize()) {
    PullToRefreshBox(
      isRefreshing = state.isRefreshing,
      onRefresh = onRefresh,
      modifier = Modifier.fillMaxSize(),
    ) {
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding =
          PaddingValues(
            top = TammatTheme.spacing.xs,
            // Reserve space for sticky bottom PrimaryButton on phone
            bottom = if (isTwoColumn) TammatTheme.spacing.xxl else TammatTheme.sizes.primaryButtonHeight + 48.dp,
          ),
        verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.md),
      ) {
        // 1. TopBar: menu | vehicle title + plate | bell with red unread dot
        item {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .padding(horizontal = TammatTheme.spacing.lg, vertical = TammatTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            CircleButton(
              icon = Icons.Rounded.Menu,
              contentDescription = s.homeMenuContentDesc,
              onClick = { showMenuSheet = true },
              raised = true,
              testTag = "home_menu_button",
            )
            Column(
              modifier = Modifier.weight(1f).padding(horizontal = TammatTheme.spacing.sm),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Text(
                text = vehicleTitle,
                style = TammatTheme.type.title,
                color = c.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = plateSubtitle,
                style = TammatTheme.type.caption,
                color = c.ink3,
                maxLines = 1,
              )
            }
            CircleButton(
              icon = Icons.Rounded.Notifications,
              contentDescription = s.homeNotificationsContentDesc,
              onClick = {
                if (onOpenNotifications != null) onOpenNotifications()
                else showNotifsSheet = true
              },
              raised = true,
              showBadgeDot = state.unreadNotificationsCount > 0,
              testTag = "home_notifications_button",
            )
          }
        }

        // Najm-issued reports: new ones first, where the driver looks before anything else.
        item {
          com.example.features.najm.NajmHomeSection(
            reports = najmReports,
            readyCars = najmReadyCars,
            onOpen = onOpenNajm,
            onOpenVehicles = onOpenVehicles,
            modifier = Modifier.padding(horizontal = TammatTheme.spacing.lg),
          )
        }

        if (isTwoColumn) {
          // Desktop 60% / 40% split layout
          item {
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .padding(horizontal = TammatTheme.spacing.lg),
              horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.lg),
              verticalAlignment = Alignment.Top,
            ) {
              Column(
                modifier = Modifier.weight(0.6f),
                verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.md),
              ) {
                StaggerItem(visible = revealStep >= 1, reducedMotion = reducedMotion) {
                  HeroCarSection(
                    colorKey = colorKey,
                    carHeight = 320.dp,
                    isOffline = state.isOfflineFallback,
                    showPrimaryInside = true,
                    onStartReport = onStartReport,
                    onOpenVehicles = onOpenVehicles,
                  )
                }
                StaggerItem(visible = revealStep >= 2, reducedMotion = reducedMotion) {
                  SideBySideStatusCards(
                    activeCase = state.activeCase,
                    driver = state.driver,
                    isLoading = isInitialLoading,
                    isError = isCardError,
                    onRetry = onRefresh,
                    onOpenCase = { state.activeCase?.let { onOpenCaseDetail(it.id) } ?: onOpenCases() },
                    onOpenPolicy = { showDocsSheet = true },
                  )
                }
              }

              Column(
                modifier = Modifier.weight(0.4f),
                verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.md),
              ) {
                StaggerItem(visible = revealStep >= 3, reducedMotion = reducedMotion) {
                  QuickActionsStrip(
                    onCallNajm = { dialPhone(context, "920000560") },
                    onTow = { showTowSheet = true },
                    onDocs = { showDocsSheet = true },
                    onEmergency = { showEmergencySheet = true },
                  )
                }
                StaggerItem(visible = revealStep >= 4, reducedMotion = reducedMotion) {
                  NextStepCard(isLoading = isInitialLoading, isError = isCardError, onRetry = onRefresh)
                }
                StaggerItem(visible = revealStep >= 4, reducedMotion = reducedMotion) {
                  NetworkWorkshopsCard(
                    insurerAr = state.driver?.insurerAr,
                    insurerEn = state.driver?.insurerEn,
                    caseLocation = state.activeCase?.let { "${it.locationEn} ${it.locationAr}" }.orEmpty(),
                    isArabic = isArabic,
                    onOpenAll = onOpenWorkshops,
                  )
                }
                StaggerItem(visible = revealStep >= 5, reducedMotion = reducedMotion) {
                  LocationCard(
                    activeCase = state.activeCase,
                    isLoading = isInitialLoading,
                    isError = isCardError,
                    onRetry = onRefresh,
                  )
                }
              }
            }
          }
        } else {
          // Phone layout top to bottom
          item {
            StaggerItem(visible = revealStep >= 1, reducedMotion = reducedMotion) {
              HeroCarSection(
                colorKey = colorKey,
                carHeight = 220.dp,
                isOffline = state.isOfflineFallback,
                showPrimaryInside = false,
                onStartReport = onStartReport,
                onOpenVehicles = onOpenVehicles,
                modifier = Modifier.padding(horizontal = TammatTheme.spacing.lg),
              )
            }
          }

          item {
            StaggerItem(visible = revealStep >= 2, reducedMotion = reducedMotion) {
              SideBySideStatusCards(
                activeCase = state.activeCase,
                driver = state.driver,
                isLoading = isInitialLoading,
                isError = isCardError,
                onRetry = onRefresh,
                onOpenCase = { state.activeCase?.let { onOpenCaseDetail(it.id) } ?: onOpenCases() },
                onOpenPolicy = { showDocsSheet = true },
                modifier = Modifier.padding(horizontal = TammatTheme.spacing.lg),
              )
            }
          }

          item {
            StaggerItem(visible = revealStep >= 3, reducedMotion = reducedMotion) {
              QuickActionsStrip(
                onCallNajm = { dialPhone(context, "920000560") },
                onTow = { showTowSheet = true },
                onDocs = { showDocsSheet = true },
                onEmergency = { showEmergencySheet = true },
                modifier = Modifier.padding(horizontal = TammatTheme.spacing.lg),
              )
            }
          }

          item {
            StaggerItem(visible = revealStep >= 3, reducedMotion = reducedMotion) {
              PartnerStrip(
                insurerAr = state.driver?.insurerAr,
                insurerEn = state.driver?.insurerEn,
                modifier = Modifier.padding(horizontal = TammatTheme.spacing.lg),
              )
            }
          }

          item {
            StaggerItem(visible = revealStep >= 4, reducedMotion = reducedMotion) {
              NetworkWorkshopsCard(
                insurerAr = state.driver?.insurerAr,
                insurerEn = state.driver?.insurerEn,
                caseLocation = state.activeCase?.let { "${it.locationEn} ${it.locationAr}" }.orEmpty(),
                isArabic = isArabic,
                onOpenAll = onOpenWorkshops,
                modifier = Modifier.padding(horizontal = TammatTheme.spacing.lg),
              )
            }
          }

          item {
            StaggerItem(visible = revealStep >= 4, reducedMotion = reducedMotion) {
              NextStepCard(
                isLoading = isInitialLoading,
                isError = isCardError,
                onRetry = onRefresh,
                modifier = Modifier.padding(horizontal = TammatTheme.spacing.lg),
              )
            }
          }

          item {
            StaggerItem(visible = revealStep >= 5, reducedMotion = reducedMotion) {
              LocationCard(
                activeCase = state.activeCase,
                isLoading = isInitialLoading,
                isError = isCardError,
                onRetry = onRefresh,
                modifier = Modifier.padding(horizontal = TammatTheme.spacing.lg),
              )
            }
          }
        }
      }
    }

    // Sticky bottom PrimaryButton above tab bar on phone
    if (!isTwoColumn) {
      Box(
        modifier =
          Modifier.align(Alignment.BottomCenter)
            .fillMaxWidth()
            .background(
              Brush.verticalGradient(
                listOf(c.canvas.copy(alpha = 0f), c.canvas.copy(alpha = 0.94f), c.canvas)
              )
            )
            .padding(horizontal = TammatTheme.spacing.lg, vertical = TammatTheme.spacing.sm),
      ) {
        PrimaryButton(
          text = if (com.example.app.Features.SELF_REPORT) s.homeReportAccidentCta else com.example.features.najm.najmStrings().homeCta,
          leadingIcon = if (com.example.app.Features.SELF_REPORT) Icons.Rounded.PhotoCamera else Icons.Rounded.Phone,
          onClick = onStartReport,
          testTag = "home_report_accident_button",
        )
      }
    }
  }

  EmergencySheet(
    visible = showEmergencySheet,
    useDialogLayout = useDialogForSheet,
    onDismiss = { showEmergencySheet = false },
  )
  NotificationsSheet(
    visible = showNotifsSheet,
    useDialogLayout = useDialogForSheet,
    notifications = state.notifications,
    onMarkAllRead = onMarkAllRead,
    onDismiss = { showNotifsSheet = false },
  )
  TowRequestSheet(
    visible = showTowSheet,
    useDialogLayout = useDialogForSheet,
    onConfirm = {
      showTowSheet = false
      onTowRequested()
    },
    onDismiss = { showTowSheet = false },
  )
  DocumentsSheet(
    visible = showDocsSheet,
    useDialogLayout = useDialogForSheet,
    driver = state.driver,
    activeCase = state.activeCase,
    onOpenCaseDetail = onOpenCaseDetail,
    onDismiss = { showDocsSheet = false },
  )
  HomeMenuSheet(
    visible = showMenuSheet,
    useDialogLayout = useDialogForSheet,
    onOpenVehicles = onOpenVehicles,
    onOpenCases = onOpenCases,
    onOpenSettings = onOpenSettings,
    onToggleLanguage = onToggleLanguage,
    onDismiss = { showMenuSheet = false },
  )
}

@Composable
private fun StaggerItem(
  visible: Boolean,
  reducedMotion: Boolean,
  content: @Composable () -> Unit,
) {
  if (reducedMotion) {
    content()
    return
  }
  AnimatedVisibility(
    visible = visible,
    enter =
      fadeIn(tween(240)) +
        slideInVertically(tween(260)) { it / 8 },
  ) {
    content()
  }
}

@Composable
private fun HeroCarSection(
  colorKey: String,
  carHeight: androidx.compose.ui.unit.Dp,
  isOffline: Boolean,
  showPrimaryInside: Boolean,
  onStartReport: () -> Unit,
  onOpenVehicles: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val paint = CarPaintToken.fromWire(colorKey)

  TammatCard(
    modifier = modifier.fillMaxWidth(),
    contentPadding = TammatTheme.spacing.md,
    testTag = "home_hero_card",
  ) {
    Car3D(
      colorKey = colorKey,
      view = CarView.HERO,
      interactive = true,
      contentDescriptionText = s.homeCarDragContentDesc,
      modifier = Modifier.fillMaxWidth().height(carHeight),
    )

    Spacer(Modifier.height(TammatTheme.spacing.xs))

    // Small chips row: colour, green "Insured", last-updated time, optional Offline chip
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        onClick = onOpenVehicles,
        shape = RoundedCornerShape(TammatTheme.radius.chip),
        color = c.surfaceSunken,
        border = BorderStroke(TammatTheme.sizes.strokeThin, c.line),
        modifier = Modifier.testTag("home_color_chip"),
      ) {
        Row(
          modifier =
            Modifier.padding(
              horizontal = TammatTheme.spacing.sm,
              vertical = TammatTheme.spacing.xxs,
            ),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xxs),
        ) {
          Box(
            modifier =
              Modifier.size(10.dp)
                .clip(CircleShape)
                .background(paint.base)
                .border(BorderStroke(1.dp, c.line), CircleShape)
          )
          Text(
            text = carColorLabel(colorKey, s),
            style = TammatTheme.type.micro,
            color = c.ink,
            maxLines = 1,
          )
        }
      }
      Tag(text = s.homeInsuredChip, tone = TagTone.SUCCESS)
      Tag(text = s.homeUpdatedAgo(14), tone = TagTone.NEUTRAL)
      if (isOffline) {
        Tag(
          text = s.homeOfflineChip,
          tone = TagTone.WARNING,
          leadingIcon = Icons.Rounded.CloudOff,
        )
      }
    }

    if (showPrimaryInside) {
      Spacer(Modifier.height(TammatTheme.spacing.lg))
      PrimaryButton(
        text = if (com.example.app.Features.SELF_REPORT) s.homeReportAccidentCta else com.example.features.najm.najmStrings().homeCta,
        leadingIcon = if (com.example.app.Features.SELF_REPORT) Icons.Rounded.PhotoCamera else Icons.Rounded.Phone,
        onClick = onStartReport,
        testTag = "home_report_accident_button_desktop",
      )
    }
  }
}

@Composable
private fun SideBySideStatusCards(
  activeCase: TammatCase?,
  driver: DriverProfile?,
  isLoading: Boolean,
  isError: Boolean,
  onRetry: () -> Unit,
  onOpenCase: () -> Unit,
  onOpenPolicy: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val isArabic = TammatTheme.language == AppLanguage.AR
  val stepCount = activeCase?.let { caseProgressStep(it.derivedState) } ?: 4

  Row(
    modifier = modifier.fillMaxWidth().height(IntrinsicSize.Max),
    horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
  ) {
    // Current case card
    TammatCard(
      onClick = onOpenCase,
      contentPadding = TammatTheme.spacing.md,
      modifier = Modifier.weight(1f).fillMaxHeight(),
      testTag = "home_current_case_card",
    ) {
      when {
        isLoading -> {
          Skeleton(height = 16.dp)
          Spacer(Modifier.height(TammatTheme.spacing.sm))
          Skeleton(height = 20.dp)
          Spacer(Modifier.height(TammatTheme.spacing.md))
          Skeleton(height = 8.dp)
        }
        isError -> {
          CardInlineError(onRetry = onRetry)
        }
        else -> {
          Text(
            text = s.homeCurrentCaseTitle,
            style = TammatTheme.type.headline,
            color = c.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Spacer(Modifier.height(TammatTheme.spacing.xs))
          Tag(text = s.homeUnderReview, tone = TagTone.WARNING)
          Spacer(Modifier.height(TammatTheme.spacing.xs))
          Text(
            text = s.homeUpdatedAgo(14),
            style = TammatTheme.type.micro,
            color = c.ink3,
          )
          Spacer(Modifier.weight(1f))
          Spacer(Modifier.height(TammatTheme.spacing.sm))
          StepBar(currentStep = stepCount, totalSteps = 9)
          Spacer(Modifier.height(TammatTheme.spacing.xs))
          Row(verticalAlignment = Alignment.Bottom) {
            Text(text = "$stepCount", style = TammatTheme.type.title, color = c.ink)
            Text(
              text = s.homeStepTotalSuffix,
              style = TammatTheme.type.caption,
              color = c.ink3,
              modifier = Modifier.padding(bottom = 3.dp),
            )
          }
        }
      }
    }

    // Insurance card
    TammatCard(
      onClick = onOpenPolicy,
      contentPadding = TammatTheme.spacing.md,
      modifier = Modifier.weight(1f).fillMaxHeight(),
      testTag = "home_insurance_card",
    ) {
      when {
        isLoading -> {
          Skeleton(height = 16.dp)
          Spacer(Modifier.height(TammatTheme.spacing.sm))
          Skeleton(height = 20.dp)
          Spacer(Modifier.height(TammatTheme.spacing.md))
          Skeleton(height = 14.dp)
        }
        isError -> {
          CardInlineError(onRetry = onRetry)
        }
        else -> {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = s.homeInsuranceTitle,
              style = TammatTheme.type.headline,
              color = c.ink,
              maxLines = 1,
              modifier = Modifier.weight(1f),
            )
            Icon(
              imageVector = Icons.Rounded.Shield,
              contentDescription = s.homeInsuranceTitle,
              tint = c.success,
              modifier = Modifier.size(TammatTheme.sizes.iconSm),
            )
          }
          Spacer(Modifier.height(TammatTheme.spacing.xs))
          Tag(text = s.homeInsuranceValid, tone = TagTone.SUCCESS)
          Spacer(Modifier.weight(1f))
          Spacer(Modifier.height(TammatTheme.spacing.sm))
          Text(
            text = if (isArabic) driver?.insurerAr ?: "التعاونية" else driver?.insurerEn ?: "Tawuniya",
            style = TammatTheme.type.headline,
            color = c.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "${s.homePolicyValidUntil} ${driver?.policyValidUntil ?: "2027-03-31"}",
            style = TammatTheme.type.micro,
            color = c.ink2,
          )
        }
      }
    }
  }
}

@Composable
private fun QuickActionsStrip(
  onCallNajm: () -> Unit,
  onTow: () -> Unit,
  onDocs: () -> Unit,
  onEmergency: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  TammatCard(
    modifier = modifier.fillMaxWidth(),
    contentPadding = TammatTheme.spacing.sm,
    testTag = "home_quick_actions_card",
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceEvenly,
      verticalAlignment = Alignment.Top,
    ) {
      QuickAction(
        icon = Icons.Rounded.Call,
        label = s.homeQuickNajm,
        onClick = onCallNajm,
        testTag = "quick_call_najm",
      )
      QuickAction(
        icon = Icons.Rounded.LocalShipping,
        label = s.homeQuickTow,
        onClick = onTow,
        testTag = "quick_tow",
      )
      QuickAction(
        icon = Icons.Rounded.Description,
        label = s.homeQuickDocs,
        onClick = onDocs,
        testTag = "quick_docs",
      )
      EmergencyQuickAction(
        label = s.homeQuickEmergency,
        onClick = onEmergency,
      )
    }
  }
}

@Composable
private fun EmergencyQuickAction(
  label: String,
  onClick: () -> Unit,
) {
  val c = TammatTheme.colors
  val interactionSource = remember { MutableInteractionSource() }
  Column(
    modifier = Modifier.width(76.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs),
  ) {
    Box(
      modifier =
        Modifier.minimumInteractiveComponentSize()
          .size(TammatTheme.sizes.circleButtonLarge + 4.dp)
          .testTag("quick_emergency")
          .pressScale(interactionSource)
          .clip(CircleShape)
          .background(c.dangerSoft, CircleShape)
          .clickable(
            role = Role.Button,
            interactionSource = interactionSource,
            indication = ripple(bounded = true, color = c.danger),
            onClick = onClick,
          ),
      contentAlignment = Alignment.Center,
    ) {
      Box(
        modifier =
          Modifier.size(TammatTheme.sizes.circleButtonLarge)
            .clip(CircleShape)
            .background(c.surface, CircleShape)
            .border(BorderStroke(TammatTheme.sizes.strokeThin, c.danger.copy(alpha = 0.35f)), CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.Warning,
          contentDescription = label,
          tint = c.danger,
          modifier = Modifier.size(TammatTheme.sizes.iconMd),
        )
      }
    }
    Text(
      text = label,
      style = TammatTheme.type.caption,
      color = c.danger,
      textAlign = TextAlign.Center,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun NextStepCard(
  isLoading: Boolean,
  isError: Boolean,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  TammatCard(modifier = modifier.fillMaxWidth(), testTag = "home_next_step_card") {
    when {
      isLoading -> {
        Skeleton(height = 16.dp)
        Spacer(Modifier.height(TammatTheme.spacing.sm))
        Skeleton(height = 38.dp)
      }
      isError -> CardInlineError(onRetry = onRetry)
      else -> {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(text = s.homeNextStepTitle, style = TammatTheme.type.headline, color = c.ink)
          TruthTag(level = TruthLevel.REVIEWED)
        }
        Spacer(Modifier.height(TammatTheme.spacing.xs))
        Text(text = s.homeNextStepBody, style = TammatTheme.type.body, color = c.ink2)
        Spacer(Modifier.height(TammatTheme.spacing.xs))
        Text(text = s.homeLiabilityNotice, style = TammatTheme.type.micro, color = c.ink3)
      }
    }
  }
}

@Composable
private fun LocationCard(
  activeCase: TammatCase?,
  isLoading: Boolean,
  isError: Boolean,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val isArabic = TammatTheme.language == AppLanguage.AR

  TammatCard(modifier = modifier.fillMaxWidth(), testTag = "home_location_card") {
    when {
      isLoading -> {
        Skeleton(height = 16.dp)
        Spacer(Modifier.height(TammatTheme.spacing.sm))
        Skeleton(height = 20.dp)
      }
      isError -> CardInlineError(onRetry = onRetry)
      else -> {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
        ) {
          StatusPin(
            tone = TagTone.NEUTRAL,
            icon = Icons.Rounded.LocationOn,
            contentDescription = s.homeLocationTitle,
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(text = s.homeLocationTitle, style = TammatTheme.type.caption, color = c.ink2)
            Text(
              text =
                if (activeCase != null) {
                  if (isArabic) activeCase.locationAr else activeCase.locationEn
                } else {
                  if (isArabic) "الرياض، المملكة العربية السعودية" else "Riyadh, Saudi Arabia"
                },
              style = TammatTheme.type.headline,
              color = c.ink,
            )
          }
          TruthTag(level = TruthLevel.REPORTED)
        }
      }
    }
  }
}

@Composable
private fun CardInlineError(onRetry: () -> Unit) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  Column(verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs)) {
    Text(text = s.cardLoadError, style = TammatTheme.type.caption, color = c.danger)
    TextAction(text = s.actionRetry, onClick = onRetry, testTag = "card_inline_retry")
  }
}
