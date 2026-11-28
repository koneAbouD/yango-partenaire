package ci.tmk.partenaire.application.services;

import java.util.Locale;

import ci.tmk.partenaire.application.domain.chauffeur.Telephones;
import ci.tmk.partenaire.application.domain.prospection.IdentiteChiffree;
import ci.tmk.partenaire.application.domain.prospection.IdentiteDechiffree;
import ci.tmk.partenaire.application.exception.ExceptionMetier;
import ci.tmk.partenaire.application.ports.securite.ChiffrementPort;

/** Normalisation, chiffrement et empreintes des données d'identité d'un dossier (section 6.6). */
public class IdentiteService {

    private final ChiffrementPort chiffrement;

    public IdentiteService(ChiffrementPort chiffrement) {
        this.chiffrement = chiffrement;
    }

    /** Lettres et chiffres en majuscules : « CI 123-456 » et « ci123456 » donnent la même empreinte. */
    public static String normaliserNumero(String numero) {
        return numero == null ? "" : numero.replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
    }

    public static String telephoneValide(String saisi) {
        String telephone = Telephones.normaliserIvoirien(saisi);
        if (telephone == null) {
            throw new ExceptionMetier("TELEPHONE_INVALIDE", "Numéro de téléphone invalide : " + saisi);
        }
        return telephone;
    }

    public IdentiteChiffree proteger(String telephone, String numeroPermis, String numeroPiece) {
        String permis = normaliserNumero(numeroPermis);
        // Le permis sert de pièce d'identité (ADR 0019) : le numéro d'une autre pièce est facultatif.
        String piece = numeroPiece == null ? "" : normaliserNumero(numeroPiece);
        if (permis.isEmpty()) {
            throw new ExceptionMetier("IDENTITE_INCOMPLETE", "Le numéro de permis est obligatoire");
        }
        return new IdentiteChiffree(chiffrement.chiffrer(telephone), chiffrement.chiffrer(permis),
                piece.isEmpty() ? null : chiffrement.chiffrer(piece), chiffrement.empreinte("tel:" + telephone),
                chiffrement.empreinte("permis:" + permis),
                piece.isEmpty() ? null : chiffrement.empreinte("piece:" + piece), Telephones.masquer(telephone));
    }

    /** Empreinte d'unicité d'un téléphone normalisé, comme dans {@link #proteger}. */
    public String empreinteTelephone(String telephone) {
        return chiffrement.empreinte("tel:" + telephone);
    }

    /** Empreinte d'unicité d'un numéro de permis, comme dans {@link #proteger}. */
    public String empreintePermis(String numeroPermis) {
        return chiffrement.empreinte("permis:" + normaliserNumero(numeroPermis));
    }

    public IdentiteDechiffree devoiler(IdentiteChiffree identite) {
        return new IdentiteDechiffree(chiffrement.dechiffrer(identite.telephoneChiffre()),
                chiffrement.dechiffrer(identite.permisChiffre()),
                identite.pieceChiffree() == null ? null : chiffrement.dechiffrer(identite.pieceChiffree()));
    }
}
