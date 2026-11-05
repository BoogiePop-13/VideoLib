package com.local.videolib.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.videolib.R
import com.local.videolib.ui.SelectionCircle
import dev.chrisbanes.haze.HazeState

@Composable
internal fun LibraryBackPill(hazeState: HazeState, elevation: Dp, onBack: () -> Unit) {
    LibraryPillSurface(hazeState, CircleShape, Modifier.size(44.dp), shadowElevation = elevation) {
        IconButton(onClick = onBack, modifier = Modifier.fillMaxSize()) {
            Icon(painterResource(R.drawable.ic_lucide_back), contentDescription = "返回",
                tint = Color.Black, modifier = Modifier.size(20.dp))
        }
    }
}

/** Shared by the library and its separate trash page. Parent owns the glass surface. */
@Composable
internal fun LibrarySelectionTools(allSelected: Boolean, onToggleAll: () -> Unit, onCancel: () -> Unit) {
    Text("全部", fontSize = 12.sp, color = Color.Black)
    SelectionCircle(selected = allSelected, subtle = true, onClick = onToggleAll)
    IconButton(onClick = onCancel, modifier = Modifier.size(32.dp)) {
        Icon(painterResource(R.drawable.ic_lucide_close), contentDescription = "取消",
            tint = Color.Black, modifier = Modifier.size(18.dp))
    }
}
