package ci.tmk.partenaire.infrastructure.config;

import java.time.Clock;
import java.util.List;

import ci.tmk.partenaire.application.domain.chauffeur.ParametresChangementNumero;
import ci.tmk.partenaire.application.domain.auth.ParametresAuthentification;
import ci.tmk.partenaire.application.domain.auth.ParametresConnexion;
import ci.tmk.partenaire.application.ports.auth.EmpreinteOtp;
import ci.tmk.partenaire.application.ports.auth.EnvoyeurOtp;
import ci.tmk.partenaire.application.ports.auth.KeycloakAdminPort;
import ci.tmk.partenaire.application.ports.auth.KeycloakAuthPort;
import ci.tmk.partenaire.application.ports.persistence.ChangementNumeroRepository;
import ci.tmk.partenaire.application.ports.persistence.CodeOtpRepository;
import ci.tmk.partenaire.application.ports.persistence.TentativeConnexionRepository;
import ci.tmk.partenaire.application.ports.persistence.ValidationConnexionRepository;
import ci.tmk.partenaire.application.ports.persistence.CompteMobileRepository;
import ci.tmk.partenaire.application.usecases.auth.ConnecterParTelephoneUseCase;
import ci.tmk.partenaire.application.usecases.auth.ConnecterUseCase;
import ci.tmk.partenaire.application.usecases.auth.DeconnecterUseCase;
import ci.tmk.partenaire.application.usecases.auth.GererSessionsAppareilUseCase;
import ci.tmk.partenaire.application.usecases.auth.RouvrirSessionAppareilUseCase;
import ci.tmk.partenaire.application.ports.persistence.SessionAppareilRepository;
import ci.tmk.partenaire.application.usecases.auth.DefinirMotDePasseUseCase;
import ci.tmk.partenaire.application.usecases.auth.DemanderCodeOtpUseCase;
import ci.tmk.partenaire.application.usecases.auth.DemanderReinitialisationUseCase;
import ci.tmk.partenaire.application.usecases.auth.RafraichirJetonsUseCase;
import ci.tmk.partenaire.application.usecases.auth.SuivreDemandeConnexionUseCase;
import ci.tmk.partenaire.application.usecases.auth.ValiderConnexionUseCase;
import ci.tmk.partenaire.application.usecases.auth.VerifierCodeOtpUseCase;
import ci.tmk.partenaire.infrastructure.config.properties.AuthentificationProperties;
import ci.tmk.partenaire.infrastructure.config.properties.ChangementNumeroProperties;
import ci.tmk.partenaire.infrastructure.config.properties.ChangementVehiculeProperties;
import ci.tmk.partenaire.infrastructure.config.properties.ConnexionProperties;
import ci.tmk.partenaire.application.domain.fidelite.ParametresFidelite;
import ci.tmk.partenaire.application.ports.persistence.FideliteRepository;
import ci.tmk.partenaire.application.ports.persistence.PointsRepository;
import ci.tmk.partenaire.application.ports.persistence.PromotionRepository;
import ci.tmk.partenaire.application.ports.persistence.RecompenseRepository;
import ci.tmk.partenaire.application.ports.validation.ValidateurSchema;
import ci.tmk.partenaire.application.services.AccesNumeroService;
import ci.tmk.partenaire.application.services.AlertesCompteService;
import ci.tmk.partenaire.application.services.RecompenseService;
import ci.tmk.partenaire.application.usecases.fidelite.CalculerCashbackUseCase;
import ci.tmk.partenaire.application.usecases.fidelite.CrediterPointsUseCase;
import ci.tmk.partenaire.application.usecases.fidelite.EchangerPointsUseCase;
import ci.tmk.partenaire.application.usecases.fidelite.EvaluerPromotionsUseCase;
import ci.tmk.partenaire.application.usecases.fidelite.GererNiveauxUseCase;
import ci.tmk.partenaire.application.usecases.fidelite.GererOffreBienvenueUseCase;
import ci.tmk.partenaire.application.usecases.fidelite.GererParrainageUseCase;
import ci.tmk.partenaire.application.usecases.fidelite.GererPromotionsUseCase;
import ci.tmk.partenaire.application.usecases.fidelite.GererRecompensesUseCase;
import ci.tmk.partenaire.application.usecases.fidelite.GetFideliteChauffeurUseCase;
import ci.tmk.partenaire.application.usecases.fidelite.RecalculerNiveauxUseCase;
import ci.tmk.partenaire.infrastructure.config.properties.FideliteProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import ci.tmk.partenaire.application.domain.credit.ParametresCredit;
import ci.tmk.partenaire.application.domain.notification.ParametresNotification;
import ci.tmk.partenaire.application.domain.yango.ParametresOutbox;
import ci.tmk.partenaire.application.domain.yango.ParametresSynchronisation;
import ci.tmk.partenaire.application.ports.event.EvenementPublisher;
import ci.tmk.partenaire.application.ports.notification.EnvoyeurCanal;
import ci.tmk.partenaire.application.ports.persistence.ActiviteRepository;
import ci.tmk.partenaire.application.ports.persistence.AuditRepository;
import ci.tmk.partenaire.application.ports.persistence.AvanceRepository;
import ci.tmk.partenaire.application.ports.persistence.ChauffeurRepository;
import ci.tmk.partenaire.application.ports.persistence.EcheanceRepository;
import ci.tmk.partenaire.application.ports.persistence.IndicateursCreditRepository;
import ci.tmk.partenaire.application.ports.persistence.JournalRepository;
import ci.tmk.partenaire.application.ports.persistence.NiveauFideliteRepository;
import ci.tmk.partenaire.application.ports.persistence.NotificationRepository;
import ci.tmk.partenaire.application.ports.persistence.OperationYangoRepository;
import ci.tmk.partenaire.application.ports.persistence.ReferentielYangoRepository;
import ci.tmk.partenaire.application.ports.persistence.RemboursementRepository;
import ci.tmk.partenaire.application.ports.persistence.RetenueRepository;
import ci.tmk.partenaire.application.ports.persistence.SyncEtatRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import ci.tmk.partenaire.application.ports.yango.YangoFleetClient;
import ci.tmk.partenaire.application.services.EncaissementService;
import ci.tmk.partenaire.application.services.JournalComptableService;
import ci.tmk.partenaire.application.services.NotificationService;
import ci.tmk.partenaire.application.services.OuvertureSessionMobileService;
import ci.tmk.partenaire.application.services.OperationYangoService;
import ci.tmk.partenaire.application.services.RechercheVehiculeService;
import ci.tmk.partenaire.application.services.PolitiqueCreditService;
import ci.tmk.partenaire.application.services.ValidationAvanceService;
import ci.tmk.partenaire.application.usecases.activite.GetActiviteUseCase;
import ci.tmk.partenaire.application.usecases.activite.SynchroniserActiviteUseCase;
import ci.tmk.partenaire.application.usecases.chauffeur.ChangerVehiculeUseCase;
import ci.tmk.partenaire.application.usecases.chauffeur.ConsulterVehiculeUseCase;
import ci.tmk.partenaire.application.usecases.chauffeur.DemanderChangementNumeroUseCase;
import ci.tmk.partenaire.application.usecases.chauffeur.LireIdentiteChauffeurUseCase;
import ci.tmk.partenaire.application.usecases.chauffeur.ModifierVehiculeUseCase;
import ci.tmk.partenaire.application.usecases.chauffeur.GetChauffeursUseCase;
import ci.tmk.partenaire.application.usecases.chauffeur.ModifierParametresCreditUseCase;
import ci.tmk.partenaire.application.usecases.chauffeur.SynchroniserChauffeursUseCase;
import ci.tmk.partenaire.application.usecases.comptabilite.ControlerProjectionUseCase;
import ci.tmk.partenaire.application.usecases.credit.AnnulerAvanceUseCase;
import ci.tmk.partenaire.application.usecases.credit.DemanderAvanceUseCase;
import ci.tmk.partenaire.application.usecases.credit.ExecuterRetenueAutomatiqueUseCase;
import ci.tmk.partenaire.application.usecases.credit.GetAvancesUseCase;
import ci.tmk.partenaire.application.usecases.credit.GetIndicateursCreditUseCase;
import ci.tmk.partenaire.application.usecases.credit.GetRemboursementsUseCase;
import ci.tmk.partenaire.application.usecases.credit.GetSituationChauffeurUseCase;
import ci.tmk.partenaire.application.usecases.credit.PasserEnContentieuxUseCase;
import ci.tmk.partenaire.application.usecases.credit.RefuserAvanceUseCase;
import ci.tmk.partenaire.application.usecases.credit.RembourserEnEspecesUseCase;
import ci.tmk.partenaire.application.usecases.credit.SuivreEcheancesUseCase;
import ci.tmk.partenaire.application.usecases.credit.TraiterChauffeurLicencieUseCase;
import ci.tmk.partenaire.application.usecases.credit.TraiterOperationYangoTermineeUseCase;
import ci.tmk.partenaire.application.usecases.credit.ValiderAvanceUseCase;
import ci.tmk.partenaire.application.usecases.notification.ConsulterNotificationsUseCase;
import ci.tmk.partenaire.application.usecases.notification.EnvoyerNotificationsUseCase;
import ci.tmk.partenaire.application.usecases.notification.RelayerAlerteSystemeUseCase;
import ci.tmk.partenaire.application.usecases.yango.GererOperationYangoUseCase;
import ci.tmk.partenaire.application.usecases.yango.GetEtatIntegrationUseCase;
import ci.tmk.partenaire.application.usecases.yango.ReferentielYangoUseCase;
import ci.tmk.partenaire.application.usecases.yango.TraiterOutboxYangoUseCase;
import ci.tmk.partenaire.infrastructure.config.properties.ActiviteProperties;
import ci.tmk.partenaire.infrastructure.config.properties.CreditProperties;
import ci.tmk.partenaire.infrastructure.config.properties.NotificationProperties;
import ci.tmk.partenaire.infrastructure.config.properties.YangoProperties;
import ci.tmk.partenaire.application.domain.prospection.ParametresProspection;
import ci.tmk.partenaire.application.ports.persistence.BaremeRepository;
import ci.tmk.partenaire.application.ports.persistence.DemandeVehiculeRepository;
import ci.tmk.partenaire.application.ports.persistence.InscriptionRepository;
import ci.tmk.partenaire.application.ports.persistence.ProspecteurRepository;
import ci.tmk.partenaire.application.ports.persistence.ReleveRepository;
import ci.tmk.partenaire.application.ports.persistence.VehiculeParcRepository;
import ci.tmk.partenaire.application.ports.securite.ChiffrementPort;
import ci.tmk.partenaire.application.ports.stockage.StockageDocuments;
import ci.tmk.partenaire.application.services.IdentiteService;
import ci.tmk.partenaire.application.services.NumeroLibreService;
import ci.tmk.partenaire.application.services.ProfilYangoService;
import ci.tmk.partenaire.application.usecases.chauffeur.DemandesVehiculeUseCase;
import ci.tmk.partenaire.application.usecases.chauffeur.GererVehiculesParcUseCase;
import ci.tmk.partenaire.application.usecases.chauffeur.ModifierChauffeurUseCase;
import ci.tmk.partenaire.application.usecases.chauffeur.SynchroniserVehiculesUseCase;
import ci.tmk.partenaire.application.usecases.chauffeur.TraiterChangementNumeroUseCase;
import ci.tmk.partenaire.application.usecases.prospection.AjouterChauffeurUseCase;
import ci.tmk.partenaire.application.usecases.prospection.CalculerCommissionsUseCase;
import ci.tmk.partenaire.application.usecases.prospection.ChauffeursDuProspecteurUseCase;
import ci.tmk.partenaire.application.usecases.prospection.DeclarerFraudeUseCase;
import ci.tmk.partenaire.application.usecases.prospection.GererDocumentsInscriptionUseCase;
import ci.tmk.partenaire.application.usecases.prospection.GererProspecteursUseCase;
import ci.tmk.partenaire.application.usecases.prospection.GererRelevesUseCase;
import ci.tmk.partenaire.application.usecases.prospection.GetGainsProspecteurUseCase;
import ci.tmk.partenaire.application.usecases.prospection.GetInscriptionsUseCase;
import ci.tmk.partenaire.application.usecases.prospection.InscrireChauffeurUseCase;
import ci.tmk.partenaire.application.usecases.prospection.TraiterCreationProfilUseCase;
import ci.tmk.partenaire.application.usecases.prospection.TraiterCreationVehiculeUseCase;
import ci.tmk.partenaire.application.usecases.prospection.ValiderInscriptionUseCase;
import ci.tmk.partenaire.infrastructure.config.properties.KeycloakProperties;
import ci.tmk.partenaire.infrastructure.config.properties.ProspectionProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Câblage de la couche application : les services et cas d'usage sont de simples classes Java, instanciées
 * ici avec les adaptateurs qui implémentent leurs ports.
 */
@Configuration
public class UseCaseBeanConfiguration {

    // ------------------------------------------------------------------ paramètres

    @Bean
    ParametresCredit parametresCredit(CreditProperties proprietes) {
        return proprietes.versDomaine();
    }

    @Bean
    ParametresNotification parametresNotification(NotificationProperties proprietes) {
        return proprietes.versDomaine();
    }

    @Bean
    ParametresOutbox parametresOutbox(YangoProperties proprietes) {
        return proprietes.parametresOutbox();
    }

    @Bean
    ParametresSynchronisation parametresSynchronisation(YangoProperties yango, ActiviteProperties activite) {
        return new ParametresSynchronisation(yango.synchronisation().taillePageProfils(),
                yango.synchronisation().chevauchement(), activite.fenetreGlissante());
    }

    // ------------------------------------------------------------------ services

    @Bean
    public JournalComptableService journalComptableService(JournalRepository journalRepository) {
        return new JournalComptableService(journalRepository);
    }

    @Bean
    public OperationYangoService operationYangoService(OperationYangoRepository operationYangoRepository,
                                                       ObjectMapper objectMapper) {
        return new OperationYangoService(operationYangoRepository, objectMapper);
    }

    @Bean
    public NotificationService notificationService(NotificationRepository notificationRepository,
                                                   ParametresNotification parametres) {
        return new NotificationService(notificationRepository, parametres.lienPaiement());
    }

    @Bean
    public AlertesCompteService alertesCompteService(ChauffeurRepository chauffeurRepository,
                                                     NotificationService notificationService, Clock horloge) {
        return new AlertesCompteService(chauffeurRepository, notificationService, horloge);
    }

    @Bean
    public PolitiqueCreditService politiqueCreditService(ChauffeurRepository chauffeurRepository,
                                                         NiveauFideliteRepository niveauFideliteRepository,
                                                         EcheanceRepository echeanceRepository,
                                                         AvanceRepository avanceRepository,
                                                         NotificationService notificationService,
                                                         ParametresCredit parametres, Clock horloge) {
        return new PolitiqueCreditService(chauffeurRepository, niveauFideliteRepository, echeanceRepository,
                avanceRepository, notificationService, parametres, horloge);
    }

    @Bean
    public EncaissementService encaissementService(AvanceRepository avanceRepository,
                                                   EcheanceRepository echeanceRepository,
                                                   RemboursementRepository remboursementRepository,
                                                   JournalComptableService journalComptableService,
                                                   NotificationService notificationService) {
        return new EncaissementService(avanceRepository, echeanceRepository, remboursementRepository,
                journalComptableService, notificationService);
    }

    @Bean
    public ValidationAvanceService validationAvanceService(AvanceRepository avanceRepository,
                                                           OperationYangoService operationYangoService,
                                                           AuditRepository auditRepository, Clock horloge) {
        return new ValidationAvanceService(avanceRepository, operationYangoService, auditRepository, horloge);
    }

    // ------------------------------------------------------------------ crédit

    @Bean
    public DemanderAvanceUseCase demanderAvanceUseCase(AvanceRepository avanceRepository,
                                                       PolitiqueCreditService politiqueCreditService,
                                                       JournalComptableService journalComptableService,
                                                       ValidationAvanceService validationAvanceService,
                                                       NotificationService notificationService,
                                                       AuditRepository auditRepository, ParametresCredit parametres) {
        return new DemanderAvanceUseCase(avanceRepository, politiqueCreditService, journalComptableService,
                validationAvanceService, notificationService, auditRepository, parametres);
    }

    @Bean
    public ValiderAvanceUseCase validerAvanceUseCase(AvanceRepository avanceRepository,
                                                     ValidationAvanceService validationAvanceService,
                                                     PolitiqueCreditService politiqueCreditService,
                                                     AuditRepository auditRepository, ParametresCredit parametres) {
        return new ValiderAvanceUseCase(avanceRepository, validationAvanceService, politiqueCreditService,
                auditRepository, parametres);
    }

    @Bean
    public RefuserAvanceUseCase refuserAvanceUseCase(AvanceRepository avanceRepository,
                                                     JournalComptableService journalComptableService,
                                                     PolitiqueCreditService politiqueCreditService,
                                                     AuditRepository auditRepository, Clock horloge) {
        return new RefuserAvanceUseCase(avanceRepository, journalComptableService, politiqueCreditService,
                auditRepository, horloge);
    }

    @Bean
    public AnnulerAvanceUseCase annulerAvanceUseCase(AvanceRepository avanceRepository,
                                                     JournalComptableService journalComptableService,
                                                     AuditRepository auditRepository, Clock horloge) {
        return new AnnulerAvanceUseCase(avanceRepository, journalComptableService, auditRepository, horloge);
    }

    @Bean
    public PasserEnContentieuxUseCase passerEnContentieuxUseCase(AvanceRepository avanceRepository,
                                                                 AuditRepository auditRepository, Clock horloge) {
        return new PasserEnContentieuxUseCase(avanceRepository, auditRepository, horloge);
    }

    @Bean
    public RembourserEnEspecesUseCase rembourserEnEspecesUseCase(RemboursementRepository remboursementRepository,
                                                                 EncaissementService encaissementService,
                                                                 PolitiqueCreditService politiqueCreditService,
                                                                 AuditRepository auditRepository) {
        return new RembourserEnEspecesUseCase(remboursementRepository, encaissementService, politiqueCreditService,
                auditRepository);
    }

    @Bean
    public GetAvancesUseCase getAvancesUseCase(AvanceRepository avanceRepository) {
        return new GetAvancesUseCase(avanceRepository);
    }

    @Bean
    public GetRemboursementsUseCase getRemboursementsUseCase(RemboursementRepository remboursementRepository) {
        return new GetRemboursementsUseCase(remboursementRepository);
    }

    @Bean
    public GetSituationChauffeurUseCase getSituationChauffeurUseCase(PolitiqueCreditService politiqueCreditService,
                                                                     JournalRepository journalRepository,
                                                                     EcheanceRepository echeanceRepository) {
        return new GetSituationChauffeurUseCase(politiqueCreditService, journalRepository, echeanceRepository);
    }

    @Bean
    public TraiterOperationYangoTermineeUseCase traiterOperationYangoTermineeUseCase(
            AvanceRepository avanceRepository, RetenueRepository retenueRepository,
            EncaissementService encaissementService, JournalComptableService journalComptableService,
            PolitiqueCreditService politiqueCreditService, NotificationService notificationService, Clock horloge) {
        return new TraiterOperationYangoTermineeUseCase(avanceRepository, retenueRepository, encaissementService,
                journalComptableService, politiqueCreditService, notificationService, horloge);
    }

    @Bean
    public ExecuterRetenueAutomatiqueUseCase executerRetenueAutomatiqueUseCase(
            EcheanceRepository echeanceRepository, RetenueRepository retenueRepository, YangoFleetClient yangoFleetClient,
            OperationYangoService operationYangoService, JournalComptableService journalComptableService,
            ExecuteurTransactionnel executeurTransactionnel, ParametresCredit parametres, Clock horloge) {
        return new ExecuterRetenueAutomatiqueUseCase(echeanceRepository, retenueRepository, yangoFleetClient,
                operationYangoService, journalComptableService, executeurTransactionnel, parametres, horloge);
    }

    @Bean
    public SuivreEcheancesUseCase suivreEcheancesUseCase(EcheanceRepository echeanceRepository,
                                                         AvanceRepository avanceRepository,
                                                         NotificationService notificationService,
                                                         ParametresCredit parametres, Clock horloge) {
        return new SuivreEcheancesUseCase(echeanceRepository, avanceRepository, notificationService, parametres,
                horloge);
    }

    @Bean
    public TraiterChauffeurLicencieUseCase traiterChauffeurLicencieUseCase(AvanceRepository avanceRepository,
                                                                           NotificationService notificationService) {
        return new TraiterChauffeurLicencieUseCase(avanceRepository, notificationService);
    }

    @Bean
    public GetIndicateursCreditUseCase getIndicateursCreditUseCase(IndicateursCreditRepository indicateursRepository,
                                                                   Clock horloge) {
        return new GetIndicateursCreditUseCase(indicateursRepository, horloge);
    }

    // ------------------------------------------------------------------ chauffeurs

    @Bean
    public ChangerVehiculeUseCase changerVehiculeUseCase(ChauffeurRepository chauffeurRepository,
                                                         YangoFleetClient yangoFleetClient,
                                                         AuditRepository auditRepository,
                                                         ExecuteurTransactionnel executeurTransactionnel,
                                                         Clock horloge, AlertesCompteService alertesCompteService,
                                                         RechercheVehiculeService rechercheVehiculeService,
                                                         ChangementVehiculeProperties proprietes) {
        return new ChangerVehiculeUseCase(chauffeurRepository, yangoFleetClient, auditRepository,
                executeurTransactionnel, horloge, alertesCompteService, rechercheVehiculeService,
                proprietes.changementsParJour());
    }

    @Bean
    public GetChauffeursUseCase getChauffeursUseCase(ChauffeurRepository chauffeurRepository) {
        return new GetChauffeursUseCase(chauffeurRepository);
    }

    @Bean
    public ModifierParametresCreditUseCase modifierParametresCreditUseCase(ChauffeurRepository chauffeurRepository,
                                                                           AuditRepository auditRepository) {
        return new ModifierParametresCreditUseCase(chauffeurRepository, auditRepository);
    }

    @Bean
    public GererVehiculesParcUseCase gererVehiculesParcUseCase(VehiculeParcRepository vehiculeParcRepository,
                                                               RechercheVehiculeService rechercheVehiculeService,
                                                               YangoFleetClient yangoFleetClient,
                                                               ChangerVehiculeUseCase changerVehiculeUseCase,
                                                               AuditRepository auditRepository,
                                                               ExecuteurTransactionnel executeurTransactionnel,
                                                               Clock horloge) {
        return new GererVehiculesParcUseCase(vehiculeParcRepository, rechercheVehiculeService, yangoFleetClient,
                changerVehiculeUseCase, auditRepository, executeurTransactionnel, horloge);
    }

    @Bean
    public LireIdentiteChauffeurUseCase lireIdentiteChauffeurUseCase(ChauffeurRepository chauffeurRepository,
                                                                     YangoFleetClient yangoFleetClient,
                                                                     AuditRepository auditRepository,
                                                                     ExecuteurTransactionnel executeurTransactionnel) {
        return new LireIdentiteChauffeurUseCase(chauffeurRepository, yangoFleetClient, auditRepository,
                executeurTransactionnel);
    }

    @Bean
    public ConsulterVehiculeUseCase consulterVehiculeUseCase(VehiculeParcRepository vehiculeParcRepository,
                                                             ChauffeurRepository chauffeurRepository,
                                                             YangoFleetClient yangoFleetClient,
                                                             ExecuteurTransactionnel executeurTransactionnel,
                                                             Clock horloge) {
        return new ConsulterVehiculeUseCase(vehiculeParcRepository, chauffeurRepository, yangoFleetClient,
                executeurTransactionnel, horloge);
    }

    @Bean
    public ModifierVehiculeUseCase modifierVehiculeUseCase(YangoFleetClient yangoFleetClient,
                                                           RechercheVehiculeService rechercheVehiculeService,
                                                           ChauffeurRepository chauffeurRepository,
                                                           AuditRepository auditRepository,
                                                           ExecuteurTransactionnel executeurTransactionnel,
                                                           ConsulterVehiculeUseCase consulterVehiculeUseCase) {
        return new ModifierVehiculeUseCase(yangoFleetClient, rechercheVehiculeService, chauffeurRepository,
                auditRepository, executeurTransactionnel, consulterVehiculeUseCase);
    }

    @Bean
    public ModifierChauffeurUseCase modifierChauffeurUseCase(InscriptionRepository inscriptionRepository,
                                                             ChauffeurRepository chauffeurRepository,
                                                             IdentiteService identiteService,
                                                             YangoFleetClient yangoFleetClient,
                                                             ExecuteurTransactionnel executeurTransactionnel,
                                                             AuditRepository auditRepository, Clock horloge,
                                                             ProspectionProperties proprietes,
                                                             AccesNumeroService accesNumeroService) {
        return new ModifierChauffeurUseCase(inscriptionRepository, chauffeurRepository, identiteService,
                yangoFleetClient, executeurTransactionnel, auditRepository, horloge, proprietes.delaiModification(),
                accesNumeroService);
    }

    // ------------------------------------------------------------------ changement de numéro (ADR 0037)

    @Bean
    ParametresChangementNumero parametresChangementNumero(ChangementNumeroProperties proprietes) {
        return proprietes.versDomaine();
    }

    @Bean
    public AccesNumeroService accesNumeroService(SessionAppareilRepository sessionAppareilRepository,
                                                 ValidationConnexionRepository validationConnexionRepository,
                                                 CompteMobileRepository compteMobileRepository, Clock horloge,
                                                 KeycloakProperties keycloak) {
        return new AccesNumeroService(sessionAppareilRepository, validationConnexionRepository,
                compteMobileRepository, horloge, keycloak.admin().clientId());
    }

    @Bean
    public NumeroLibreService numeroLibreService(ChauffeurRepository chauffeurRepository,
                                                 InscriptionRepository inscriptionRepository,
                                                 ProspecteurRepository prospecteurRepository,
                                                 IdentiteService identiteService) {
        return new NumeroLibreService(chauffeurRepository, inscriptionRepository, prospecteurRepository,
                identiteService);
    }

    @Bean
    public DemanderChangementNumeroUseCase demanderChangementNumeroUseCase(
            ChangementNumeroRepository changementNumeroRepository, ChauffeurRepository chauffeurRepository,
            ProspecteurRepository prospecteurRepository, NumeroLibreService numeroLibreService,
            SessionAppareilRepository sessionAppareilRepository,
            TentativeConnexionRepository tentativeConnexionRepository, ParametresConnexion parametresConnexion,
            NotificationService notificationService, AlertesCompteService alertesCompteService,
            AuditRepository auditRepository, ExecuteurTransactionnel executeurTransactionnel,
            ParametresChangementNumero parametresChangementNumero, Clock horloge) {
        return new DemanderChangementNumeroUseCase(changementNumeroRepository, chauffeurRepository,
                prospecteurRepository, sessionAppareilRepository, numeroLibreService, tentativeConnexionRepository,
                parametresConnexion.fenetre(),
                notificationService, alertesCompteService, auditRepository, executeurTransactionnel,
                parametresChangementNumero, horloge);
    }

    @Bean
    public TraiterChangementNumeroUseCase traiterChangementNumeroUseCase(
            ChangementNumeroRepository changementNumeroRepository, ChauffeurRepository chauffeurRepository,
            ProspecteurRepository prospecteurRepository, ModifierChauffeurUseCase modifierChauffeurUseCase,
            AccesNumeroService accesNumeroService, NumeroLibreService numeroLibreService,
            AlertesCompteService alertesCompteService,
            AuditRepository auditRepository, ExecuteurTransactionnel executeurTransactionnel,
            ParametresChangementNumero parametresChangementNumero, Clock horloge) {
        return new TraiterChangementNumeroUseCase(changementNumeroRepository, chauffeurRepository,
                prospecteurRepository, modifierChauffeurUseCase, accesNumeroService, numeroLibreService, alertesCompteService,
                auditRepository, executeurTransactionnel, parametresChangementNumero, horloge);
    }

    @Bean
    public ChauffeursDuProspecteurUseCase chauffeursDuProspecteurUseCase(InscriptionRepository inscriptionRepository,
                                                                         ChauffeurRepository chauffeurRepository,
                                                                         ChangerVehiculeUseCase changerVehiculeUseCase,
                                                                         GererVehiculesParcUseCase gererVehiculesParcUseCase,
                                                                         ExecuteurTransactionnel executeurTransactionnel,
                                                                         ProspecteurRepository prospecteurRepository,
                                                                         DemandeVehiculeRepository demandeVehiculeRepository,
                                                                         DemandesVehiculeUseCase demandesVehiculeUseCase) {
        return new ChauffeursDuProspecteurUseCase(inscriptionRepository, chauffeurRepository, changerVehiculeUseCase,
                gererVehiculesParcUseCase, executeurTransactionnel, prospecteurRepository, demandeVehiculeRepository,
                demandesVehiculeUseCase);
    }

    @Bean
    public DemandesVehiculeUseCase demandesVehiculeUseCase(DemandeVehiculeRepository demandeVehiculeRepository,
                                                           RechercheVehiculeService rechercheVehiculeService,
                                                           GererVehiculesParcUseCase gererVehiculesParcUseCase,
                                                           NotificationService notificationService,
                                                           AuditRepository auditRepository,
                                                           ExecuteurTransactionnel executeurTransactionnel,
                                                           Clock horloge) {
        return new DemandesVehiculeUseCase(demandeVehiculeRepository, rechercheVehiculeService,
                gererVehiculesParcUseCase, notificationService, auditRepository, executeurTransactionnel, horloge);
    }

    @Bean
    public AjouterChauffeurUseCase ajouterChauffeurUseCase(InscrireChauffeurUseCase inscrireChauffeurUseCase,
                                                           ValiderInscriptionUseCase validerInscriptionUseCase) {
        return new AjouterChauffeurUseCase(inscrireChauffeurUseCase, validerInscriptionUseCase);
    }

    @Bean
    public SynchroniserVehiculesUseCase synchroniserVehiculesUseCase(YangoFleetClient yangoFleetClient,
                                                                     VehiculeParcRepository vehiculeParcRepository,
                                                                     SyncEtatRepository syncEtatRepository,
                                                                     ExecuteurTransactionnel executeurTransactionnel,
                                                                     YangoProperties yangoProperties, Clock horloge) {
        return new SynchroniserVehiculesUseCase(yangoFleetClient, vehiculeParcRepository, syncEtatRepository,
                executeurTransactionnel, yangoProperties.synchronisation().taillePageVehicules(), horloge);
    }

    @Bean
    public SynchroniserChauffeursUseCase synchroniserChauffeursUseCase(
            YangoFleetClient yangoFleetClient, ChauffeurRepository chauffeurRepository,
            SyncEtatRepository syncEtatRepository, ExecuteurTransactionnel executeurTransactionnel,
            EvenementPublisher evenementPublisher, ParametresSynchronisation parametres, Clock horloge,
            AlertesCompteService alertesCompteService, AccesNumeroService accesNumeroService) {
        return new SynchroniserChauffeursUseCase(yangoFleetClient, chauffeurRepository, syncEtatRepository,
                executeurTransactionnel, evenementPublisher, parametres, horloge, alertesCompteService,
                accesNumeroService);
    }

    // ------------------------------------------------------------------ Yango

    @Bean
    public TraiterOutboxYangoUseCase traiterOutboxYangoUseCase(
            OperationYangoRepository operationYangoRepository, OperationYangoService operationYangoService,
            ProfilYangoService profilYangoService, YangoFleetClient yangoFleetClient, ParametresOutbox parametres,
            EvenementPublisher evenementPublisher, AuditRepository auditRepository,
            ExecuteurTransactionnel executeurTransactionnel, Clock horloge,
            RechercheVehiculeService rechercheVehiculeService) {
        return new TraiterOutboxYangoUseCase(operationYangoRepository, operationYangoService, profilYangoService,
                yangoFleetClient, parametres, evenementPublisher, auditRepository, executeurTransactionnel, horloge,
                rechercheVehiculeService);
    }

    @Bean
    public RechercheVehiculeService rechercheVehiculeService(VehiculeParcRepository vehiculeParcRepository,
                                                             YangoFleetClient yangoFleetClient,
                                                             ExecuteurTransactionnel executeurTransactionnel) {
        return new RechercheVehiculeService(vehiculeParcRepository, yangoFleetClient, executeurTransactionnel);
    }

    @Bean
    public GererOperationYangoUseCase gererOperationYangoUseCase(OperationYangoRepository operationYangoRepository,
                                                                 EvenementPublisher evenementPublisher,
                                                                 AuditRepository auditRepository) {
        return new GererOperationYangoUseCase(operationYangoRepository, evenementPublisher, auditRepository);
    }

    @Bean
    public GetEtatIntegrationUseCase getEtatIntegrationUseCase(SyncEtatRepository syncEtatRepository,
                                                               OperationYangoRepository operationYangoRepository) {
        return new GetEtatIntegrationUseCase(syncEtatRepository, operationYangoRepository);
    }

    @Bean
    public ReferentielYangoUseCase referentielYangoUseCase(YangoFleetClient yangoFleetClient,
                                                           ReferentielYangoRepository referentielYangoRepository,
                                                           SyncEtatRepository syncEtatRepository,
                                                           ExecuteurTransactionnel executeurTransactionnel,
                                                           Clock horloge) {
        return new ReferentielYangoUseCase(yangoFleetClient, referentielYangoRepository, syncEtatRepository,
                executeurTransactionnel, horloge);
    }

    // ------------------------------------------------------------------ prospection

    @Bean
    ParametresProspection parametresProspection(ProspectionProperties proprietes) {
        return proprietes.versDomaine();
    }

    @Bean
    public IdentiteService identiteService(ChiffrementPort chiffrementPort) {
        return new IdentiteService(chiffrementPort);
    }

    @Bean
    public ProfilYangoService profilYangoService(InscriptionRepository inscriptionRepository,
                                                 IdentiteService identiteService, ParametresProspection parametres,
                                                 Clock horloge) {
        return new ProfilYangoService(inscriptionRepository, identiteService, parametres, horloge);
    }

    @Bean
    public GererProspecteursUseCase gererProspecteursUseCase(ProspecteurRepository prospecteurRepository,
                                                             AuditRepository auditRepository, Clock horloge) {
        return new GererProspecteursUseCase(prospecteurRepository, auditRepository, horloge);
    }

    @Bean
    public InscrireChauffeurUseCase inscrireChauffeurUseCase(ProspecteurRepository prospecteurRepository,
                                                             InscriptionRepository inscriptionRepository,
                                                             ChauffeurRepository chauffeurRepository,
                                                             IdentiteService identiteService,
                                                             NotificationService notificationService,
                                                             ParametresProspection parametres, Clock horloge) {
        return new InscrireChauffeurUseCase(prospecteurRepository, inscriptionRepository, chauffeurRepository,
                identiteService, notificationService, parametres, horloge);
    }

    @Bean
    public GererDocumentsInscriptionUseCase gererDocumentsInscriptionUseCase(
            InscriptionRepository inscriptionRepository, StockageDocuments stockageDocuments,
            AuditRepository auditRepository, ParametresProspection parametres,
            ProspecteurRepository prospecteurRepository, ValiderInscriptionUseCase validerInscriptionUseCase) {
        return new GererDocumentsInscriptionUseCase(inscriptionRepository, stockageDocuments, auditRepository, parametres,
                prospecteurRepository, validerInscriptionUseCase);
    }

    @Bean
    public GetInscriptionsUseCase getInscriptionsUseCase(InscriptionRepository inscriptionRepository,
                                                         IdentiteService identiteService, AuditRepository auditRepository) {
        return new GetInscriptionsUseCase(inscriptionRepository, identiteService, auditRepository);
    }

    @Bean
    public ValiderInscriptionUseCase validerInscriptionUseCase(InscriptionRepository inscriptionRepository,
                                                               ChauffeurRepository chauffeurRepository,
                                                               IdentiteService identiteService,
                                                               OperationYangoService operationYangoService,
                                                               AuditRepository auditRepository, Clock horloge) {
        return new ValiderInscriptionUseCase(inscriptionRepository, chauffeurRepository, identiteService,
                operationYangoService, auditRepository, horloge);
    }

    @Bean
    public TraiterCreationProfilUseCase traiterCreationProfilUseCase(InscriptionRepository inscriptionRepository,
                                                                     ChauffeurRepository chauffeurRepository,
                                                                     IdentiteService identiteService,
                                                                     NotificationService notificationService,
                                                                     Clock horloge,
                                                                     OperationYangoService operationYangoService) {
        return new TraiterCreationProfilUseCase(inscriptionRepository, chauffeurRepository, identiteService,
                notificationService, horloge, operationYangoService);
    }

    @Bean
    public TraiterCreationVehiculeUseCase traiterCreationVehiculeUseCase(InscriptionRepository inscriptionRepository,
                                                                         ChauffeurRepository chauffeurRepository,
                                                                         NotificationService notificationService) {
        return new TraiterCreationVehiculeUseCase(inscriptionRepository, chauffeurRepository, notificationService);
    }

    @Bean
    public DeclarerFraudeUseCase declarerFraudeUseCase(InscriptionRepository inscriptionRepository,
                                                       AuditRepository auditRepository, Clock horloge) {
        return new DeclarerFraudeUseCase(inscriptionRepository, auditRepository, horloge);
    }

    @Bean
    public CalculerCommissionsUseCase calculerCommissionsUseCase(ProspecteurRepository prospecteurRepository,
                                                                 ReleveRepository releveRepository,
                                                                 BaremeRepository baremeRepository,
                                                                 NotificationService notificationService,
                                                                 ExecuteurTransactionnel executeurTransactionnel,
                                                                 ParametresProspection parametres, Clock horloge) {
        return new CalculerCommissionsUseCase(prospecteurRepository, releveRepository, baremeRepository,
                notificationService, executeurTransactionnel, parametres, horloge);
    }

    @Bean
    public GererRelevesUseCase gererRelevesUseCase(ReleveRepository releveRepository,
                                                   JournalComptableService journalComptableService,
                                                   AuditRepository auditRepository, Clock horloge) {
        return new GererRelevesUseCase(releveRepository, journalComptableService, auditRepository, horloge);
    }

    @Bean
    public GetGainsProspecteurUseCase getGainsProspecteurUseCase(InscriptionRepository inscriptionRepository,
                                                                 ReleveRepository releveRepository,
                                                                 BaremeRepository baremeRepository,
                                                                 CalculerCommissionsUseCase calculerCommissionsUseCase,
                                                                 Clock horloge) {
        return new GetGainsProspecteurUseCase(inscriptionRepository, releveRepository, baremeRepository,
                calculerCommissionsUseCase, horloge);
    }

    // ------------------------------------------------------------------ activité

    @Bean
    public SynchroniserActiviteUseCase synchroniserActiviteUseCase(
            YangoFleetClient yangoFleetClient, ActiviteRepository activiteRepository,
            SyncEtatRepository syncEtatRepository, ExecuteurTransactionnel executeurTransactionnel,
            ParametresSynchronisation parametres, Clock horloge) {
        return new SynchroniserActiviteUseCase(yangoFleetClient, activiteRepository, syncEtatRepository,
                executeurTransactionnel, parametres, horloge);
    }

    @Bean
    public GetActiviteUseCase getActiviteUseCase(ActiviteRepository activiteRepository) {
        return new GetActiviteUseCase(activiteRepository);
    }

    // ------------------------------------------------------------------ notifications et comptabilité

    @Bean
    public EnvoyerNotificationsUseCase envoyerNotificationsUseCase(NotificationRepository notificationRepository,
                                                                   List<EnvoyeurCanal> envoyeurs,
                                                                   ExecuteurTransactionnel executeurTransactionnel,
                                                                   ParametresNotification parametres, Clock horloge) {
        return new EnvoyerNotificationsUseCase(notificationRepository, envoyeurs, executeurTransactionnel, parametres,
                horloge);
    }

    @Bean
    public ConsulterNotificationsUseCase consulterNotificationsUseCase(NotificationRepository notificationRepository) {
        return new ConsulterNotificationsUseCase(notificationRepository);
    }

    @Bean
    public RelayerAlerteSystemeUseCase relayerAlerteSystemeUseCase(NotificationService notificationService) {
        return new RelayerAlerteSystemeUseCase(notificationService);
    }

    @Bean
    public ControlerProjectionUseCase controlerProjectionUseCase(JournalComptableService journalComptableService,
                                                                 EvenementPublisher evenementPublisher) {
        return new ControlerProjectionUseCase(journalComptableService, evenementPublisher);
    }

    // ------------------------------------------------------------------ fidélisation

    @Bean
    ParametresFidelite parametresFidelite(FideliteProperties proprietes) {
        return proprietes.versDomaine();
    }

    @Bean
    public RecompenseService recompenseService(RecompenseRepository recompenseRepository,
                                               PromotionRepository promotionRepository,
                                               PointsRepository pointsRepository,
                                               ChauffeurRepository chauffeurRepository,
                                               OperationYangoService operationYangoService,
                                               JournalComptableService journalComptableService,
                                               NotificationService notificationService,
                                               PolitiqueCreditService politiqueCreditService,
                                               ParametresFidelite parametres, Clock horloge) {
        return new RecompenseService(recompenseRepository, promotionRepository, pointsRepository, chauffeurRepository,
                operationYangoService, journalComptableService, notificationService, politiqueCreditService,
                parametres, horloge);
    }

    @Bean
    public GererPromotionsUseCase gererPromotionsUseCase(PromotionRepository promotionRepository,
                                                         ValidateurSchema validateurSchema,
                                                         AuditRepository auditRepository, ObjectMapper objectMapper) {
        return new GererPromotionsUseCase(promotionRepository, validateurSchema, auditRepository, objectMapper);
    }

    @Bean
    public EvaluerPromotionsUseCase evaluerPromotionsUseCase(PromotionRepository promotionRepository,
                                                             RecompenseRepository recompenseRepository,
                                                             FideliteRepository fideliteRepository,
                                                             RecompenseService recompenseService,
                                                             NotificationService notificationService,
                                                             ExecuteurTransactionnel executeurTransactionnel,
                                                             Clock horloge) {
        return new EvaluerPromotionsUseCase(promotionRepository, recompenseRepository, fideliteRepository,
                recompenseService, notificationService, executeurTransactionnel, horloge);
    }

    @Bean
    public GererRecompensesUseCase gererRecompensesUseCase(RecompenseRepository recompenseRepository,
                                                           RecompenseService recompenseService,
                                                           AuditRepository auditRepository) {
        return new GererRecompensesUseCase(recompenseRepository, recompenseService, auditRepository);
    }

    @Bean
    public RecalculerNiveauxUseCase recalculerNiveauxUseCase(FideliteRepository fideliteRepository,
                                                             NiveauFideliteRepository niveauFideliteRepository,
                                                             OperationYangoService operationYangoService,
                                                             PolitiqueCreditService politiqueCreditService,
                                                             ExecuteurTransactionnel executeurTransactionnel,
                                                             Clock horloge) {
        return new RecalculerNiveauxUseCase(fideliteRepository, niveauFideliteRepository, operationYangoService,
                politiqueCreditService, executeurTransactionnel, horloge);
    }

    @Bean
    public CrediterPointsUseCase crediterPointsUseCase(FideliteRepository fideliteRepository,
                                                       PointsRepository pointsRepository,
                                                       ParametresFidelite parametres, Clock horloge) {
        return new CrediterPointsUseCase(fideliteRepository, pointsRepository, parametres, horloge);
    }

    @Bean
    public EchangerPointsUseCase echangerPointsUseCase(PointsRepository pointsRepository,
                                                       RecompenseRepository recompenseRepository,
                                                       RecompenseService recompenseService,
                                                       ParametresFidelite parametres, Clock horloge) {
        return new EchangerPointsUseCase(pointsRepository, recompenseRepository, recompenseService, parametres,
                horloge);
    }

    @Bean
    public CalculerCashbackUseCase calculerCashbackUseCase(FideliteRepository fideliteRepository,
                                                           RecompenseService recompenseService,
                                                           NotificationService notificationService,
                                                           ParametresFidelite parametres,
                                                           ExecuteurTransactionnel executeurTransactionnel,
                                                           Clock horloge) {
        return new CalculerCashbackUseCase(fideliteRepository, recompenseService, notificationService, parametres,
                executeurTransactionnel, horloge);
    }

    @Bean
    public GererParrainageUseCase gererParrainageUseCase(FideliteRepository fideliteRepository,
                                                         PolitiqueCreditService politiqueCreditService,
                                                         RecompenseService recompenseService,
                                                         AuditRepository auditRepository,
                                                         ParametresFidelite parametres,
                                                         ExecuteurTransactionnel executeurTransactionnel) {
        return new GererParrainageUseCase(fideliteRepository, politiqueCreditService, recompenseService,
                auditRepository, parametres, executeurTransactionnel);
    }

    @Bean
    public GererOffreBienvenueUseCase gererOffreBienvenueUseCase(FideliteRepository fideliteRepository,
                                                                 ChauffeurRepository chauffeurRepository,
                                                                 NiveauFideliteRepository niveauFideliteRepository,
                                                                 OperationYangoRepository operationYangoRepository,
                                                                 OperationYangoService operationYangoService,
                                                                 NotificationService notificationService,
                                                                 ParametresFidelite parametres,
                                                                 ParametresProspection parametresProspection,
                                                                 ExecuteurTransactionnel executeurTransactionnel,
                                                                 Clock horloge) {
        return new GererOffreBienvenueUseCase(fideliteRepository, chauffeurRepository, niveauFideliteRepository,
                operationYangoRepository, operationYangoService, notificationService, parametres,
                parametresProspection, executeurTransactionnel, horloge);
    }

    @Bean
    public GetFideliteChauffeurUseCase getFideliteChauffeurUseCase(PolitiqueCreditService politiqueCreditService,
                                                                   NiveauFideliteRepository niveauFideliteRepository,
                                                                   FideliteRepository fideliteRepository,
                                                                   PointsRepository pointsRepository,
                                                                   PromotionRepository promotionRepository,
                                                                   RecompenseRepository recompenseRepository,
                                                                   ParametresFidelite parametres, Clock horloge) {
        return new GetFideliteChauffeurUseCase(politiqueCreditService, niveauFideliteRepository, fideliteRepository,
                pointsRepository, promotionRepository, recompenseRepository, parametres, horloge);
    }

    @Bean
    public GererNiveauxUseCase gererNiveauxUseCase(NiveauFideliteRepository niveauFideliteRepository,
                                                   AuditRepository auditRepository) {
        return new GererNiveauxUseCase(niveauFideliteRepository, auditRepository);
    }

    // ------------------------------------------------------------------ authentification (ADR 0013)

    @Bean
    ParametresAuthentification parametresAuthentification(AuthentificationProperties proprietes) {
        return proprietes.versDomaine();
    }

    @Bean
    ParametresConnexion parametresConnexion(ConnexionProperties proprietes) {
        return proprietes.versDomaine();
    }

    @Bean
    public ConnecterUseCase connecterUseCase(KeycloakAuthPort keycloakAuthPort,
                                             AccesNumeroService accesNumeroService) {
        return new ConnecterUseCase(keycloakAuthPort, accesNumeroService);
    }

    @Bean
    public DemanderCodeOtpUseCase demanderCodeOtpUseCase(CompteMobileRepository compteMobileRepository,
                                                         CodeOtpRepository codeOtpRepository, EmpreinteOtp empreinteOtp,
                                                         EnvoyeurOtp envoyeurOtp, ParametresAuthentification parametres,
                                                         ExecuteurTransactionnel executeurTransactionnel, Clock horloge) {
        return new DemanderCodeOtpUseCase(compteMobileRepository, codeOtpRepository, empreinteOtp, envoyeurOtp,
                parametres, executeurTransactionnel, horloge);
    }

    @Bean
    public OuvertureSessionMobileService ouvertureSessionMobileService(CompteMobileRepository compteMobileRepository,
                                                                       KeycloakAdminPort keycloakAdminPort,
                                                                       KeycloakAuthPort keycloakAuthPort,
                                                                       ExecuteurTransactionnel executeurTransactionnel,
                                                                       SessionAppareilRepository sessionAppareilRepository,
                                                                       ValidationConnexionRepository validationConnexionRepository,
                                                                       ParametresConnexion parametresConnexion,
                                                                       Clock horloge) {
        return new OuvertureSessionMobileService(compteMobileRepository, keycloakAdminPort, keycloakAuthPort,
                executeurTransactionnel, sessionAppareilRepository, validationConnexionRepository, parametresConnexion,
                horloge);
    }

    @Bean
    public RouvrirSessionAppareilUseCase rouvrirSessionAppareilUseCase(
            SessionAppareilRepository sessionAppareilRepository, CompteMobileRepository compteMobileRepository,
            ValidationConnexionRepository validationConnexionRepository,
            OuvertureSessionMobileService ouvertureSessionMobileService, ExecuteurTransactionnel executeurTransactionnel,
            ParametresConnexion parametresConnexion, Clock horloge) {
        return new RouvrirSessionAppareilUseCase(sessionAppareilRepository, compteMobileRepository,
                validationConnexionRepository,
                ouvertureSessionMobileService, executeurTransactionnel, parametresConnexion, horloge);
    }

    @Bean
    public GererSessionsAppareilUseCase gererSessionsAppareilUseCase(SessionAppareilRepository sessionAppareilRepository,
                                                                     ExecuteurTransactionnel executeurTransactionnel,
                                                                     Clock horloge) {
        return new GererSessionsAppareilUseCase(sessionAppareilRepository, executeurTransactionnel, horloge);
    }

    @Bean
    public VerifierCodeOtpUseCase verifierCodeOtpUseCase(CompteMobileRepository compteMobileRepository,
                                                         CodeOtpRepository codeOtpRepository, EmpreinteOtp empreinteOtp,
                                                         OuvertureSessionMobileService ouvertureSessionMobileService,
                                                         ParametresAuthentification parametres,
                                                         ExecuteurTransactionnel executeurTransactionnel, Clock horloge) {
        return new VerifierCodeOtpUseCase(compteMobileRepository, codeOtpRepository, empreinteOtp,
                ouvertureSessionMobileService, parametres, executeurTransactionnel, horloge);
    }

    @Bean
    public ConnecterParTelephoneUseCase connecterParTelephoneUseCase(CompteMobileRepository compteMobileRepository,
                                                               SynchroniserChauffeursUseCase synchroniserChauffeursUseCase,
                                                               OuvertureSessionMobileService ouvertureSessionMobileService,
                                                               ExecuteurTransactionnel executeurTransactionnel,
                                                               TentativeConnexionRepository tentativeConnexionRepository,
                                                               ParametresConnexion parametresConnexion,
                                                               ValidationConnexionRepository validationConnexionRepository,
                                                               NotificationService notificationService, Clock horloge,
                                                               AlertesCompteService alertesCompteService) {
        return new ConnecterParTelephoneUseCase(compteMobileRepository, synchroniserChauffeursUseCase,
                ouvertureSessionMobileService, executeurTransactionnel, tentativeConnexionRepository,
                parametresConnexion, validationConnexionRepository, notificationService, horloge,
                alertesCompteService);
    }

    @Bean
    public SuivreDemandeConnexionUseCase suivreDemandeConnexionUseCase(
            ValidationConnexionRepository validationConnexionRepository, CompteMobileRepository compteMobileRepository,
            OuvertureSessionMobileService ouvertureSessionMobileService, ExecuteurTransactionnel executeurTransactionnel,
            Clock horloge, AlertesCompteService alertesCompteService) {
        return new SuivreDemandeConnexionUseCase(validationConnexionRepository, compteMobileRepository,
                ouvertureSessionMobileService, executeurTransactionnel, horloge, alertesCompteService);
    }

    @Bean
    public ValiderConnexionUseCase validerConnexionUseCase(ValidationConnexionRepository validationConnexionRepository,
                                                           AuditRepository auditRepository,
                                                           ExecuteurTransactionnel executeurTransactionnel, Clock horloge) {
        return new ValiderConnexionUseCase(validationConnexionRepository, auditRepository, executeurTransactionnel,
                horloge);
    }

    @Bean
    public RafraichirJetonsUseCase rafraichirJetonsUseCase(KeycloakAuthPort keycloakAuthPort,
                                                           AccesNumeroService accesNumeroService) {
        return new RafraichirJetonsUseCase(keycloakAuthPort, accesNumeroService);
    }

    @Bean
    public DeconnecterUseCase deconnecterUseCase(KeycloakAuthPort keycloakAuthPort,
                                                 SessionAppareilRepository sessionAppareilRepository,
                                                 ExecuteurTransactionnel executeurTransactionnel, Clock horloge) {
        return new DeconnecterUseCase(keycloakAuthPort, sessionAppareilRepository, executeurTransactionnel, horloge);
    }

    @Bean
    public DefinirMotDePasseUseCase definirMotDePasseUseCase(KeycloakAdminPort keycloakAdminPort) {
        return new DefinirMotDePasseUseCase(keycloakAdminPort);
    }

    @Bean
    public DemanderReinitialisationUseCase demanderReinitialisationUseCase(KeycloakAdminPort keycloakAdminPort) {
        return new DemanderReinitialisationUseCase(keycloakAdminPort);
    }
}
