package br.ufrn.sigbarbershop.repository.jdbc;

import br.ufrn.sigbarbershop.repository.AvailabilityRepository;
import br.ufrn.sigbarbershop.repository.contract.AbstractAvailabilityRepositoryContractTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/** #47: the repository contract suite against MySQL (see {@link MySqlTestDatabase}). */
@EnabledIfEnvironmentVariable(named = MySqlTestDatabase.URL_VARIABLE, matches = ".+")
class JdbcAvailabilityRepositoryContractTest extends AbstractAvailabilityRepositoryContractTest {

    @BeforeEach
    void emptyTables() {
        MySqlTestDatabase.truncateAll();
    }

    @Override
    protected AvailabilityRepository newRepository() {
        return new JdbcAvailabilityRepository(MySqlTestDatabase.runner());
    }
}
