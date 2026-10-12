package so.mindful

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import so.mindful.notify.Channels
import so.mindful.notify.RescheduleObserver

@HiltAndroidApp
class MindfulApp : Application() {
    @Inject lateinit var rescheduler: RescheduleObserver

    override fun onCreate() {
        super.onCreate()
        Channels.create(this)
        rescheduler.start()
    }
}
