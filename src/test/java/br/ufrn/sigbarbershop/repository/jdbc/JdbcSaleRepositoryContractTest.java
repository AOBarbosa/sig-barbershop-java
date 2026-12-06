package br.ufrn.sigbarbershop.repository.jdbc;

import br.ufrn.sigbarbershop.repository.SaleRepository;
import br.ufrn.sigbarbershop.repository.contract.AbstractSaleRepositoryContractTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/** #47: the repository contract suite against MySQL (see {@link MySqlTestDatabase}). */
@EnabledIfEnvironmentVariable(named = MySqlTestDatabase.URL_VARIABLE, matches = ".+")
class JdbcSaleRepositoryContractTest extends AbstractSaleRepositoryContractTest {

    @BeforeEach
    void emptyTables() {
        MySqlTestDatabase.truncateAll();
    }

    @Override
    protected SaleRepository newRepository() {
        return new JdbcAggregateRepositories.Sales(MySqlTestDatabase.runner());
    }
}
