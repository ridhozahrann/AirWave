package com.airwave.wifianalyzer.domain.model

/** Progress of an in-flight throughput test: a plain-language phase plus a 0..1 fraction. */
data class SpeedTestProgress(
    val phase: String,
    val fraction: Float
)

/** Outcome of a download/upload throughput probe against a public test server. */
data class SpeedTestResult(
    val downloadMbps: Double,
    val uploadMbps: Double,
    val latencyMs: Double?
)
