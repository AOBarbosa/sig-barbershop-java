package br.ufrn.sigbarbershop.repository.jdbc;

import br.ufrn.sigbarbershop.repository.LoyaltyRuleRepository;
import br.ufrn.sigbarbershop.repository.PointsMovementRepository;
import br.ufrn.sigbarbershop.repository.contract.AbstractLoyaltyRepositoriesContractTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/** #47: the repository contract suite against MySQL (see {@link MySqlTestDatabase}). */
@EnabledIfEnvironmentVariable(named = MySqlTestDatabase.URL_VARIABLE, matches = ".+")
class JdbcLoyaltyRepositoriesContractTest extends AbstractLoyaltyRepositoriesContractTest {

    @BeforeEach
    void emptyTables() {
        MySqlTestDatabase.truncateAll();
    }

    @Override
    protected LoyaltyRuleRepository newRules() {
        return new JdbcLoyaltyRepositories.Rules(MySqlTestDatabase.runner());
    }

    @Override
    protected PointsMovementRepository newMovements() {
        return new JdbcLoyaltyRepositories.Movements(MySqlTestDatabase.runner());
    }
}
