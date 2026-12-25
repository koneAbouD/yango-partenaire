import '../../domain/entities/session.dart';

/// État de l'authentification (classe scellée : les `switch` sont exhaustifs), comme VTC Manager.
sealed class EtatAuth {
  const EtatAuth();
}

/// Démarrage : la session n'est pas encore vérifiée.
class EtatInconnu extends EtatAuth {
  const EtatInconnu();
}

class NonConnecte extends EtatAuth {
  const NonConnecte([this.message]);

  /// Motif d'une déconnexion subie (« Session expirée… »).
  final String? message;
}

class Connecte extends EtatAuth {
  const Connecte(this.session);

  final Session session;
}

/// Session ouverte mais sous clé : seul le code d'accès (ou la biométrie) ressort le jeton du coffre chiffré.
class Verrouille extends EtatAuth {
  const Verrouille({this.nom, this.message});

  final String? nom;
  final String? message;
}

/// Connexion réussie, code d'accès à choisir avant d'entrer dans l'application.
class ChoixCode extends EtatAuth {
  const ChoixCode({this.nom});

  final String? nom;
}

/// Connexion réussie alors qu'un code existe déjà : on le redemande au lieu d'en faire choisir un nouveau.
class RepriseCode extends EtatAuth {
  const RepriseCode({this.nom});

  final String? nom;
}

/// Issue d'un déverrouillage par code ou par biométrie.
sealed class IssueDeverrouillage {
  const IssueDeverrouillage();
}

class Deverrouille extends IssueDeverrouillage {
  const Deverrouille();
}

class CodeFaux extends IssueDeverrouillage {
  const CodeFaux(this.essaisRestants);

  final int essaisRestants;
}

class Patienter extends IssueDeverrouillage {
  const Patienter(this.duree);

  final Duration duree;
}

class ReconnexionRequise extends IssueDeverrouillage {
  const ReconnexionRequise();
}

/// Code juste, mais serveur injoignable : la session reste sous clé, sans rien perdre. Il suffit de réessayer.
class HorsLigne extends IssueDeverrouillage {
  const HorsLigne(this.message);

  final String message;
}

class BiometrieEchouee extends IssueDeverrouillage {
  const BiometrieEchouee([this.message]);

  /// `null` : l'utilisateur a renoncé, rien à afficher.
  final String? message;
}

/// Preuve que le code d'accès vient d'être saisi (ADR 0037) : le jeton de la session d'appareil, que seul le code
/// sort du coffre chiffré.
class PreuveCode {
  const PreuveCode({required this.jetonAppareil, required this.appareilId});

  final String jetonAppareil;
  final String appareilId;
}
