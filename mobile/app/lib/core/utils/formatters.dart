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

/// Durée écoulée lisible : « 12 min », « 2 h », « 3 j ».
String duree(Duration d) {
  if (d.inMinutes < 1) return 'moins d\'une minute';
  if (d.inMinutes < 60) return '${d.inMinutes} min';
  if (d.inHours < 24) return '${d.inHours} h';
  return '${d.inDays} j';
}

/// Depuis quand : « depuis 2 h ».
String depuis(DateTime date, {DateTime? maintenant}) => 'depuis ${duree((maintenant ?? DateTime.now()).difference(date))}';

/// Date du jour en toutes lettres : « dimanche 29 novembre ».
String jourEnLettres(DateTime d) => DateFormat('EEEE d MMMM', 'fr').format(d.toLocal());
