package org.agroleaf.app.ml

/**
 * Tuned thresholds for honest abstention (Challenge 2), ported 1:1 from
 * `web/src/ai/abstain.ts` `ABSTAIN_THRESHOLDS` and `docs/specs/C2_abstention.md`.
 *
 * The hard not-rice gate is NOT here: it is read from [Thresholds.notRice] (model_meta.json).
 */
object AbstainThresholds {
    /** Dead leaf: at least this share of brown / straw pixels ... */
    const val DEAD_BROWN_MIN = 0.45

    /** ... and at most this share of living green. */
    const val DEAD_GREEN_MAX = 0.20

    /** Minimum green share for a region to count as a living leaf. */
    const val MIN_GREEN_FOR_LEAF = 0.12

    /** Unrelated crop (single photo): normalised disease entropy at least this ... */
    const val UNRELATED_ENTROPY_MIN = 0.80

    /** ... with a top-1 minus top-2 margin at most this. */
    const val UNRELATED_MARGIN_MAX = 0.10

    /** Unrelated crop (single photo): soft p(not_rice) on green tissue. */
    const val UNRELATED_NOT_RICE_SOFT = 0.50

    /**
     * Tungro exception: a leaf confidently called tungro (top-1 >= [Thresholds.high]) that keeps
     * at least this much green is screened, not abstained as dead (its yellow falls in the brown band).
     */
    const val TUNGRO_KEEPS_GREEN_MIN = 0.12

    /** Field-row variant of [UNRELATED_NOT_RICE_SOFT]. */
    const val FIELD_UNRELATED_NOT_RICE = 0.70

    /** Field-row variant of [UNRELATED_ENTROPY_MIN]. */
    const val FIELD_ENTROPY_MIN = 0.90

    /** Field-row variant of [UNRELATED_MARGIN_MAX]. */
    const val FIELD_MARGIN_MAX = 0.05

    /** An "unrelated" region whose grey (sky / soil / background) share is at least this is not_rice instead. */
    const val BACKGROUND_GREY_MIN = 0.35
}

/** HSV colour bands used by [computeColorStats], ported from `web/src/ai/leafColor.ts`. */
object ColorBands {
    const val GREEN_HUE_MIN = 60.0
    const val GREEN_HUE_MAX = 170.0
    const val GREEN_SAT_MIN = 0.20
    const val GREEN_VAL_MIN = 0.15

    const val BROWN_HUE_MIN = 15.0
    const val BROWN_HUE_MAX = 55.0
    const val BROWN_SAT_MIN = 0.20

    /** Straw: low saturation, mid value, r > g > b. */
    const val STRAW_SAT_MAX = 0.25
    const val STRAW_VAL_MIN = 0.25
    const val STRAW_VAL_MAX = 0.75

    const val GREY_SAT_MAX = 0.15

    /** Regions larger than this many pixels are sampled every second pixel in x and y. */
    const val STRIDE_AREA_LIMIT = 200_000
}

/** Class id of the out-of-distribution output. */
internal const val NOT_RICE_ID = ModelMeta.NOT_RICE

/** Class id that needs [Thresholds.healthyHigh] for a HIGH tier. */
internal const val HEALTHY_ID = "healthy"

/** Class id covered by the dead-leaf tungro exception. */
internal const val TUNGRO_ID = "tungro"
