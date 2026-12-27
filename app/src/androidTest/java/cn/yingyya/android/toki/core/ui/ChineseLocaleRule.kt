package cn.yingyya.android.toki.core.ui

import android.app.LocaleManager
import android.content.res.Configuration
import android.os.LocaleList
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.rules.ExternalResource
import java.util.Locale

/**
 * 将 Compose 测试进程固定为简体中文，避免英文设备导致中文断言失败。
 */
class ChineseLocaleRule : ExternalResource() {
    private var originalLocale: Locale? = null
    private var originalApplicationLocales: LocaleList? = null

    override fun before() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        originalLocale = Locale.getDefault()
        originalApplicationLocales = context.getSystemService(LocaleManager::class.java)
            ?.applicationLocales
            ?: context.resources.configuration.locales

        Locale.setDefault(Locale.SIMPLIFIED_CHINESE)
        context.getSystemService(LocaleManager::class.java)
            ?.applicationLocales = LocaleList(Locale.SIMPLIFIED_CHINESE)
    }

    override fun after() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        originalLocale?.let(Locale::setDefault)
        context.getSystemService(LocaleManager::class.java)
            ?.applicationLocales = originalApplicationLocales ?: LocaleList.getEmptyLocaleList()
    }

    private fun updateResources(context: android.content.Context, locales: LocaleList) {
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocales(locales)
        context.resources.updateConfiguration(
            configuration,
            context.resources.displayMetrics,
        )
    }
}
