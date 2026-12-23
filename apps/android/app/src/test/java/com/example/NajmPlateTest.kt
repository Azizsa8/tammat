package com.example

import com.example.data.NajmClient
import org.junit.Assert.assertEquals
import org.junit.Test

/** The phone must build the same plate key the server matches on, or a driver never gets their report. */
class NajmPlateTest {
  @Test
  fun latinAndArabicPlatesGiveTheSameKey() {
    assertEquals("ABJ1234", NajmClient.plateKey("ABJ", "1234"))
    assertEquals("ABJ1234", NajmClient.plateKey("أبح", "1234"))
    assertEquals("ABJ1234", NajmClient.plateKey("أ ب ج", "١٢٣٤"))
  }

  @Test
  fun unusablePlatesGiveNoKey() {
    assertEquals("", NajmClient.plateKey("", "1234"))
    assertEquals("", NajmClient.plateKey("ABJ", ""))
    assertEquals("", NajmClient.plateKey("ABDE", "1234"))
  }

  @Test
  fun storedPlateSplitsIntoLettersAndDigits() {
    assertEquals("ABJ" to "1234", NajmClient.splitPlate("ABJ 1234"))
    assertEquals("أبج" to "1234", NajmClient.splitPlate("أ ب ج 1234"))
  }

  @Test
  fun vinIsCleanedAndCapped() {
    assertEquals("4T1BZ1HK7RU104928", NajmClient.vinOf("4t1-bz1hk7ru104928"))
    assertEquals("", NajmClient.vinOf(null))
  }
}
