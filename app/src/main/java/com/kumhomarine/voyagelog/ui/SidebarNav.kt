package com.kumhomarine.voyagelog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kumhomarine.voyagelog.ui.theme.*

@Composable
fun SidebarNav(
    currentScreen: NavScreen,
    onScreenSelected: (NavScreen) -> Unit,
    modifier: Modifier = Modifier
) {
    val navItems = listOf(
        NavScreen.HOME to Icons.Default.DirectionsBoat,
        NavScreen.HISTORY to Icons.Default.History,
        NavScreen.STATISTICS to Icons.Default.BarChart,
        NavScreen.SETTINGS to Icons.Default.Settings
    )

    Surface(
        modifier = modifier
            .width(88.dp)
            .fillMaxHeight(),
        color = SurfaceDark,
        shadowElevation = 0.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderDark)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            navItems.forEach { (screen, icon) ->
                NavItem(
                    screen = screen,
                    icon = icon,
                    isSelected = currentScreen == screen,
                    onClick = { onScreenSelected(screen) }
                )
            }
        }
    }
}

@Composable
private fun NavItem(
    screen: NavScreen,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val backgroundColor = if (isSelected) AccentBlue.copy(alpha = 0.12f) else Color.Transparent
    val contentColor = if (isSelected) AccentBlue else TextSecondary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp, horizontal = 6.dp)
            .background(backgroundColor)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(if (isSelected) 3.dp else 0.dp)
                .height(36.dp)
                .background(if (isSelected) AccentBlue else Color.Transparent)
        )
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = screen.label,
                modifier = Modifier.size(22.dp),
                tint = contentColor
            )
            Text(
                text = screen.label,
                fontSize = 11.sp,
                color = contentColor,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
            )
        }
    }
}
