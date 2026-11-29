package fi.anssi.kalakartta.utils

import androidx.activity.result.ActivityResultCaller
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContract
import androidx.annotation.MainThread

/** Register as an Activity field; bind and activate only after asynchronous startup finishes. */
@MainThread
class DeferredActivityResult<I, O>(
    caller: ActivityResultCaller,
    contract: ActivityResultContract<I, O>
) {
    private var handler: ((O) -> Unit)? = null
    private var active = false
    private val pending = mutableListOf<O>()
    private val launcher = caller.registerForActivityResult(contract) { result ->
        if (active) checkNotNull(handler)(result) else pending.add(result)
    }

    fun bind(onResult: (O) -> Unit): ActivityResultLauncher<I> {
        check(handler == null) { "Activity result handler already bound" }
        handler = onResult
        return launcher
    }

    fun activate() {
        val onResult = checkNotNull(handler) { "Activity result handler must be bound first" }
        if (active) return
        active = true
        val results = pending.toList()
        pending.clear()
        results.forEach(onResult)
    }
}
