import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:fpdart/fpdart.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:partenaire/core/error/failure.dart';
import 'package:partenaire/core/widgets/dialogue_gestion.dart';
import 'package:partenaire/features/avance/domain/entities/avance.dart';
import 'package:partenaire/features/avance/domain/entities/statut_avance.dart';
import 'package:partenaire/features/avance/domain/repositories/avance_repository.dart';
import 'package:partenaire/features/avance/presentation/widgets/saisie_avance_dialog.dart';
import 'package:partenaire/features/chauffeur/domain/entities/fiche_chauffeur.dart';
import 'package:partenaire/features/chauffeur/domain/entities/gestion_parc.dart';
import 'package:partenaire/features/chauffeur/presentation/widgets/ajout_chauffeur_dialog.dart';
import 'package:partenaire/features/chauffeur/presentation/widgets/ajout_vehicule_dialog.dart';
import 'package:partenaire/features/chauffeur/domain/entities/modification_chauffeur.dart';
import 'package:partenaire/features/chauffeur/presentation/widgets/modification_chauffeur_dialog.dart';
import 'package:partenaire/features/prospection/domain/entities/gains.dart';
import 'package:partenaire/features/prospection/domain/entities/vehicule_apporte.dart';
import 'package:partenaire/features/prospection/domain/repositories/prospection_repository.dart';
import 'package:partenaire/features/prospection/presentation/widgets/ajout_prospecteur_dialog.dart';
import 'package:partenaire/features/chauffeur/domain/repositories/chauffeur_repository.dart';
import 'package:partenaire/features/chauffeur/presentation/widgets/parametres_credit_dialog.dart';
import 'package:partenaire/features/remboursement/domain/entities/remboursement.dart';
import 'package:partenaire/features/remboursement/domain/repositories/remboursement_repository.dart';
import 'package:partenaire/features/remboursement/presentation/widgets/encaissement_especes_dialog.dart';
import 'package:partenaire/features/situation/domain/entities/situation_chauffeur.dart';

class FauxAvances implements AvanceRepository {
  final List<int> montants = [];
  Failure? refus;

  @override
  Future<Either<Failure, Avance>> demanderPour(String chauffeurId, int montant, {required String cle}) async {
    if (refus != null) return left(refus!);
    montants.add(montant);
    return right(Avance(id: 'a', chauffeurId: chauffeurId, montant: montant, statut: StatutAvance.demandee,
        niveau: 'BRONZE', demandeeLe: DateTime(2026, 11, 28)));
  }

  @override
  dynamic noSuchMethod(Invocation invocation) => super.noSuchMethod(invocation);
}

class FauxRemboursements implements RemboursementRepository {
  final List<(int, String?)> encaissements = [];

  @override
  Future<Either<Failure, Remboursement>> encaisserEspeces(String chauffeurId, int montant,
      {String? reference, required String cle}) async {
    encaissements.add((montant, reference));
    return right(Remboursement(id: 'r', chauffeurId: chauffeurId, montant: montant, canal: 'ESPECES',
        date: DateTime(2026, 11, 28), reference: reference));
  }

  @override
  dynamic noSuchMethod(Invocation invocation) => super.noSuchMethod(invocation);
}

class FauxChauffeurs implements ChauffeurRepository {
  final List<(int?, bool)> modifications = [];
  final List<NouveauChauffeur> ajouts = [];
  final List<(VehiculeApporte, String?)> vehiculesAjoutes = [];
  Failure? refusVehicule;

  @override
  Future<Either<Failure, String>> ajouter(NouveauChauffeur chauffeur) async {
    ajouts.add(chauffeur);
    return right(chauffeur.id);
  }

  @override
  Future<Either<Failure, VehiculeParc>> ajouterVehicule(VehiculeApporte vehicule, {String? chauffeurId}) async {
    if (refusVehicule != null) return left(refusVehicule!);
    vehiculesAjoutes.add((vehicule, chauffeurId));
    return right(VehiculeParc(yangoCarId: 'car-1', immatriculation: vehicule.immatriculation));
  }

  @override
  Future<Either<Failure, List<FicheChauffeur>>> rechercher(String texte) async => right(const [
        FicheChauffeur(id: 'c9', statut: 'ACTIF', niveau: 'OR', retenueAutorisee: false, prenom: 'Yao', nom: 'Kouassi',
            telephone: '+2250700000009'),
      ]);

  @override
  Future<Either<Failure, FicheChauffeur>> modifierCredit(String id,
      {int? plafondPersonnalise, required bool retenueAutorisee}) async {
    modifications.add((plafondPersonnalise, retenueAutorisee));
    return right(const FicheChauffeur(id: 'c1', statut: 'ACTIF', niveau: 'BRONZE', retenueAutorisee: false));
  }

  @override
  dynamic noSuchMethod(Invocation invocation) => super.noSuchMethod(invocation);
}

class FauxProspection implements ProspectionRepository {
  final List<(String, String, String, bool)> creations = [];
  Failure? refus;

  @override
  Future<Either<Failure, Prospecteur>> creerProspecteur(String nom, String telephone, String type,
      {bool creationDirecte = false}) async {
    if (refus != null) return left(refus!);
    creations.add((nom, telephone, type, creationDirecte));
    return right(Prospecteur(id: 'p9', nom: nom, telephone: '+225$telephone', statut: 'ACTIF', type: type,
        creationDirecte: creationDirecte));
  }

  @override
  dynamic noSuchMethod(Invocation invocation) => super.noSuchMethod(invocation);
}

const situation = SituationChauffeur(
  chauffeurId: 'c1',
  nom: 'Awa Koné',
  niveau: 'BRONZE',
  plafond: 20000,
  encours: 8000,
  enAttente: 0,
  creditDisponible: 12000,
  montantProchaineEcheance: 0,
  retenueAutomatiqueActive: false,
);

Future<void> ouvrir(WidgetTester tester, Future<bool> Function(BuildContext) action) async {
  tester.view.physicalSize = const Size(1200, 1100);
  tester.view.devicePixelRatio = 1;
  addTearDown(tester.view.reset);
  await tester.pumpWidget(MaterialApp(
    home: Scaffold(
      body: Builder(builder: (context) => TextButton(onPressed: () => action(context), child: const Text('ouvrir'))),
    ),
  ));
  await tester.tap(find.text('ouvrir'));
  await tester.pumpAndSettle();
}

void main() {
  setUpAll(() => initializeDateFormatting('fr'));

  testWidgets('avance : bornée par le crédit disponible, montant rapide puis enregistrement', (tester) async {
    final depot = FauxAvances();
    await ouvrir(tester, (c) => saisirAvance(c, depot, 'c1', situation, nom: 'Awa Koné'));

    expect(find.text('Pour Awa Koné'), findsOneWidget);
    expect(find.text('12 000 FCFA'), findsWidgets);
    await tester.enterText(find.byKey(const Key('champ-montant-avance')), '15000');
    await tester.pump();
    expect(find.text('15 000'), findsOneWidget, reason: 'chiffres groupés pendant la frappe');
    expect(find.textContaining('Au plus 12 000 FCFA'), findsOneWidget);
    await tester.tap(find.byKey(const Key('bouton-enregistrer-avance')));
    await tester.pump();
    expect(depot.montants, isEmpty);

    await tester.tap(find.text('5 000 FCFA'));
    await tester.pump();
    expect(find.text('Enregistrer 5 000 FCFA'), findsOneWidget);
    await tester.tap(find.byKey(const Key('bouton-enregistrer-avance')));
    await tester.pumpAndSettle();
    expect(depot.montants, [5000]);
    expect(find.text('Avance de 5 000 FCFA enregistrée'), findsOneWidget);
  });

  testWidgets('avance : un refus du serveur reste affiché dans la fenêtre', (tester) async {
    final depot = FauxAvances()..refus = const ServerFailure('Chauffeur bloqué : échéance impayée');
    await ouvrir(tester, (c) => saisirAvance(c, depot, 'c1', situation));

    await tester.enterText(find.byKey(const Key('champ-montant-avance')), '3000');
    await tester.tap(find.byKey(const Key('bouton-enregistrer-avance')));
    await tester.pumpAndSettle();
    expect(find.text('Chauffeur bloqué : échéance impayée'), findsOneWidget);
    expect(find.byKey(const Key('champ-montant-avance')), findsOneWidget);
  });

  testWidgets('encaissement : jamais plus que la dette, reste affiché, reçu facultatif', (tester) async {
    final depot = FauxRemboursements();
    await ouvrir(tester, (c) => encaisserEspeces(c, depot, 'c1', 8000, nom: 'Awa Koné'));

    expect(find.text('8 000'), findsOneWidget, reason: 'la dette restante est proposée');
    await tester.enterText(find.byKey(const Key('champ-montant-encaissement')), '9000');
    await tester.pump();
    expect(find.textContaining('Au plus 8 000 FCFA'), findsOneWidget);

    await tester.tap(find.text('Moitié'));
    await tester.pump();
    expect(find.text('Restera après encaissement'), findsOneWidget);
    await tester.enterText(find.byKey(const Key('champ-reference-encaissement')), 'rec-0457');
    await tester.tap(find.byKey(const Key('bouton-encaisser')));
    await tester.pumpAndSettle();
    expect(depot.encaissements, [(4000, 'REC-0457')]);
    expect(find.text('4 000 FCFA encaissés'), findsOneWidget);
  });

  testWidgets('paramètres de crédit : plafond personnalisé et retenue, rien à enregistrer sans changement',
      (tester) async {
    final depot = FauxChauffeurs();
    const fiche = FicheChauffeur(
        id: 'c1', statut: 'ACTIF', niveau: 'BRONZE', retenueAutorisee: false, prenom: 'Awa', nom: 'Koné');
    await ouvrir(tester,
        (c) => modifierParametresCredit(c, depot, fiche, plafondActuel: 20000, niveauLibelle: 'Bronze'));

    expect(find.text('Aucune modification pour l\'instant.'), findsOneWidget);
    expect(tester.widget<BoutonDialogue>(find.byKey(const Key('bouton-enregistrer-parametres'))).onPressed, isNull);

    await tester.tap(find.text('Personnalisé'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('25 000 FCFA'));
    await tester.tap(find.byKey(const Key('interrupteur-retenue')));
    await tester.pump();
    await tester.tap(find.byKey(const Key('bouton-enregistrer-parametres')));
    await tester.pumpAndSettle();
    expect(depot.modifications, [(25000, true)]);
    expect(find.text('Paramètres enregistrés'), findsOneWidget);
  });

  testWidgets('ajouter un chauffeur : champs et dates exigés, véhicule facultatif, dossier envoyé', (tester) async {
    final depot = FauxChauffeurs();
    String? cree;
    await ouvrir(tester, (c) async {
      cree = await ajouterChauffeur(c, depot);
      return cree != null;
    });

    await tester.tap(find.byKey(const Key('bouton-ajouter-chauffeur')));
    await tester.pump();
    expect(depot.ajouts, isEmpty);
    expect(find.text('À choisir'), findsNWidgets(2), reason: 'dates du permis signalées');

    await tester.enterText(find.byKey(const Key('ajout-prenom')), 'Moussa');
    await tester.enterText(find.byKey(const Key('ajout-nom')), 'Diallo');
    await tester.enterText(find.byKey(const Key('ajout-telephone')), '0544332211');
    await tester.enterText(find.byKey(const Key('ajout-permis')), 'ci 778899');
    for (final cle in ['ajout-delivrance', 'ajout-expiration']) {
      await tester.tap(find.byKey(Key(cle)));
      await tester.pumpAndSettle();
      await tester.tap(find.byKey(const Key('fermer-selecteur-date')));
      await tester.pumpAndSettle();
    }
    await tester.tap(find.byKey(const Key('ajout-avec-vehicule')));
    await tester.pumpAndSettle();
    await tester.enterText(find.byKey(const Key('vehicule-marque')), 'Suzuki');
    await tester.enterText(find.byKey(const Key('vehicule-modele')), 'Dzire');
    await tester.enterText(find.byKey(const Key('vehicule-annee')), '2020');
    await tester.enterText(find.byKey(const Key('vehicule-plaque')), 'ab-123-cd-01');
    await tester.ensureVisible(find.byKey(const Key('vehicule-couleur-GRIS')));
    await tester.tap(find.byKey(const Key('vehicule-couleur-GRIS')));
    await tester.tap(find.text('Manuelle'));
    await tester.pump();
    await tester.ensureVisible(find.byKey(const Key('bouton-ajouter-chauffeur')));
    await tester.tap(find.byKey(const Key('bouton-ajouter-chauffeur')));
    await tester.pumpAndSettle();

    final a = depot.ajouts.single;
    expect([a.prenom, a.nom, a.telephone, a.numeroPermis], ['Moussa', 'Diallo', '0544332211', 'CI 778899']);
    expect(a.vehicule!.immatriculation, 'AB123CD01');
    expect(a.versApi()['vehicule'], containsPair('couleur', 'GRIS'));
    expect(cree, a.id);
    expect(find.text('Chauffeur enregistré : création en cours chez Yango'), findsOneWidget);
  });

  testWidgets('ajouter un véhicule : lié au chauffeur choisi, refus du serveur affiché', (tester) async {
    final depot = FauxChauffeurs()..refusVehicule = const ServerFailure('Ce véhicule est déjà dans le parc');
    await ouvrir(tester, (c) => ajouterVehicule(c, depot));

    await tester.enterText(find.byKey(const Key('vehicule-marque')), 'Kia');
    await tester.enterText(find.byKey(const Key('vehicule-modele')), 'Rio');
    await tester.enterText(find.byKey(const Key('vehicule-annee')), '2021');
    await tester.enterText(find.byKey(const Key('vehicule-plaque')), '123456 ww ci 01');
    await tester.tap(find.byKey(const Key('vehicule-couleur-BLANC')));
    await tester.tap(find.text('Automatique'));
    await tester.enterText(find.byKey(const Key('vehicule-chauffeur')), 'Yao');
    await tester.pumpAndSettle();
    await tester.tap(find.text('Yao Kouassi'));
    await tester.pumpAndSettle();
    expect(find.text('Ajouter et lier'), findsOneWidget);

    await tester.tap(find.byKey(const Key('bouton-ajouter-vehicule')));
    await tester.pumpAndSettle();
    expect(find.text('Ce véhicule est déjà dans le parc'), findsOneWidget);

    depot.refusVehicule = null;
    await tester.tap(find.byKey(const Key('bouton-ajouter-vehicule')));
    await tester.pumpAndSettle();
    expect(depot.vehiculesAjoutes.single.$1.immatriculation, '123456WWCI01');
    expect(depot.vehiculesAjoutes.single.$2, 'c9');
    expect(find.text('Véhicule 123456WWCI01 ajouté au parc Yango'), findsOneWidget);
  });

  testWidgets('nouveau prospecteur : aperçu en direct, statut, autonomie et refus du serveur', (tester) async {
    final depot = FauxProspection()..refus = const ServerFailure('Un prospecteur utilise déjà ce numéro');
    await ouvrir(tester, (c) async => await ajouterProspecteur(c, depot) != null);

    // Rien n'est envoyé tant que le nom et les 10 chiffres manquent.
    await tester.tap(find.byKey(const Key('bouton-creer-prospecteur')));
    await tester.pumpAndSettle();
    expect(find.text('Obligatoire'), findsOneWidget);
    expect(find.text('Numéro à 10 chiffres'), findsOneWidget);
    expect(depot.creations, isEmpty);

    await tester.enterText(find.byKey(const Key('prospecteur-nom')), '  Fatou   Bamba ');
    await tester.enterText(find.byKey(const Key('prospecteur-telephone')), '+225 0722222222');
    await tester.pumpAndSettle();
    expect(tester.widget<Text>(find.byKey(const Key('apercu-prospecteur-nom'))).data, 'Fatou Bamba');
    expect(find.text('+225 07 22 22 22 22 · Indépendant'), findsOneWidget);
    expect(find.text('Avec validation'), findsOneWidget);

    await tester.tap(find.byKey(const Key('prospecteur-type-SALARIE')));
    await tester.tap(find.byKey(const Key('prospecteur-creation-directe')));
    await tester.pumpAndSettle();
    expect(find.text('Sans validation'), findsOneWidget);
    expect(find.text('+225 07 22 22 22 22 · Salarié'), findsOneWidget);

    await tester.tap(find.byKey(const Key('bouton-creer-prospecteur')));
    await tester.pumpAndSettle();
    expect(find.text('Un prospecteur utilise déjà ce numéro'), findsOneWidget);

    depot.refus = null;
    await tester.tap(find.byKey(const Key('bouton-creer-prospecteur')));
    await tester.pumpAndSettle();
    expect(depot.creations.single, ('Fatou Bamba', '0722222222', 'SALARIE', true));
    expect(find.text('Fatou Bamba rejoint l\'équipe terrain'), findsOneWidget);
  });

  testWidgets('modifier un chauffeur : seuls les champs changés partent, refus du serveur affiché', (tester) async {
    final envois = <Map<String, dynamic>>[];
    Failure? refus = const ServerFailure('Le chauffeur n\'est modifiable que 15 minutes après son inscription');
    var modifie = false;
    await ouvrir(tester, (c) async {
      modifie = await modifierChauffeur(
        c,
        actuelle: IdentiteModifiable(
            prenom: 'Awa', nom: 'Kone', telephone: '+2250701020304', permisExpireLe: DateTime(2030, 1, 15)),
        enregistrer: (m) async {
          envois.add(m.versApi());
          return refus == null ? right(null) : left(refus);
        },
      );
      return modifie;
    });

    expect(find.text('07 01 02 03 04'), findsOneWidget, reason: 'téléphone actuel prérempli');
    await tester.enterText(find.byKey(const Key('modif-nom')), 'Koné');
    await tester.enterText(find.byKey(const Key('modif-permis')), 'ci 55');
    await tester.ensureVisible(find.byKey(const Key('bouton-enregistrer-modification')));
    await tester.tap(find.byKey(const Key('bouton-enregistrer-modification')));
    await tester.pumpAndSettle();
    expect(envois.single, {'nom': 'Koné', 'numeroPermis': 'CI 55'});
    expect(find.textContaining('15 minutes'), findsOneWidget);

    refus = null;
    await tester.tap(find.byKey(const Key('bouton-enregistrer-modification')));
    await tester.pumpAndSettle();
    expect(modifie, isTrue);
    expect(find.text('Chauffeur modifié'), findsOneWidget);
  });
}
