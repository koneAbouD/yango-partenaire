package ci.tmk.partenaire.infrastructure.transaction;

import java.util.function.Supplier;

import ci.tmk.partenaire.application.ports.transaction.ExecuteurTransactionnel;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
class SpringExecuteurTransactionnel implements ExecuteurTransactionnel {

    private final TransactionTemplate transaction;

    SpringExecuteurTransactionnel(TransactionTemplate transaction) {
        this.transaction = transaction;
    }

    @Override
    public <T> T executer(Supplier<T> traitement) {
        return transaction.execute(statut -> traitement.get());
    }
}
