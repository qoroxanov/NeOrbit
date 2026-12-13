package com.neorbit.ui.glass

import android.content.Context
import android.content.DialogInterface
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** Confirmation dialog in the app theme, called the same way as AlertDialog.Builder. */
class GlassDialog(private val context: Context) {
    private val builder = MaterialAlertDialogBuilder(context)

    fun setTitle(value: CharSequence) = apply { builder.setTitle(value) }
    fun setMessage(value: CharSequence) = apply { builder.setMessage(value) }
    fun setPositiveButton(label: CharSequence, listener: DialogInterface.OnClickListener?) =
        apply { builder.setPositiveButton(label, listener) }
    fun setNegativeButton(label: CharSequence, listener: DialogInterface.OnClickListener?) =
        apply { builder.setNegativeButton(label, listener) }

    fun show() {
        builder.show()
    }
}
