package com.example.features.details

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.location.Geocoder
import android.location.LocationManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.domain.DetailsValidator
import com.example.domain.TruthLevel
import com.example.domain.sha256Hex
import com.example.ui.components.Tag
import com.example.ui.components.TagTone
import com.example.ui.components.TruthTag
import com.example.ui.theme.SketchColors
import com.example.ui.theme.TammatTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.tan

private val mapHttpClient by lazy {
  OkHttpClient.Builder().build()
}

@Composable
fun PartyTruthBadge(isVerifiedByParty: Boolean) {
  val s = TammatTheme.strings
  if (isVerifiedByParty) {
    Tag(text = s.detailsVerifiedByParty, tone = TagTone.SUCCESS)
  } else {
    TruthTag(level = TruthLevel.REPORTED)
  }
}

/**
 * Input field that strictly defers showing any validation error until the user has
 * focused and then LEFT (blurred) the field. Supports optional value masking while blurred.
 */
@Composable
fun ValidatedField(
  value: String,
  onValueChange: (String) -> Unit,
  label: String,
  modifier: Modifier = Modifier,
  placeholder: String = "",
  keyboardType: KeyboardType = KeyboardType.Text,
  singleLine: Boolean = true,
  supportingText: String? = null,
  errorText: String? = null,
  isValid: Boolean = true,
  maskWhenUnfocused: Boolean = false,
  badge: (@Composable () -> Unit)? = null,
  testTag: String? = null,
) {
  val c = TammatTheme.colors
  var wasFocused by remember { mutableStateOf(false) }
  var isFocused by remember { mutableStateOf(false) }
  var hasBlurred by remember { mutableStateOf(false) }

  val showError = hasBlurred && !isValid && !errorText.isNullOrBlank()
  val displayValue =
    if (maskWhenUnfocused && !isFocused && value.isNotBlank()) {
      DetailsValidator.maskNationalId(value)
    } else {
      value
    }

  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(bottom = TammatTheme.spacing.xs),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(text = label, style = TammatTheme.type.caption, color = c.ink2)
      badge?.invoke()
    }
    OutlinedTextField(
      value = displayValue,
      onValueChange = { next ->
        if (!maskWhenUnfocused || isFocused) onValueChange(next)
      },
      singleLine = singleLine,
      isError = showError,
      placeholder = {
        Text(
          text = placeholder,
          style = TammatTheme.type.body,
          color = c.ink3,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      },
      textStyle = TammatTheme.type.body.copy(color = c.ink),
      shape = RoundedCornerShape(TammatTheme.radius.control),
      keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
      colors =
        OutlinedTextFieldDefaults.colors(
          focusedBorderColor = c.ink,
          unfocusedBorderColor = c.line,
          errorBorderColor = c.danger,
          focusedContainerColor = c.surface,
          unfocusedContainerColor = c.surfaceSunken,
          errorContainerColor = c.dangerSoft.copy(alpha = 0.25f),
          focusedTextColor = c.ink,
          unfocusedTextColor = c.ink,
          cursorColor = c.ink,
        ),
      modifier =
        Modifier.fillMaxWidth()
          .onFocusChanged { state ->
            isFocused = state.isFocused
            if (state.isFocused) {
              wasFocused = true
            } else if (wasFocused) {
              hasBlurred = true
            }
          }
          .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    )
    if (showError) {
      Spacer(Modifier.height(TammatTheme.spacing.xxs))
      Text(
        text = errorText.orEmpty(),
        style = TammatTheme.type.micro,
        color = c.danger,
      )
    } else if (!supportingText.isNullOrBlank()) {
      Spacer(Modifier.height(TammatTheme.spacing.xxs))
      Text(
        text = supportingText,
        style = TammatTheme.type.micro,
        color = c.ink3,
      )
    }
  }
}

@Composable
fun YesNoChoiceRow(
  selected: Boolean?,
  onSelect: (Boolean) -> Unit,
  yesTag: String,
  noTag: String,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
  ) {
    ChoiceTile(
      label = s.triageYes,
      icon = Icons.Rounded.Check,
      isSelected = selected == true,
      onClick = { onSelect(true) },
      modifier = Modifier.weight(1f),
      testTag = yesTag,
    )
    ChoiceTile(
      label = s.triageNo,
      icon = Icons.Rounded.Close,
      isSelected = selected == false,
      onClick = { onSelect(false) },
      modifier = Modifier.weight(1f),
      testTag = noTag,
    )
  }
}

@Composable
private fun ChoiceTile(
  label: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  isSelected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  testTag: String,
) {
  val c = TammatTheme.colors
  val shape = RoundedCornerShape(TammatTheme.radius.control)
  Surface(
    shape = shape,
    color = if (isSelected) c.action else c.surfaceSunken,
    border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) c.action else c.line),
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .height(60.dp)
        .clip(shape)
        .clickable(onClick = onClick)
        .testTag(testTag),
  ) {
    Row(
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxSize(),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = if (isSelected) c.onAction else c.ink2,
        modifier = Modifier.size(TammatTheme.sizes.iconMd),
      )
      Spacer(Modifier.width(TammatTheme.spacing.xs))
      Text(
        text = label,
        style = TammatTheme.type.headline,
        color = if (isSelected) c.onAction else c.ink,
      )
    }
  }
}

@Composable
fun NumberStepperRow(
  label: String,
  value: Int,
  minValue: Int,
  maxValue: Int,
  onChange: (Int) -> Unit,
  testTagPrefix: String,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = TammatTheme.type.body,
      color = c.ink,
      modifier = Modifier.weight(1f),
    )
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
    ) {
      Box(
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .size(40.dp)
            .clip(CircleShape)
            .background(c.surfaceSunken)
            .border(1.dp, c.line, CircleShape)
            .clickable(enabled = value > minValue) { onChange((value - 1).coerceAtLeast(minValue)) }
            .testTag("${testTagPrefix}_minus"),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          Icons.Rounded.Remove,
          contentDescription = s.detailsRemoveAction,
          tint = if (value > minValue) c.ink else c.ink3,
          modifier = Modifier.size(18.dp),
        )
      }
      Text(
        text = value.toString(),
        style = TammatTheme.type.title,
        color = c.ink,
        modifier = Modifier.width(32.dp),
        maxLines = 1,
      )
      Box(
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .size(40.dp)
            .clip(CircleShape)
            .background(c.surfaceSunken)
            .border(1.dp, c.line, CircleShape)
            .clickable(enabled = value < maxValue) { onChange((value + 1).coerceAtMost(maxValue)) }
            .testTag("${testTagPrefix}_plus"),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          Icons.Rounded.Add,
          contentDescription = label,
          tint = if (value < maxValue) c.ink else c.ink3,
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

/**
 * Minimal monochrome map card fetching an OpenStreetMap tile for the current coordinates,
 * with draggable pin and styled vector street-grid fallback when offline.
 */
@Composable
fun LocationMapCard(
  latitude: Double,
  longitude: Double,
  onLocationChanged: (Double, Double) -> Unit,
  onRequestGps: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  var tileBitmap by remember { mutableStateOf<Bitmap?>(null) }
  var pinOffsetX by remember { mutableStateOf(0f) }
  var pinOffsetY by remember { mutableStateOf(0f) }

  val tileZ = 15
  val tileX = remember(latitude, longitude) { lonToTileX(longitude, tileZ) }
  val tileY = remember(latitude, longitude) { latToTileY(latitude, tileZ) }

  LaunchedEffect(tileX, tileY) {
    tileBitmap = fetchOsmTile(tileZ, tileX, tileY)
  }

  val monoFilter =
    remember {
      ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
    }

  val waterColor = if (c.isDark) SketchColors.mapWaterDark else SketchColors.mapWaterLight
  val gridColor = if (c.isDark) SketchColors.mapGridDark else SketchColors.mapGridLight

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .height(200.dp)
        .clip(RoundedCornerShape(TammatTheme.radius.control))
        .background(waterColor)
        .border(1.dp, c.line, RoundedCornerShape(TammatTheme.radius.control))
        .pointerInput(latitude, longitude) {
          detectTapGestures { pos ->
            val dx = (pos.x - size.width / 2f) / size.width.toFloat()
            val dy = (pos.y - size.height / 2f) / size.height.toFloat()
            pinOffsetX = 0f
            pinOffsetY = 0f
            onLocationChanged(latitude - dy * 0.008, longitude + dx * 0.008)
          }
        },
  ) {
    if (tileBitmap != null) {
      Image(
        bitmap = tileBitmap!!.asImageBitmap(),
        contentDescription = s.detailsLocationPinHint,
        contentScale = ContentScale.Crop,
        colorFilter = monoFilter,
        alpha = if (c.isDark) 0.72f else 0.92f,
        modifier = Modifier.fillMaxSize(),
      )
    } else {
      // Monochrome styled vector street grid fallback when offline
      Canvas(modifier = Modifier.fillMaxSize()) {
        val stepX = size.width / 6f
        val stepY = size.height / 4f
        for (i in 1..5) {
          drawLine(gridColor, Offset(i * stepX, 0f), Offset(i * stepX, size.height), strokeWidth = 2f)
        }
        for (j in 1..3) {
          drawLine(gridColor, Offset(0f, j * stepY), Offset(size.width, j * stepY), strokeWidth = 2f)
        }
        // Main diagonal avenue
        drawLine(c.surface, Offset(0f, size.height * 0.75f), Offset(size.width, size.height * 0.22f), strokeWidth = 10f)
        drawLine(c.surface, Offset(size.width * 0.25f, 0f), Offset(size.width * 0.72f, size.height), strokeWidth = 8f)
      }
    }

    // Draggable pin
    Box(
      modifier =
        Modifier.align(Alignment.Center)
          .offset { IntOffset(pinOffsetX.roundToInt(), (pinOffsetY - 18f).roundToInt()) }
          .size(48.dp)
          .pointerInput(latitude, longitude) {
            detectDragGestures(
              onDragEnd = {
                val dLat = -(pinOffsetY / 300f) * 0.008
                val dLon = (pinOffsetX / 300f) * 0.008
                pinOffsetX = 0f
                pinOffsetY = 0f
                onLocationChanged(latitude + dLat, longitude + dLon)
              },
              onDrag = { change, dragAmount ->
                change.consume()
                pinOffsetX = (pinOffsetX + dragAmount.x).coerceIn(-160f, 160f)
                pinOffsetY = (pinOffsetY + dragAmount.y).coerceIn(-100f, 100f)
              },
            )
          },
      contentAlignment = Alignment.Center,
    ) {
      Box(
        modifier =
          Modifier.size(36.dp)
            .clip(CircleShape)
            .background(c.action)
            .border(2.dp, c.surface, CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          Icons.Rounded.LocationOn,
          contentDescription = s.detailsLocationPinHint,
          tint = c.onAction,
          modifier = Modifier.size(20.dp),
        )
      }
    }

    // Locate me button
    Surface(
      shape = CircleShape,
      color = c.surface,
      border = BorderStroke(1.dp, c.line),
      modifier =
        Modifier.align(Alignment.BottomEnd)
          .padding(TammatTheme.spacing.sm)
          .minimumInteractiveComponentSize()
          .size(42.dp)
          .clip(CircleShape)
          .clickable(onClick = onRequestGps)
          .testTag("details_gps_button"),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          Icons.Rounded.MyLocation,
          contentDescription = s.detailsUseMyLocation,
          tint = c.ink,
          modifier = Modifier.size(20.dp),
        )
      }
    }

    // Subtle coordinate chip
    Surface(
      shape = RoundedCornerShape(TammatTheme.radius.chip),
      color = c.surface.copy(alpha = 0.9f),
      border = BorderStroke(1.dp, c.line),
      modifier = Modifier.align(Alignment.TopStart).padding(TammatTheme.spacing.xs),
    ) {
      Text(
        text = "${"%.4f".format(Locale.US, latitude)}, ${"%.4f".format(Locale.US, longitude)}",
        style = TammatTheme.type.micro,
        color = c.ink,
        modifier = Modifier.padding(horizontal = TammatTheme.spacing.xs, vertical = 2.dp),
      )
    }
  }
}

private suspend fun fetchOsmTile(z: Int, x: Int, y: Int): Bitmap? =
  withContext(Dispatchers.IO) {
    runCatching {
      val url = "https://tile.openstreetmap.org/$z/$x/$y.png"
      val req =
        Request.Builder()
          .url(url)
          .header("User-Agent", "TammatDriver/1.0")
          .build()
      mapHttpClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return@withContext null
        val bytes = resp.body?.bytes() ?: return@withContext null
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
      }
    }.getOrNull()
  }

private fun lonToTileX(lon: Double, zoom: Int): Int =
  floor((lon + 180.0) / 360.0 * (1 shl zoom)).toInt()

private fun latToTileY(lat: Double, zoom: Int): Int {
  val rad = lat * PI / 180.0
  return floor((1.0 - ln(tan(rad) + 1.0 / cos(rad)) / PI) / 2.0 * (1 shl zoom)).toInt()
}

@SuppressLint("MissingPermission")
fun resolveLastKnownLocation(context: Context): Pair<Double, Double>? {
  val fine =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
      PackageManager.PERMISSION_GRANTED
  val coarse =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
      PackageManager.PERMISSION_GRANTED
  if (!fine && !coarse) return null
  val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
  val loc =
    lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
      ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
  return loc?.let { it.latitude to it.longitude }
}

@Suppress("DEPRECATION")
suspend fun reverseGeocodeAddress(
  context: Context,
  lat: Double,
  lon: Double,
  isArabic: Boolean,
): String =
  withContext(Dispatchers.IO) {
    runCatching {
      val locale = if (isArabic) Locale("ar", "SA") else Locale("en", "US")
      val geocoder = Geocoder(context, locale)
      val list = geocoder.getFromLocation(lat, lon, 1)
      val first = list?.firstOrNull()
      first?.getAddressLine(0)?.takeIf { it.isNotBlank() }
    }.getOrNull() ?: DetailsValidator.mockReverseGeocode(lat, lon, isArabic)
  }

/**
 * Deterministic monochrome QR-style matrix derived from the mock invite link.
 */
@Composable
fun InviteQrCanvas(payload: String, modifier: Modifier = Modifier) {
  val c = TammatTheme.colors
  val modules = 21
  val hashBytes = remember(payload) { sha256Hex(payload) }

  Canvas(
    modifier =
      modifier
        .size(164.dp)
        .clip(RoundedCornerShape(TammatTheme.radius.control))
        .background(c.surface)
        .border(1.dp, c.line, RoundedCornerShape(TammatTheme.radius.control))
        .padding(12.dp),
  ) {
    val cell = size.width / modules
    fun drawFinder(col: Int, row: Int) {
      drawRect(c.ink, Offset(col * cell, row * cell), Size(7 * cell, 7 * cell))
      drawRect(c.surface, Offset((col + 1) * cell, (row + 1) * cell), Size(5 * cell, 5 * cell))
      drawRect(c.ink, Offset((col + 2) * cell, (row + 2) * cell), Size(3 * cell, 3 * cell))
    }
    drawFinder(0, 0)
    drawFinder(modules - 7, 0)
    drawFinder(0, modules - 7)

    for (r in 0 until modules) {
      for (col in 0 until modules) {
        val inFinder =
          (r < 8 && col < 8) || (r < 8 && col >= modules - 8) || (r >= modules - 8 && col < 8)
        if (inFinder) continue
        if (r == 6 || col == 6) {
          if ((r + col) % 2 == 0) {
            drawRect(c.ink, Offset(col * cell, r * cell), Size(cell, cell))
          }
          continue
        }
        val idx = (r * modules + col) % hashBytes.length
        val nibble = hashBytes[idx].digitToIntOrNull(16) ?: 0
        if ((nibble + r * 3 + col * 5) % 2 == 0) {
          drawRect(c.ink, Offset(col * cell, r * cell), Size(cell, cell))
        }
      }
    }
  }
}
