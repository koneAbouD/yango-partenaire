# Image Keycloak du realm « partenaire ». L'authentification passe par le backend (ADR 0013) : connexion par
# mot de passe (client partenaire-backend) et, après un code OTP vérifié par le backend, émission de jetons par
# échange (impersonation par le compte de service partenaire-admin), qui exige ces deux options.
FROM quay.io/keycloak/keycloak:26.8.2 AS builder
ENV KC_DB=postgres KC_HEALTH_ENABLED=true KC_METRICS_ENABLED=true \
    KC_FEATURES=token-exchange,admin-fine-grained-authz:v1
RUN /opt/keycloak/bin/kc.sh build

FROM quay.io/keycloak/keycloak:26.8.2
COPY --from=builder /opt/keycloak/ /opt/keycloak/
COPY realm/ /opt/keycloak/data/import/
ENTRYPOINT ["/opt/keycloak/bin/kc.sh"]
