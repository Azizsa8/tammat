package com.example.features.najm

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.NajmParty
import com.example.data.NajmPhoto
import com.example.data.NajmReport
import com.example.features.home.dialPhone
import com.example.i18n.NajmStrings
import com.example.i18n.najmStringsFor
import com.example.ui.TammatViewModel
import com.example.ui.components.CircleButton
import com.example.ui.components.PrimaryButton
import com.example.ui.components.SecondaryButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.Tag
import com.example.ui.components.TagTone
import com.example.ui.components.TammatCard
import com.example.ui.components.TopBar
import com.example.ui.theme.TammatTheme
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/** Najm's call-centre number, as the Home quick action already dials it. */
const val NAJM_PHONE = "920000560"

@Composable
fun najmStrings(): NajmStrings = najmStringsFor(TammatTheme.language)

/** "2026-12-23T10:15:00.000Z" shown in local time with Western digits. Unreadable input is shown as-is. */
fun najmDate(iso: String): String {
  if (iso.length < 16) return iso
  return runCatching {
    val inFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
    val hasZone = iso.endsWith("Z") || iso.length > 19 && (iso[19] == '.' || iso[19] == 'Z')
    if (!hasZone) inFmt.timeZone = TimeZone.getDefault()
    val d = inFmt.parse(iso.substring(0, 16)) ?: return iso
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(d)
  }.getOrDefault(iso)
}

private fun partyLetter(idx: Int, arabic: Boolean): String =
  if (arabic) listOf("أ", "ب", "ج", "د", "هـ", "و").getOrElse(idx) { "${idx + 1}" }
  else ('A' + idx).toString()

private fun catLabel(cat: String, s: NajmStrings): String =
  when (cat) {
    "scene" -> s.catScene
    "vehicle" -> s.catVehicle
    "damage" -> s.catDamage
    "plate" -> s.catPlate
    "document" -> s.catDocument
    else -> s.catOther
  }

private fun roadLabel(road: String, s: NajmStrings): String =
  when (road) {
    "highway" -> s.roadHighway
    "parking" -> s.roadParking
    "roundabout" -> s.roadRoundabout
    "intersection" -> s.roadIntersection
    else -> s.roadCity
  }

private fun injuryLabel(v: String, s: NajmStrings): String =
  when (v) {
    "minor" -> s.injuryMinor
    "serious" -> s.injurySerious
    else -> s.injuryNone
  }

// ---------------------------------------------------------------- Home

/**
 * Home: new Najm reports get a card each; ones already opened sit in a short list. With no report
 * and no car that has a VIN, a hint explains why nothing can arrive yet.
 */
@Composable
fun NajmHomeSection(
  reports: List<NajmReport>,
  readyCars: Int,
  onOpen: (String) -> Unit,
  onOpenVehicles: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val s = najmStrings()
  val c = TammatTheme.colors
  val fresh = reports.filter { !it.seen }
  val opened = reports.filter { it.seen }
  if (reports.isEmpty() && readyCars > 0) return
  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm)) {
    fresh.forEach { r ->
      TammatCard(onClick = { onOpen(r.accidentId) }, testTag = "najm_fresh_${r.accidentId}") {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.md)) {
          Box(
            modifier = Modifier.size(TammatTheme.sizes.circleButton).clip(RoundedCornerShape(TammatTheme.radius.chip)).background(c.dangerSoft),
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Rounded.Flag, contentDescription = null, tint = c.danger, modifier = Modifier.size(TammatTheme.sizes.iconMd))
          }
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xxs)) {
            Text("${s.newFromNajm} · ${r.najmRef}", style = TammatTheme.type.caption, color = c.danger, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(s.reportHereTitle, style = TammatTheme.type.headline, color = c.ink)
            Text(
              listOfNotNull(r.address.ifBlank { null }, r.me?.liabilityPct?.let { "${s.yourShare} $it%" }).joinToString(" · "),
              style = TammatTheme.type.caption,
              color = c.ink2,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
    if (opened.isNotEmpty()) {
      SectionHeader(title = s.myReportsTitle)
      opened.forEach { r ->
        TammatCard(onClick = { onOpen(r.accidentId) }, contentPadding = TammatTheme.spacing.md, testTag = "najm_row_${r.accidentId}") {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm)) {
            Icon(Icons.Rounded.Flag, contentDescription = null, tint = c.ink2, modifier = Modifier.size(TammatTheme.sizes.iconSm))
            Column(modifier = Modifier.weight(1f)) {
              Text(r.najmRef, style = TammatTheme.type.body, color = c.ink, maxLines = 1)
              Text(
                listOfNotNull(najmDate(r.whenAt), r.address.ifBlank { null }).joinToString(" · "),
                style = TammatTheme.type.caption, color = c.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis,
              )
            }
            r.me?.liabilityPct?.let { Tag(text = "$it%") }
          }
        }
      }
    }
    if (reports.isEmpty() && readyCars == 0) {
      TammatCard(onClick = onOpenVehicles, contentPadding = TammatTheme.spacing.md, testTag = "najm_need_vin") {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm)) {
          Icon(Icons.Rounded.DirectionsCar, contentDescription = null, tint = c.warning, modifier = Modifier.size(TammatTheme.sizes.iconMd))
          Text(s.noVinCars, style = TammatTheme.type.body, color = c.ink, modifier = Modifier.weight(1f))
        }
      }
    }
  }
}

// ---------------------------------------------------------------- Report

@Composable
fun NajmReportScreen(
  accidentId: String,
  viewModel: TammatViewModel,
  onBack: () -> Unit,
) {
  val s = najmStrings()
  val c = TammatTheme.colors
  val arabic = TammatTheme.language == com.example.i18n.AppLanguage.AR
  val reports by viewModel.najmReports.collectAsStateWithLifecycle()
  val report = reports.firstOrNull { it.accidentId == accidentId }
  var viewing by remember { mutableStateOf<NajmPhoto?>(null) }

  LaunchedEffect(report?.accidentId, report?.seen) {
    if (report != null && !report.seen) viewModel.markNajmSeen(report.accidentId)
  }

  Column(modifier = Modifier.fillMaxSize().background(c.canvas).windowInsetsPadding(WindowInsets.statusBars)) {
    TopBar(
      title = s.screenTitle,
      subtitle = report?.najmRef,
      leading = {
        CircleButton(
          icon = Icons.AutoMirrored.Rounded.ArrowBack,
          contentDescription = TammatTheme.strings.actionBack,
          onClick = onBack,
          raised = true,
          testTag = "najm_back_button",
        )
      },
    )
    if (report == null) {
      Text(s.notFound, style = TammatTheme.type.body, color = c.ink2, modifier = Modifier.padding(TammatTheme.spacing.lg))
      return@Column
    }
    Column(
      modifier =
        Modifier.fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = TammatTheme.spacing.lg)
          .navigationBarsPadding(),
      verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.md),
    ) {
      TammatCard {
        Row(horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs), verticalAlignment = Alignment.CenterVertically) {
          Tag(text = s.screenTitle, tone = TagTone.SUCCESS)
          Text("${s.issuedOn} ${najmDate(report.issuedAt)}", style = TammatTheme.type.caption, color = c.ink3)
        }
        Spacer(Modifier.height(TammatTheme.spacing.xs))
        Text(report.najmRef, style = TammatTheme.type.title, color = c.ink)
        if (report.reference.isNotBlank()) {
          Text("${s.reference}: ${report.reference}", style = TammatTheme.type.caption, color = c.ink2)
        }
      }

      LiabilityCard(report = report, arabic = arabic, s = s)

      SectionHeader(title = s.partiesTitle)
      report.parties.forEach { p -> PartyCard(p = p, arabic = arabic, s = s) }

      SectionHeader(title = s.whereWhen)
      TammatCard {
        Text(najmDate(report.whenAt), style = TammatTheme.type.headline, color = c.ink)
        Text(
          listOf(report.address, report.city, roadLabel(report.roadType, s)).filter { it.isNotBlank() }.joinToString(" · "),
          style = TammatTheme.type.body, color = c.ink2,
        )
        if (report.officerName.isNotBlank()) {
          Spacer(Modifier.height(TammatTheme.spacing.xs))
          Text(
            "${s.officer}: ${report.officerName}${if (report.officerBadge.isNotBlank()) " · ${report.officerBadge}" else ""}",
            style = TammatTheme.type.caption, color = c.ink3,
          )
        }
      }

      if (report.narrative.isNotBlank()) {
        SectionHeader(title = s.whatHappened)
        TammatCard { Text(report.narrative, style = TammatTheme.type.body, color = c.ink) }
      }

      if (report.photos.isNotEmpty()) {
        SectionHeader(title = "${s.photosTitle} · ${report.photos.size}")
        report.photos.chunked(2).forEach { row ->
          Row(horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm)) {
            row.forEach { ph ->
              NajmPhotoTile(
                report = report,
                photo = ph,
                caption = listOf(catLabel(ph.cat, s), ph.label).filter { it.isNotBlank() }.joinToString(" · "),
                viewModel = viewModel,
                onOpen = { viewing = ph },
                modifier = Modifier.weight(1f),
              )
            }
            if (row.size == 1) Spacer(Modifier.weight(1f))
          }
        }
      }
      Spacer(Modifier.height(TammatTheme.spacing.xxl))
    }
  }

  viewing?.let { ph ->
    Dialog(onDismissRequest = { viewing = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
      Box(modifier = Modifier.fillMaxSize().background(c.ink).clickable { viewing = null }, contentAlignment = Alignment.Center) {
        if (report != null) {
          val bmp by produceBitmap(viewModel, report, ph.id, 2048)
          bmp?.let { Image(it.asImageBitmap(), contentDescription = catLabel(ph.cat, s), contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth()) }
            ?: Text(s.photoLoading, style = TammatTheme.type.body, color = c.surface)
        }
      }
    }
  }
}

@Composable
private fun LiabilityCard(report: NajmReport, arabic: Boolean, s: NajmStrings) {
  val c = TammatTheme.colors
  TammatCard(testTag = "najm_liability") {
    Text(s.liabilityTitle, style = TammatTheme.type.headline, color = c.ink)
    Spacer(Modifier.height(TammatTheme.spacing.sm))
    report.parties.forEach { p ->
      val pct = p.liabilityPct
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm)) {
        Text(
          "${s.party} ${partyLetter(p.idx, arabic)}${if (p.you) " · ${s.you}" else ""}",
          style = TammatTheme.type.caption,
          color = if (p.you) c.ink else c.ink2,
          modifier = Modifier.width(96.dp),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Box(
          modifier =
            Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(TammatTheme.radius.chip)).background(c.surfaceSunken)
        ) {
          if (pct != null && pct > 0) {
            Box(
              modifier =
                Modifier.fillMaxWidth(pct / 100f).height(10.dp).clip(RoundedCornerShape(TammatTheme.radius.chip))
                  .background(if (p.you) c.action else c.ink3)
            )
          }
        }
        Text(pct?.let { "$it%" } ?: s.liabilityOpen, style = TammatTheme.type.caption, color = c.ink, maxLines = 1)
      }
      Spacer(Modifier.height(TammatTheme.spacing.xs))
    }
    Text(s.liabilityNote, style = TammatTheme.type.micro, color = c.ink3)
  }
}

@Composable
private fun PartyCard(p: NajmParty, arabic: Boolean, s: NajmStrings) {
  val c = TammatTheme.colors
  TammatCard(testTag = "najm_party_${p.idx}") {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs)) {
      Tag(text = "${s.party} ${partyLetter(p.idx, arabic)}", tone = if (p.you) TagTone.SUCCESS else TagTone.NEUTRAL)
      if (p.you) Tag(text = s.you, tone = TagTone.SUCCESS)
    }
    Spacer(Modifier.height(TammatTheme.spacing.xs))
    Text(p.driverName, style = TammatTheme.type.headline, color = c.ink)
    Text(
      listOf("${p.plateLetters} ${p.plateDigits}".trim(), listOf(p.make, p.model).filter { it.isNotBlank() }.joinToString(" "), p.year?.toString().orEmpty(), p.color)
        .filter { it.isNotBlank() }.joinToString(" · "),
      style = TammatTheme.type.body, color = c.ink2,
    )
    Spacer(Modifier.height(TammatTheme.spacing.xs))
    InfoLine(s.insurer, p.insurer)
    if (p.you) InfoLine(s.policy, p.policyNo)
    InfoLine(s.mobile, p.mobile)
    InfoLine(s.nationalId, p.nationalId)
    InfoLine(s.injuries, injuryLabel(p.injuries, s))
    InfoLine(s.damage, p.damage)
  }
}

@Composable
private fun InfoLine(label: String, value: String) {
  if (value.isBlank()) return
  val c = TammatTheme.colors
  Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm)) {
    Text(label, style = TammatTheme.type.caption, color = c.ink3, modifier = Modifier.width(96.dp))
    Text(value, style = TammatTheme.type.caption, color = c.ink, modifier = Modifier.weight(1f))
  }
}

@Composable
private fun produceBitmap(viewModel: TammatViewModel, report: NajmReport, photoId: String, maxSide: Int) =
  androidx.compose.runtime.produceState<Bitmap?>(initialValue = null, report.accidentId, photoId, maxSide) {
    value = viewModel.najmPhoto(report, photoId, maxSide)
  }

@Composable
private fun NajmPhotoTile(
  report: NajmReport,
  photo: NajmPhoto,
  caption: String,
  viewModel: TammatViewModel,
  onOpen: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val c = TammatTheme.colors
  val s = najmStrings()
  var failed by remember(photo.id) { mutableStateOf(false) }
  val bmp by androidx.compose.runtime.produceState<Bitmap?>(initialValue = null, report.accidentId, photo.id) {
    value = viewModel.najmPhoto(report, photo.id, 480)
    failed = value == null
  }
  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xxs)) {
    Box(
      modifier =
        Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(RoundedCornerShape(TammatTheme.radius.control))
          .background(c.surfaceSunken).clickable(enabled = bmp != null, onClick = onOpen)
          .testTag("najm_photo_${photo.id}"),
      contentAlignment = Alignment.Center,
    ) {
      val b = bmp
      if (b != null) Image(b.asImageBitmap(), contentDescription = caption, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
      else Text(if (failed) s.photoFailed else s.photoLoading, style = TammatTheme.type.micro, color = c.ink3)
    }
    Text(caption, style = TammatTheme.type.micro, color = c.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
  }
}

// ---------------------------------------------------------------- How it works

/** Shown where the old "report an accident" entry was: the driver calls Najm, Najm fills in the report. */
@Composable
fun NajmHowItWorksScreen(
  onBack: () -> Unit,
  onOpenVehicles: () -> Unit,
) {
  val s = najmStrings()
  val c = TammatTheme.colors
  val context = LocalContext.current
  Column(modifier = Modifier.fillMaxSize().background(c.canvas).windowInsetsPadding(WindowInsets.statusBars)) {
    TopBar(
      title = s.howTitle,
      leading = {
        CircleButton(
          icon = Icons.AutoMirrored.Rounded.ArrowBack,
          contentDescription = TammatTheme.strings.actionBack,
          onClick = onBack,
          raised = true,
          testTag = "najm_how_back_button",
        )
      },
    )
    Column(
      modifier =
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
          .padding(horizontal = TammatTheme.spacing.lg).navigationBarsPadding(),
      verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.md),
    ) {
      Text(s.howIntro, style = TammatTheme.type.body, color = c.ink2)
      TammatCard {
        listOf(s.howStep1, s.howStep2, s.howStep3, s.howStep4).forEachIndexed { i, step ->
          Row(
            modifier = Modifier.padding(vertical = TammatTheme.spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier = Modifier.size(28.dp).clip(RoundedCornerShape(TammatTheme.radius.chip)).background(c.surfaceSunken),
              contentAlignment = Alignment.Center,
            ) { Text("${i + 1}", style = TammatTheme.type.caption, color = c.ink) }
            Text(step, style = TammatTheme.type.body, color = c.ink, modifier = Modifier.weight(1f))
          }
        }
      }
      TammatCard { Text(s.howVinNote, style = TammatTheme.type.caption, color = c.ink2) }
      PrimaryButton(text = s.callNajm, leadingIcon = Icons.Rounded.Phone, onClick = { dialPhone(context, NAJM_PHONE) }, testTag = "najm_call_button")
      SecondaryButton(text = s.openVehicles, leadingIcon = Icons.Rounded.DirectionsCar, onClick = onOpenVehicles, testTag = "najm_vehicles_button")
      Spacer(Modifier.height(TammatTheme.spacing.xxl))
    }
  }
}
