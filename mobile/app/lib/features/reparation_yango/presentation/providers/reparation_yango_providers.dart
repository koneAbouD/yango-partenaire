import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../../core/error/failure.dart';
import '../../../auth/presentation/providers/auth_controller.dart';
import '../../data/repositories_impl/yango_pro_repository_impl.dart';
import '../../domain/entities/etat_yango_pro.dart';
import '../../domain/repositories/yango_pro_repository.dart';

final yangoProRepositoryProvider = Provider<YangoProRepository>(
    (ref) => YangoProRepositoryImpl(sortieAttendue: ref.watch(gestionnaireSessionProvider).sortieAttendue));

final etatYangoProProvider =
    FutureProvider.autoDispose<EtatYangoPro>((ref) => ref.watch(yangoProRepositoryProvider).etat().ouEchec());
