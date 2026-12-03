package org.agroleaf.app.capture

/**
 * Demo photos bundled in `assets/samples/` (same files as reference web/public/samples).
 * Sources and licences are in `assets/samples/samples.json`: RiceLeafDiseaseBD v3 (CC BY 4.0,
 * doi:10.17632/86s4jzj2m4.3) and BanglaRiceLeaf (CC0 1.0, doi:10.7910/DVN/XAOBYW).
 * Each was EXIF-normalised, resized to max 480 px and re-encoded as JPEG.
 */
object SampleImages {

    const val ASSET_DIR = "samples"

    /** Prefix of the URI form handed to `CaptureScreen.onImage` for a sample. */
    const val ASSET_URI_PREFIX = "file:///android_asset/"

    data class Sample(val id: String, val classId: String, val file: String)

    val all: List<Sample> = listOf(
        Sample("healthy", "healthy", "healthy.jpg"),
        Sample("blast", "blast", "blast.jpg"),
        Sample("brown_spot", "brown_spot", "brown_spot.jpg"),
        Sample("leaf_smut", "leaf_smut", "leaf_smut.jpg"),
        Sample("tungro", "tungro", "tungro.jpg"),
        Sample("sheath_blight", "sheath_blight", "sheath_blight.jpg"),
    )

    /** Asset path, e.g. `samples/blast.jpg`. */
    fun assetPath(file: String): String = "$ASSET_DIR/$file"

    /** URI string, e.g. `file:///android_asset/samples/blast.jpg`. */
    fun uriString(file: String): String = ASSET_URI_PREFIX + assetPath(file)

    /**
     * Asset path for a `file:///android_asset/...` URI given as [scheme] + [path], or null when
     * the URI is not an asset URI. Rejects `..` so only bundled assets can be opened.
     */
    fun assetPathFromUri(scheme: String?, path: String?): String? {
        if (scheme != "file" || path == null) return null
        val prefix = "/android_asset/"
        if (!path.startsWith(prefix)) return null
        val asset = path.removePrefix(prefix)
        if (asset.isEmpty() || asset.split('/').any { it == ".." || it.isEmpty() }) return null
        return asset
    }
}
