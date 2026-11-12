package ci.tmk.partenaire.application.ports.stockage;

/** Stockage des documents (photos des dossiers), chiffrés au repos par l'adaptateur. */
public interface StockageDocuments {

    void enregistrer(String cle, byte[] contenu);

    byte[] lire(String cle);
}
