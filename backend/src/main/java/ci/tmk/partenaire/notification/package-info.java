/**
 * File d'envoi des notifications (push, SMS, WhatsApp) avec tentatives, gabarits paramétrables et alertes du
 * back-office. Les modules métier déposent une demande dans leur transaction ; un job envoie.
 */
@ApplicationModule(displayName = "Notifications")
package ci.tmk.partenaire.notification;

import org.springframework.modulith.ApplicationModule;
