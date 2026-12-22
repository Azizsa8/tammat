package com.example

import com.example.domain.AccidentDetails
import com.example.domain.DetailsValidator
import com.example.domain.OtherVehicleDetails
import com.example.domain.RoadType
import com.example.domain.SaudiInsurers
import com.example.domain.WhenWhereDetails
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccidentDetailsTest {
  @Test
  fun saudiMobileNormalization_acceptsCommonForms() {
    assertEquals("+966 50 482 1930", DetailsValidator.normalizeSaudiMobile("0504821930"))
    assertEquals("+966 55 123 4567", DetailsValidator.normalizeSaudiMobile("+966 55 123 4567"))
    assertEquals("+966 59 000 1111", DetailsValidator.normalizeSaudiMobile("966590001111"))
    assertEquals("+966 54 987 6543", DetailsValidator.normalizeSaudiMobile("549876543"))
    assertEquals("+966 50 123 4567", DetailsValidator.normalizeSaudiMobile("٠٥٠١٢٣٤٥٦٧"))
  }

  @Test
  fun saudiMobileNormalization_rejectsInvalid() {
    assertNull(DetailsValidator.normalizeSaudiMobile("0412345678"))
    assertNull(DetailsValidator.normalizeSaudiMobile("050123"))
    assertFalse(DetailsValidator.isValidSaudiMobile("12345"))
    assertTrue(DetailsValidator.isValidSaudiMobile(""))
  }

  @Test
  fun nationalId_validationAndMasking() {
    assertTrue(DetailsValidator.isValidNationalId("1084726193"))
    assertTrue(DetailsValidator.isValidNationalId("2345678901"))
    assertFalse(DetailsValidator.isValidNationalId("3084726193"))
    assertFalse(DetailsValidator.isValidNationalId("10847"))
    assertEquals("••••••6193", DetailsValidator.maskNationalId("1084726193"))
    assertEquals("1234", DetailsValidator.maskNationalId("1234"))
  }

  @Test
  fun saudiInsurers_containsAll16AndSearchesBilingually() {
    assertEquals(17, SaudiInsurers.all.size)
    assertNotNull(SaudiInsurers.findById("tawuniya"))
    assertNotNull(SaudiInsurers.findById("uca"))
    assertTrue(SaudiInsurers.search("bupa").any { it.id == "bupa" })
    assertTrue(SaudiInsurers.search("التعاونية").any { it.id == "tawuniya" })
  }

  @Test
  fun plateLatinMapping_updatesAutomatically() {
    val ov = OtherVehicleDetails(involved = true, plateLettersAr = "أ ب ح", plateDigits = "4567")
    assertEquals("ABJ 4567", ov.plateLatin)
  }

  @Test
  fun summaryPrompt_isNeutralAndUsesStructuredFacts() {
    val details =
      AccidentDetails(
        caseId = "case-1",
        whenWhere = WhenWhereDetails(dateTime = "2026-12-19 14:30", address = "Riyadh", roadType = RoadType.HIGHWAY),
        otherVehicle = OtherVehicleDetails(involved = true, make = "Hyundai", model = "Elantra", vehicleCount = 2),
      )
    val prompt = details.toStructuredSummaryPrompt(isArabic = false)
    assertTrue(prompt.contains("highway"))
    assertTrue(prompt.contains("Hyundai Elantra"))
    assertTrue(prompt.contains("Never assign fault or liability"))
  }
}
