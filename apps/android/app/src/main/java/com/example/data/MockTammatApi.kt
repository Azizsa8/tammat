package com.example.data

import kotlinx.coroutines.delay
import kotlin.random.Random

class SimulatedApiException(message: String) : RuntimeException(message)

class MockTammatApi(private val random: Random = Random.Default) {
  /**
   * Simulates network latency between 300ms and 900ms.
   * When [failureToggleEnabled] is true, fails randomly with 5% probability.
   */
  suspend fun <T> execute(failureToggleEnabled: Boolean, block: suspend () -> T): T {
    val latencyMs = random.nextLong(from = 300L, until = 901L)
    delay(latencyMs)
    if (failureToggleEnabled && random.nextDouble() < 0.05) {
      throw SimulatedApiException("Transient mock API failure (5% simulation)")
    }
    return block()
  }
}
