package com.local.videolib.ui.settings

import android.content.Context
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.view.ContextThemeWrapper
import com.local.videolib.R
import com.local.videolib.data.SortOption
import com.local.videolib.ui.components.useOneUiDialogGlass
import com.local.videolib.ui.theme.oneUiSettingsTheme

/** Both entry points use the native One UI radio list and the same value mapping. */
internal fun createSortChoiceDialog(
    context: Context,
    current: SortOption,
    onChosen: (SortOption) -> Unit,
): AlertDialog {
    val themed = ContextThemeWrapper(context, context.oneUiSettingsTheme())
    val options = themed.resources.getStringArray(R.array.settings_sort_values).map(SortOption::valueOf)
    return AlertDialog.Builder(themed)
        .setTitle(R.string.settings_sort_title)
        .setSingleChoiceItems(R.array.settings_sort_entries, options.indexOf(current)) { dialog, index ->
            val chosen = options[index]
            if (chosen != current) onChosen(chosen)
            dialog.dismiss()
        }
        .setNegativeButton(android.R.string.cancel, null)
        .create()
        .apply { useOneUiDialogGlass() }
}
