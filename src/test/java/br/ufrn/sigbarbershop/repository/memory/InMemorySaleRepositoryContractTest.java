package br.ufrn.sigbarbershop.repository.memory;

import br.ufrn.sigbarbershop.repository.contract.AbstractSaleRepositoryContractTest;

import br.ufrn.sigbarbershop.repository.SaleRepository;

class InMemorySaleRepositoryContractTest extends AbstractSaleRepositoryContractTest {
    @Override
    protected SaleRepository newRepository() {
        return new InMemorySaleRepository();
    }
}
