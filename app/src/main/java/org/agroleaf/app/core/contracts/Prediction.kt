package org.agroleaf.app.core.contracts
enum class Tier { HIGH, MEDIUM, LOW, NOT_RICE }
enum class AbstainReason { NONE, NOT_RICE, DEAD_LEAF, UNRELATED_CROP }
data class ClassScore(val classId: String, val probability: Float)
data class Prediction(val tier: Tier, val top1: ClassScore, val top2: ClassScore?, val probabilities: Map<String, Float>,
                      val abstainReason: AbstainReason, val cam7x7: FloatArray?, val inferenceMs: Long)
