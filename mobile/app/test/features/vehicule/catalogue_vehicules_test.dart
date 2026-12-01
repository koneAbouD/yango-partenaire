import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:partenaire/features/chauffeur/presentation/widgets/champs_vehicule.dart';
import 'package:partenaire/features/vehicule/domain/entities/catalogue_vehicules.dart';

import '../../helpers/support.dart';

void main() {
  test('catalogue : marques triées, modèles par marque, libellés de Yango retrouvés malgré la casse', () {
    final marques = CatalogueVehicules.marques();
    expect(marques, [...marques]..sort((a, b) => a.toLowerCase().compareTo(b.toLowerCase())));
    expect(marques, containsAll(['Toyota', 'Mercedes-Benz', 'Suzuki']));
    expect(CatalogueVehicules.modeles('Mercedes-Benz'), contains('E-klasse'));
    expect(CatalogueVehicules.modeles(null), isEmpty);
    expect(CatalogueVehicules.marqueConnue(' toyota '), 'Toyota');
    expect(CatalogueVehicules.marqueConnue('mercedes benz'), 'Mercedes-Benz');
    expect(CatalogueVehicules.modeleConnu('Toyota', 'land cruiser prado'), 'Land Cruiser Prado');
    expect(CatalogueVehicules.marqueConnue('Tata'), isNull);
    for (final modeles in CatalogueVehicules.modelesParMarque.values) {
      expect(modeles.toSet().length, modeles.length);
    }
  });

  test('saisie : un véhicule existant hors catalogue garde sa marque et son modèle', () {
    final s = SaisieVehicule()..prendre(marque: 'Tata', modele: 'Indica');
    addTearDown(s.liberer);
    expect(s.marque, 'Tata');
    expect(s.marquesProposees.last, 'Tata');
    expect(s.modelesProposes, ['Indica']);

    // Une autre marque : le modèle d'origine n'y est plus proposé.
    s.choisirMarque('Kia');
    expect(s.modele, isNull);
    expect(s.modelesProposes, isNot(contains('Indica')));
    s.choisirMarque('Tata');
    expect(s.modelesProposes, ['Indica']);
  });

  test('saisie : libellés ramenés au catalogue, modèle conservé seulement s\'il existe chez la nouvelle marque', () {
    final s = SaisieVehicule()..prendre(marque: 'renault', modele: 'logan');
    addTearDown(s.liberer);
    expect((s.marque, s.modele), ('Renault', 'Logan'));
    expect(s.marquesProposees, CatalogueVehicules.marques());

    s.choisirMarque('Dacia');
    expect(s.modele, 'Logan');
    s.choisirMarque('Toyota');
    expect(s.modele, isNull);
  });

  testWidgets('écran : recherche dans les listes, modèles de la marque choisie, saisie exacte acceptée', (tester) async {
    final saisie = SaisieVehicule();
    addTearDown(saisie.liberer);
    final formulaire = GlobalKey<FormState>();
    await tester.pumpWidget(MaterialApp(
      home: Scaffold(
        body: StatefulBuilder(
          builder: (context, setState) => SingleChildScrollView(
            child: Form(
              key: formulaire,
              child: ChampsVehicule(saisie: saisie, tente: false, onChanged: () => setState(() {})),
            ),
          ),
        ),
      ),
    ));
    TextField champ(String cle) =>
        tester.widget<TextField>(find.descendant(of: find.byKey(Key(cle)), matching: find.byType(TextField)));
    List<String> entrees() =>
        tester.widgetList<Text>(find.descendant(of: find.byType(MenuItemButton), matching: find.byType(Text)))
            .map((t) => t.data!)
            .toList();

    // Sans marque, le modèle est inactif ; le formulaire réclame la marque.
    expect(champ('vehicule-modele').enabled, isFalse);
    expect(formulaire.currentState!.validate(), isFalse);
    await tester.pump();
    expect(find.text('Choisir la marque'), findsOneWidget);

    // La frappe filtre, sans tenir compte de la casse ; ce qui commence par le texte vient d'abord.
    await tester.tap(find.descendant(of: find.byKey(const Key('vehicule-marque')), matching: find.byType(TextField)));
    await tester.pumpAndSettle();
    await tester.enterText(
        find.descendant(of: find.byKey(const Key('vehicule-marque')), matching: find.byType(TextField)), 'su');
    await tester.pumpAndSettle();
    expect(entrees(), ['Suzuki', 'Mitsubishi']);
    await tester.tap(find.widgetWithText(MenuItemButton, 'Suzuki'));
    await tester.pumpAndSettle();
    expect(saisie.marque, 'Suzuki');
    expect(champ('vehicule-modele').enabled, isTrue);

    await choisirDansListe(tester, const Key('vehicule-modele'), 'S-Presso');
    expect(saisie.modele, 'S-Presso');

    // Autre marque : le modèle se vide, la liste ne propose que ses modèles.
    await choisirDansListe(tester, const Key('vehicule-marque'), 'Toyota');
    expect(saisie.modele, isNull);
    await tester.tap(find.descendant(of: find.byKey(const Key('vehicule-modele')), matching: find.byType(TextField)));
    await tester.pumpAndSettle();
    expect(entrees(), containsAll(['Corolla', 'Yaris']));
    expect(entrees(), isNot(contains('S-Presso')));
    await tester.tapAt(const Offset(5, 5));
    await tester.pumpAndSettle();

    // Une option tapée en entier (casse différente) est retenue ; un texte inconnu laisse le champ vide.
    await tester.enterText(
        find.descendant(of: find.byKey(const Key('vehicule-modele')), matching: find.byType(TextField)), 'corolla');
    await tester.pumpAndSettle();
    expect(saisie.modele, 'Corolla');
    await tester.tap(find.descendant(of: find.byKey(const Key('vehicule-modele')), matching: find.byType(TextField)));
    await tester.pumpAndSettle();
    await tester.enterText(
        find.descendant(of: find.byKey(const Key('vehicule-modele')), matching: find.byType(TextField)), 'Corollo');
    await tester.pumpAndSettle();
    expect(saisie.modele, isNull);
    expect(entrees(), ['Aucun résultat']);
  });
}
