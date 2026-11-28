import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:tmk_pin/tmk_pin.dart';

const _theme = PinTheme(
  accent: Color(0xFF43A047),
  digit: Color(0xFF1A1A2E),
  border: Color(0xFFE4E9EE),
  filled: Color(0xFF43A047),
  error: Color(0xFFB71C1C),
);

/// Écran de code sur toutes les formes d'écran : téléphone, paysage,
/// tablette, bureau, et police agrandie. Les cases restent visibles, sans
/// débordement.
void main() {
  const tailles = <Size>[
    Size(320, 480), Size(320, 568), Size(360, 640), Size(390, 844), Size(430, 932),
    Size(568, 320), Size(640, 360), Size(844, 390), Size(932, 430),
    Size(768, 1024), Size(1024, 768), Size(820, 1180), Size(1280, 800), Size(1920, 1080),
    Size(600, 600), Size(700, 500), Size(500, 400), Size(280, 653),
  ];
  for (final echelle in [1.0, 1.3, 2.0]) {
    for (final t in tailles) {
      testWidgets('${t.width.toInt()}x${t.height.toInt()} @$echelle', (tester) async {
        tester.view.physicalSize = t;
        tester.view.devicePixelRatio = 1;
        addTearDown(tester.view.reset);
        await tester.pumpWidget(MaterialApp(
          home: MediaQuery(
            data: MediaQueryData(size: t, textScaler: TextScaler.linear(echelle)),
            child: Scaffold(
              body: PinLayout(
                theme: _theme,
                brand: const SizedBox(width: 96, height: 96, child: ColoredBox(color: Colors.blue)),
                topSpacing: 48,
                prompt: 'Utilisez votre empreinte ou saisissez votre code',
                message: 'Code incorrect. 4 essais restants.',
                length: PinService.codeLength,
                filled: 2,
                auxKey: PinAuxKey(icon: Icons.fingerprint, label: 'x', onTap: () {}),
                action: IconButton(onPressed: () {}, icon: const Icon(Icons.logout)),
                footer: const Text('Code oublié ?'),
                onDigit: (_) {},
                onBackspace: () {},
              ),
            ),
          ),
        ));
        final e = tester.takeException();
        final pave = tester.getRect(find.byType(PinKeypad));
        final cases = tester.getRect(find.byType(PinBoxes));
        // ignore: avoid_print
        expect(e, isNull);
        final visible = cases.bottom <= t.height && (pave.left >= cases.right || cases.bottom <= pave.top) && cases.top >= 0;
        expect(visible, isTrue, reason: 'cases masquées');
        // Paysage étroit : les cases ne doivent pas être écrasées par le pavé.
        expect(cases.width, greaterThanOrEqualTo(200));
      });
    }
  }
}
