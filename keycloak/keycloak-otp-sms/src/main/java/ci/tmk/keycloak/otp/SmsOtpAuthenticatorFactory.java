package ci.tmk.keycloak.otp;

import java.util.List;

import org.keycloak.Config;
import org.keycloak.authentication.Authenticator;
import org.keycloak.authentication.AuthenticatorFactory;
import org.keycloak.models.AuthenticationExecutionModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.provider.ProviderConfigProperty;
import org.keycloak.provider.ProviderConfigurationBuilder;

public class SmsOtpAuthenticatorFactory implements AuthenticatorFactory {

    public static final String ID = "partenaire-otp-sms";

    static final String LONGUEUR = "longueur";
    static final String DUREE_VALIDITE = "dureeValiditeSecondes";
    static final String ESSAIS_MAX = "essaisMax";
    static final String MESSAGE = "message";
    static final String FOURNISSEUR = "fournisseur";
    static final String URL = "url";
    static final String JETON = "jeton";
    static final String EXPEDITEUR = "expediteur";

    private static final SmsOtpAuthenticator INSTANCE = new SmsOtpAuthenticator();

    @Override
    public String getId() {
        return ID;
    }

    @Override
    public String getDisplayType() {
        return "Téléphone + code SMS (Partenaire)";
    }

    @Override
    public String getHelpText() {
        return "Identifie l'utilisateur par son attribut « telephone » et valide un code à usage unique envoyé par SMS.";
    }

    @Override
    public String getReferenceCategory() {
        return "otp-sms";
    }

    @Override
    public boolean isConfigurable() {
        return true;
    }

    @Override
    public boolean isUserSetupAllowed() {
        return false;
    }

    @Override
    public AuthenticationExecutionModel.Requirement[] getRequirementChoices() {
        return new AuthenticationExecutionModel.Requirement[] {
                AuthenticationExecutionModel.Requirement.REQUIRED,
                AuthenticationExecutionModel.Requirement.ALTERNATIVE,
                AuthenticationExecutionModel.Requirement.DISABLED};
    }

    @Override
    public List<ProviderConfigProperty> getConfigProperties() {
        return ProviderConfigurationBuilder.create()
                .property().name(LONGUEUR).label("Longueur du code").type(ProviderConfigProperty.STRING_TYPE)
                .defaultValue("6").add()
                .property().name(DUREE_VALIDITE).label("Validité (secondes)").type(ProviderConfigProperty.STRING_TYPE)
                .defaultValue("300").add()
                .property().name(ESSAIS_MAX).label("Essais maximum").type(ProviderConfigProperty.STRING_TYPE)
                .defaultValue("3").add()
                .property().name(MESSAGE).label("Message (%s = code, %d = minutes)")
                .type(ProviderConfigProperty.STRING_TYPE)
                .defaultValue("Votre code de connexion Partenaire : %s (valable %d min).").add()
                .property().name(FOURNISSEUR).label("Fournisseur SMS").type(ProviderConfigProperty.LIST_TYPE)
                .options("JOURNAL", "HTTP").defaultValue("JOURNAL").add()
                .property().name(URL).label("URL de la passerelle SMS").type(ProviderConfigProperty.STRING_TYPE).add()
                .property().name(JETON).label("Jeton de la passerelle").type(ProviderConfigProperty.PASSWORD).secret(true).add()
                .property().name(EXPEDITEUR).label("Expéditeur").type(ProviderConfigProperty.STRING_TYPE)
                .defaultValue("PARTENAIRE").add()
                .build();
    }

    @Override
    public Authenticator create(KeycloakSession session) {
        return INSTANCE;
    }

    @Override
    public void init(Config.Scope config) {
    }

    @Override
    public void postInit(KeycloakSessionFactory factory) {
    }

    @Override
    public void close() {
    }
}
