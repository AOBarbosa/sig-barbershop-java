package br.ufrn.sigbarbershop.repository.memory;

import br.ufrn.sigbarbershop.repository.contract.AbstractRoleRepositoriesContractTest;

import br.ufrn.sigbarbershop.repository.BarberRepository;
import br.ufrn.sigbarbershop.repository.CashierRepository;
import br.ufrn.sigbarbershop.repository.CustomerRepository;

class InMemoryRoleRepositoriesContractTest extends AbstractRoleRepositoriesContractTest {
    @Override
    protected CustomerRepository newCustomers() {
        return new InMemoryCustomerRepository();
    }

    @Override
    protected CashierRepository newCashiers() {
        return new InMemoryCashierRepository();
    }

    @Override
    protected BarberRepository newBarbers() {
        return new InMemoryBarberRepository();
    }
}
