/**
 * Intégration Yango Fleet API (section 3) : client résilient, outbox des écritures sur le solde chauffeur,
 * suivi des synchronisations et référentiels (règles de travail, catégories de transactions).
 * <p>
 * Les autres modules n'utilisent que les types de ce paquet ; {@code internal} et {@code web} sont privés.
 */
@ApplicationModule(displayName = "Yango Fleet API")
package ci.tmk.partenaire.yango;

import org.springframework.modulith.ApplicationModule;
