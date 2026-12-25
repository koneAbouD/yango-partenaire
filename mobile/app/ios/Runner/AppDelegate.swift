import Flutter
import UIKit

@main
@objc class AppDelegate: FlutterAppDelegate, FlutterImplicitEngineDelegate {
  override func application(
    _ application: UIApplication,
    didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]?
  ) -> Bool {
    return super.application(application, didFinishLaunchingWithOptions: launchOptions)
  }

  func didInitializeImplicitFlutterEngine(_ engineBridge: FlutterImplicitEngineBridge) {
    GeneratedPluginRegistrant.register(with: engineBridge.pluginRegistry)
    // Réparation guidée de Yango Pro (ADR 0038) : iOS ne permet que d'ouvrir l'App Store, qui propose aussi de lancer
    // l'application.
    let canal = FlutterMethodChannel(
      name: "ci.tmk.partenaire/yango_pro", binaryMessenger: engineBridge.applicationRegistrar.messenger())
    canal.setMethodCallHandler { appel, reponse in
      switch appel.method {
      case "etat":
        reponse(["installe": true, "marque": "Apple"])
      case "ouvrir", "ouvrirMagasin":
        UIApplication.shared.open(URL(string: "https://apps.apple.com/ci/app/id1561369989")!) { reponse($0) }
      default:
        reponse(FlutterMethodNotImplemented)
      }
    }
  }
}
