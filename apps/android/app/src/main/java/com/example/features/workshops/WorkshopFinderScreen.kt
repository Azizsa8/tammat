package com.example.features.workshops

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.CaseState
import com.example.domain.CertifiedWorkshop
import com.example.domain.LatLng
import com.example.domain.RankedWorkshop
import com.example.domain.SaudiInsurers
import com.example.domain.WorkshopDirectory
import com.example.domain.WorkshopQuery
import com.example.domain.WorkshopSort
import com.example.i18n.AppLanguage
import com.example.ui.TammatViewModel
import com.example.ui.components.ChipGroup
import com.example.ui.components.ChipOption
import com.example.ui.components.CircleButton
import com.example.ui.components.EmptyState
import com.example.ui.components.LoadingScreen
import com.example.ui.components.PrimaryButton
import com.example.ui.components.SecondaryButton
import com.example.ui.components.Tag
import com.example.ui.components.TagTone
import com.example.ui.components.TammatCard
import com.example.ui.components.TammatField
import com.example.ui.components.TammatSheet
import com.example.ui.components.TopBar
import com.example.ui.theme.MonogramTones
import com.example.ui.theme.TammatTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Where distances are measured from, and how to say so. */
private data class Origin(val point: LatLng, val fromDevice: Boolean, val cityLabel: String)

@Composable
fun WorkshopFinderScreen(
  caseId: String?,
  viewModel: TammatViewModel,
  useDialogForSheet: Boolean,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val isArabic = TammatTheme.language == AppLanguage.AR
  val context = LocalContext.current
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()

  var loaded by remember { mutableStateOf(WorkshopDirectory.isLoaded) }
  LaunchedEffect(Unit) {
    if (!loaded) {
      withContext(Dispatchers.IO) { runCatching { WorkshopDirectory.ensureLoaded(context) } }
      loaded = WorkshopDirectory.isLoaded
    }
  }

  val driver = uiState.driver
  val tammatCase = caseId?.let { id -> uiState.cases.firstOrNull { it.id == id } }
  val canChoose = tammatCase?.derivedState == CaseState.DECIDED
  val policyInsurerName = driver?.let { if (isArabic) it.insurerAr else it.insurerEn }.orEmpty()
  val policyInsurerId = if (loaded) WorkshopDirectory.insurerIdFor(driver?.insurerAr, driver?.insurerEn) else null

  var insurerFilter by rememberSaveable(policyInsurerId) { mutableStateOf(policyInsurerId) }
  var text by rememberSaveable { mutableStateOf("") }
  var cityEn by rememberSaveable { mutableStateOf<String?>(null) }
  var service by rememberSaveable { mutableStateOf<String?>(null) }
  var sort by rememberSaveable { mutableStateOf(WorkshopSort.BEST_MATCH) }
  var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
  var locationNote by remember { mutableStateOf<String?>(null) }

  // Until the phone shares a location, measure from the city the accident happened in (or Riyadh).
  val fallbackOrigin =
    remember(loaded, tammatCase?.id) {
      val place = tammatCase?.let { "${it.locationEn} ${it.locationAr}" }.orEmpty()
      val centre = if (loaded) WorkshopDirectory.cityCentre(place) else null
      val label =
        if (centre != null) {
          WorkshopDirectory.workshops.firstOrNull { it.lat == centre.lat && it.lng == centre.lng }
            ?.let { if (isArabic) it.cityAr else it.cityEn }
        } else {
          null
        }
      Origin(centre ?: WorkshopDirectory.DEFAULT_ORIGIN, false, label ?: if (isArabic) "الرياض" else "Riyadh")
    }
  var deviceOrigin by remember { mutableStateOf<LatLng?>(null) }
  val origin = deviceOrigin?.let { Origin(it, true, "") } ?: fallbackOrigin

  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
      if (grants.values.any { it }) {
        deviceOrigin = lastKnownLocation(context)
        locationNote = if (deviceOrigin == null) s.workshopsLocationOff else null
      }
    }
  LaunchedEffect(Unit) {
    if (hasLocationPermission(context)) deviceOrigin = lastKnownLocation(context)
  }

  val query = WorkshopQuery(insurerFilter, text, cityEn, service, sort)
  val results =
    remember(loaded, query, origin.point) {
      if (loaded) WorkshopDirectory.search(query, origin.point) else emptyList()
    }
  val cities = remember(loaded, insurerFilter) { if (loaded) WorkshopDirectory.citiesFor(insurerFilter) else emptyList() }
  val networkName = insurerFilter?.let { id -> insurerName(id, isArabic) }

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .background(c.canvas)
        .windowInsetsPadding(WindowInsets.statusBars)
        .navigationBarsPadding(),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Column(modifier = Modifier.fillMaxSize().widthIn(max = 920.dp)) {
      TopBar(
        title = s.workshopsTitle,
        subtitle =
          if (networkName != null) {
            s.workshopsSubtitleNetwork(networkName, WorkshopDirectory.countFor(insurerFilter))
          } else {
            s.workshopsSubtitleAll(WorkshopDirectory.workshops.size)
          },
        leading = {
          CircleButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = s.actionBack,
            onClick = onBack,
            testTag = "workshops_back",
          )
        },
      )

      if (!loaded) {
        LoadingScreen()
        return@Column
      }

      LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("workshops_list"),
        contentPadding = PaddingValues(start = TammatTheme.spacing.lg, end = TammatTheme.spacing.lg, bottom = TammatTheme.spacing.section),
        verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
      ) {
        item(key = "hero") {
          NetworkHero(
            policyInsurerName = policyInsurerName,
            hasNetwork = policyInsurerId != null,
            networkCount = WorkshopDirectory.countFor(policyInsurerId),
            allCount = WorkshopDirectory.workshops.size,
            cityCount = WorkshopDirectory.citiesFor(policyInsurerId).size,
          )
        }

        item(key = "filters") {
          Column(verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs)) {
            TammatField(
              value = text,
              onValueChange = { text = it },
              label = s.workshopsSearchLabel,
              placeholder = s.workshopsSearchHint,
              testTag = "workshops_search",
            )
            val networkOptions =
              buildList {
                if (policyInsurerId != null) add(ChipOption<String?>(policyInsurerId, s.workshopsNetworkChip(policyInsurerName), "ws_net_policy"))
                WorkshopDirectory.insurers.keys
                  .filter { it != policyInsurerId }
                  .forEach { id -> add(ChipOption<String?>(id, s.workshopsNetworkChip(insurerName(id, isArabic)), "ws_net_$id")) }
                add(ChipOption<String?>(null, s.workshopsAllChip, "ws_net_all"))
              }
            ChipGroup(
              options = networkOptions,
              selected = insurerFilter,
              onSelected = {
                insurerFilter = it
                cityEn = null
              },
            )
            ChipGroup(
              options =
                listOf(
                  ChipOption(WorkshopSort.BEST_MATCH, s.workshopsSortBest, "ws_sort_best"),
                  ChipOption(WorkshopSort.NEAREST, s.workshopsSortNearest, "ws_sort_near"),
                  ChipOption(WorkshopSort.MOST_SERVICES, s.workshopsSortServices, "ws_sort_services"),
                  ChipOption(WorkshopSort.NAME, s.workshopsSortName, "ws_sort_name"),
                ),
              selected = sort,
              onSelected = { sort = it },
            )
            ChipGroup(
              options =
                listOf(ChipOption<String?>(null, s.workshopsAllCities)) +
                  cities.map { (en, ar) -> ChipOption<String?>(en, if (isArabic) ar else en) },
              selected = cityEn,
              onSelected = { cityEn = it },
            )
            ChipGroup(
              options =
                listOf(ChipOption<String?>(null, s.workshopsAnyService)) +
                  WorkshopDirectory.serviceLabels.map { (key, label) ->
                    ChipOption<String?>(key, if (isArabic) label.first else label.second)
                  },
              selected = service,
              onSelected = { service = it },
            )
          }
        }

        item(key = "origin") {
          OriginRow(
            origin = origin,
            note = locationNote,
            onUseLocation = {
              if (hasLocationPermission(context)) {
                deviceOrigin = lastKnownLocation(context)
                locationNote = if (deviceOrigin == null) s.workshopsLocationOff else null
              } else {
                permissionLauncher.launch(
                  arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
                )
              }
            },
          )
        }

        if (policyInsurerId == null && policyInsurerName.isNotBlank()) {
          item(key = "no_network") {
            Text(
              text = s.workshopsNoNetwork(policyInsurerName),
              style = TammatTheme.type.caption,
              color = c.ink2,
            )
          }
        }

        item(key = "count") {
          Text(text = s.workshopsResults(results.size), style = TammatTheme.type.micro, color = c.ink3)
        }

        if (results.isEmpty()) {
          item(key = "empty") {
            EmptyState(
              title = s.workshopsEmptyTitle,
              body = s.workshopsEmptyBody,
              icon = Icons.Rounded.Search,
              actionLabel = s.workshopsAllChip,
              onAction = {
                insurerFilter = null
                cityEn = null
                service = null
                text = ""
              },
            )
          }
        }

        items(results, key = { it.workshop.id }) { ranked ->
          WorkshopRow(
            ranked = ranked,
            networkName = networkName,
            isArabic = isArabic,
            onClick = { selectedId = ranked.workshop.id },
          )
        }
      }
    }
  }

  val selected = WorkshopDirectory.byId(selectedId)
  TammatSheet(
    visible = selected != null,
    title = selected?.name.orEmpty(),
    onDismiss = { selectedId = null },
    useDialogLayout = useDialogForSheet,
  ) {
    if (selected != null) {
      val distance = WorkshopDirectory.distanceKm(origin.point, selected)
      WorkshopDetail(
        workshop = selected,
        distanceKm = distance,
        isArabic = isArabic,
        canChoose = canChoose && caseId != null,
        showChooseHint = caseId != null && !canChoose,
        onDirections = { openDirections(context, selected) },
        onChoose = {
          if (caseId != null) {
            viewModel.chooseWorkshopAndStartRepair(caseId, WorkshopDirectory.toApproved(selected, distance), s.workshopStartedToast)
            selectedId = null
            onBack()
          }
        },
      )
    }
  }
}

@Composable
private fun NetworkHero(
  policyInsurerName: String,
  hasNetwork: Boolean,
  networkCount: Int,
  allCount: Int,
  cityCount: Int,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val shape = RoundedCornerShape(TammatTheme.radius.card)
  Box(
    modifier =
      Modifier.fillMaxWidth()
        .clip(shape)
        .background(Brush.linearGradient(listOf(c.actionHi, c.actionLo)))
        .padding(TammatTheme.spacing.lg)
        .testTag("workshops_hero"),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs)) {
        Icon(Icons.Rounded.Shield, contentDescription = null, tint = c.onAction, modifier = Modifier.size(TammatTheme.sizes.iconSm))
        Text(
          text = if (hasNetwork) s.workshopsNetworkChip(policyInsurerName) else s.workshopsAllChip,
          style = TammatTheme.type.caption,
          color = c.onAction,
        )
      }
      Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs)) {
        Text(
          text = (if (hasNetwork) networkCount else allCount).toString(),
          style = TammatTheme.type.display,
          color = c.onAction,
        )
        Text(
          text = s.workshopsTitle,
          style = TammatTheme.type.body,
          color = c.onAction,
          modifier = Modifier.padding(bottom = TammatTheme.spacing.xs),
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.md)) {
        HeroStat(value = cityCount.toString(), label = s.workshopsAllCities)
        HeroStat(value = allCount.toString(), label = s.workshopsAllChip)
      }
    }
  }
}

@Composable
private fun HeroStat(value: String, label: String) {
  val c = TammatTheme.colors
  Column {
    Text(text = value, style = TammatTheme.type.headline, color = c.onAction)
    Text(text = label, style = TammatTheme.type.micro, color = c.onAction.copy(alpha = 0.72f))
  }
}

@Composable
private fun OriginRow(origin: Origin, note: String?, onUseLocation: () -> Unit) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  Column(verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xxs)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs),
    ) {
      Icon(
        if (origin.fromDevice) Icons.Rounded.MyLocation else Icons.Rounded.LocationOn,
        contentDescription = null,
        tint = c.ink2,
        modifier = Modifier.size(TammatTheme.sizes.iconSm),
      )
      Text(
        text = if (origin.fromDevice) s.workshopsFromYou else s.workshopsFromCity(origin.cityLabel),
        style = TammatTheme.type.caption,
        color = c.ink,
        modifier = Modifier.weight(1f),
      )
      if (!origin.fromDevice) {
        Surface(
          shape = RoundedCornerShape(TammatTheme.radius.chip),
          color = c.surface,
          border = BorderStroke(1.dp, c.line),
          onClick = onUseLocation,
          modifier = Modifier.testTag("workshops_use_location"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = TammatTheme.spacing.sm, vertical = TammatTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xxs),
          ) {
            Icon(Icons.Rounded.MyLocation, contentDescription = null, tint = c.ink, modifier = Modifier.size(16.dp))
            Text(text = s.workshopsUseLocation, style = TammatTheme.type.micro, color = c.ink)
          }
        }
      }
    }
    if (note != null) Text(text = note, style = TammatTheme.type.micro, color = c.warning)
    Text(text = s.workshopsApproxNote, style = TammatTheme.type.micro, color = c.ink3)
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WorkshopRow(
  ranked: RankedWorkshop,
  networkName: String?,
  isArabic: Boolean,
  onClick: () -> Unit,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val w = ranked.workshop
  TammatCard(onClick = onClick, contentPadding = TammatTheme.spacing.md, testTag = "workshop_row_${w.id}") {
    Row(horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm), verticalAlignment = Alignment.Top) {
      WorkshopMonogram(workshop = w, size = 52.dp)
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xxs)) {
        Text(
          text = w.name,
          style = TammatTheme.type.body.copy(fontWeight = FontWeight.SemiBold),
          color = c.ink,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xxs)) {
          Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = c.ink3, modifier = Modifier.size(14.dp))
          Text(
            text = placeLine(w, isArabic),
            style = TammatTheme.type.micro,
            color = c.ink2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xxs), verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xxs)) {
          if (networkName != null && w.acceptedBy.isNotEmpty()) Tag(text = s.workshopsInNetwork(networkName), tone = TagTone.SUCCESS)
          if (w.doesCollisionRepair) Tag(text = s.workshopsCollision, tone = TagTone.NEUTRAL, leadingIcon = Icons.Rounded.Build)
          val shown = w.services.filterNot { w.doesCollisionRepair && (it == "body" || it == "paint") }.take(2)
          shown.forEach { key -> Tag(text = serviceLabel(key, isArabic), tone = TagTone.NEUTRAL) }
          val rest = w.services.size - shown.size - if (w.doesCollisionRepair) 2 else 0
          if (rest > 0) Tag(text = s.workshopsMore(rest), tone = TagTone.NEUTRAL)
        }
      }
      DistancePill(ranked.distanceKm)
    }
  }
}

@Composable
private fun DistancePill(distanceKm: Double?) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  Surface(shape = RoundedCornerShape(TammatTheme.radius.chip), color = c.surfaceSunken) {
    Text(
      text = distanceKm?.let { s.workshopsDistanceApprox(it) } ?: s.workshopsNoDistance,
      style = TammatTheme.type.micro.copy(fontWeight = FontWeight.Medium),
      color = if (distanceKm == null) c.ink3 else c.ink,
      modifier = Modifier.padding(horizontal = TammatTheme.spacing.xs, vertical = TammatTheme.spacing.xxs),
    )
  }
}

/** A neutral mark for a workshop: its first distinctive letter on a muted tone picked from its id. */
@Composable
fun WorkshopMonogram(workshop: CertifiedWorkshop, size: Dp, modifier: Modifier = Modifier) {
  val c = TammatTheme.colors
  val tone = MonogramTones[Math.floorMod(workshop.id.hashCode(), MonogramTones.size)]
  val letter = WorkshopDirectory.distinctiveName(workshop.name).trimStart('ا', 'ل').ifEmpty { workshop.name }.take(1)
  Box(modifier = modifier.size(size)) {
    Box(
      modifier =
        Modifier.size(size)
          .clip(RoundedCornerShape(size * 0.32f))
          .background(Brush.linearGradient(listOf(tone, tone.copy(alpha = 0.78f))))
          .border(BorderStroke(1.dp, c.onAction.copy(alpha = 0.18f)), RoundedCornerShape(size * 0.32f)),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = letter,
        color = c.onAction,
        style = TammatTheme.type.headline.copy(fontSize = (size.value * 0.42f).sp, fontWeight = FontWeight.Bold),
      )
    }
    if (workshop.acceptedBy.isNotEmpty()) {
      Box(
        modifier =
          Modifier.align(Alignment.BottomEnd)
            .size(size * 0.36f)
            .clip(CircleShape)
            .background(c.surface)
            .padding(2.dp)
            .clip(CircleShape)
            .background(c.success),
        contentAlignment = Alignment.Center,
      ) {
        Icon(Icons.Rounded.Verified, contentDescription = null, tint = c.onAction, modifier = Modifier.size(size * 0.22f))
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WorkshopDetail(
  workshop: CertifiedWorkshop,
  distanceKm: Double?,
  isArabic: Boolean,
  canChoose: Boolean,
  showChooseHint: Boolean,
  onDirections: () -> Unit,
  onChoose: () -> Unit,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  Column(verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.md), modifier = Modifier.testTag("workshop_detail")) {
    Row(horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm), verticalAlignment = Alignment.CenterVertically) {
      WorkshopMonogram(workshop = workshop, size = 64.dp)
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xxs)) {
        Text(text = placeLine(workshop, isArabic), style = TammatTheme.type.caption, color = c.ink2)
        Row(horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xxs)) {
          Tag(text = s.workshopsCertified, tone = TagTone.SUCCESS, leadingIcon = Icons.Rounded.Verified)
          DistancePill(distanceKm)
        }
      }
    }

    DetailSection(title = s.workshopsServicesTitle) {
      FlowRow(horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xxs), verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xxs)) {
        workshop.services.forEach { Tag(text = serviceLabel(it, isArabic), tone = TagTone.NEUTRAL) }
      }
    }

    DetailSection(title = s.workshopsWhyTitle) {
      Column(verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs)) {
        Text(text = s.workshopsCertifiedNote, style = TammatTheme.type.caption, color = c.ink2)
        workshop.acceptedBy.forEach { (insurerId, entry) ->
          val ins = WorkshopDirectory.insurers[insurerId]
          if (ins != null) {
            Text(
              text = s.workshopsSourceNote(insurerName(insurerId, isArabic), entry, ins.source),
              style = TammatTheme.type.caption,
              color = c.ink2,
            )
          }
        }
      }
    }

    SecondaryButton(
      text = s.workshopsDirections,
      onClick = onDirections,
      leadingIcon = Icons.Rounded.Directions,
      modifier = Modifier.fillMaxWidth(),
      testTag = "workshop_directions",
    )
    if (canChoose) {
      PrimaryButton(
        text = s.workshopsChoose,
        onClick = onChoose,
        leadingIcon = Icons.Rounded.Build,
        modifier = Modifier.fillMaxWidth(),
        testTag = "workshop_choose",
      )
    } else if (showChooseHint) {
      Text(text = s.workshopsChooseLater, style = TammatTheme.type.micro, color = c.ink3)
    }
    Spacer(Modifier.height(TammatTheme.spacing.xs))
  }
}

@Composable
private fun DetailSection(title: String, content: @Composable () -> Unit) {
  val c = TammatTheme.colors
  Column(verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs)) {
    Text(text = title, style = TammatTheme.type.caption.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
    content()
  }
}

/**
 * The case timeline's peek at the network: the three best matches for accident repair and a way into the
 * full finder. Shown on any open case, so the driver can look before the assessment decision is out.
 */
@Composable
fun NetworkWorkshopsCard(
  insurerAr: String?,
  insurerEn: String?,
  caseLocation: String,
  isArabic: Boolean,
  onOpenAll: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val context = LocalContext.current
  var loaded by remember { mutableStateOf(WorkshopDirectory.isLoaded) }
  LaunchedEffect(Unit) {
    if (!loaded) {
      withContext(Dispatchers.IO) { runCatching { WorkshopDirectory.ensureLoaded(context) } }
      loaded = WorkshopDirectory.isLoaded
    }
  }
  if (!loaded) return
  val insurerId = WorkshopDirectory.insurerIdFor(insurerAr, insurerEn)
  val name = (if (isArabic) insurerAr else insurerEn).orEmpty()
  val origin = remember(caseLocation) { WorkshopDirectory.cityCentre(caseLocation) ?: WorkshopDirectory.DEFAULT_ORIGIN }
  val top =
    remember(insurerId, origin) {
      WorkshopDirectory.search(WorkshopQuery(insurerId = insurerId, sort = WorkshopSort.BEST_MATCH), origin).take(3)
    }

  TammatCard(modifier = modifier.fillMaxWidth(), testTag = "case_network_workshops") {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs)) {
      Icon(Icons.Rounded.Shield, contentDescription = null, tint = c.success, modifier = Modifier.size(TammatTheme.sizes.iconSm))
      Text(
        text = if (insurerId != null) s.workshopsPeekTitle(name) else s.workshopsTitle,
        style = TammatTheme.type.headline,
        color = c.ink,
      )
    }
    Text(text = s.workshopsPeekBody, style = TammatTheme.type.caption, color = c.ink2)
    Spacer(Modifier.height(TammatTheme.spacing.sm))
    Column(verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm)) {
      top.forEach { r ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm)) {
          WorkshopMonogram(workshop = r.workshop, size = 40.dp)
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = r.workshop.name,
              style = TammatTheme.type.caption.copy(fontWeight = FontWeight.Medium),
              color = c.ink,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(text = placeLine(r.workshop, isArabic), style = TammatTheme.type.micro, color = c.ink2, maxLines = 1)
          }
          DistancePill(r.distanceKm)
        }
      }
    }
    Spacer(Modifier.height(TammatTheme.spacing.md))
    SecondaryButton(
      text = s.workshopsSeeAll(WorkshopDirectory.countFor(insurerId)),
      onClick = onOpenAll,
      modifier = Modifier.fillMaxWidth(),
      testTag = "case_network_workshops_all",
    )
  }
}

private fun insurerName(id: String, isArabic: Boolean): String {
  SaudiInsurers.findById(id)?.let { return if (isArabic) it.nameAr else it.nameEn }
  val d = WorkshopDirectory.insurers[id] ?: return id
  return if (isArabic) d.nameAr else d.nameEn
}

private fun serviceLabel(key: String, isArabic: Boolean): String =
  WorkshopDirectory.serviceLabels[key]?.let { if (isArabic) it.first else it.second } ?: key

private fun placeLine(w: CertifiedWorkshop, isArabic: Boolean): String {
  val parts = if (isArabic) listOf(w.districtAr, w.cityAr) else listOf(w.districtEn, w.cityEn)
  return parts.filter { it.isNotBlank() }.joinToString(if (isArabic) "، " else ", ")
}

private fun hasLocationPermission(context: Context): Boolean =
  ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

/** The freshest fix any provider already has: no waiting on GPS, and good enough for "which is closer". */
@SuppressLint("MissingPermission")
private fun lastKnownLocation(context: Context): LatLng? {
  if (!hasLocationPermission(context)) return null
  val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
  return runCatching {
    lm.getProviders(true)
      .mapNotNull { lm.getLastKnownLocation(it) }
      .maxByOrNull { it.time }
      ?.let { LatLng(it.latitude, it.longitude) }
  }.getOrNull()
}

/** Opens the map app searching the workshop by name, which finds the real shop rather than our area pin. */
private fun openDirections(context: Context, w: CertifiedWorkshop) {
  val q = Uri.encode(listOf(w.name, w.districtAr, w.cityAr).filter { it.isNotBlank() }.joinToString(" "))
  val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/?api=1&query=$q"))
  try {
    context.startActivity(intent)
  } catch (_: ActivityNotFoundException) {
    // No browser or maps app: nothing sensible to open.
  }
}
