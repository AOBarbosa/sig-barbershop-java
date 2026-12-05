package br.ufrn.sigbarbershop.repository.memory;

import br.ufrn.sigbarbershop.repository.contract.AbstractAvailabilityRepositoryContractTest;

import br.ufrn.sigbarbershop.repository.AvailabilityRepository;

class InMemoryAvailabilityRepositoryContractTest extends AbstractAvailabilityRepositoryContractTest {
    @Override
    protected AvailabilityRepository newRepository() {
        return new InMemoryAvailabilityRepository();
    }
}
