import 'package:flutter/material.dart';

class AppTheme {
  AppTheme._();

  static ThemeData clair() => ThemeData(
        colorScheme: ColorScheme.fromSeed(seedColor: const Color(0xFFFFCC00)),
        inputDecorationTheme: const InputDecorationTheme(border: OutlineInputBorder()),
      );
}
