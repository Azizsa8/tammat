package com.example.domain

import java.security.MessageDigest

enum class EvidenceKind(val wireName: String) {
  PHOTO("photo"),
  VIDEO("video"),
  AUDIO("audio"),
  DOCUMENT("document"),
  STATEMENT("statement"),
}

data class EvidenceItem(
  val id: String,
  val kind: EvidenceKind,
  val sha256: String,
  val capturedAt: String,
  val byteCount: Long,
  val labelAr: String = "",
  val labelEn: String = "",
  val truthLevel: TruthLevel = TruthLevel.REPORTED,
)

data class EvidenceManifest(
  val caseId: String,
  val items: List<EvidenceItem>,
  val canonicalPayload: String,
  val rootSha256: String,
)

fun sha256Hex(bytes: ByteArray): String {
  val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
  return buildString(digest.size * 2) {
    for (b in digest) {
      val v = b.toInt() and 0xFF
      append("0123456789abcdef"[v ushr 4])
      append("0123456789abcdef"[v and 0x0F])
    }
  }
}

fun sha256Hex(text: String): String = sha256Hex(text.toByteArray(Charsets.UTF_8))

fun buildManifest(caseId: String, items: List<EvidenceItem>): EvidenceManifest {
  val sorted = items.sortedBy { it.id }
  val lines = buildList {
    add("tammat-manifest-v1")
    add(caseId)
    for (item in sorted) {
      add("${item.id}|${item.kind.wireName}|${item.sha256}|${item.byteCount}")
    }
  }
  val payload = lines.joinToString("\n")
  val root = sha256Hex(payload)
  return EvidenceManifest(
    caseId = caseId,
    items = sorted,
    canonicalPayload = payload,
    rootSha256 = root,
  )
}
