package br.ufrn.sigbarbershop.repository.jdbc;

import br.ufrn.sigbarbershop.repository.PhoneRepository;
import br.ufrn.sigbarbershop.repository.contract.AbstractPhoneRepositoryContractTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/** #47: the repository contract suite against MySQL (see {@link MySqlTestDatabase}). */
@EnabledIfEnvironmentVariable(named = MySqlTestDatabase.URL_VARIABLE, matches = ".+")
class JdbcPhoneRepositoryContractTest extends AbstractPhoneRepositoryContractTest {

    @BeforeEach
    void emptyTables() {
        MySqlTestDatabase.truncateAll();
    }

    @Override
    protected PhoneRepository newRepository() {
        return new JdbcPhoneRepository(MySqlTestDatabase.runner());
    }
}
