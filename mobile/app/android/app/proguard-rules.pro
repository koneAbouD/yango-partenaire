# Règles R8 de l'application (ADR 0035). Flutter et les plugins fournissent déjà les leurs ;
# ajouter ici uniquement ce qu'un plantage de build release révèle.

# Flutter référence les classes Play Core (composants différés) sans les embarquer.
-dontwarn com.google.android.play.core.**
