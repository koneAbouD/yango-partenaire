package ci.tmk.partenaire.infrastructure.yango;

import java.io.IOException;
import java.net.URI;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import ci.tmk.partenaire.application.domain.chauffeur.IdentiteChauffeurYango;
import ci.tmk.partenaire.application.domain.chauffeur.ModificationChauffeur;
import ci.tmk.partenaire.application.domain.prospection.BoiteVitesses;
import ci.tmk.partenaire.application.domain.prospection.ProfilChauffeurACreer;
import ci.tmk.partenaire.application.domain.prospection.VehiculeACreer;
import ci.tmk.partenaire.application.domain.yango.DetailVehiculeYango;
import ci.tmk.partenaire.application.domain.yango.ModificationVehicule;
import ci.tmk.partenaire.application.domain.yango.CategorieTransactionYango;
import ci.tmk.partenaire.application.domain.yango.CommandeYango;
import ci.tmk.partenaire.application.domain.yango.EcritureSoldeYango;
import ci.tmk.partenaire.application.domain.yango.Page;
import ci.tmk.partenaire.application.domain.yango.PageProfilsChauffeurs;
import ci.tmk.partenaire.application.domain.yango.PageVehiculesParc;
import ci.tmk.partenaire.application.domain.yango.ProfilChauffeurYango;
import ci.tmk.partenaire.application.domain.yango.RegleTravailYango;
import ci.tmk.partenaire.application.domain.yango.RequetePeriode;
import ci.tmk.partenaire.application.domain.yango.RequeteProfilsChauffeurs;
import ci.tmk.partenaire.application.domain.yango.ResultatTransactionYango;
import ci.tmk.partenaire.application.domain.yango.SoldeYango;
import ci.tmk.partenaire.application.domain.yango.StatutTransactionYango;
import ci.tmk.partenaire.application.domain.yango.TransactionParcYango;
import ci.tmk.partenaire.application.domain.yango.VehiculeParcYango;
import ci.tmk.partenaire.application.exception.YangoApiException;
import ci.tmk.partenaire.application.ports.yango.YangoFleetClient;
import ci.tmk.partenaire.infrastructure.config.properties.YangoProperties;
import ci.tmk.partenaire.infrastructure.yango.ApiYango.Account;
import ci.tmk.partenaire.infrastructure.yango.ApiYango.ElementProfil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.core.IntervalFunction;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRequest;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriBuilder;

/**
 * Client HTTP de la Fleet API (section 3.4) : limiteur de débit, disjoncteur, retry avec backoff exponentiel
 * et jitter sur 429/5xx/panne réseau. Une écriture n'est retentée que parce qu'elle porte un jeton
 * d'idempotence ; les POST de lecture ({@code list}) sont sans effet de bord.
 */
class HttpYangoFleetClient implements YangoFleetClient {

    private static final Logger LOG = LoggerFactory.getLogger(HttpYangoFleetClient.class);

    private static final List<String> CHAMPS_PROFIL = List.of(
            "id", "first_name", "last_name", "phones", "work_status", "work_rule_id",
            "created_date", "driver_license");
    private static final List<String> CHAMPS_COMPTE = List.of("id", "balance", "balance_limit", "currency");
    private static final List<String> CHAMPS_VEHICULE = List.of("id", "brand", "model", "number");
    private static final List<String> CHAMPS_STATUT = List.of("status");
    private static final List<String> CHAMPS_VEHICULE_PARC =
            List.of("id", "status", "brand", "model", "year", "color", "number");
    private static final int VEHICULES_PAR_RECHERCHE = 100;
    private static final DateTimeFormatter DATE_SANS_DEUX_POINTS =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss[.SSSSSS][.SSS]XX");

    private final RestClient http;
    private final ObjectMapper mapper;
    private final YangoProperties proprietes;
    private final CircuitBreaker disjoncteur;
    private final RateLimiter limiteur;
    private final Retry retry;

    HttpYangoFleetClient(RestClient http, ObjectMapper mapper, YangoProperties proprietes,
                         CircuitBreaker disjoncteur, RateLimiter limiteur) {
        this.http = http;
        this.mapper = mapper;
        this.proprietes = proprietes;
        this.disjoncteur = disjoncteur;
        this.limiteur = limiteur;
        YangoProperties.Retry conf = proprietes.retry();
        this.retry = Retry.of("yango", RetryConfig.custom()
                .maxAttempts(conf.maxTentatives())
                .intervalFunction(IntervalFunction.ofExponentialRandomBackoff(
                        conf.attenteInitiale(), conf.multiplicateur(), conf.facteurAleatoire()))
                .retryOnException(e -> e instanceof YangoApiException y && y.transitoire())
                .build());
        this.retry.getEventPublisher().onRetry(e -> LOG.info("Nouvel essai Yango n°{} après : {}",
                e.getNumberOfRetryAttempts(), e.getLastThrowable() == null ? "?" : e.getLastThrowable().getMessage()));
    }

    @Override
    public PageProfilsChauffeurs listerProfilsChauffeurs(RequeteProfilsChauffeurs requete) {
        ApiYango.Intervalle majDepuis = requete.majDepuis() == null ? null
                : new ApiYango.Intervalle(requete.majDepuis().toString(), null);
        var corps = new ApiYango.RequeteListeProfils(
                new ApiYango.Query(new ApiYango.Park(proprietes.parkId(), majDepuis), requete.texte()),
                new ApiYango.Fields(CHAMPS_PROFIL, CHAMPS_COMPTE, CHAMPS_VEHICULE, CHAMPS_STATUT),
                requete.limit(), requete.offset(),
                List.of(new ApiYango.Tri("asc", "driver_profile.created_date")));

        ApiYango.ReponseListeProfils reponse = appeler("driver-profiles/list", () -> http.post()
                .uri("/v1/parks/driver-profiles/list")
                .contentType(MediaType.APPLICATION_JSON)
                .body(corps)
                .retrieve()
                .onStatus(s -> !s.is2xxSuccessful(), this::leverErreur)
                .body(ApiYango.ReponseListeProfils.class));

        List<ElementProfil> elements = reponse.driverProfiles() == null ? List.of() : reponse.driverProfiles();
        int total = reponse.total() == null ? elements.size() : reponse.total();
        return new PageProfilsChauffeurs(elements.stream().map(HttpYangoFleetClient::versProfil).toList(), total);
    }

    @Override
    public List<VehiculeParcYango> rechercherVehicules(String texte) {
        var corps = new ApiYango.RequeteVehicules(
                new ApiYango.QueryVehicules(new ApiYango.ParkVehicules(proprietes.parkId()), texte),
                new ApiYango.FieldsVehicules(CHAMPS_VEHICULE_PARC), VEHICULES_PAR_RECHERCHE, 0);
        ApiYango.ReponseVehicules reponse = appeler("cars/list", () -> http.post()
                .uri("/v1/parks/cars/list")
                .contentType(MediaType.APPLICATION_JSON)
                .body(corps)
                .retrieve()
                .onStatus(s -> !s.is2xxSuccessful(), this::leverErreur)
                .body(ApiYango.ReponseVehicules.class));
        List<ApiYango.Vehicle> vehicules = reponse == null || reponse.cars() == null ? List.of() : reponse.cars();
        return vehicules.stream().map(v -> new VehiculeParcYango(v.id(), v.number(), v.brand(), v.model(), v.year(),
                v.color(), v.status())).toList();
    }

    @Override
    public PageVehiculesParc listerVehicules(int limite, int offset) {
        var corps = new ApiYango.RequeteVehicules(
                new ApiYango.QueryVehicules(new ApiYango.ParkVehicules(proprietes.parkId()), null),
                new ApiYango.FieldsVehicules(CHAMPS_VEHICULE_PARC), limite, offset);
        ApiYango.ReponseVehicules reponse = appeler("cars/list", () -> http.post()
                .uri("/v1/parks/cars/list")
                .contentType(MediaType.APPLICATION_JSON)
                .body(corps)
                .retrieve()
                .onStatus(s -> !s.is2xxSuccessful(), this::leverErreur)
                .body(ApiYango.ReponseVehicules.class));
        List<ApiYango.Vehicle> vehicules = reponse == null || reponse.cars() == null ? List.of() : reponse.cars();
        int total = reponse == null || reponse.total() == null ? vehicules.size() : reponse.total();
        return new PageVehiculesParc(vehicules.stream().map(v -> new VehiculeParcYango(v.id(), v.number(), v.brand(),
                v.model(), v.year(), v.color(), v.status())).toList(), total);
    }

    @Override
    public Page<CommandeYango> listerCommandes(RequetePeriode requete) {
        var corps = new ApiYango.RequeteCommandes(
                new ApiYango.QueryCommandes(new ApiYango.ParkCommandes(proprietes.parkId(),
                        new ApiYango.FiltreCommandes(intervalle(requete)))),
                Math.min(requete.limite(), 50), vide(requete.curseur()));
        ApiYango.ReponseCommandes reponse = appeler("orders/list", () -> http.post()
                .uri("/v1/parks/orders/list")
                .contentType(MediaType.APPLICATION_JSON)
                .body(corps)
                .retrieve()
                .onStatus(s -> !s.is2xxSuccessful(), this::leverErreur)
                .body(ApiYango.ReponseCommandes.class));
        List<ApiYango.Commande> commandes = reponse.orders() == null ? List.of() : reponse.orders();
        List<CommandeYango> elements = commandes.stream().map(c -> new CommandeYango(c.id(),
                c.driverProfile() == null ? null : c.driverProfile().id(), c.status(), instant(c.bookedAt()),
                instant(c.endedAt()), MontantYango.depuisYango(c.price()), c.paymentMethod(), c.category())).toList();
        return new Page<>(elements, suivant(reponse.cursor(), elements.size(), corps.limit()));
    }

    @Override
    public Page<TransactionParcYango> listerTransactionsParc(RequetePeriode requete) {
        var corps = new ApiYango.RequeteTransactions(
                new ApiYango.QueryTransactions(new ApiYango.ParkTransactions(proprietes.parkId(),
                        new ApiYango.FiltreTransactions(intervalle(requete)))),
                Math.min(requete.limite(), 1000), vide(requete.curseur()));
        ApiYango.ReponseTransactions reponse = appeler("transactions/list", () -> http.post()
                .uri("/v2/parks/transactions/list")
                .contentType(MediaType.APPLICATION_JSON)
                .body(corps)
                .retrieve()
                .onStatus(s -> !s.is2xxSuccessful(), this::leverErreur)
                .body(ApiYango.ReponseTransactions.class));
        List<ApiYango.Transaction> transactions = reponse.transactions() == null ? List.of() : reponse.transactions();
        List<TransactionParcYango> elements = transactions.stream().map(t -> new TransactionParcYango(t.id(),
                t.driverProfileId(), t.categoryId(), MontantYango.depuisYangoOuZero(t.amount()), instant(t.eventAt()),
                t.orderId(), t.description())).toList();
        return new Page<>(elements, suivant(reponse.cursor(), elements.size(), corps.limit()));
    }

    private static ApiYango.Intervalle intervalle(RequetePeriode requete) {
        return new ApiYango.Intervalle(requete.debut().atOffset(java.time.ZoneOffset.UTC).toString(),
                requete.fin().atOffset(java.time.ZoneOffset.UTC).toString());
    }

    /** Première page : curseur omis (la Fleet API refuse une chaîne vide, longueur minimale 1). */
    private static String vide(String curseur) {
        return curseur == null || curseur.isBlank() ? null : curseur;
    }

    /** Fin de pagination : curseur absent ou page incomplète. */
    private static String suivant(String curseur, int taille, int limite) {
        return curseur == null || curseur.isBlank() || taille < limite ? null : curseur;
    }

    private static java.time.Instant instant(String valeur) {
        OffsetDateTime date = date(valeur);
        return date == null ? null : date.toInstant();
    }

    @Override
    public List<RegleTravailYango> listerReglesTravail() {
        ApiYango.ReponseReglesTravail reponse = appeler("driver-work-rules", () -> http.get()
                .uri(u -> u.path("/v1/parks/driver-work-rules").queryParam("park_id", proprietes.parkId()).build())
                .retrieve()
                .onStatus(s -> !s.is2xxSuccessful(), this::leverErreur)
                .body(ApiYango.ReponseReglesTravail.class));
        if (reponse.rules() == null) {
            return List.of();
        }
        return reponse.rules().stream()
                .map(r -> new RegleTravailYango(r.id(), r.name(), !Boolean.FALSE.equals(r.isEnabled())))
                .toList();
    }

    @Override
    public List<CategorieTransactionYango> listerCategoriesTransactions() {
        var corps = new ApiYango.RequeteCategories(
                new ApiYango.QueryCategories(new ApiYango.ParkId(proprietes.parkId())));
        ApiYango.ReponseCategories reponse = appeler("transactions/categories/list", () -> http.post()
                .uri("/v2/parks/transactions/categories/list")
                .contentType(MediaType.APPLICATION_JSON)
                .body(corps)
                .retrieve()
                .onStatus(s -> !s.is2xxSuccessful(), this::leverErreur)
                .body(ApiYango.ReponseCategories.class));
        if (reponse.categories() == null) {
            return List.of();
        }
        return reponse.categories().stream()
                .map(c -> new CategorieTransactionYango(c.id(), c.name(), c.groupName(),
                        !Boolean.FALSE.equals(c.isEnabled())))
                .toList();
    }

    @Override
    public SoldeYango lireSolde(String yangoDriverId) {
        ApiYango.ReponseSoldeBloque reponse = appeler("blocked-balance", () -> http.get()
                .uri(u -> u.path("/v1/parks/contractors/blocked-balance")
                        .queryParam("contractor_id", yangoDriverId).build())
                .header("X-Park-ID", proprietes.parkId())
                .retrieve()
                .onStatus(s -> !s.is2xxSuccessful(), this::leverErreur)
                .body(ApiYango.ReponseSoldeBloque.class));
        return new SoldeYango(MontantYango.depuisYangoOuZero(reponse.balance()),
                MontantYango.depuisYangoOuZero(reponse.blockedBalance()));
    }

    @Override
    public ResultatTransactionYango ecrireSurSolde(EcritureSoldeYango ecriture, String jetonIdempotence) {
        if (jetonIdempotence == null || jetonIdempotence.length() < 16 || jetonIdempotence.length() > 64) {
            throw new IllegalArgumentException("Jeton d'idempotence obligatoire (16 à 64 caractères)");
        }
        var corps = new ApiYango.RequeteTransactionV3(
                proprietes.parkId(),
                ecriture.yangoDriverId(),
                MontantYango.versYango(ecriture.montant()),
                tronquer(ecriture.description(), 256),
                ecriture.soldeMinimum() == null ? null
                        : new ApiYango.Condition(MontantYango.versYango(ecriture.soldeMinimum())),
                donnees(ecriture));

        ApiYango.ReponseTransactionV3 reponse = appeler("transactions v3", () -> http.post()
                .uri("/v3/parks/driver-profiles/transactions")
                .header("X-Idempotency-Token", jetonIdempotence)
                .contentType(MediaType.APPLICATION_JSON)
                .body(corps)
                .retrieve()
                .onStatus(s -> !s.is2xxSuccessful(), this::leverErreur)
                .body(ApiYango.ReponseTransactionV3.class));
        return new ResultatTransactionYango(reponse.id(), reponse.version() == null ? 1 : reponse.version(),
                StatutTransactionYango.depuisApi(reponse.status()), reponse.statusDescription());
    }

    @Override
    public String creerProfilChauffeur(ProfilChauffeurACreer p, String jetonIdempotence) {
        exigerJeton(jetonIdempotence);
        var corps = new ApiYango.RequeteCreationProfil(
                p.workRuleId() == null || p.workRuleId().isBlank() ? null
                        : new ApiYango.CompteProfil(p.limiteSolde(), p.workRuleId(), true),
                new ApiYango.OrderProvider(true, true),
                new ApiYango.Personne(new ApiYango.NomComplet(p.prenom(), p.nom()), new ApiYango.Contact(p.telephone()),
                        new ApiYango.Permis(p.permisPays(), p.numeroPermis(), jour(p.permisDelivreLe()),
                                jour(p.permisExpireLe()), jour(p.dateNaissance())),
                        p.conduitDepuis() == null ? null : new ApiYango.Experience(jour(p.conduitDepuis()))),
                new ApiYango.ProfilEmbauche(jour(p.dateEmbauche())));
        ApiYango.ReponseCreationProfil reponse = appeler("contractors/driver-profile", () -> http.post()
                .uri("/v2/parks/contractors/driver-profile")
                .header("X-Idempotency-Token", jetonIdempotence)
                .header("X-Park-ID", proprietes.parkId())
                .contentType(MediaType.APPLICATION_JSON)
                .body(corps)
                .retrieve()
                .onStatus(s -> !s.is2xxSuccessful(), this::leverErreur)
                .body(ApiYango.ReponseCreationProfil.class));
        if (reponse == null || reponse.contractorProfileId() == null) {
            throw new YangoApiException(200, "REPONSE_INVALIDE", "Création de profil sans contractor_profile_id");
        }
        return reponse.contractorProfileId();
    }

    @Override
    public String creerVehicule(VehiculeACreer v, String jetonIdempotence) {
        exigerJeton(jetonIdempotence);
        var corps = new ApiYango.RequeteCreationVehicule(
                new ApiYango.ProfilParcVehicule(v.immatriculation(), "working"),
                new ApiYango.LicencesVehicule(v.immatriculation()),
                new ApiYango.SpecificationsVehicule(v.marque(), v.modele(), CouleursYango.versYango(v.couleur()),
                        v.annee(), v.boite() == BoiteVitesses.AUTOMATIQUE ? "automatic" : "mechanical"));
        ApiYango.ReponseCreationVehicule reponse = appeler("vehicles/car", () -> http.post()
                .uri("/v2/parks/vehicles/car")
                .header("X-Idempotency-Token", jetonIdempotence)
                .header("X-Park-ID", proprietes.parkId())
                .contentType(MediaType.APPLICATION_JSON)
                .body(corps)
                .retrieve()
                .onStatus(s -> !s.is2xxSuccessful(), this::leverErreur)
                .body(ApiYango.ReponseCreationVehicule.class));
        if (reponse == null || reponse.vehicleId() == null) {
            throw new YangoApiException(200, "REPONSE_INVALIDE", "Création de véhicule sans vehicle_id");
        }
        return reponse.vehicleId();
    }

    @Override
    public DetailVehiculeYango lireVehicule(String yangoCarId) {
        ObjectNode corps = lireVehiculeComplet(yangoCarId);
        JsonNode parc = corps.path("park_profile");
        JsonNode licences = corps.path("vehicle_licenses");
        JsonNode specs = corps.path("vehicle_specifications");
        String couleur = specs.path("color").asText(null);
        String boite = specs.path("transmission").asText(null);
        return new DetailVehiculeYango(yangoCarId, licences.path("licence_plate_number").asText(null),
                specs.path("brand").asText(null), specs.path("model").asText(null),
                specs.path("year").isNumber() ? specs.path("year").asInt() : null,
                CouleursYango.depuisYango(couleur), couleur,
                "automatic".equals(boite) ? BoiteVitesses.AUTOMATIQUE
                        : "mechanical".equals(boite) ? BoiteVitesses.MANUELLE : null,
                parc.path("status").asText(null), parc.path("callsign").asText(null));
    }

    @Override
    public void modifierVehicule(String yangoCarId, ModificationVehicule m) {
        if (m.vide()) {
            return;
        }
        ObjectNode corps = lireVehiculeComplet(yangoCarId);
        ObjectNode specs = bloc(corps, "vehicle_specifications");
        remplacer(specs, "brand", m.marque());
        remplacer(specs, "model", m.modele());
        if (m.annee() != null) {
            specs.put("year", m.annee());
        }
        if (m.couleur() != null) {
            specs.put("color", CouleursYango.versYango(m.couleur()));
        }
        if (m.boite() != null) {
            specs.put("transmission", m.boite() == BoiteVitesses.AUTOMATIQUE ? "automatic" : "mechanical");
        }
        remplacer(bloc(corps, "vehicle_licenses"), "licence_plate_number", m.immatriculation());
        remplacer(bloc(corps, "park_profile"), "status", m.statut());
        appeler("vehicles/car (modification)", () -> http.put()
                .uri(u -> u.path("/v2/parks/vehicles/car").queryParam("vehicle_id", yangoCarId).build())
                .header("X-Park-ID", proprietes.parkId())
                .contentType(MediaType.APPLICATION_JSON)
                .body(corps)
                .retrieve()
                .onStatus(s -> !s.is2xxSuccessful(), this::leverErreur)
                .toBodilessEntity());
    }

    /** {@code GET /v2/parks/vehicles/car} : le corps complet, seul que le {@code PUT} accepte. */
    private ObjectNode lireVehiculeComplet(String yangoCarId) {
        JsonNode vehicule = appeler("vehicles/car (lecture)", () -> http.get()
                .uri(u -> u.path("/v2/parks/vehicles/car").queryParam("vehicle_id", yangoCarId).build())
                .header("X-Park-ID", proprietes.parkId())
                .retrieve()
                .onStatus(s -> !s.is2xxSuccessful(), this::leverErreur)
                .body(JsonNode.class));
        if (!(vehicule instanceof ObjectNode corps)) {
            throw new YangoApiException(200, "REPONSE_INVALIDE", "Véhicule Yango illisible");
        }
        return corps;
    }

    @Override
    public void detacherVehicule(String yangoDriverId, String yangoCarId) {
        appeler("car-bindings (détacher)", () -> http.delete()
                .uri(u -> liaison(u, yangoDriverId, yangoCarId))
                .retrieve()
                .onStatus(s -> !s.is2xxSuccessful(), this::leverErreur)
                .toBodilessEntity());
    }

    @Override
    public void lierVehicule(String yangoDriverId, String yangoCarId) {
        appeler("car-bindings (lier)", () -> http.put()
                .uri(u -> liaison(u, yangoDriverId, yangoCarId))
                .retrieve()
                .onStatus(s -> !s.is2xxSuccessful(), this::leverErreur)
                .toBodilessEntity());
    }

    /** Paramètres de {@code car-bindings} : liaison et détachement sont idempotents, donc rejouables. */
    private URI liaison(UriBuilder u, String yangoDriverId, String yangoCarId) {
        return u.path("/v1/parks/driver-profiles/car-bindings")
                .queryParam("park_id", proprietes.parkId())
                .queryParam("driver_profile_id", yangoDriverId)
                .queryParam("car_id", yangoCarId)
                .build();
    }

    @Override
    public void changerRegleTravail(String yangoDriverId, String workRuleId) {
        ObjectNode corps = lireProfilComplet(yangoDriverId);
        if (!(corps.get("account") instanceof ObjectNode compte)) {
            throw new YangoApiException(200, "REPONSE_INVALIDE", "Profil Yango sans bloc account");
        }
        if (workRuleId.equals(compte.path("work_rule_id").asText(null))) {
            return;
        }
        compte.put("work_rule_id", workRuleId);
        ecrireProfilComplet(yangoDriverId, corps);
    }

    @Override
    public void modifierProfilChauffeur(String yangoDriverId, ModificationChauffeur m) {
        if (m.vide()) {
            return;
        }
        ObjectNode corps = lireProfilComplet(yangoDriverId);
        ObjectNode personne = bloc(corps, "person");
        ObjectNode nomComplet = bloc(personne, "full_name");
        remplacer(nomComplet, "first_name", m.prenom());
        remplacer(nomComplet, "last_name", m.nom());
        if (m.telephone() != null) {
            bloc(personne, "contact_info").put("phone", m.telephone());
        }
        if (m.numeroPermis() != null || m.permisPays() != null || m.permisDelivreLe() != null
                || m.permisExpireLe() != null || m.dateNaissance() != null) {
            ObjectNode permis = bloc(personne, "driver_license");
            remplacer(permis, "number", m.numeroPermis());
            remplacer(permis, "country", m.permisPays());
            remplacer(permis, "issue_date", jour(m.permisDelivreLe()));
            remplacer(permis, "expiry_date", jour(m.permisExpireLe()));
            remplacer(permis, "birth_date", jour(m.dateNaissance()));
        }
        if (m.conduitDepuis() != null) {
            bloc(personne, "driver_license_experience").put("total_since_date", jour(m.conduitDepuis()));
        }
        ecrireProfilComplet(yangoDriverId, corps);
    }

    @Override
    public IdentiteChauffeurYango lireIdentiteChauffeur(String yangoDriverId) {
        JsonNode personne = lireProfilComplet(yangoDriverId).path("person");
        JsonNode nom = personne.path("full_name");
        JsonNode permis = personne.path("driver_license");
        return new IdentiteChauffeurYango(nom.path("first_name").asText(null), nom.path("last_name").asText(null),
                personne.path("contact_info").path("phone").asText(null), permis.path("number").asText(null),
                permis.path("country").asText(null), jourLu(permis.path("issue_date")),
                jourLu(permis.path("expiry_date")), jourLu(permis.path("birth_date")),
                jourLu(personne.path("driver_license_experience").path("total_since_date")));
    }

    /** « 2020-01-15 » ou « 2020-01-15T00:00:00+0000 » → la date ; absente ou illisible → {@code null}. */
    private static java.time.LocalDate jourLu(JsonNode noeud) {
        String texte = noeud.asText(null);
        if (texte == null || texte.length() < 10) {
            return null;
        }
        try {
            return java.time.LocalDate.parse(texte.substring(0, 10));
        } catch (java.time.format.DateTimeParseException e) {
            return null;
        }
    }

    /** {@code GET /v2/parks/contractors/driver-profile} : le profil complet, seul corps que le {@code PUT} accepte. */
    private ObjectNode lireProfilComplet(String yangoDriverId) {
        JsonNode profil = appeler("contractors/driver-profile (lecture)", () -> http.get()
                .uri(u -> u.path("/v2/parks/contractors/driver-profile")
                        .queryParam("contractor_profile_id", yangoDriverId).build())
                .header("X-Park-ID", proprietes.parkId())
                .retrieve()
                .onStatus(s -> !s.is2xxSuccessful(), this::leverErreur)
                .body(JsonNode.class));
        if (!(profil instanceof ObjectNode corps)) {
            throw new YangoApiException(200, "REPONSE_INVALIDE", "Profil Yango illisible");
        }
        return corps;
    }

    /** Le PUT est idempotent (même corps = même état) : il peut être retenté sans jeton. */
    private void ecrireProfilComplet(String yangoDriverId, ObjectNode corps) {
        appeler("contractors/driver-profile (modification)", () -> http.put()
                .uri(u -> u.path("/v2/parks/contractors/driver-profile")
                        .queryParam("contractor_profile_id", yangoDriverId).build())
                .header("X-Park-ID", proprietes.parkId())
                .contentType(MediaType.APPLICATION_JSON)
                .body(corps)
                .retrieve()
                .onStatus(s -> !s.is2xxSuccessful(), this::leverErreur)
                .toBodilessEntity());
    }

    private static ObjectNode bloc(ObjectNode parent, String nom) {
        return parent.get(nom) instanceof ObjectNode existant ? existant : parent.putObject(nom);
    }

    private static void remplacer(ObjectNode noeud, String champ, String valeur) {
        if (valeur != null) {
            noeud.put(champ, valeur);
        }
    }

    private static String jour(java.time.LocalDate date) {
        return date == null ? null : date.toString();
    }

    private static void exigerJeton(String jetonIdempotence) {
        if (jetonIdempotence == null || jetonIdempotence.length() < 16 || jetonIdempotence.length() > 64) {
            throw new IllegalArgumentException("Jeton d'idempotence obligatoire (16 à 64 caractères)");
        }
    }

    @Override
    public ResultatTransactionYango statutTransaction(String yangoDriverId, String transactionId, int version) {
        ApiYango.ReponseStatutTransaction reponse = appeler("transactions/status", () -> http.get()
                .uri(u -> u.path("/v3/parks/driver-profiles/transactions/status")
                        .queryParam("park_id", proprietes.parkId())
                        .queryParam("contractor_profile_id", yangoDriverId)
                        .queryParam("id", transactionId)
                        .queryParam("version", version)
                        .build())
                .retrieve()
                .onStatus(s -> !s.is2xxSuccessful(), this::leverErreur)
                .body(ApiYango.ReponseStatutTransaction.class));
        ApiYango.VersionInfo info = reponse.versionInfo();
        if (info == null || info.status() == null) {
            throw new YangoApiException(200, "STATUT_ABSENT", "Réponse de statut sans version_info");
        }
        return new ResultatTransactionYango(reponse.id(), info.version() == null ? version : info.version(),
                StatutTransactionYango.depuisApi(info.status()), info.statusDescription());
    }

    private <T> T appeler(String operation, Supplier<T> appel) {
        Supplier<T> protege = RateLimiter.decorateSupplier(limiteur, () -> {
            try {
                return appel.get();
            } catch (ResourceAccessException e) {
                throw new YangoApiException("Yango injoignable (" + operation + ") : " + e.getMessage(), e);
            }
        });
        protege = CircuitBreaker.decorateSupplier(disjoncteur, protege);
        protege = Retry.decorateSupplier(retry, protege);
        try {
            return protege.get();
        } catch (CallNotPermittedException e) {
            throw new YangoApiException("Disjoncteur Yango ouvert : appel " + operation + " différé", e);
        } catch (RequestNotPermitted e) {
            throw new YangoApiException(429, "LIMITE_LOCALE", "Limite de débit locale atteinte (" + operation + ")");
        }
    }

    private void leverErreur(HttpRequest requete, ClientHttpResponse reponse) throws IOException {
        int statut = reponse.getStatusCode().value();
        if (reponse.getStatusCode().is3xxRedirection()) {
            String cible = reponse.getHeaders().getFirst(HttpHeaders.LOCATION);
            LOG.error("Yango a déplacé {} {} vers {} : mettre à jour le client", requete.getMethod(),
                    requete.getURI().getPath(), cible);
            throw new YangoApiException(statut, "URL_DEPLACEE", "Ressource Yango déplacée vers " + cible);
        }
        ApiYango.Erreur erreur = lireErreur(reponse);
        String message = erreur.message() != null ? erreur.message() : "Erreur Yango HTTP " + statut;
        if (statut == 403) {
            message = "Droits insuffisants sur la Fleet API : " + message;
        }
        LOG.warn("Erreur Yango {} sur {} {} : {}", statut, requete.getMethod(), requete.getURI().getPath(), message);
        throw new YangoApiException(statut, erreur.code() != null ? erreur.code() : "HTTP_" + statut, message);
    }

    private ApiYango.Erreur lireErreur(ClientHttpResponse reponse) {
        try {
            byte[] corps = reponse.getBody().readAllBytes();
            if (corps.length == 0) {
                return new ApiYango.Erreur(null, null);
            }
            return mapper.readValue(corps, ApiYango.Erreur.class);
        } catch (IOException | RuntimeException e) {
            return new ApiYango.Erreur(null, null);
        }
    }

    private static Map<String, Object> donnees(EcritureSoldeYango ecriture) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("kind", ecriture.nature().kind());
        switch (ecriture.nature()) {
            case TOPUP -> data.put("fee_amount", "0");
            case OTHER -> data.put("reason", ecriture.description() == null ? "Retenue partenaire"
                    : tronquer(ecriture.description(), 1000));
            case REFERAL -> {
                EcritureSoldeYango.Parrainage p = ecriture.parrainage();
                data.put("parent_driver_id", p.parentDriverId());
                data.put("child_driver_id", p.childDriverId());
                if (p.nombreCommandesRequis() != null) {
                    data.put("required_orders_count", p.nombreCommandesRequis());
                }
            }
            case BONUS -> {
                // Pas de champ obligatoire en dehors de kind.
            }
        }
        return data;
    }

    private static ProfilChauffeurYango versProfil(ElementProfil element) {
        ApiYango.DriverProfile p = element.driverProfile();
        Account compte = element.accounts() == null || element.accounts().isEmpty() ? null : element.accounts().getFirst();
        ApiYango.Car car = element.car();
        return new ProfilChauffeurYango(
                p.id(),
                p.firstName(),
                p.lastName(),
                p.phones() == null ? List.of() : p.phones(),
                p.driverLicense() == null ? null : p.driverLicense().normalizedNumber(),
                p.workStatus(),
                element.currentStatus() == null ? null : element.currentStatus().status(),
                p.workRuleId(),
                compte == null ? null : MontantYango.depuisYango(compte.balance()),
                compte == null ? null : MontantYango.depuisYango(compte.balanceLimit()),
                date(p.createdDate()),
                date(p.updatedAt()),
                car == null || car.id() == null ? null
                        : new ProfilChauffeurYango.VehiculeYango(car.id(), car.number(), car.brand(), car.model()));
    }

    /** Accepte ISO 8601 strict et la variante sans « : » dans le décalage ({@code +0000}). */
    static OffsetDateTime date(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return null;
        }
        try {
            return OffsetDateTime.parse(valeur);
        } catch (DateTimeParseException e) {
            try {
                return OffsetDateTime.parse(valeur, DATE_SANS_DEUX_POINTS);
            } catch (DateTimeParseException e2) {
                LOG.warn("Date Yango illisible ignorée : {}", valeur);
                return null;
            }
        }
    }

    private static String tronquer(String texte, int max) {
        if (texte == null || texte.isBlank()) {
            return null;
        }
        return texte.length() <= max ? texte : texte.substring(0, max);
    }
}
