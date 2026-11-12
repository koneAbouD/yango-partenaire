package ci.tmk.partenaire.application.usecases.credit;

import ci.tmk.partenaire.application.exception.ExceptionMetier;

final class Motifs {

    private Motifs() {
    }

    static void exiger(String motif) {
        if (motif == null || motif.isBlank()) {
            throw new ExceptionMetier("MOTIF_OBLIGATOIRE", "Le motif est obligatoire");
        }
    }
}
