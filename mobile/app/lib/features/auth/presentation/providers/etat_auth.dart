import '../../domain/entities/resultat_connexion.dart';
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
  const Verrouille({this.nom, this.message, this.volontaire = false});

  final String? nom;
  final String? message;

  /// « Se déconnecter » depuis les réglages : la biométrie attend un geste, sinon elle rouvrirait aussitôt la session.
  final bool volontaire;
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

/// Code oublié ou bloqué (ADR 0041) : l'administrateur doit accepter avant le choix d'un nouveau code. Le numéro est
/// déjà connu, il n'est pas redemandé.
class NouveauCodeDemande extends EtatAuth {
  const NouveauCodeDemande({this.demande, this.message, this.bloque = false});

  /// `null` : la demande n'a pas pu partir ([message] dit pourquoi), elle est à renvoyer.
  final DemandeValidation? demande;
  final String? message;

  /// Demande partie d'elle-même après trop de codes faux.
  final bool bloque;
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

/// Jeton de la session d'appareil (ADR 0029) et téléphone auquel il est lié.
class SessionAppareil {
  const SessionAppareil({required this.jeton, required this.appareilId});

  final String jeton;
  final String appareilId;
}
