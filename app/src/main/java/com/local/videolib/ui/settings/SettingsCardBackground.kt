package com.local.videolib.ui.settings

import android.graphics.Canvas
import android.graphics.Paint
import androidx.preference.Preference
import androidx.preference.PreferenceGroup
import androidx.recyclerview.widget.RecyclerView

/** Card surfaces sit below the native row feedback, dividers and SESL corner masks. */
internal class SettingsCardBackground(
    color: Int,
    private val preferences: List<Preference>,
) : RecyclerView.ItemDecoration() {
    private val paint = Paint().apply { this.color = color }

    override fun onDraw(canvas: Canvas, parent: RecyclerView, state: RecyclerView.State) {
        val positions = parent.adapter as? PreferenceGroup.PreferencePositionCallback ?: return
        for (preference in preferences) {
            val position = positions.getPreferenceAdapterPosition(preference)
            if (position == RecyclerView.NO_POSITION) continue
            val row = parent.findViewHolderForAdapterPosition(position)?.itemView ?: continue
            canvas.drawRect(row.x, row.y, row.x + row.width, row.y + row.height, paint)
        }
    }
}
