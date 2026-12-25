package ci.tmk.partenaire.application.usecases.auth;

import java.time.Clock;

import ci.tmk.partenaire.application.domain.auth.CodeOtp;
import ci.tmk.partenaire.application.domain.auth.CompteMobile;
import ci.tmk.partenaire.application.domain.auth.Jetons;
import ci.tmk.partenaire.application.domain.auth.ParametresAuthentification;
import ci.tmk.partenaire.application.domain.chauffeur.Telephones;
import ci.tmk.partenaire.application.exception.AuthentificationRefuseeException;
import ci.tmk.partenaire.application.ports.auth.EmpreinteOtp;
import ci.tmk.partenaire.application.ports.persistence.CodeOtpRepository;
import ci.tmk.partenaire.application.ports.persistence.CompteMobileRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import ci.tmk.partenaire.application.services.OuvertureSessionMobileService;

/**
 * Vérifie un code de connexion (prospecteurs) puis émet les jetons du compte par
 * {@link OuvertureSessionMobileService}. Les chauffeurs se connectent par leur seul numéro
 * ({@link ConnecterParTelephoneUseCase}, ADR 0015).
 */
public class VerifierCodeOtpUseCase {

    private final CompteMobileRepository comptes;
    private final CodeOtpRepository codes;
    private final EmpreinteOtp empreintes;
    private final OuvertureSessionMobileService ouverture;
    private final ParametresAuthentification conf;
    private final ExecuteurTransactionnel transaction;
    private final Clock horloge;

    public VerifierCodeOtpUseCase(CompteMobileRepository comptes, CodeOtpRepository codes, EmpreinteOtp empreintes,
                                  OuvertureSessionMobileService ouverture, ParametresAuthentification conf,
                                  ExecuteurTransactionnel transaction, Clock horloge) {
        this.comptes = comptes;
        this.codes = codes;
        this.empreintes = empreintes;
        this.ouverture = ouverture;
        this.conf = conf;
        this.transaction = transaction;
        this.horloge = horloge;
    }

    public Jetons executer(String telephoneSaisi, String code) {
        conf.exigerActif();
        String telephone = Telephones.normaliserIvoirien(telephoneSaisi);
        // L'issue est validée en base avant de lever l'erreur : un essai manqué reste décompté.
        Issue issue = transaction.executer(() -> verifier(telephone, code));
        if (issue.refus() != null) {
            throw issue.refus();
        }
        return ouverture.ouvrir(issue.compte());
    }

    private record Issue(CompteMobile compte, AuthentificationRefuseeException refus) {
    }

    private Issue verifier(String telephone, String code) {
        CodeOtp otp = telephone == null ? null : codes.dernierActif(telephone).orElse(null);
        if (otp == null || !otp.utilisable(horloge.instant(), conf.tentativesMax())) {
            return new Issue(null, new AuthentificationRefuseeException("CODE_EXPIRE",
                    "Code invalide ou expiré. Demandez un nouveau code."));
        }
        if (code == null || !empreintes.correspond(code.trim(), otp.empreinte())) {
            codes.enregistrerTentative(otp.id(), otp.tentatives() + 1);
            return new Issue(null, new AuthentificationRefuseeException("CODE_INCORRECT", "Code incorrect."));
        }
        codes.consommer(otp.id());
        return comptes.eligible(telephone).map(c -> new Issue(c, null))
                .orElseGet(() -> new Issue(null, new AuthentificationRefuseeException("COMPTE_INACTIF",
                        "Aucun compte actif n'est associé à ce numéro.")));
    }
}
