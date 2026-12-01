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
}
