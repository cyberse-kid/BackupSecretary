package com.clickwise.backupsecretary.ui

import android.view.View
import android.widget.TextView

/** Muestra el texto, o esconde la vista si está vacío. */
fun TextView.showIf(value: String?) {
    text = value
    visibility = if (value.isNullOrBlank()) View.GONE else View.VISIBLE
}
