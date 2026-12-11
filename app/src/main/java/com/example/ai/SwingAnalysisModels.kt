package com.example.ai

import kotlinx.serialization.Serializable

@Serializable
data class SwingCheckpoint(
    val phase: String,
    val timestampHint: String,
    val observation: String
)

@Serializable
data class SwingAnalysisResult(
    val checkpoints: List<SwingCheckpoint>,
    val kineticSequencing: String,
    val weightShiftAnalysis: String,
    val prioritizedFix: String,
    val swingFeelCue: String,
    val threeMinuteDrill: String
)
