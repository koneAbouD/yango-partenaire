import 'package:flutter/material.dart';

import '../../../../core/widgets/app_header.dart';
import '../widgets/liste_connexions_a_valider.dart';

/// Espace du prospecteur : connexions sur un nouveau téléphone à valider (ADR 0017).
class ConnexionsAValiderPage extends StatelessWidget {
  const ConnexionsAValiderPage({super.key});

  @override
  Widget build(BuildContext context) => const Scaffold(
        appBar: AppHeader(title: 'Connexions à valider'),
        body: ListeConnexionsAValider(gestion: false),
      );
}
