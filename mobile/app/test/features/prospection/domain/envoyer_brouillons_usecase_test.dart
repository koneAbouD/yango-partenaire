import 'package:flutter_test/flutter_test.dart';
import 'package:partenaire/features/prospection/data/datasources/prospection_remote_datasource.dart';
import 'package:partenaire/features/prospection/data/repositories_impl/prospection_repository_impl.dart';
import 'package:partenaire/features/prospection/domain/entities/brouillon.dart';
import 'package:partenaire/features/prospection/domain/usecases/envoyer_brouillons_usecase.dart';

import '../../../helpers/faux_prospection.dart';
import '../../../helpers/support.dart';

void main() {
  late FauxServeur serveur;
  late BrouillonsEnMemoire local;
  late EnvoyerBrouillonsUseCase envoyer;

  setUp(() {
    serveur = FauxServeur();
    local = BrouillonsEnMemoire();
    envoyer = EnvoyerBrouillonsUseCase(
        ProspectionRepositoryImpl(ProspectionRemoteDatasource(clientSimule(serveur))), local);
  });

  test('envoie le dossier puis les photos, et supprime le brouillon', () async {
    local.brouillons['b1'] = brouillonTest();
    serveur.reponses['POST /prospects'] = (201, inscriptionJson('b1', 'SOUMISE'));
    serveur.reponses['POST /prospects/b1/documents'] = (200, {'id': 'd', 'type': 'PERMIS'});

    final bilan = await envoyer.executer();

    expect(bilan.envoyes, 1);
    expect(local.brouillons, isEmpty);
    expect(serveur.requetes.where((r) => r.path == '/prospects/b1/documents'), hasLength(3));
    expect((serveur.requetes.first.data as Map)['permisDelivreLe'], '2020-01-15');
  });

  test('après une coupure, reprend aux photos sans renvoyer le dossier', () async {
    local.brouillons['b1'] = brouillonTest();
    serveur.reponses['POST /prospects'] = (201, inscriptionJson('b1', 'SOUMISE'));

    final premier = await envoyer.executer();

    expect(premier.enAttente, 1);
    final conserve = local.brouillons['b1']!;
    expect(conserve.dossierEnvoye, isTrue);
    expect(conserve.derniereErreur, isNotNull);

    serveur.requetes.clear();
    serveur.reponses['POST /prospects/b1/documents'] = (200, {'id': 'd'});
    final second = await envoyer.executer();

    expect(second.envoyes, 1);
    expect(serveur.requetes.where((r) => r.path == '/prospects'), isEmpty);
    expect(local.brouillons, isEmpty);
  });

  test('un refus métier laisse le brouillon avec le message', () async {
    local.brouillons['b1'] = brouillonTest();
    serveur.reponses['POST /prospects'] =
        (422, {'code': 'DOUBLON_PARC', 'detail': 'Ce chauffeur fait déjà partie du parc'});

    final bilan = await envoyer.executer();

    expect(bilan.erreurs.single, contains('déjà partie du parc'));
    expect(local.brouillons['b1']!.derniereErreur, 'Ce chauffeur fait déjà partie du parc');
  });

  test('un brouillon survit à la sérialisation locale', () {
    final b = brouillonTest(dossierEnvoye: true);
    final relu = Brouillon.fromJson(b.toJson());

    expect(relu.toJson(), b.toJson());
    expect(relu.versApi().containsKey('dateNaissance'), isFalse);
    expect(relu.photos.map((p) => p.type.code), ['PERMIS', 'PIECE_IDENTITE', 'PHOTO_CHAUFFEUR']);
  });
}
