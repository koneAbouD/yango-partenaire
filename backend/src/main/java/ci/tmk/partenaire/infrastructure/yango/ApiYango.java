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

    record Query(Park park) {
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

    // --- erreurs ---

    record Erreur(String code, String message) {
    }
}
