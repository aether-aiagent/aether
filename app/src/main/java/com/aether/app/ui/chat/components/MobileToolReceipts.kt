package com.aether.app.ui.chat.components

/** A receipt can record success or failure; absence does not imply the tool is running. */
internal data class MobileToolReceipts(val total: Int, val received: Int, val failed: Int)

internal fun mobileToolReceipts(errors: Sequence<Boolean?>): MobileToolReceipts? {
    var total = 0
    var received = 0
    var failed = 0
    for (error in errors) {
        total++
        if (error != null) received++
        if (error == true) failed++
    }
    return if (total == 0) null else MobileToolReceipts(total, received, failed)
}
