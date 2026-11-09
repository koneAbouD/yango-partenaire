package ci.tmk.partenaire.credit.web;

import java.util.UUID;

import ci.tmk.partenaire.commun.securite.UtilisateurCourant;
import ci.tmk.partenaire.credit.CreditService;
import ci.tmk.partenaire.credit.Remboursement;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/remboursements")
@Tag(name = "Remboursements")
class RemboursementController {

    record RemboursementEspeces(@NotNull UUID chauffeurId, @NotNull @Positive Long montant, String reference) {
    }

    private final CreditService credit;

    RemboursementController(CreditService credit) {
        this.credit = credit;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('GESTIONNAIRE', 'ADMIN')")
    @Operation(summary = "Encaisser un remboursement en espèces (imputation FIFO)")
    Remboursement encaisser(@Valid @RequestBody RemboursementEspeces corps,
                            @RequestHeader(name = "Idempotency-Key", required = false) String cle) {
        return credit.rembourserEnEspeces(corps.chauffeurId(), corps.montant(), corps.reference(),
                UtilisateurCourant.identifiant(), cle);
    }
}
