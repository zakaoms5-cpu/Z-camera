package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CameraFilter
import com.example.ui.theme.ViewfinderPillBg
import com.example.ui.theme.ZBlue

@Composable
fun FilterStrip(
    selectedFilter: CameraFilter,
    onSelectFilter: (CameraFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ViewfinderPillBg,
        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.14f)),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CameraFilter.entries.forEach { filter ->
                val isSelected = filter == selectedFilter
                val swatchColors = when (filter) {
                    CameraFilter.NONE -> listOf(Color(0xFF4F5D75), Color(0xFF8D99AE))
                    CameraFilter.VIVID -> listOf(Color(0xFF2F7BFF), Color(0xFFFF5F6D))
                    CameraFilter.MONO -> listOf(Color(0xFF1F242D), Color(0xFFD6DCE5))
                    CameraFilter.WARM -> listOf(Color(0xFFE07A38), Color(0xFFF6C26B))
                    CameraFilter.COOL -> listOf(Color(0xFF1D4E89), Color(0xFF72B5E8))
                    CameraFilter.CINEMATIC -> listOf(Color(0xFF0E3B43), Color(0xFFE2955A))
                    CameraFilter.FILM -> listOf(Color(0xFF6B5B4D), Color(0xFFCBBBA0))
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectFilter(filter) }
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                        .testTag("filter_${filter.name.lowercase()}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Brush.linearGradient(swatchColors))
                    ) {
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.Transparent)
                                    .padding(1.5.dp)
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.Transparent,
                                border = BorderStroke(2.dp, ZBlue),
                                modifier = Modifier.matchParentSize()
                            ) {}
                        }
                    }
                    Text(
                        text = stringResource(filter.labelRes),
                        color = if (isSelected) ZBlue else Color.White.copy(alpha = 0.8f),
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}
