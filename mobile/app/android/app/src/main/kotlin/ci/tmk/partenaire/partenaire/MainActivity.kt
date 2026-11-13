package ci.tmk.partenaire.partenaire

import io.flutter.embedding.android.FlutterFragmentActivity

/**
 * FlutterFragmentActivity et non FlutterActivity : le déverrouillage biométrique (`local_auth`) a besoin d'une
 * activité à fragments pour afficher l'invite système.
 */
class MainActivity : FlutterFragmentActivity()
