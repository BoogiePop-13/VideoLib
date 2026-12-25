package com.local.videolib.ui.settings

import android.content.Context
import android.view.LayoutInflater
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.view.ContextThemeWrapper
import androidx.appcompat.widget.SwitchCompat
import com.local.videolib.R
import com.local.videolib.data.SortOption
import com.local.videolib.ui.components.useOneUiDialogGlass
import com.local.videolib.ui.theme.oneUiSettingsTheme

/** Both entry points use the native One UI radio list and the same value mapping. */
internal fun createSortChoiceDialog(
    context: Context,
    current: SortOption,
    dateGrouping: Boolean? = null,
    onDateGroupingChanged: (Boolean) -> Unit = {},
    onChosen: (SortOption) -> Unit,
): AlertDialog {
    val themed = ContextThemeWrapper(context, context.oneUiSettingsTheme())
    val options = themed.resources.getStringArray(R.array.settings_sort_values).map(SortOption::valueOf)
    var pendingSort = current
    val dialog = AlertDialog.Builder(themed)
        .setTitle(R.string.settings_sort_title)
        .setSingleChoiceItems(R.array.settings_sort_entries, options.indexOf(current)) { dialog, index ->
            pendingSort = options[index]
            if (dateGrouping == null) {
                if (pendingSort != current) onChosen(pendingSort)
                dialog.dismiss()
            }
        }
        .setNegativeButton(android.R.string.cancel, null)
    if (dateGrouping != null) {
        val footer = LayoutInflater.from(dialog.context).inflate(R.layout.folder_sort_footer, null)
        val toggle = footer.findViewById<SwitchCompat>(R.id.sort_group_by_date)
        toggle.isChecked = dateGrouping
        dialog.setView(footer)
        dialog.setPositiveButton(R.string.settings_sort_done) { _, _ ->
            if (pendingSort != current) onChosen(pendingSort)
            if (toggle.isChecked != dateGrouping) onDateGroupingChanged(toggle.isChecked)
        }
    }
    return dialog.create().apply { useOneUiDialogGlass() }
}
