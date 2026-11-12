import 'package:flutter_test/flutter_test.dart';
import 'package:partenaire/features/auth/domain/entities/session.dart';

import '../../../helpers/support.dart';

void main() {
  test('lit les rôles Keycloak et le téléphone dans le jeton', () {
    final session = Session.depuisJeton(jeton({'CHAUFFEUR'}, telephone: '+2250701020304'));
    expect(session.estChauffeur, isTrue);
    expect(session.estGestion, isFalse);
    expect(session.telephone, '+2250701020304');
    expect(session.nom, 'Awa Koné');
  });

  test('un administrateur a accès à la gestion', () {
    expect(Session.depuisJeton(jeton({'ADMIN'})).estGestion, isTrue);
    expect(Session.depuisJeton('pas-un-jwt').roles, isEmpty);
  });
}
