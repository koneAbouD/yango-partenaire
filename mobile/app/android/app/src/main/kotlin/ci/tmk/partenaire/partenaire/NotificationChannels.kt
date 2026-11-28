package ci.tmk.partenaire.partenaire

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

/**
 * Canal des notifications push. Depuis Android 8, une notification dont le canal n'existe pas reste silencieuse.
 * L'identifiant doit rester celui de `FcmEnvoyeur.CANAL_ANDROID` (backend), de `PushService.canalAndroid` (Dart) et
 * du `meta-data` du manifeste.
 */
object NotificationChannels {

    const val DEFAUT = "vtc_notifications_default"

    fun creer(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val canal = NotificationChannel(DEFAUT, "Alertes Partenaire", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Connexions à votre compte, changements de véhicule, avances et récompenses."
        }
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(canal)
    }
}
