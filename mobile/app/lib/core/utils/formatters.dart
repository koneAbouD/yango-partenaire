import 'package:intl/intl.dart';

final _montant = NumberFormat.decimalPattern('fr');
final _date = DateFormat('dd/MM/yyyy', 'fr');
final _dateHeure = DateFormat("dd/MM/yyyy 'à' HH'h'mm", 'fr');

/// « 12 500 FCFA »
String fcfa(int montant) => '${_montant.format(montant).replaceAll(' ', ' ').replaceAll(' ', ' ')} FCFA';

String date(DateTime d) => _date.format(d.toLocal());

String dateHeure(DateTime d) => _dateHeure.format(d.toLocal());

String niveau(String code) => switch (code) {
      'BRONZE' => 'Bronze',
      'ARGENT' => 'Argent',
      'OR' => 'Or',
      'PLATINE' => 'Platine',
      _ => code,
    };
