import 'package:flutter/material.dart';

class AppTheme {
  AppTheme._();

  /// Application mobile (chauffeurs, prospecteurs) : matière jaune Yango.
  static ThemeData clair() => ThemeData(
        colorScheme: ColorScheme.fromSeed(seedColor: const Color(0xFFFFCC00)),
        inputDecorationTheme: const InputDecorationTheme(border: OutlineInputBorder()),
      );

  /// Jaune Yango : marque et signaux du back-office, jamais la teinte de toute l'interface.
  static const jauneYango = Color(0xFFFFCC00);

  /// Back-office : surfaces neutres, filets fins plutôt qu'ombres, action principale en noir (blanc en sombre),
  /// jaune réservé à la marque et aux sélections, bleu pour les liens et le focus.
  static ThemeData gestion(Brightness luminosite) {
    final sombre = luminosite == Brightness.dark;
    final scheme = sombre
        ? const ColorScheme(
            brightness: Brightness.dark,
            primary: Color(0xFFF2F1EC),
            onPrimary: Color(0xFF1A1A18),
            primaryContainer: Color(0xFF3D3300),
            onPrimaryContainer: Color(0xFFFFE58A),
            secondary: jauneYango,
            onSecondary: Color(0xFF1A1A18),
            secondaryContainer: Color(0xFF3D3300),
            onSecondaryContainer: Color(0xFFFFE58A),
            tertiary: Color(0xFF8AB4F8),
            onTertiary: Color(0xFF0B1F44),
            tertiaryContainer: Color(0xFF1B2F55),
            onTertiaryContainer: Color(0xFFD6E3FB),
            error: Color(0xFFF28B82),
            onError: Color(0xFF3B0A0A),
            errorContainer: Color(0xFF5C1A1A),
            onErrorContainer: Color(0xFFFCDADA),
            surface: Color(0xFF1C1C1A),
            onSurface: Color(0xFFECEBE6),
            onSurfaceVariant: Color(0xFFA3A29B),
            surfaceContainerLowest: Color(0xFF1C1C1A),
            surfaceContainerLow: Color(0xFF181817),
            surfaceContainer: Color(0xFF121211),
            surfaceContainerHigh: Color(0xFF2A2A27),
            surfaceContainerHighest: Color(0xFF33332F),
            outline: Color(0xFF6E6D66),
            outlineVariant: Color(0xFF34332F),
            inverseSurface: Color(0xFFECEBE6),
            onInverseSurface: Color(0xFF1A1A18),
            inversePrimary: Color(0xFF1A1A18),
            shadow: Colors.black,
            scrim: Colors.black,
          )
        : const ColorScheme(
            brightness: Brightness.light,
            primary: Color(0xFF1A1A18),
            onPrimary: Colors.white,
            primaryContainer: Color(0xFFFFF3C4),
            onPrimaryContainer: Color(0xFF4D3D00),
            secondary: jauneYango,
            onSecondary: Color(0xFF1A1A18),
            secondaryContainer: Color(0xFFFFF3C4),
            onSecondaryContainer: Color(0xFF4D3D00),
            tertiary: Color(0xFF2F6FDB),
            onTertiary: Colors.white,
            tertiaryContainer: Color(0xFFE6EEFB),
            onTertiaryContainer: Color(0xFF10356F),
            error: Color(0xFFC62828),
            onError: Colors.white,
            errorContainer: Color(0xFFFCEBEB),
            onErrorContainer: Color(0xFF7A1C1C),
            surface: Colors.white,
            onSurface: Color(0xFF1A1A18),
            onSurfaceVariant: Color(0xFF6B6A64),
            surfaceContainerLowest: Colors.white,
            surfaceContainerLow: Color(0xFFFAFAF8),
            surfaceContainer: Color(0xFFF4F4F1),
            surfaceContainerHigh: Color(0xFFEDEDE9),
            surfaceContainerHighest: Color(0xFFE6E5E0),
            outline: Color(0xFFA8A7A0),
            outlineVariant: Color(0xFFE3E2DC),
            inverseSurface: Color(0xFF2A2A27),
            onInverseSurface: Color(0xFFF2F1EC),
            inversePrimary: Color(0xFFF2F1EC),
            shadow: Colors.black,
            scrim: Colors.black,
          );
    const rayon = 10.0;
    final filet = BorderSide(color: scheme.outlineVariant);
    final formeControle = RoundedRectangleBorder(borderRadius: BorderRadius.circular(rayon));
    const tailleControle = Size(0, 40);
    final base = ThemeData(colorScheme: scheme, useMaterial3: true);
    final texte = base.textTheme.apply(bodyColor: scheme.onSurface, displayColor: scheme.onSurface);
    return base.copyWith(
      scaffoldBackgroundColor: scheme.surfaceContainer,
      canvasColor: scheme.surfaceContainer,
      textTheme: texte.copyWith(
        headlineSmall: texte.headlineSmall?.copyWith(fontWeight: FontWeight.w700, letterSpacing: -0.4),
        titleLarge: texte.titleLarge?.copyWith(fontWeight: FontWeight.w700, letterSpacing: -0.2),
      ),
      splashFactory: InkSparkle.splashFactory,
      hoverColor: scheme.onSurface.withValues(alpha: 0.04),
      focusColor: scheme.tertiary.withValues(alpha: 0.12),
      highlightColor: scheme.onSurface.withValues(alpha: 0.06),
      dividerTheme: DividerThemeData(color: scheme.outlineVariant, thickness: 1, space: 1),
      appBarTheme: AppBarTheme(
        backgroundColor: scheme.surface,
        foregroundColor: scheme.onSurface,
        surfaceTintColor: Colors.transparent,
        elevation: 0,
        scrolledUnderElevation: 0,
        shape: Border(bottom: filet),
        titleTextStyle: texte.titleMedium?.copyWith(fontWeight: FontWeight.w700),
      ),
      cardTheme: CardThemeData(
        color: scheme.surface,
        surfaceTintColor: Colors.transparent,
        elevation: 0,
        margin: EdgeInsets.zero,
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14), side: filet),
      ),
      filledButtonTheme: FilledButtonThemeData(
        style: FilledButton.styleFrom(minimumSize: tailleControle, shape: formeControle, elevation: 0),
      ),
      outlinedButtonTheme: OutlinedButtonThemeData(
        style: OutlinedButton.styleFrom(
          minimumSize: tailleControle,
          shape: formeControle,
          foregroundColor: scheme.onSurface,
          side: BorderSide(color: scheme.outlineVariant),
        ),
      ),
      textButtonTheme: TextButtonThemeData(
        style: TextButton.styleFrom(shape: formeControle, foregroundColor: scheme.onSurface),
      ),
      iconButtonTheme: IconButtonThemeData(
        style: IconButton.styleFrom(shape: formeControle, foregroundColor: scheme.onSurfaceVariant),
      ),
      inputDecorationTheme: InputDecorationTheme(
        filled: true,
        fillColor: scheme.surface,
        isDense: true,
        contentPadding: const EdgeInsets.symmetric(horizontal: 12, vertical: 12),
        border: OutlineInputBorder(borderRadius: BorderRadius.circular(rayon), borderSide: filet),
        enabledBorder: OutlineInputBorder(borderRadius: BorderRadius.circular(rayon), borderSide: filet),
        focusedBorder: OutlineInputBorder(
            borderRadius: BorderRadius.circular(rayon), borderSide: BorderSide(color: scheme.tertiary, width: 1.5)),
      ),
      chipTheme: ChipThemeData(
        shape: formeControle,
        side: filet,
        backgroundColor: scheme.surface,
        selectedColor: scheme.primaryContainer,
      ),
      dialogTheme: DialogThemeData(
        backgroundColor: scheme.surface,
        surfaceTintColor: Colors.transparent,
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16)),
      ),
      bottomSheetTheme: BottomSheetThemeData(
        backgroundColor: scheme.surface,
        surfaceTintColor: Colors.transparent,
        showDragHandle: true,
      ),
      snackBarTheme: SnackBarThemeData(
        behavior: SnackBarBehavior.floating,
        width: 420,
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(rayon)),
      ),
      tooltipTheme: TooltipThemeData(
        waitDuration: const Duration(milliseconds: 400),
        decoration: BoxDecoration(color: scheme.inverseSurface, borderRadius: BorderRadius.circular(6)),
        textStyle: texte.bodySmall?.copyWith(color: scheme.onInverseSurface),
      ),
      navigationBarTheme: NavigationBarThemeData(
        backgroundColor: scheme.surface,
        surfaceTintColor: Colors.transparent,
        indicatorColor: scheme.primaryContainer,
        height: 64,
        labelTextStyle: WidgetStatePropertyAll(texte.labelSmall?.copyWith(fontWeight: FontWeight.w600)),
      ),
      drawerTheme: DrawerThemeData(backgroundColor: scheme.surface, surfaceTintColor: Colors.transparent),
      progressIndicatorTheme: ProgressIndicatorThemeData(color: scheme.onSurface, linearTrackColor: scheme.outlineVariant),
      pageTransitionsTheme: const PageTransitionsTheme(builders: {
        TargetPlatform.android: FadeForwardsPageTransitionsBuilder(),
        TargetPlatform.iOS: CupertinoPageTransitionsBuilder(),
        TargetPlatform.macOS: FadeForwardsPageTransitionsBuilder(),
        TargetPlatform.windows: FadeForwardsPageTransitionsBuilder(),
        TargetPlatform.linux: FadeForwardsPageTransitionsBuilder(),
      }),
    );
  }
}
