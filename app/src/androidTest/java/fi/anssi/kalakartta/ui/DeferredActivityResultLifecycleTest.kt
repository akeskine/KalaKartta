package fi.anssi.kalakartta.ui

import android.net.Uri
import androidx.activity.result.ActivityResultCallback
import androidx.activity.result.ActivityResultCaller
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import fi.anssi.kalakartta.io.ImportExportManager
import fi.anssi.kalakartta.utils.DeferredActivityResult
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Exercises the real AndroidX registry and lifecycle without touching the app database. */
@RunWith(AndroidJUnit4::class)
class DeferredActivityResultLifecycleTest {
    @Test
    fun reportedLateRegistrationFailureIsReproduced() = onMain {
        val caller = Caller()
        caller.lifecycle.currentState = Lifecycle.State.RESUMED
        val failure = assertThrows(IllegalStateException::class.java) {
            caller.registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
        }
        assertTrue(failure.message.orEmpty().contains("before they are STARTED"))
        caller.lifecycle.currentState = Lifecycle.State.DESTROYED
    }

    @Test
    fun handlersCanBindAndLaunchAfterResumedWhenRegisteredEarly() = onMain {
        val caller = Caller()
        val permission = DeferredActivityResult(caller, ActivityResultContracts.RequestPermission())
        val documents = ImportExportManager.Launchers(caller)
        val settings = DeferredActivityResult(caller, ActivityResultContracts.StartActivityForResult())
        caller.lifecycle.currentState = Lifecycle.State.RESUMED

        var permissionResult: Boolean? = null
        val permissionLauncher = permission.bind { permissionResult = it }
        var documentCancellations = 0
        listOf(documents.export, documents.exportSpecies, documents.exportRoutes,
            documents.exportDiary, documents.importPoints, documents.importSpecies,
            documents.importRoutes, documents.importDiary, documents.exportMedia,
            documents.importMedia, documents.exportAll, documents.importAll).forEach {
            it.bind { result -> assertNull(result); documentCancellations++ }
        }
        settings.bind { }

        // The Activity is already resumed, but database/UI startup is not complete.
        permissionLauncher.launch("permission")
        val permissionCode = caller.lastRequestCode
        caller.registry.dispatchResult(permissionCode, true)
        assertNull(permissionResult)
        caller.launchDocument(1)
        caller.registry.dispatchResult(caller.lastRequestCode, null as Uri?)
        assertEquals(0, documentCancellations)

        permission.activate()
        documents.activate()
        settings.activate()
        assertEquals(true, permissionResult)
        assertEquals(1, documentCancellations)
        documents.activate()
        assertEquals(1, documentCancellations)

        caller.lifecycle.currentState = Lifecycle.State.DESTROYED
        assertFalse(caller.registry.dispatchResult(permissionCode, false))
    }

    private fun onMain(block: () -> Unit) =
        InstrumentationRegistry.getInstrumentation().runOnMainSync(block)

    private class Caller : ActivityResultCaller, LifecycleOwner {
        override val lifecycle = LifecycleRegistry(this)
        var lastRequestCode = 0
        private val launchers = mutableListOf<ActivityResultLauncher<*>>()
        val registry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>,
                input: I, options: ActivityOptionsCompat?) {
                lastRequestCode = requestCode
            }
        }

        @Suppress("UNCHECKED_CAST")
        fun launchDocument(index: Int) {
            (launchers[index] as ActivityResultLauncher<String>).launch("test.json")
        }

        override fun <I, O> registerForActivityResult(
            contract: ActivityResultContract<I, O>, callback: ActivityResultCallback<O>
        ): ActivityResultLauncher<I> = registerForActivityResult(contract, registry, callback)

        override fun <I, O> registerForActivityResult(
            contract: ActivityResultContract<I, O>, registry: ActivityResultRegistry,
            callback: ActivityResultCallback<O>
        ): ActivityResultLauncher<I> = registry.register("result-${launchers.size}", this, contract, callback)
            .also { launchers.add(it) }
    }
}
