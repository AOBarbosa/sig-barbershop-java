package br.ufrn.sigbarbershop.repository.memory;

import br.ufrn.sigbarbershop.repository.contract.AbstractLoyaltyRepositoriesContractTest;

import br.ufrn.sigbarbershop.repository.LoyaltyRuleRepository;
import br.ufrn.sigbarbershop.repository.PointsMovementRepository;

class InMemoryLoyaltyRepositoriesContractTest extends AbstractLoyaltyRepositoriesContractTest {
    @Override
    protected LoyaltyRuleRepository newRules() {
        return new InMemoryLoyaltyRuleRepository();
    }

    @Override
    protected PointsMovementRepository newMovements() {
        return new InMemoryPointsMovementRepository();
    }
}
