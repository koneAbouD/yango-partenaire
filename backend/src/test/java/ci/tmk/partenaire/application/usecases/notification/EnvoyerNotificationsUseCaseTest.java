package ci.tmk.partenaire.application.usecases.notification;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

import ci.tmk.partenaire.application.domain.notification.Canal;
import ci.tmk.partenaire.application.domain.notification.Destinataire;
import ci.tmk.partenaire.application.domain.notification.Gabarit;
import ci.tmk.partenaire.application.domain.notification.NotificationAEnvoyer;
import ci.tmk.partenaire.application.domain.notification.NotificationEnvoyee;
import ci.tmk.partenaire.application.domain.notification.ParametresNotification;
import ci.tmk.partenaire.application.ports.notification.EnvoyeurCanal;
import ci.tmk.partenaire.application.ports.persistence.NotificationRepository;
import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import org.junit.jupiter.api.Test;

/** Test unitaire pur : faux adaptateurs pour la file et les fournisseurs. */
class EnvoyerNotificationsUseCaseTest {

    private static final Instant MAINTENANT = Instant.parse("2026-11-12T10:00:00Z");
    private static final ParametresNotification CONF = new ParametresNotification(
            List.of(Duration.ofMinutes(1), Duration.ofMinutes(5)), 10, "https://payer");
    private static final ExecuteurTransactionnel SANS_TRANSACTION = new ExecuteurTransactionnel() {
        @Override
        public <T> T executer(Supplier<T> traitement) {
            return traitement.get();
        }
    };

    record Reprogrammation(boolean abandon, int tentatives, Instant prochaine) {
    }

    static class FileEnMemoire implements NotificationRepository {
        final List<NotificationAEnvoyer> file = new ArrayList<>();
        final List<UUID> envoyees = new ArrayList<>();
        final Map<UUID, Reprogrammation> reprogrammees = new HashMap<>();
        final Map<UUID, List<String>> appareils = new HashMap<>();

        @Override
        public List<NotificationAEnvoyer> aEnvoyer(Instant maintenant, int limite) {
            return List.copyOf(file);
        }

        @Override
        public List<String> jetonsPush(UUID chauffeurId) {
            return appareils.getOrDefault(chauffeurId, List.of());
        }

        @Override
        public void marquerEnvoyee(UUID id) {
            envoyees.add(id);
        }

        @Override
        public void reprogrammer(UUID id, boolean abandon, int tentatives, String erreur, Instant prochaine) {
            reprogrammees.put(id, new Reprogrammation(abandon, tentatives, prochaine));
        }

        @Override
        public Optional<Gabarit> gabarit(String code, Canal canal) {
            return Optional.empty();
        }

        @Override
        public void inserer(Destinataire d, Canal c, String g, String t, String contenu, String r) {
        }

        @Override
        public List<NotificationEnvoyee> alertesNonLues(Set<String> roles, int limite) {
            return List.of();
        }

        @Override
        public List<NotificationEnvoyee> pushDuChauffeur(UUID chauffeurId, int limite) {
            return List.of();
        }

        @Override
        public boolean marquerLue(UUID id, String par) {
            return false;
        }

        @Override
        public void enregistrerAppareil(UUID chauffeurId, String jetonPush, String plateforme) {
        }

        @Override
        public void supprimerAppareil(UUID chauffeurId, String jetonPush) {
        }

        @Override
        public void supprimerAppareils(List<String> jetonsPush) {
        }
    }

    static class Envoyeur implements EnvoyeurCanal {
        final Canal canal;
        final boolean enPanne;
        final List<List<String>> jetonsRecus = new ArrayList<>();

        Envoyeur(Canal canal, boolean enPanne) {
            this.canal = canal;
            this.enPanne = enPanne;
        }

        @Override
        public Canal canal() {
            return canal;
        }

        @Override
        public void envoyer(String telephone, List<String> jetonsPush, String titre, String contenu) {
            if (enPanne) {
                throw new IllegalStateException("Passerelle indisponible");
            }
            jetonsRecus.add(jetonsPush);
        }
    }

    private final FileEnMemoire file = new FileEnMemoire();

    private EnvoyerNotificationsUseCase casDUsage(EnvoyeurCanal... envoyeurs) {
        return new EnvoyerNotificationsUseCase(file, List.of(envoyeurs), SANS_TRANSACTION, CONF,
                Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    }

    private NotificationAEnvoyer notification(Canal canal, int tentatives, UUID chauffeur) {
        NotificationAEnvoyer n = new NotificationAEnvoyer(UUID.randomUUID(), Destinataire.Type.CHAUFFEUR,
                chauffeur.toString(), "+2250701020304", canal, "Titre", "Contenu", tentatives);
        file.file.add(n);
        return n;
    }

    @Test
    void pushEnvoyeAuxAppareilsDuChauffeur() {
        UUID chauffeur = UUID.randomUUID();
        file.appareils.put(chauffeur, List.of("jeton-1", "jeton-2"));
        NotificationAEnvoyer n = notification(Canal.PUSH, 0, chauffeur);
        Envoyeur push = new Envoyeur(Canal.PUSH, false);

        assertThat(casDUsage(push).executer()).isEqualTo(1);

        assertThat(file.envoyees).containsExactly(n.id());
        assertThat(push.jetonsRecus).containsExactly(List.of("jeton-1", "jeton-2"));
    }

    @Test
    void echecReprogrammeAvecBackoffPuisAbandon() {
        NotificationAEnvoyer premiere = notification(Canal.SMS, 0, UUID.randomUUID());
        NotificationAEnvoyer derniere = notification(Canal.SMS, 2, UUID.randomUUID());

        casDUsage(new Envoyeur(Canal.SMS, true)).executer();

        assertThat(file.envoyees).isEmpty();
        assertThat(file.reprogrammees.get(premiere.id()))
                .isEqualTo(new Reprogrammation(false, 1, MAINTENANT.plus(Duration.ofMinutes(1))));
        assertThat(file.reprogrammees.get(derniere.id()).abandon()).isTrue();
    }

    @Test
    void canalSansFournisseurReprogramme() {
        NotificationAEnvoyer n = notification(Canal.WHATSAPP, 0, UUID.randomUUID());

        casDUsage(new Envoyeur(Canal.SMS, false)).executer();

        assertThat(file.reprogrammees).containsKey(n.id());
    }
}
