package app.dhyan

import android.app.Application
import android.content.Context
import app.dhyan.core.AppsRepo
import app.dhyan.core.Db
import app.dhyan.core.FocusController
import app.dhyan.core.FocusSoundPlayer
import app.dhyan.core.Notify
import app.dhyan.core.Prefs
import app.dhyan.core.Schedules
import app.dhyan.core.UsageRepo
import kotlinx.coroutines.flow.MutableStateFlow

class Graph(context: Context) {
    val appContext: Context = context.applicationContext
    val prefs = Prefs(appContext)
    val db = Db(appContext)
    val apps = AppsRepo(appContext)
    val usage = UsageRepo(appContext)
    val sound = FocusSoundPlayer(appContext)

    /** Bumped after any write so screens can refresh without a full reactive layer. */
    val rev = MutableStateFlow(0)

    val focus = FocusController(prefs, db) { bump() }

    fun bump() {
        rev.value = rev.value + 1
    }

    fun start() {
        Notify.ensureChannels(appContext)
        Schedules.sync(appContext)
        // Do not start GuardService here: Application.onCreate also runs for
        // background process starts, where a foreground-service start is denied.
        // MainActivity, BootReceiver and ScheduleReceiver start it explicitly.
    }
}

class DhyanApp : Application() {
    lateinit var graph: Graph
        private set

    override fun onCreate() {
        super.onCreate()
        graph = Graph(this)
        graph.start()
    }
}
