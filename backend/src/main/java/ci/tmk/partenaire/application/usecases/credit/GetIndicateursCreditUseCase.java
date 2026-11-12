package ci.tmk.partenaire.application.usecases.credit;

import java.time.Clock;
import java.util.List;

import ci.tmk.partenaire.application.domain.credit.DetteEnRetard;
import ci.tmk.partenaire.application.domain.credit.TableauDeBordCredit;
import ci.tmk.partenaire.application.ports.persistence.IndicateursCreditRepository;
import org.springframework.transaction.annotation.Transactional;

/** Indicateurs du recouvrement (section 4.6) et dettes en retard. */
public class GetIndicateursCreditUseCase {

    private final IndicateursCreditRepository indicateurs;
    private final Clock horloge;

    public GetIndicateursCreditUseCase(IndicateursCreditRepository indicateurs, Clock horloge) {
        this.indicateurs = indicateurs;
        this.horloge = horloge;
    }

    @Transactional(readOnly = true)
    public TableauDeBordCredit tableauDeBord() {
        return indicateurs.tableauDeBord(horloge.instant());
    }

    @Transactional(readOnly = true)
    public List<DetteEnRetard> dettesEnRetard(int limite) {
        return indicateurs.dettesEnRetard(horloge.instant(), Math.min(Math.max(limite, 1), 1000));
    }
}
