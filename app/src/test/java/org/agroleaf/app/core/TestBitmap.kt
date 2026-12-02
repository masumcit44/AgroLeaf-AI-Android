package org.agroleaf.app.core

import android.graphics.Bitmap

/**
 * Plain JVM unit tests have no real Android framework. The fakes never read the bitmap, so an
 * uninitialised instance is enough to satisfy the non-null parameter.
 */
internal fun fakeBitmap(): Bitmap {
    val unsafeField = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe")
    unsafeField.isAccessible = true
    val unsafe = unsafeField.get(null) as sun.misc.Unsafe
    return unsafe.allocateInstance(Bitmap::class.java) as Bitmap
}
