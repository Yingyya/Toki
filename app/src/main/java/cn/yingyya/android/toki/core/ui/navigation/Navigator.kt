package cn.yingyya.android.toki.core.ui.navigation

import androidx.compose.runtime.staticCompositionLocalOf
import top.yukonga.miuix.kmp.nav.core.NavBackStack
import top.yukonga.miuix.kmp.nav.core.NavKey

val LocalNavigator = staticCompositionLocalOf<Navigator> { error("No navigator found!") }

class Navigator(private val navBackStack: NavBackStack) {
    fun navigate(navKey: NavKey) {
        if (navKey !in navBackStack) {
            navBackStack.add(navKey)
        }
    }

    fun back() {
        if (navBackStack.size > 1) {
            navBackStack.removeLastOrNull()
        }
    }

    /**
     * 将指定路由移动到返回栈顶，并移除满足 [replace] 条件的旧路由。
     *
     * 如果 [navKey] 已在返回栈中，则弹出其上方的页面并复用原页面；否则先移除
     * [replace] 选中的旧路由，再把 [navKey] 添加到栈顶。此方法用于同一类页面
     * 只保留一个实例、但需要切换其参数的外部打开场景。
     *
     * @param navKey 需要显示在栈顶的路由。
     * @param replace 返回 `true` 时应从返回栈中移除的旧路由。
     */
    fun navigateReplacing(
        navKey: NavKey,
        replace: (NavKey) -> Boolean = { false },
    ) {
        val existingIndex = navBackStack.indexOfLast { it == navKey }
        if (existingIndex >= 0) {
            while (navBackStack.size > existingIndex + 1) {
                navBackStack.removeLastOrNull()
            }
            return
        }
        for (index in navBackStack.lastIndex downTo 0) {
            if (replace(navBackStack[index])) {
                navBackStack.removeAt(index)
            }
        }
        navBackStack.add(navKey)
    }
}
