package ci.tmk.partenaire.application.ports.auth;

/** Empreinte à sens unique des codes OTP. */
public interface EmpreinteOtp {

    String empreinte(String code);

    boolean correspond(String code, String empreinte);
}
