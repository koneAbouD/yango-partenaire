package ci.tmk.partenaire.partenaire

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.graphics.drawable.toBitmap
import io.flutter.plugin.common.BinaryMessenger
import io.flutter.plugin.common.MethodChannel
import java.io.ByteArrayOutputStream

/**
 * Réparation guidée de Yango Pro (ADR 0038). Android interdit d'effacer les données d'une autre application : on ouvre
 * sa fiche dans les réglages, le chauffeur fait le geste. Les identifiants restent ici, jamais reçus de Dart, et sont
 * déclarés dans les `<queries>` du manifeste.
 */
object YangoPro {

    private const val CANAL = "ci.tmk.partenaire/yango_pro"
    private const val TAILLE_ICONE = 192
    private const val ACTUEL = "com.yango.driver"

    /** Yango Pro, puis son ancienne application, encore présente sur certains téléphones. */
    private val PAQUETS = listOf(ACTUEL, "ru.yandex.taximeter")

    fun brancher(activite: Activity, messager: BinaryMessenger) {
        MethodChannel(messager, CANAL).setMethodCallHandler { appel, reponse ->
            when (appel.method) {
                "etat" -> reponse.success(etat(activite))
                "ouvrirReglages" -> reponse.success(ouvrirReglages(activite))
                "ouvrir" -> reponse.success(ouvrir(activite))
                "ouvrirMagasin" -> reponse.success(ouvrirMagasin(activite))
                else -> reponse.notImplemented()
            }
        }
    }

    /** Présence, marque du téléphone (le guide montre ses écrans) et vraie icône de Yango Pro. */
    private fun etat(activite: Activity): Map<String, Any?> {
        val paquet = installe(activite)
        return mapOf("installe" to (paquet != null), "marque" to Build.MANUFACTURER, "icone" to paquet?.let { icone(activite, it) })
    }

    /** Simple illustration : sans elle, le guide garde un dessin neutre. */
    private fun icone(activite: Activity, paquet: String): ByteArray? = try {
        val image = activite.packageManager.getApplicationIcon(paquet).toBitmap(TAILLE_ICONE, TAILLE_ICONE)
        ByteArrayOutputStream().also { image.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
    } catch (_: Exception) {
        null
    }

    private fun installe(activite: Activity): String? = PAQUETS.firstOrNull {
        try {
            activite.packageManager.getPackageInfo(it, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    private fun ouvrirReglages(activite: Activity): Boolean {
        val paquet = installe(activite) ?: return false
        // Toujours depuis la fiche, premier écran du guide : sinon les réglages rouvrent sur leur dernière page.
        val fiche = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", paquet, null))
        return demarrer(activite, fiche.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK))
    }

    private fun ouvrir(activite: Activity): Boolean {
        val intention = installe(activite)?.let(activite.packageManager::getLaunchIntentForPackage) ?: return false
        return demarrer(activite, intention)
    }

    private fun ouvrirMagasin(activite: Activity): Boolean {
        val paquet = installe(activite) ?: ACTUEL
        return demarrer(activite, Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$paquet"))) ||
            demarrer(activite, Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$paquet")))
    }

    /** Dans sa propre tâche : rouvrir Partenaire ramène à Partenaire, pas aux réglages. */
    private fun demarrer(activite: Activity, intention: Intent): Boolean = try {
        activite.startActivity(intention.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
