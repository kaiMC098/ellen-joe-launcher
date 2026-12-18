package com.israadev.nuxlauncher.ui.screens

import kotlin.math.PI
import kotlin.math.cos

private const val TWO_PI_F = (PI * 2.0).toFloat()

/**
 * Ánh xạ tên tư thế sang khóa hoạt ảnh ổn định (dùng cho test và chọn nhịp chuyển động).
 * Bảy tư thế hỗ trợ: idle, wave, dance, eat, sit, run, work.
 */
internal fun skinPoseToAnimKey(pose: String): String = when (pose.trim().lowercase()) {
    "idle" -> "idle"
    "wave" -> "wave"
    "dance" -> "dance"
    "eat" -> "eat"
    "sit" -> "sit"
    "run" -> "run"
    "work" -> "work"
    else -> "idle"
}

/**
 * Giá trị pha dao động tại thời điểm [t] (0f..1f) cho tư thế [pose].
 * Dùng cos để t=0 và t=0.5 cho giá trị khác nhau; biên độ idle nhỏ hơn run.
 */
internal fun skinAnimPhase(pose: String, t: Float): Float {
    val p = t.coerceIn(0f, 1f)
    val wave = cos(p * TWO_PI_F)
    val amplitude = when (skinPoseToAnimKey(pose)) {
        "idle" -> 0.08f
        "wave" -> 0.90f
        "dance" -> 1.00f
        "eat" -> 0.75f
        "sit" -> 0.12f
        "run" -> 1.00f
        "work" -> 0.70f
        else -> 0.08f
    }
    // sit giữ tư thế thấp (offset) nhưng vẫn có dao động nhỏ
    val base = if (skinPoseToAnimKey(pose) == "sit") -0.15f else 0f
    return base + wave * amplitude
}

/** Thời lượng một vòng hoạt ảnh (ms) cho từng tư thế. */
internal fun skinPoseDurationMs(pose: String): Int = when (skinPoseToAnimKey(pose)) {
    "idle" -> 2200
    "wave" -> 900
    "dance" -> 800
    "eat" -> 900
    "sit" -> 2600
    "run" -> 650
    "work" -> 700
    else -> 2200
}
