package com.example.domain

/**
 * Saudi license plate Arabic-to-Latin transliteration following the official Traffic mapping.
 * Includes ج -> J alongside ح -> J so seeded plates like "أ ب ج 1234" translate cleanly to "ABJ 1234".
 */
object SaudiPlate {
  private val arabicToLatinMap: Map<Char, Char> =
    mapOf(
      'أ' to 'A',
      'ا' to 'A',
      'إ' to 'A',
      'آ' to 'A',
      'ب' to 'B',
      'ح' to 'J',
      'ج' to 'J',
      'د' to 'D',
      'ر' to 'R',
      'س' to 'S',
      'ص' to 'X',
      'ط' to 'T',
      'ع' to 'E',
      'ق' to 'G',
      'ك' to 'K',
      'ل' to 'L',
      'م' to 'Z',
      'ن' to 'N',
      'ه' to 'H',
      'و' to 'U',
      'ى' to 'V',
      'ي' to 'V',
    )

  val allowedArabicLetters: List<Char> =
    listOf('أ', 'ب', 'ح', 'د', 'ر', 'س', 'ص', 'ط', 'ع', 'ق', 'ك', 'ل', 'م', 'ن', 'ه', 'و', 'ى')

  fun toLatinLetters(arabicLetters: String): String =
    arabicLetters
      .filter { !it.isWhitespace() && it != 'ـ' }
      .take(3)
      .mapNotNull { ch ->
        when {
          ch in arabicToLatinMap -> arabicToLatinMap[ch]
          ch.isLetter() && ch.code < 128 -> ch.uppercaseChar()
          else -> null
        }
      }
      .joinToString("")

  fun toWesternDigits(input: String): String =
    buildString {
      for (ch in input) {
        when (ch) {
          in '0'..'9' -> append(ch)
          in '٠'..'٩' -> append(('0' + (ch - '٠')))
          in '۰'..'۹' -> append(('0' + (ch - '۰')))
        }
      }
    }.take(4)

  fun formatArabicPlate(letters: String, digits: String): String {
    val cleanLetters =
      letters
        .filter { !it.isWhitespace() && it != 'ـ' }
        .take(3)
        .toList()
        .joinToString(" ")
    val cleanDigits = toWesternDigits(digits)
    return listOf(cleanLetters, cleanDigits).filter { it.isNotBlank() }.joinToString(" ")
  }

  fun formatLatinPlate(arabicLetters: String, digits: String): String {
    val latin = toLatinLetters(arabicLetters)
    val cleanDigits = toWesternDigits(digits)
    return listOf(latin, cleanDigits).filter { it.isNotBlank() }.joinToString(" ")
  }

  fun extractLetters(plateAr: String): String =
    plateAr.filter { it.isLetter() }.take(3)

  fun extractDigits(plateAr: String): String =
    toWesternDigits(plateAr)
}

/**
 * Maps CaseState to the 9-segment claim progress indicator on Home.
 */
fun caseProgressStep(state: CaseState): Int =
  when (state) {
    CaseState.DRAFT -> 1
    CaseState.SUBMITTED -> 2
    CaseState.ASSIGNED -> 4
    CaseState.INFO_REQUESTED -> 4
    CaseState.REVIEWED -> 5
    CaseState.DECIDED -> 6
    CaseState.IN_REPAIR -> 7
    CaseState.AWAITING_APPROVAL -> 8
    CaseState.HANDED_OVER -> 8
    CaseState.CLOSED -> 9
    CaseState.WITHDRAWN -> 0
  }
