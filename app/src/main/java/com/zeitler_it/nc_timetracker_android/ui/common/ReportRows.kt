package com.zeitler_it.nc_timetracker_android.ui.common

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.text.NumberFormat

/** Rows shown in the Reports and Timelines lists; totals and exports use all rows. */
const val REPORT_DISPLAY_LIMIT = 1_000

/** "Showing the first 1,000 of N rows." — [textRes] takes the shown and total counts. */
@Composable
fun RowsNotice(
    total: Int,
    @StringRes textRes: Int,
) {
    val format = NumberFormat.getIntegerInstance()
    Text(
        text = stringResource(textRes, format.format(REPORT_DISPLAY_LIMIT), format.format(total)),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}

/**
 * A quoted CSV cell. A leading ' keeps spreadsheet programs from running
 * text that starts with =, +, -, @, tab or CR as a formula — like the web app.
 */
fun csvCell(value: String): String {
    val text = if (value.isNotEmpty() && value[0] in "=+-@\t\r") "'$value" else value
    return "\"${text.replace("\"", "\"\"")}\""
}
