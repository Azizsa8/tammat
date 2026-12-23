package com.example.app

/**
 * Product switches. In the pilot workflow the driver does not report the accident: a Najm officer
 * fills in the report and Tammat delivers it to each party. The self-report flow stays in the code,
 * unreachable, so it can come back by flipping SELF_REPORT.
 */
object Features {
  const val SELF_REPORT = false
}
