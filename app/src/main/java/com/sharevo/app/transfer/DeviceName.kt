package com.sharevo.app.transfer

import android.content.Context
import android.os.Build
import android.provider.Settings

object DeviceName {
    /** The name the user gave the phone in Settings, or its model as a fallback. */
    fun get(context: Context): String =
        Settings.Global.getString(context.contentResolver, "device_name")
            ?.takeIf { it.isNotBlank() }
            ?.take(60)
            ?: "${Build.MANUFACTURER} ${Build.MODEL}"
}
