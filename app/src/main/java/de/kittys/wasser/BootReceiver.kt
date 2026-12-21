// Version 0.1.0
package de.kittys.wasser

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Nach einem Neustart des Handys muss die Erinnerung neu geplant werden. */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            ReminderScheduler.scheduleNext(context, WaterStore(context))
        }
    }
}
// Version 0.1.0
