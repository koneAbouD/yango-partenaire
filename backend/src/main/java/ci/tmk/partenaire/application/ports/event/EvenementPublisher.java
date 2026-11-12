package ci.tmk.partenaire.application.ports.event;

/**
 * Publication d'un événement métier. Publié dans une transaction, il n'est délivré qu'après validation de
 * celle-ci (registre d'événements persistant).
 */
public interface EvenementPublisher {

    void publier(Object evenement);
}
