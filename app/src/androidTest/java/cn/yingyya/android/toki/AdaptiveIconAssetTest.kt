/**
 * 验证自适应图标的背景与前景资源配置符合 Android 桌面图标规范。
 */
package cn.yingyya.android.toki

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AdaptiveIconAssetTest {
    @Test
    fun `adaptive icon uses a transparent foreground without a baked background`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val adaptiveIcon = context.getDrawable(R.mipmap.ic_launcher)
        assertTrue(adaptiveIcon is AdaptiveIconDrawable)
        val icon = adaptiveIcon as AdaptiveIconDrawable
        assertNotNull(icon.foreground)
        assertNotNull(icon.background)

        val options = BitmapFactory.Options().apply {
            inScaled = false
        }
        val bitmap = requireNotNull(
            BitmapFactory.decodeResource(
                context.resources,
                R.mipmap.ic_launcher_foreground,
                options,
            ),
        )
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(
            pixels,
            0,
            bitmap.width,
            0,
            0,
            bitmap.width,
            bitmap.height,
        )

        var opaqueWhiteCount = 0
        pixels.forEach { pixel ->
            val alpha = pixel ushr 24
            val red = pixel shr 16 and 0xFF
            val green = pixel shr 8 and 0xFF
            val blue = pixel and 0xFF
            if (alpha > 248 && red > 244 && green > 244 && blue > 244) {
                opaqueWhiteCount++
            }
        }

        assertEquals(0, pixels.first() ushr 24)
        assertEquals(0, pixels.last() ushr 24)
        assertEquals(0, opaqueWhiteCount)
        bitmap.recycle()
    }
}
