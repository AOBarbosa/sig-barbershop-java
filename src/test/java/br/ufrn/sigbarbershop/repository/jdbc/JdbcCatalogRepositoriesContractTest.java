package br.ufrn.sigbarbershop.repository.jdbc;

import br.ufrn.sigbarbershop.repository.ProductRepository;
import br.ufrn.sigbarbershop.repository.ServiceOfferingRepository;
import br.ufrn.sigbarbershop.repository.contract.AbstractCatalogRepositoriesContractTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/** #47: the repository contract suite against MySQL (see {@link MySqlTestDatabase}). */
@EnabledIfEnvironmentVariable(named = MySqlTestDatabase.URL_VARIABLE, matches = ".+")
class JdbcCatalogRepositoriesContractTest extends AbstractCatalogRepositoriesContractTest {

    @BeforeEach
    void emptyTables() {
        MySqlTestDatabase.truncateAll();
    }

    @Override
    protected ServiceOfferingRepository newServices() {
        return new JdbcCatalogRepositories.Services(MySqlTestDatabase.runner());
    }

    @Override
    protected ProductRepository newProducts() {
        return new JdbcCatalogRepositories.Products(MySqlTestDatabase.runner());
    }
}
