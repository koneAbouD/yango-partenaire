// Modèles de l'API. Montants en FCFA entiers ; dates ISO 8601.

DateTime? _date(Object? v) => v == null ? null : DateTime.parse(v as String).toLocal();
int _entier(Object? v) => v == null ? 0 : (v as num).toInt();
double? _decimal(Object? v) => v == null ? null : (v as num).toDouble();
List<T> _liste<T>(Object? v, T Function(Map<String, dynamic>) lire) =>
    v == null ? <T>[] : (v as List).map((e) => lire(e as Map<String, dynamic>)).toList();

enum StatutAvance {
  demandee('DEMANDEE', 'En attente de validation'),
  validee('VALIDEE', 'Validée'),
  rechargeEnCours('RECHARGE_EN_COURS', 'Recharge en cours'),
  enCours('EN_COURS', 'À rembourser'),
  partiellementRemboursee('PARTIELLEMENT_REMBOURSEE', 'Partiellement remboursée'),
  soldee('SOLDEE', 'Soldée'),
  refusee('REFUSEE', 'Refusée'),
  echecRecharge('ECHEC_RECHARGE', 'Recharge échouée'),
  enRetard('EN_RETARD', 'En retard'),
  contentieux('CONTENTIEUX', 'Contentieux'),
  annulee('ANNULEE', 'Annulée');

  const StatutAvance(this.code, this.libelle);

  final String code;
  final String libelle;

  static StatutAvance depuis(String code) => values.firstWhere((s) => s.code == code);

  bool get ouverte => const {enCours, partiellementRemboursee, enRetard, contentieux}.contains(this);
}

class Echeance {
  Echeance.fromJson(Map<String, dynamic> j)
      : id = j['id'] as String,
        rang = _entier(j['rang']),
        montant = _entier(j['montant']),
        montantRembourse = _entier(j['montantRembourse']),
        dateEcheance = _date(j['dateEcheance'])!,
        statut = j['statut'] as String;

  final String id;
  final int rang;
  final int montant;
  final int montantRembourse;
  final DateTime dateEcheance;
  final String statut;

  int get restant => montant - montantRembourse;
}

class Avance {
  Avance.fromJson(Map<String, dynamic> j)
      : id = j['id'] as String,
        chauffeurId = j['chauffeurId'] as String,
        montant = _entier(j['montant']),
        statut = StatutAvance.depuis(j['statut'] as String),
        niveau = j['niveau'] as String,
        dateEcheance = _date(j['dateEcheance']),
        demandeePar = j['demandeePar'] as String?,
        demandeeLe = _date(j['demandeeLe'])!,
        premiereValidationPar = j['premiereValidationPar'] as String?,
        motifRefus = j['motifRefus'] as String?,
        motifEchec = j['motifEchec'] as String?,
        echeances = _liste(j['echeances'], Echeance.fromJson);

  final String id;
  final String chauffeurId;
  final int montant;
  final StatutAvance statut;
  final String niveau;
  final DateTime? dateEcheance;
  final String? demandeePar;
  final DateTime demandeeLe;
  final String? premiereValidationPar;
  final String? motifRefus;
  final String? motifEchec;
  final List<Echeance> echeances;

  int get resteDu =>
      echeances.where((e) => e.statut != 'ANNULEE').fold(0, (total, e) => total + e.restant);
}

class Remboursement {
  Remboursement.fromJson(Map<String, dynamic> j)
      : id = j['id'] as String,
        chauffeurId = j['chauffeurId'] as String,
        montant = _entier(j['montant']),
        canal = j['canal'] as String,
        reference = j['reference'] as String?,
        date = _date(j['date'])!;

  final String id;
  final String chauffeurId;
  final int montant;
  final String canal;
  final String? reference;
  final DateTime date;

  String get libelleCanal => switch (canal) {
        'ESPECES' => 'Espèces',
        'RETENUE_YANGO' => 'Retenue sur solde Yango',
        'WAVE' => 'Wave',
        'ORANGE' => 'Orange Money',
        'MTN' => 'MTN MoMo',
        'MOOV' => 'Moov Money',
        _ => canal,
      };
}

class SituationChauffeur {
  SituationChauffeur.fromJson(Map<String, dynamic> j)
      : chauffeurId = j['chauffeurId'] as String,
        nom = (j['nom'] ?? '') as String,
        niveau = j['niveau'] as String,
        plafond = _entier(j['plafond']),
        encours = _entier(j['encours']),
        enAttente = _entier(j['enAttente']),
        creditDisponible = _entier(j['creditDisponible']),
        prochaineEcheance = _date(j['prochaineEcheance']),
        montantProchaineEcheance = _entier(j['montantProchaineEcheance']),
        retenueAutomatiqueActive = (j['retenueAutomatiqueActive'] ?? false) as bool,
        soldeYango = j['soldeYango'] == null ? null : _entier(j['soldeYango']),
        points = _entier(j['points']),
        motifsBlocage = ((j['motifsBlocage'] ?? const []) as List).cast<String>();

  final String chauffeurId;
  final String nom;
  final String niveau;
  final int plafond;
  final int encours;
  final int enAttente;
  final int creditDisponible;
  final DateTime? prochaineEcheance;
  final int montantProchaineEcheance;
  final bool retenueAutomatiqueActive;
  final int? soldeYango;
  final int points;
  final List<String> motifsBlocage;

  bool get bloque => motifsBlocage.isNotEmpty;
}

class Historique {
  Historique.fromJson(Map<String, dynamic> j)
      : avances = _liste(j['avances'], Avance.fromJson),
        remboursements = _liste(j['remboursements'], Remboursement.fromJson);

  final List<Avance> avances;
  final List<Remboursement> remboursements;
}

class Notification {
  Notification.fromJson(Map<String, dynamic> j)
      : id = j['id'] as String,
        canal = j['canal'] as String,
        gabarit = j['gabarit'] as String,
        titre = j['titre'] as String,
        contenu = j['contenu'] as String,
        reference = j['reference'] as String?,
        statut = j['statut'] as String,
        creeLe = _date(j['creeLe'])!;

  final String id;
  final String canal;
  final String gabarit;
  final String titre;
  final String contenu;
  final String? reference;
  final String statut;
  final DateTime creeLe;
}

class FicheChauffeur {
  FicheChauffeur.fromJson(Map<String, dynamic> j)
      : id = j['id'] as String,
        yangoDriverId = j['yangoDriverId'] as String?,
        prenom = j['prenom'] as String?,
        nom = j['nom'] as String?,
        telephone = j['telephone'] as String?,
        statut = j['statut'] as String,
        workStatusYango = j['workStatusYango'] as String?,
        niveau = j['niveau'] as String,
        plafondPersonnalise = j['plafondPersonnalise'] == null ? null : _entier(j['plafondPersonnalise']),
        retenueAutorisee = (j['retenueAutorisee'] ?? false) as bool,
        soldeYango = j['soldeYango'] == null ? null : _entier(j['soldeYango']);

  final String id;
  final String? yangoDriverId;
  final String? prenom;
  final String? nom;
  final String? telephone;
  final String statut;
  final String? workStatusYango;
  final String niveau;
  final int? plafondPersonnalise;
  final bool retenueAutorisee;
  final int? soldeYango;

  String get nomComplet => [prenom, nom].whereType<String>().join(' ').trim();
}

class DetteEnRetard {
  DetteEnRetard.fromJson(Map<String, dynamic> j)
      : avanceId = j['avanceId'] as String,
        chauffeurId = j['chauffeurId'] as String,
        nom = (j['nom'] ?? '') as String,
        telephone = j['telephone'] as String?,
        statut = StatutAvance.depuis(j['statut'] as String),
        restant = _entier(j['restant']),
        plusAncienneEcheance = _date(j['plusAncienneEcheance'])!,
        joursRetard = _entier(j['joursRetard']),
        contentieuxPropose = (j['contentieuxPropose'] ?? false) as bool;

  final String avanceId;
  final String chauffeurId;
  final String nom;
  final String? telephone;
  final StatutAvance statut;
  final int restant;
  final DateTime plusAncienneEcheance;
  final int joursRetard;
  final bool contentieuxPropose;
}

class Debiteur {
  Debiteur.fromJson(Map<String, dynamic> j)
      : chauffeurId = j['chauffeurId'] as String,
        nom = (j['nom'] ?? '') as String,
        encours = _entier(j['encours']);

  final String chauffeurId;
  final String nom;
  final int encours;
}

class TableauDeBord {
  TableauDeBord.fromJson(Map<String, dynamic> j)
      : encoursTotal = _entier(j['encoursTotal']),
        retard1a3 = _entier(j['encoursRetard1a3']),
        retard4a15 = _entier(j['encoursRetard4a15']),
        retard16a30 = _entier(j['encoursRetard16a30']),
        retardPlus30 = _entier(j['encoursRetardPlus30']),
        tauxRecouvrement7j = _decimal(j['tauxRecouvrement7j']),
        tauxRecouvrement30j = _decimal(j['tauxRecouvrement30j']),
        partRetenue30j = _decimal(j['partRetenueAutomatique30j']),
        delaiMoyenHeures = _decimal(j['delaiMoyenRemboursementHeures']),
        topDebiteurs = _liste(j['topDebiteurs'], Debiteur.fromJson),
        rechargesEnEchec30j = _entier(j['rechargesEnEchec30j']),
        avancesAValider = _entier(j['avancesAValider']);

  final int encoursTotal;
  final int retard1a3;
  final int retard4a15;
  final int retard16a30;
  final int retardPlus30;
  final double? tauxRecouvrement7j;
  final double? tauxRecouvrement30j;
  final double? partRetenue30j;
  final double? delaiMoyenHeures;
  final List<Debiteur> topDebiteurs;
  final int rechargesEnEchec30j;
  final int avancesAValider;

  int get encoursEnRetard => retard1a3 + retard4a15 + retard16a30 + retardPlus30;
}

class EtatSynchronisation {
  EtatSynchronisation.fromJson(Map<String, dynamic> j)
      : flux = j['flux'] as String,
        dernierSucces = _date(j['dernierSucces']),
        derniereErreur = j['derniereErreur'] as String?,
        derniereErreurLe = _date(j['derniereErreurLe']);

  final String flux;
  final DateTime? dernierSucces;
  final String? derniereErreur;
  final DateTime? derniereErreurLe;
}

class OperationYango {
  OperationYango.fromJson(Map<String, dynamic> j)
      : id = j['id'] as String,
        type = j['type'] as String,
        montant = j['montant'] == null ? null : _entier(j['montant']),
        statut = j['statut'] as String,
        derniereErreur = j['derniereErreur'] as String?,
        alerteEmise = (j['alerteEmise'] ?? false) as bool,
        creeLe = _date(j['creeLe'])!;

  final String id;
  final String type;
  final int? montant;
  final String statut;
  final String? derniereErreur;
  final bool alerteEmise;
  final DateTime creeLe;
}

class EtatIntegration {
  EtatIntegration.fromJson(Map<String, dynamic> j)
      : flux = _liste(j['flux'], EtatSynchronisation.fromJson),
        operations = _liste(j['operationsAQuestionner'], OperationYango.fromJson);

  final List<EtatSynchronisation> flux;
  final List<OperationYango> operations;
}
