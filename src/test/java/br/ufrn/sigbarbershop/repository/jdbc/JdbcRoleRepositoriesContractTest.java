package br.ufrn.sigbarbershop.repository.jdbc;

import br.ufrn.sigbarbershop.repository.BarberRepository;
import br.ufrn.sigbarbershop.repository.CashierRepository;
import br.ufrn.sigbarbershop.repository.CustomerRepository;
import br.ufrn.sigbarbershop.repository.contract.AbstractRoleRepositoriesContractTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/** #47: the repository contract suite against MySQL (see {@link MySqlTestDatabase}). */
@EnabledIfEnvironmentVariable(named = MySqlTestDatabase.URL_VARIABLE, matches = ".+")
class JdbcRoleRepositoriesContractTest extends AbstractRoleRepositoriesContractTest {

    @BeforeEach
    void emptyTables() {
        MySqlTestDatabase.truncateAll();
    }

    @Override
    protected CustomerRepository newCustomers() {
        return new JdbcRoleRepositories.Customers(MySqlTestDatabase.runner());
    }

    @Override
    protected CashierRepository newCashiers() {
        return new JdbcRoleRepositories.Cashiers(MySqlTestDatabase.runner());
    }

    @Override
    protected BarberRepository newBarbers() {
        return new JdbcRoleRepositories.Barbers(MySqlTestDatabase.runner());
    }
}
