package br.ufrn.sigbarbershop.repository.memory;

import br.ufrn.sigbarbershop.repository.contract.AbstractCatalogRepositoriesContractTest;

import br.ufrn.sigbarbershop.repository.ProductRepository;
import br.ufrn.sigbarbershop.repository.ServiceOfferingRepository;

class InMemoryCatalogRepositoriesContractTest extends AbstractCatalogRepositoriesContractTest {
    @Override
    protected ServiceOfferingRepository newServices() {
        return new InMemoryServiceOfferingRepository();
    }

    @Override
    protected ProductRepository newProducts() {
        return new InMemoryProductRepository();
    }
}
