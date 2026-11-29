package fi.anssi.kalakartta.utils

import androidx.activity.result.ActivityResultCallback
import androidx.activity.result.ActivityResultCaller
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityOptionsCompat
import fi.anssi.kalakartta.io.ImportExportManager
import org.junit.Assert.*
import org.junit.Test

class DeferredActivityResultTest {
    @Test
    fun permissionResultDuringDatabaseOpeningWaitsUntilUiIsReady() {
        val caller = Caller()
        val result = DeferredActivityResult(caller, ActivityResultContracts.RequestPermission())
        caller.started = true
        caller.deliver(0, true)
        val received = mutableListOf<Boolean>()
        val launcher = result.bind { received.add(it) }
        assertTrue(received.isEmpty())
        result.activate()
        assertEquals(listOf(true), received)
        launcher.launch("permission")
        assertEquals(listOf("permission"), caller.launchedInputs)
        caller.deliver(0, false)
        assertEquals(listOf(true, false), received)
        assertEquals(1, caller.callbacks.size)
    }

    @Test
    fun cancelledDocumentResultIsPreservedAndDeliveredOnlyOnce() {
        val caller = Caller()
        val result = DeferredActivityResult(caller, ActivityResultContracts.OpenDocument())
        var cancellations = 0
        result.bind { assertNull(it); cancellations++ }
        caller.started = true
        caller.deliver(0, null)
        assertEquals(0, cancellations)
        result.activate()
        result.activate()
        assertEquals(1, cancellations)
    }

    @Test
    fun everyImportAndExportHandlerCanBindAfterActivityStarts() {
        val caller = Caller()
        val launchers = ImportExportManager.Launchers(caller)
        assertEquals(12, caller.callbacks.size)
        caller.started = true
        repeat(12) { caller.deliver(it, null) }
        var cancellations = 0
        listOf(launchers.export, launchers.exportSpecies, launchers.exportRoutes,
            launchers.exportDiary, launchers.importPoints, launchers.importSpecies,
            launchers.importRoutes, launchers.importDiary, launchers.exportMedia,
            launchers.importMedia, launchers.exportAll, launchers.importAll).forEach {
            it.bind { result -> assertNull(result); cancellations++ }
        }
        assertEquals(0, cancellations)
        launchers.activate()
        assertEquals(12, cancellations)
        assertEquals(12, caller.callbacks.size)
    }

    private class Caller : ActivityResultCaller {
        var started = false
        val callbacks = mutableListOf<(Any?) -> Unit>()
        val launchedInputs = mutableListOf<Any?>()

        fun deliver(index: Int, value: Any?) = callbacks[index](value)

        override fun <I, O> registerForActivityResult(
            contract: ActivityResultContract<I, O>, callback: ActivityResultCallback<O>
        ): ActivityResultLauncher<I> {
            check(!started) { "Registration after STARTED" }
            callbacks.add { value ->
                @Suppress("UNCHECKED_CAST")
                callback.onActivityResult(value as O)
            }
            val registeredContract = contract
            return object : ActivityResultLauncher<I>() {
                override val contract: ActivityResultContract<I, *> = registeredContract
                override fun launch(input: I, options: ActivityOptionsCompat?) { launchedInputs.add(input) }
                override fun unregister() = Unit
            }
        }

        override fun <I, O> registerForActivityResult(
            contract: ActivityResultContract<I, O>, registry: ActivityResultRegistry,
            callback: ActivityResultCallback<O>
        ): ActivityResultLauncher<I> = error("Not used by the production registration path")
    }
}
