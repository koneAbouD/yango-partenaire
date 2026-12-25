package ci.tmk.partenaire.partenaire

import android.os.Bundle
import android.view.WindowManager
import io.flutter.embedding.android.FlutterFragmentActivity
import io.flutter.embedding.engine.FlutterEngine

/**
 * FlutterFragmentActivity et non FlutterActivity : le déverrouillage biométrique (`local_auth`) a besoin d'une
 * activité à fragments pour afficher l'invite système.
 */
class MainActivity : FlutterFragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        // Ni capture ni enregistrement d'écran, et un aperçu vide dans les applications récentes : montants, soldes
        // et code de parrainage ne doivent pas sortir de l'application.
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        super.onCreate(savedInstanceState)
    }

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        // Avant toute notification : sinon elle arrive sans son ni priorité.
        NotificationChannels.creer(applicationContext)
        YangoPro.brancher(this, flutterEngine.dartExecutor.binaryMessenger)
    }
}
