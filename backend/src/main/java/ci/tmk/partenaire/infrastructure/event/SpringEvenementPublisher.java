package ci.tmk.partenaire.infrastructure.event;

import ci.tmk.partenaire.application.ports.event.EvenementPublisher;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * Publication par Spring ; le registre JDBC de Spring Modulith ({@code event_publication}) rend la livraison
 * aux écouteurs {@code @ApplicationModuleListener} durable et rejouée au redémarrage.
 */
@Component
class SpringEvenementPublisher implements EvenementPublisher {

    private final ApplicationEventPublisher publisher;

    SpringEvenementPublisher(ApplicationEventPublisher publisher) {
        this.publisher = publisher;
    }

    @Override
    public void publier(Object evenement) {
        publisher.publishEvent(evenement);
    }
}
