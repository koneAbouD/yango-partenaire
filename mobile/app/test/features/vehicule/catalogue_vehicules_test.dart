import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:partenaire/features/chauffeur/presentation/widgets/champs_vehicule.dart';
import 'package:partenaire/features/vehicule/domain/entities/catalogue_vehicules.dart';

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

  testWidgets('écran : la liste des modèles suit la marque choisie', (tester) async {
    final saisie = SaisieVehicule();
    addTearDown(saisie.liberer);
    await tester.pumpWidget(MaterialApp(
      home: Scaffold(
        body: StatefulBuilder(
          builder: (context, setState) => SingleChildScrollView(
            child: Form(child: ChampsVehicule(saisie: saisie, tente: false, onChanged: () => setState(() {}))),
          ),
        ),
      ),
    ));
    Future<List<String>> modelesAffiches() async {
      await tester.tap(find.byKey(const Key('vehicule-modele')));
      await tester.pumpAndSettle();
      final menu = find.byType(Scrollable).last;
      final textes = tester
          .widgetList<Text>(find.descendant(of: menu, matching: find.byType(Text)))
          .map((t) => t.data!)
          .toList();
      await tester.tapAt(const Offset(5, 5));
      await tester.pumpAndSettle();
      return textes;
    }

    // Sans marque, le modèle est inactif.
    final modele = tester.widget<DropdownButton<String>>(
        find.descendant(of: find.byKey(const Key('vehicule-modele')), matching: find.byType(DropdownButton<String>)));
    expect(modele.onChanged, isNull);

    await choisir(tester, 'vehicule-marque', 'Kia');
    expect(await modelesAffiches(), containsAll(['Rio', 'Picanto']));
    expect(await modelesAffiches(), isNot(contains('Corolla')));

    await choisir(tester, 'vehicule-modele', 'Rio');
    await choisir(tester, 'vehicule-marque', 'Toyota');
    expect(saisie.modele, isNull);
    final apres = await modelesAffiches();
    expect(apres, contains('Corolla'));
    expect(apres, isNot(contains('Rio')));
  });
}

Future<void> choisir(WidgetTester tester, String cle, String valeur) async {
  await tester.tap(find.byKey(Key(cle)));
  await tester.pumpAndSettle();
  final menu = find.byType(Scrollable).last;
  final entree = find.descendant(of: menu, matching: find.text(valeur));
  await tester.scrollUntilVisible(entree, 48, scrollable: menu);
  await tester.ensureVisible(entree);
  await tester.pumpAndSettle();
  await tester.tap(entree);
  await tester.pumpAndSettle();
}
