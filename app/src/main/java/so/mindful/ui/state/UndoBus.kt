package so.mindful.ui.state

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import so.mindful.data.PlannerRepository

/** Holds the last deleted activity so any screen (Today) can offer Undo after a delete made elsewhere (the editor). */
@Singleton
class UndoBus @Inject constructor() {
    private val _pending = MutableStateFlow<PlannerRepository.ActivitySnapshot?>(null)
    val pending: StateFlow<PlannerRepository.ActivitySnapshot?> = _pending.asStateFlow()

    fun post(snapshot: PlannerRepository.ActivitySnapshot) { _pending.value = snapshot }

    /** Returns and clears the pending snapshot. */
    fun take(): PlannerRepository.ActivitySnapshot? = _pending.value.also { _pending.value = null }

    fun dismiss() { _pending.value = null }
}
