package br.ufrn.sigbarbershop.repository.memory;

import br.ufrn.sigbarbershop.repository.contract.AbstractAppointmentRepositoryContractTest;

import br.ufrn.sigbarbershop.repository.AppointmentRepository;

class InMemoryAppointmentRepositoryContractTest extends AbstractAppointmentRepositoryContractTest {
    @Override
    protected AppointmentRepository newRepository() {
        return new InMemoryAppointmentRepository();
    }
}
