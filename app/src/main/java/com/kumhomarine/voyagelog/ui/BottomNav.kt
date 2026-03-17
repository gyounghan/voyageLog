package com.kumhomarine.voyagelog.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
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
fun BottomNav(
    currentScreen: NavScreen,
    onScreenSelected: (NavScreen) -> Unit,
    modifier: Modifier = Modifier
) {
    val navItems = listOf(
        NavScreen.HOME to Icons.Default.Map,
        NavScreen.HISTORY to Icons.Default.History,
        NavScreen.STATISTICS to Icons.Default.BarChart,
        NavScreen.SETTINGS to Icons.Default.Settings
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp),
        color = SurfaceDark,
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            navItems.forEach { (screen, icon) ->
                val isSelected = currentScreen == screen
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .then(
                            if (isSelected) Modifier
                                .background(AccentBlue.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                            else Modifier
                        )
                        .clickable { onScreenSelected(screen) },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = screen.label,
                            modifier = Modifier.size(20.dp),
                            tint = if (isSelected) AccentBlue else TextSecondary
                        )
                        Text(
                            text = screen.label,
                            fontSize = 12.sp,
                            color = if (isSelected) AccentBlue else TextSecondary,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}
