package io.github.dongchyeon.dialtimer.dial

/** Tunable "feel" parameters (defaults carried over from the web prototype). */
data class FeelParams(
    /** 0..1 — pull of the displayed dial toward the nearest minute detent while dragging. */
    val detentStrength: Float = 0.55f,
    /** Degrees of visual overshoot kick when crossing a detent. */
    val overshootDeg: Float = 1.2f,
    /** Duration of the overshoot decay in ms. */
    val overshootMs: Float = 90f,
    /** Exponential velocity decay per ms during inertia (higher = stops sooner). */
    val inertiaFriction: Float = 0.0045f,
    /** Finger-to-rotation ratio (1 = dial follows the finger exactly). */
    val dragRatio: Float = 1f,
)
