package com.example.features.cases

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DriverProfile
import com.example.data.TammatCase
import com.example.domain.CaptureSession
import com.example.domain.CaseDocument
import com.example.domain.CaseMessage
import com.example.domain.EvidenceItem
import com.example.domain.IntegrityCheckRow
import com.example.domain.ShotStatus
import com.example.domain.Submission
import com.example.domain.TruthLevel
import com.example.domain.sha256Hex
import com.example.features.capture.captureShotLabel
import com.example.features.capture.loadThumbnailBitmap
import com.example.ui.components.CircleButton
import com.example.ui.components.SecondaryButton
import com.example.ui.components.StatusPin
import com.example.ui.components.Tag
import com.example.ui.components.TagTone
import com.example.ui.components.TammatCard
import com.example.ui.components.TammatDivider
import com.example.ui.components.TammatSheet
import com.example.ui.components.TruthTag
import com.example.ui.theme.CameraOverlayColors
import com.example.ui.theme.TammatTheme
import kotlinx.coroutines.launch

@Composable
fun CaseEvidenceTab(
  tammatCase: TammatCase,
  captureSession: CaptureSession,
  isArabic: Boolean,
  onVerifyIntegrity: suspend (List<EvidenceItem>) -> List<IntegrityCheckRow>,
  onCopyHash: (String) -> Unit,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  val clipboard = LocalClipboardManager.current
  val scope = rememberCoroutineScope()
  val manifest = tammatCase.manifest

  var isVerifying by remember { mutableStateOf(false) }
  var checkResults by remember(tammatCase.id) { mutableStateOf<Map<String, IntegrityCheckRow>>(emptyMap()) }
  val capturedPhotos = captureSession.slots.filter { it.status is ShotStatus.Captured }

  Column(verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.md)) {
    // Manifest root fingerprint & Verify integrity button
    TammatCard(testTag = "case_evidence_manifest_card") {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
      ) {
        Box(
          modifier = Modifier.size(44.dp).clip(CircleShape).background(c.successSoft),
          contentAlignment = Alignment.Center,
        ) {
          Icon(Icons.Rounded.Lock, contentDescription = null, tint = c.success)
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(text = s.casesManifestRootLabel, style = TammatTheme.type.caption, color = c.ink2)
          Text(
            text = Submission.formatFingerprintGroups(manifest.rootSha256),
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            color = c.ink,
          )
        }
        CircleButton(
          icon = Icons.Rounded.ContentCopy,
          contentDescription = s.actionCopyHash,
          onClick = {
            clipboard.setText(AnnotatedString(manifest.rootSha256))
            onCopyHash(manifest.rootSha256)
          },
          raised = false,
          testTag = "case_copy_manifest_button",
        )
      }

      Spacer(Modifier.height(TammatTheme.spacing.md))
      SecondaryButton(
        text = if (isVerifying) s.integrityVerifying else s.integrityVerifyButton,
        leadingIcon = Icons.Rounded.VerifiedUser,
        loading = isVerifying,
        enabled = !isVerifying && manifest.items.isNotEmpty(),
        onClick = {
          isVerifying = true
          scope.launch {
            val rows = onVerifyIntegrity(manifest.items)
            checkResults = rows.associateBy { it.evidenceId }
            isVerifying = false
          }
        },
        testTag = "verify_integrity_button",
      )

      if (checkResults.isNotEmpty()) {
        val allValid = checkResults.values.all { it.verified }
        Spacer(Modifier.height(TammatTheme.spacing.sm))
        Tag(
          text = if (allValid) s.integrityAllValid else s.integrityMismatch,
          tone = if (allValid) TagTone.SUCCESS else TagTone.DANGER,
        )
      }
    }

    // Captured Photo Grid
    if (capturedPhotos.isNotEmpty()) {
      TammatCard {
        val rows = capturedPhotos.chunked(3)
        Column(verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs)) {
          rows.forEach { rowSlots ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs)) {
              rowSlots.forEach { slot ->
                val bmp = remember(slot.localFilePath) { loadThumbnailBitmap(slot.localFilePath, 260) }
                Box(
                  modifier =
                    Modifier.weight(1f)
                      .aspectRatio(1f)
                      .clip(RoundedCornerShape(TammatTheme.radius.control))
                      .background(c.surfaceSunken)
                      .border(BorderStroke(1.dp, c.line), RoundedCornerShape(TammatTheme.radius.control)),
                ) {
                  if (bmp != null) {
                    Image(
                      bitmap = bmp.asImageBitmap(),
                      contentDescription = captureShotLabel(slot.spec.id, s),
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.fillMaxSize(),
                    )
                  }
                  Surface(
                    shape = RoundedCornerShape(TammatTheme.radius.chip),
                    color = CameraOverlayColors.glassPill,
                    modifier = Modifier.align(Alignment.BottomStart).padding(4.dp),
                  ) {
                    Text(
                      text = captureShotLabel(slot.spec.id, s),
                      style = TammatTheme.type.micro,
                      color = CameraOverlayColors.onGlass,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                  }
                }
              }
              repeat(3 - rowSlots.size) { Spacer(Modifier.weight(1f)) }
            }
          }
        }
      }
    }

    // Evidence log items with per-file SHA-256 verification status
    TammatCard(testTag = "case_evidence_list_card") {
      Text(text = s.casesEvidenceTitle, style = TammatTheme.type.headline, color = c.ink)
      Spacer(Modifier.height(TammatTheme.spacing.sm))
      if (manifest.items.isEmpty()) {
        Text(text = s.casesNoEvidence, style = TammatTheme.type.caption, color = c.ink2)
      } else {
        manifest.items.forEachIndexed { idx, ev ->
          val check = checkResults[ev.id]
          Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = TammatTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
          ) {
            StatusPin(
              tone =
                when {
                  check == null -> TagTone.NEUTRAL
                  check.verified -> TagTone.SUCCESS
                  else -> TagTone.DANGER
                },
              icon =
                when {
                  check == null -> Icons.Rounded.Description
                  check.verified -> Icons.Rounded.Check
                  else -> Icons.Rounded.WarningAmber
                },
              contentDescription = evidenceKindLabel(ev.kind, s),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = if (isArabic) ev.labelAr else ev.labelEn,
                style = TammatTheme.type.caption.copy(fontWeight = FontWeight.Medium),
                color = c.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "${evidenceKindLabel(ev.kind, s)} · ${ev.sha256.take(12)}...",
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = c.ink3,
              )
            }
            if (check != null) {
              Tag(
                text = if (check.verified) "✓ ${s.integrityRowVerified}" else "!",
                tone = if (check.verified) TagTone.SUCCESS else TagTone.DANGER,
              )
            } else {
              TruthTag(level = ev.truthLevel)
            }
          }
          if (idx < manifest.items.lastIndex) TammatDivider()
        }
      }
    }
  }
}

@Composable
fun CaseDocumentsTab(
  tammatCase: TammatCase,
  driver: DriverProfile?,
  isArabic: Boolean,
  useDialogForSheet: Boolean,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  var previewDoc by remember { mutableStateOf<CaseDocument?>(null) }

  val docs =
    remember(tammatCase.id, tammatCase.manifest.rootSha256, driver?.policyNumber) {
      listOf(
        CaseDocument(
          id = "doc-najm",
          titleAr = "قرار نجم لتحديد المسؤولية",
          titleEn = "Najm Liability Decision",
          issuedByAr = "شركة نجم لخدمات التأمين",
          issuedByEn = "Najm Insurance Services",
          issuedAt = tammatCase.incidentDate,
          sizeKb = 412,
          truthLevel = TruthLevel.OFFICIAL,
          sha256 = sha256Hex("najm-${tammatCase.id}"),
          summaryAr = "وثيقة نجم الرسمية. لا يحسب تطبيق تمت نسب المسؤولية.",
          summaryEn = "Official Najm document. Tammat does not calculate liability.",
        ),
        CaseDocument(
          id = "doc-insurer",
          titleAr = "خطاب قرار شركة التأمين",
          titleEn = "Insurer Decision Letter",
          issuedByAr = driver?.insurerAr ?: "التعاونية",
          issuedByEn = driver?.insurerEn ?: "Tawuniya",
          issuedAt = tammatCase.updatedAt.take(10),
          sizeKb = 284,
          truthLevel = TruthLevel.OFFICIAL,
          sha256 = sha256Hex("decision-${tammatCase.id}"),
          summaryAr = "تفاصيل القرار والتغطية المعتمدة للإصلاح وفق الوثيقة.",
          summaryEn = "Approved repair coverage decision letter per active policy.",
        ),
        CaseDocument(
          id = "doc-policy",
          titleAr = "وثيقة التأمين",
          titleEn = "Insurance Policy Certificate",
          issuedByAr = driver?.insurerAr ?: "التعاونية",
          issuedByEn = driver?.insurerEn ?: "Tawuniya",
          issuedAt = driver?.policyValidUntil ?: "2027-03-31",
          sizeKb = 198,
          truthLevel = TruthLevel.VERIFIED,
          sha256 = sha256Hex("policy-${driver?.policyNumber ?: "default"}"),
          summaryAr = "رقم الوثيقة: ${driver?.policyNumber ?: "TW-2026-884210"}",
          summaryEn = "Policy number: ${driver?.policyNumber ?: "TW-2026-884210"}",
        ),
        CaseDocument(
          id = "doc-manifest",
          titleAr = "إثبات بصمة الأدلة (Manifest)",
          titleEn = "Evidence Manifest Proof",
          issuedByAr = "منصة تمت",
          issuedByEn = "Tammat Platform",
          issuedAt = tammatCase.updatedAt.take(10),
          sizeKb = 18,
          truthLevel = TruthLevel.VERIFIED,
          sha256 = tammatCase.manifest.rootSha256,
          summaryAr = "البصمة الجذرية: ${Submission.formatFingerprintGroups(tammatCase.manifest.rootSha256)}",
          summaryEn = "Root hash: ${Submission.formatFingerprintGroups(tammatCase.manifest.rootSha256)}",
        ),
      )
    }

  Column(verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm)) {
    docs.forEach { doc ->
      val icon =
        when (doc.id) {
          "doc-najm" -> Icons.Rounded.Gavel
          "doc-policy" -> Icons.Rounded.Shield
          else -> Icons.Rounded.PictureAsPdf
        }
      TammatCard(
        onClick = { previewDoc = doc },
        testTag = "case_doc_${doc.id}",
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
        ) {
          StatusPin(
            tone = if (doc.truthLevel == TruthLevel.OFFICIAL) TagTone.SUCCESS else TagTone.NEUTRAL,
            icon = icon,
            contentDescription = if (isArabic) doc.titleAr else doc.titleEn,
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = if (isArabic) doc.titleAr else doc.titleEn,
              style = TammatTheme.type.headline,
              color = c.ink,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "${if (isArabic) doc.issuedByAr else doc.issuedByEn} · PDF · ${doc.sizeKb} KB",
              style = TammatTheme.type.micro,
              color = c.ink3,
            )
          }
          TruthTag(level = doc.truthLevel)
        }
      }
    }
  }

  val active = previewDoc
  if (active != null) {
    TammatSheet(
      visible = true,
      title = if (isArabic) active.titleAr else active.titleEn,
      onDismiss = { previewDoc = null },
      useDialogLayout = useDialogForSheet,
    ) {
      TruthTag(level = active.truthLevel)
      Spacer(Modifier.height(TammatTheme.spacing.sm))
      Text(
        text = if (isArabic) active.summaryAr else active.summaryEn,
        style = TammatTheme.type.body,
        color = c.ink,
      )
      Spacer(Modifier.height(TammatTheme.spacing.sm))
      Text(
        text = "SHA-256: ${Submission.formatFingerprintGroups(active.sha256)}",
        fontFamily = FontFamily.Monospace,
        fontSize = 12.sp,
        color = c.ink2,
      )
      Spacer(Modifier.height(TammatTheme.spacing.md))
      Text(text = s.documentsPreviewHint, style = TammatTheme.type.caption, color = c.ink3)
    }
  }
}

@Composable
fun CaseMessagesTab(
  messages: List<CaseMessage>,
  onSendMessage: (body: String, attachmentLabel: String?) -> Unit,
) {
  val c = TammatTheme.colors
  val s = TammatTheme.strings
  var draft by remember { mutableStateOf("") }
  var pendingAttachment by remember { mutableStateOf<String?>(null) }

  val picker =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) pendingAttachment = uri.lastPathSegment ?: "photo.jpg"
    }

  Column(verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.md)) {
    TammatCard {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.sm),
      ) {
        Box(
          modifier = Modifier.size(38.dp).clip(CircleShape).background(c.surfaceSunken),
          contentAlignment = Alignment.Center,
        ) {
          Text(s.messagesAssessorName.take(1), style = TammatTheme.type.headline, color = c.ink)
        }
        Column {
          Text(text = s.messagesAssessorName, style = TammatTheme.type.headline, color = c.ink)
          Text(text = s.messagesAssessorRole, style = TammatTheme.type.micro, color = c.ink3)
        }
      }
    }

    if (messages.isEmpty()) {
      TammatCard {
        Text(text = s.messagesEmpty, style = TammatTheme.type.body, color = c.ink2)
      }
    } else {
      Column(verticalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs)) {
        messages.forEach { msg ->
          val align = if (msg.fromAssessor) Alignment.Start else Alignment.End
          Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = align) {
            Surface(
              shape = RoundedCornerShape(TammatTheme.radius.card),
              color = if (msg.fromAssessor) c.surface else c.action,
              border = if (msg.fromAssessor) BorderStroke(1.dp, c.line) else null,
              modifier = Modifier.fillMaxWidth(0.84f),
            ) {
              Column(modifier = Modifier.padding(TammatTheme.spacing.md)) {
                if (!msg.attachmentLabel.isNullOrBlank()) {
                  Tag(
                    text = msg.attachmentLabel,
                    tone = TagTone.NEUTRAL,
                    leadingIcon = Icons.Rounded.AttachFile,
                  )
                  Spacer(Modifier.height(4.dp))
                }
                Text(
                  text = msg.body,
                  style = TammatTheme.type.body,
                  color = if (msg.fromAssessor) c.ink else c.onAction,
                )
              }
            }
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = msg.timestamp.take(16).replace("T", " "),
                style = TammatTheme.type.micro,
                color = c.ink3,
              )
              if (!msg.fromAssessor && msg.isRead) {
                Icon(Icons.Rounded.DoneAll, contentDescription = s.messagesReadReceipt, tint = c.ink3, modifier = Modifier.size(14.dp))
              }
            }
          }
        }
      }
    }

    TammatCard(contentPadding = TammatTheme.spacing.sm) {
      if (pendingAttachment != null) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(bottom = TammatTheme.spacing.xs),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Tag(text = pendingAttachment.orEmpty(), tone = TagTone.NEUTRAL, leadingIcon = Icons.Rounded.AttachFile)
        }
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TammatTheme.spacing.xs),
      ) {
        CircleButton(
          icon = Icons.Rounded.AttachFile,
          contentDescription = s.messagesAttachPhoto,
          onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
          raised = false,
          testTag = "chat_attach_button",
        )
        OutlinedTextField(
          value = draft,
          onValueChange = { draft = it },
          placeholder = { Text(s.messagesInputPlaceholder, style = TammatTheme.type.caption, color = c.ink3) },
          singleLine = true,
          shape = RoundedCornerShape(TammatTheme.radius.chip),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedBorderColor = c.ink,
              unfocusedBorderColor = c.line,
              focusedContainerColor = c.surface,
              unfocusedContainerColor = c.surfaceSunken,
            ),
          modifier = Modifier.weight(1f).testTag("chat_input_field"),
        )
        CircleButton(
          icon = Icons.AutoMirrored.Rounded.Send,
          contentDescription = s.messagesSendDesc,
          enabled = draft.isNotBlank() || pendingAttachment != null,
          onClick = {
            onSendMessage(draft, pendingAttachment)
            draft = ""
            pendingAttachment = null
          },
          raised = true,
          testTag = "chat_send_button",
        )
      }
    }
  }
}
