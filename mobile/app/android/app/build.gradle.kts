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

    // Une application par public (ADR 0039), chacune avec son point d'entrée Dart :
    //   flutter build … --flavor chauffeur -t lib/main_chauffeur.dart
    // Identifiants Google Play : définitifs après le premier envoi, ne jamais les changer.
    flavorDimensions += "public"
    productFlavors {
        create("chauffeur") {
            dimension = "public"
            applicationId = "ci.tmk.partenaire"
            manifestPlaceholders["nomApplication"] = "Partenaire TMK"
        }
        create("prospecteur") {
            dimension = "public"
            applicationId = "ci.tmk.partenaire.prospecteur"
            manifestPlaceholders["nomApplication"] = "TMK Prospecteur"
        }
    }

    // APK distribué directement (construire_apk.sh, `-P apkCompact=true`) : bibliothèques natives compressées, fichier
    // environ deux fois plus petit à télécharger ; Android les décompresse à l'installation. Inutile pour l'AAB, que
    // Google Play compresse déjà.
    packaging {
        jniLibs.useLegacyPackaging = project.findProperty("apkCompact") == "true"
    }

    // Application en français seulement : les textes des bibliothèques Android dans les autres langues sont retirés.
    androidResources {
        localeFilters += "fr"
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

// Seul le chauffeur reçoit des notifications push : l'application prospecteur n'est pas déclarée dans Firebase.
tasks.matching { it.name.startsWith("processProspecteur") && it.name.endsWith("GoogleServices") }.configureEach {
    enabled = false
}

// `flutter run` sans `--flavor` (bouton d'un IDE) : l'outil Flutter cherche app-debug.apk, que les variantes ne produisent
// pas (« Gradle build failed to produce an .apk file »). En debug, l'application chauffeur est alors construite seule et
// posée sous ce nom. En release, la variante reste obligatoire.
if (gradle.startParameter.taskNames.any { it.substringAfterLast(":") == "assembleDebug" }) {
    androidComponents.beforeVariants(androidComponents.selector().withFlavor("public" to "prospecteur")) {
        it.enable = false
    }
    val dossierApk = layout.buildDirectory.dir("outputs/flutter-apk")
    tasks.matching { it.name == "assembleDebug" }.configureEach {
        doLast {
            val dossier = dossierApk.get().asFile
            dossier.resolve("app-chauffeur-debug.apk").copyTo(dossier.resolve("app-debug.apk"), overwrite = true)
        }
    }
}

flutter {
    source = "../.."
}
