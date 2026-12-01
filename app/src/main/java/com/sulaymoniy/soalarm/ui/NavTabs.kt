package com.sulaymoniy.soalarm.ui

import com.sulaymoniy.soalarm.i18n.str
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.sp
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.ui.theme.FirstLight
import com.sulaymoniy.soalarm.ui.theme.SurfaceNavy
import com.sulaymoniy.soalarm.ui.theme.TextSoft

/** The five main sections. */
enum class Tab(val label: String, val icon: Int) {
    Alarm(str(R.string.alarm), R.drawable.ic_nav_alarm),
    Sleep(str(R.string.sleep), R.drawable.ic_nav_sleep),
    Run(str(R.string.run), R.drawable.ic_nav_run),
    Report(str(R.string.report), R.drawable.ic_nav_report),
    Settings(str(R.string.settings), R.drawable.ic_nav_settings),
}

/** Line icons with the label underneath; the selected tab is peach. */
@Composable
fun BottomTabs(selected: Tab, onSelect: (Tab) -> Unit) {
    NavigationBar(containerColor = SurfaceNavy) {
        Tab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                icon = { AnimatedTabIcon(tab, tab == selected, androidx.compose.material3.LocalContentColor.current) },
                label = {
                    // Grows with the system font only up to 1.3x: at the largest size the five
                    // labels ("Settings", "Настройки") were cut off.
                    // Through dp, so Android 14's non-linear font scaling is undone exactly.
                    val d = androidx.compose.ui.platform.LocalDensity.current
                    val k = minOf(d.fontScale, 1.3f)
                    FitText(tab.label, maxSize = with(d) { androidx.compose.ui.unit.Dp(12f * k).toSp() }, minSize = with(d) { androidx.compose.ui.unit.Dp(9f * k).toSp() })
                },
                alwaysShowLabel = true,
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = FirstLight,
                    selectedTextColor = FirstLight,
                    indicatorColor = Color(0x2EF4B183),
                    unselectedIconColor = TextSoft,
                    unselectedTextColor = TextSoft,
                ),
            )
        }
    }
}
