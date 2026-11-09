/**
 * Activité des chauffeurs (section 3.5) : commandes et transactions brutes synchronisées depuis Yango (upsert,
 * fenêtre glissante + rattrapage nocturne) et agrégat {@code activite_journaliere}, source unique des modules
 * fidélité, promotion et prospection.
 */
@ApplicationModule(displayName = "Activité")
package ci.tmk.partenaire.activite;

import org.springframework.modulith.ApplicationModule;
