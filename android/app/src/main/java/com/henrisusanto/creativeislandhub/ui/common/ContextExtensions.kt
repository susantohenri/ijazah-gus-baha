package com.henrisusanto.creativeislandhub.ui.common

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper

/** Unwraps [ContextWrapper] chains to find the hosting [Activity], if any. */
tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
