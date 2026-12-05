package br.ufrn.sigbarbershop.repository.memory;

import br.ufrn.sigbarbershop.repository.contract.AbstractPersonRepositoryContractTest;

import br.ufrn.sigbarbershop.repository.PersonRepository;

class InMemoryPersonRepositoryContractTest extends AbstractPersonRepositoryContractTest {
    @Override
    protected PersonRepository newRepository() {
        return new InMemoryPersonRepository();
    }
}
