import java.util.Properties

plugins {
    id("com.android.application")
    id("kotlin-android")
    // The Flutter Gradle Plugin must be applied after the Android and Kotlin Gradle plugins.
    id("dev.flutter.flutter-gradle-plugin")
}

// Notifications push : google-services.json se télécharge depuis la console Firebase (application ci.tmk.partenaire).
// Sans lui, l'application se construit quand même ; seules les notifications push sont inactives.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

// Signature de publication (ADR 0035) : android/key.properties, hors dépôt (modèle : key.properties.example).
// storeFile accepte un chemin absolu ou relatif au dossier android/.
val proprietesCle = Properties().apply {
    val fichier = rootProject.file("key.properties")
    if (fichier.exists()) fichier.inputStream().use { load(it) }
}
val cleDePublication = proprietesCle.getProperty("storeFile") != null

android {
    namespace = "ci.tmk.partenaire.partenaire"
    compileSdk = flutter.compileSdkVersion
    ndkVersion = flutter.ndkVersion

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = JavaVersion.VERSION_17.toString()
    }

    defaultConfig {
        // Identifiant Google Play : définitif après le premier envoi, ne jamais le changer.
        applicationId = "ci.tmk.partenaire"
        // versionCode / versionName : `version: x.y.z+N` de pubspec.yaml (N augmente à chaque envoi).
        minSdk = flutter.minSdkVersion
        targetSdk = flutter.targetSdkVersion
        versionCode = flutter.versionCode
        versionName = flutter.versionName
    }

    signingConfigs {
        if (cleDePublication) {
            create("release") {
                storeFile = rootProject.file(proprietesCle.getProperty("storeFile"))
                storePassword = proprietesCle.getProperty("storePassword")
                keyAlias = proprietesCle.getProperty("keyAlias")
                keyPassword = proprietesCle.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // Sans key.properties, clé debug : `flutter run --release` reste possible, mais Google Play refuse
            // l'AAB (construire_aab.sh exige la clé).
            signingConfig = signingConfigs.getByName(if (cleDePublication) "release" else "debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
}

flutter {
    source = "../.."
}
