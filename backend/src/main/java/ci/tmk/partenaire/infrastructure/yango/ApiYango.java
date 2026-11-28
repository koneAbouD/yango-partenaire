package ci.tmk.partenaire.infrastructure.yango;

import java.util.List;
import java.util.Map;

/**
 * Schémas JSON de la Fleet API (noms en snake_case via l'ObjectMapper dédié). Seuls les champs utiles sont
 * déclarés ; les champs inconnus sont ignorés.
 */
final class ApiYango {

    private ApiYango() {
    }

    // --- driver-profiles/list ---

    record RequeteListeProfils(Query query, Fields fields, int limit, int offset, List<Tri> sortOrder) {
    }

    record Query(Park park, String text) {
    }

    record Park(String id, Intervalle updatedAt) {
    }

    record Intervalle(String from, String to) {
    }

    record Fields(List<String> driverProfile, List<String> account, List<String> car, List<String> currentStatus) {
    }

    record Tri(String direction, String field) {
    }

    record ReponseListeProfils(List<ElementProfil> driverProfiles, Integer total, Integer limit, Integer offset) {
    }

    record ElementProfil(DriverProfile driverProfile, List<Account> accounts, CurrentStatus currentStatus, Car car) {
    }

    record DriverProfile(String id, String firstName, String lastName, List<String> phones, String workStatus,
                         String workRuleId, String createdDate, String updatedAt, DriverLicense driverLicense) {
    }

    record DriverLicense(String number, String normalizedNumber) {
    }

    record Account(String id, String balance, String balanceLimit, String currency) {
    }

    record CurrentStatus(String status) {
    }

    record Car(String id, String brand, String model, String number) {
    }

    // --- cars/list ---

    record RequeteVehicules(QueryVehicules query, FieldsVehicules fields, int limit, int offset) {
    }

    record QueryVehicules(ParkVehicules park, String text) {
    }

    record ParkVehicules(String id) {
    }

    record FieldsVehicules(List<String> car) {
    }

    record ReponseVehicules(List<Vehicle> cars, Integer total, Integer limit, Integer offset) {
    }

    record Vehicle(String id, String status, String brand, String model, Integer year, String color, String number) {
    }

    // --- orders/list ---

    record RequeteCommandes(QueryCommandes query, int limit, String cursor) {
    }

    record QueryCommandes(ParkCommandes park) {
    }

    record ParkCommandes(String id, FiltreCommandes order) {
    }

    record FiltreCommandes(Intervalle endedAt) {
    }

    record ReponseCommandes(List<Commande> orders, String cursor) {
    }

    record Commande(String id, String status, String bookedAt, String endedAt, String price, String paymentMethod,
                    String category, DriverRef driverProfile) {
    }

    record DriverRef(String id) {
    }

    // --- transactions/list ---

    record RequeteTransactions(QueryTransactions query, int limit, String cursor) {
    }

    record QueryTransactions(ParkTransactions park) {
    }

    record ParkTransactions(String id, FiltreTransactions transaction) {
    }

    record FiltreTransactions(Intervalle eventAt) {
    }

    record ReponseTransactions(List<Transaction> transactions, String cursor) {
    }

    record Transaction(String id, String eventAt, String categoryId, String amount, String description,
                       String driverProfileId, String orderId) {
    }

    // --- driver-work-rules ---

    record ReponseReglesTravail(List<RegleTravail> rules) {
    }

    record RegleTravail(String id, String name, Boolean isEnabled) {
    }

    // --- transactions/categories/list ---

    record RequeteCategories(QueryCategories query) {
    }

    record QueryCategories(ParkId park) {
    }

    record ParkId(String id) {
    }

    record ReponseCategories(List<Categorie> categories) {
    }

    record Categorie(String id, String name, String groupId, String groupName, Boolean isEnabled) {
    }

    // --- blocked-balance ---

    record ReponseSoldeBloque(String balance, String blockedBalance) {
    }

    // --- transactions v3 ---

    record RequeteTransactionV3(String parkId, String contractorProfileId, String amount, String description,
                                Condition condition, Map<String, Object> data) {
    }

    record Condition(String balanceMin) {
    }

    record ReponseTransactionV3(String id, Integer version, String status, String statusDescription) {
    }

    record ReponseStatutTransaction(String id, Integer latestVersion, VersionInfo versionInfo) {
    }

    record VersionInfo(Integer version, String status, String amount, String statusDescription) {
    }

    // --- contractors/driver-profile ---

    record RequeteCreationProfil(CompteProfil account, OrderProvider orderProvider, Personne person, ProfilEmbauche profile) {
    }

    record CompteProfil(String balanceLimit, String workRuleId, boolean blockOrdersOnBalanceBelowLimit) {
    }

    record OrderProvider(boolean platform, boolean partner) {
    }

    record Personne(NomComplet fullName, Contact contactInfo, Permis driverLicense, Experience driverLicenseExperience) {
    }

    record NomComplet(String firstName, String lastName) {
    }

    record Contact(String phone) {
    }

    record Permis(String country, String number, String issueDate, String expiryDate, String birthDate) {
    }

    record Experience(String totalSinceDate) {
    }

    record ProfilEmbauche(String hireDate) {
    }

    record ReponseCreationProfil(String contractorProfileId) {
    }

    // --- création de véhicule (POST /v2/parks/vehicles/car) ---

    record RequeteCreationVehicule(ProfilParcVehicule parkProfile, LicencesVehicule vehicleLicenses,
                                   SpecificationsVehicule vehicleSpecifications) {
    }

    /** {@code callsign} : indicatif du véhicule dans le parc (ici la plaque) ; {@code status} : {@code working}. */
    record ProfilParcVehicule(String callsign, String status) {
    }

    record LicencesVehicule(String licencePlateNumber) {
    }

    /** {@code color} : valeur de la liste fermée de Yango ; {@code transmission} : {@code mechanical}, {@code automatic}. */
    record SpecificationsVehicule(String brand, String model, String color, int year, String transmission) {
    }

    record ReponseCreationVehicule(String vehicleId) {
    }

    // --- erreurs ---

    record Erreur(String code, String message) {
    }
}
