# Image Keycloak avec l'authenticator « téléphone + OTP SMS » et le realm « partenaire ».
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY keycloak-otp-sms/pom.xml .
RUN mvn -q -B dependency:go-offline
COPY keycloak-otp-sms/src ./src
RUN mvn -q -B package

FROM quay.io/keycloak/keycloak:26.8.2 AS builder
ENV KC_DB=postgres KC_HEALTH_ENABLED=true KC_METRICS_ENABLED=true
COPY --from=build /src/target/keycloak-otp-sms.jar /opt/keycloak/providers/
RUN /opt/keycloak/bin/kc.sh build

FROM quay.io/keycloak/keycloak:26.8.2
COPY --from=builder /opt/keycloak/ /opt/keycloak/
COPY realm/ /opt/keycloak/data/import/
ENTRYPOINT ["/opt/keycloak/bin/kc.sh"]
