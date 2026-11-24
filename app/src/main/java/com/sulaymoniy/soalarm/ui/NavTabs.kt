package com.sulaymoniy.soalarm.ui

import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import com.sulaymoniy.soalarm.R
import com.sulaymoniy.soalarm.ui.theme.FirstLight
import com.sulaymoniy.soalarm.ui.theme.SurfaceNavy
import com.sulaymoniy.soalarm.ui.theme.TextSoft

/** The five main sections. */
enum class Tab(val label: String, val icon: Int) {
    Alarm("Alarm", R.drawable.ic_nav_alarm),
    Sleep("Sleep", R.drawable.ic_nav_sleep),
    Run("Run", R.drawable.ic_nav_run),
    Report("Report", R.drawable.ic_nav_report),
    Settings("Settings", R.drawable.ic_nav_settings),
}

/** Line icons with the label underneath; the selected tab is peach. */
@Composable
fun BottomTabs(selected: Tab, onSelect: (Tab) -> Unit) {
    NavigationBar(containerColor = SurfaceNavy) {
        Tab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                label = { Text(tab.label) },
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
