package br.ufrn.sigbarbershop.repository.memory;

import br.ufrn.sigbarbershop.repository.contract.AbstractPhoneRepositoryContractTest;

import br.ufrn.sigbarbershop.repository.PhoneRepository;

class InMemoryPhoneRepositoryContractTest extends AbstractPhoneRepositoryContractTest {
    @Override
    protected PhoneRepository newRepository() {
        return new InMemoryPhoneRepository();
    }
}
