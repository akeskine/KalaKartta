package fi.anssi.kalakartta.utils

/** A source can load several image groups at the same time. */
internal class CopernicusTileLoadingState(private val onLoadingChanged: (Boolean) -> Unit) {
    private var activeLoads = 0

    fun <T> track(load: () -> T): T {
        synchronized(this) {
            activeLoads++
            if (activeLoads == 1) onLoadingChanged(true)
        }
        try {
            return load()
        } finally {
            synchronized(this) {
                activeLoads--
                if (activeLoads == 0) onLoadingChanged(false)
            }
        }
    }
}
