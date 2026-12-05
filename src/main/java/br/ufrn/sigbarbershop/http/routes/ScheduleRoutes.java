package br.ufrn.sigbarbershop.http.routes;

import br.ufrn.sigbarbershop.domain.AccessPolicy;
import br.ufrn.sigbarbershop.domain.Appointment;
import br.ufrn.sigbarbershop.domain.AppointmentItem;
import br.ufrn.sigbarbershop.domain.AppointmentStatus;
import br.ufrn.sigbarbershop.domain.Role;
import br.ufrn.sigbarbershop.http.Authenticator.CurrentUser;
import br.ufrn.sigbarbershop.http.Request;
import br.ufrn.sigbarbershop.http.Response;
import br.ufrn.sigbarbershop.http.Router;
import br.ufrn.sigbarbershop.http.ValidationException;
import br.ufrn.sigbarbershop.http.dto.AtendimentoVendaDtos.AtendimentoCreate;
import br.ufrn.sigbarbershop.http.dto.AtendimentoVendaDtos.AtendimentoServicoCreate;
import br.ufrn.sigbarbershop.http.dto.AtendimentoVendaDtos.AtendimentoStatusUpdate;
import br.ufrn.sigbarbershop.http.dto.AtendimentoVendaDtos.AtendimentoUpdate;
import br.ufrn.sigbarbershop.http.dto.BarbeiroDtos.BarbeiroCompletoCreate;
import br.ufrn.sigbarbershop.http.dto.BarbeiroDtos.BarbeiroCompletoUpdate;
import br.ufrn.sigbarbershop.http.dto.BarbeiroDtos.BarbeiroCreate;
import br.ufrn.sigbarbershop.http.dto.BarbeiroDtos.BarbeiroUpdate;
import br.ufrn.sigbarbershop.http.dto.BarbeiroDtos.DisponibilidadeCreate;
import br.ufrn.sigbarbershop.http.dto.BarbeiroDtos.DisponibilidadeUpdate;
import br.ufrn.sigbarbershop.service.AppointmentService;
import br.ufrn.sigbarbershop.service.AppointmentUpdate;
import br.ufrn.sigbarbershop.service.AvailabilityService;
import br.ufrn.sigbarbershop.service.AvailabilityUpdate;
import br.ufrn.sigbarbershop.service.BarberService;
import br.ufrn.sigbarbershop.service.BarberView;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Barbers, availabilities and appointments (routes #27–#39, #52–#60). Access as in MIGRATION_PLAN
 * §4.2: barbers readable by anyone (commission only for admins), written by admins; availabilities
 * written by staff; appointments readable by the owner or staff, booked by a client only for
 * themselves, changed by staff.
 */
public final class ScheduleRoutes {

    private final BarberService barbers;
    private final AvailabilityService availabilities;
    private final AppointmentService appointments;
    private final Access access;

    public ScheduleRoutes(BarberService barbers, AvailabilityService availabilities, AppointmentService appointments,
                          Access access) {
        this.barbers = barbers;
        this.availabilities = availabilities;
        this.appointments = appointments;
        this.access = access;
    }

    public void register(Router router) {
        registerBarbers(router);
        registerAvailabilities(router);
        registerAppointments(router);
    }

    private void registerBarbers(Router router) {
        router.add("GET", "/barbeiros", req -> {
            Role viewer = access.optionalRole(req);
            return Response.ok(Views.list(barbers.list(), b -> Views.barber(b, viewer)));
        });
        router.add("GET", "/barbeiros/{id}", req -> {
            Role viewer = access.optionalRole(req);
            return Response.ok(Views.barber(barbers.get(req.intParam("id")), viewer));
        });
        router.add("GET", "/barbeiros/{id}/disponibilidades", req ->
                Response.ok(Views.list(availabilities.listByBarber(req.intParam("id")), Views::availability)));
        router.add("GET", "/barbeiros/{id}/horarios-ocupados", req -> {
            int id = req.intParam("id");
            LocalDateTime from = Params.requiredDateTime(req, "inicio");
            LocalDateTime to = Params.requiredDateTime(req, "fim");
            return Response.ok(Views.list(availabilities.busySlots(id, from, to), Views::busySlot));
        });
        router.add("POST", "/barbeiros", req -> {
            access.admin(req);
            BarbeiroCreate b = BarbeiroCreate.from(req.jsonBody());
            return Response.created(Views.barber(barbers.create(b.pessoaId(), b.apelido(), b.comissao()), Role.ADMIN));
        });
        router.add("POST", "/barbeiros/completo", req -> {
            access.admin(req);
            BarbeiroCompletoCreate b = BarbeiroCompletoCreate.from(req.jsonBody());
            BarberView v = barbers.createComplete(Params.person(b.pessoa()), b.apelido(), b.comissao());
            return Response.created(Views.pair("barbeiro", Views.barber(v.barber(), Role.ADMIN), v.person()));
        });
        router.add("PUT", "/barbeiros/{id}/completo", req -> {
            access.admin(req);
            int id = req.intParam("id");
            BarbeiroCompletoUpdate b = BarbeiroCompletoUpdate.from(req.jsonBody());
            BarberView v = barbers.updateComplete(id, PeopleRoutes.personUpdate(b.pessoa()), barberUpdate(b.barbeiro()));
            return Response.ok(Views.pair("barbeiro", Views.barber(v.barber(), Role.ADMIN), v.person()));
        });
        router.add("PUT", "/barbeiros/{id}", req -> {
            access.admin(req);
            int id = req.intParam("id");
            BarbeiroUpdate b = BarbeiroUpdate.from(req.jsonBody());
            return Response.ok(Views.barber(barbers.update(id, barberUpdate(b)), Role.ADMIN));
        });
        router.add("DELETE", "/barbeiros/{id}", req -> {
            access.admin(req);
            barbers.delete(req.intParam("id"));
            return Response.noContent();
        });
    }

    private void registerAvailabilities(Router router) {
        router.add("GET", "/disponibilidades/{id}", req ->
                Response.ok(Views.availability(availabilities.get(req.intParam("id")))));
        router.add("POST", "/disponibilidades", req -> {
            access.staff(req);
            DisponibilidadeCreate d = DisponibilidadeCreate.from(req.jsonBody());
            return Response.created(Views.availability(
                    availabilities.create(d.barbeiroId(), d.dia(), d.inicio(), d.fim(), d.ativo())));
        });
        router.add("PUT", "/disponibilidades/{id}", req -> {
            access.staff(req);
            int id = req.intParam("id");
            DisponibilidadeUpdate d = DisponibilidadeUpdate.from(req.jsonBody());
            AvailabilityUpdate changes = new AvailabilityUpdate(null, d.dia().value(), d.inicio().value(),
                    d.fim().value(), d.ativo().value());
            return Response.ok(Views.availability(availabilities.update(id, changes)));
        });
        router.add("DELETE", "/disponibilidades/{id}", req -> {
            access.staff(req);
            availabilities.delete(req.intParam("id"));
            return Response.noContent();
        });
    }

    private void registerAppointments(Router router) {
        router.add("GET", "/atendimentos", req -> {
            CurrentUser user = access.user(req);
            List<Appointment> list = user.role().atLeast(Role.STAFF)
                    ? appointments.list() : appointments.listByClient(user.personId());
            return Response.ok(Views.list(list, Views::appointment));
        });
        router.add("GET", "/atendimentos/{id}", req -> Response.ok(Views.appointment(owned(req))));
        router.add("GET", "/atendimentos/{id}/servicos", req -> {
            Appointment a = owned(req);
            return Response.ok(Views.list(appointments.items(a.id()), item -> Views.appointmentItem(a.id(), item)));
        });
        router.add("POST", "/atendimentos/{id}/servicos", req -> {
            Appointment a = owned(req);
            AtendimentoServicoCreate body = AtendimentoServicoCreate.from(req.jsonBody());
            Appointment updated = appointments.addService(a.id(), body.servicoId());
            return Response.created(Views.appointmentItem(a.id(), line(updated, body.servicoId())));
        });
        router.add("DELETE", "/atendimentos/{id}/servicos/{sid}", req -> {
            access.staff(req);
            appointments.removeService(req.intParam("id"), req.intParam("sid"));
            return Response.noContent();
        });
        router.add("POST", "/atendimentos", req -> {
            CurrentUser user = access.user(req);
            AtendimentoCreate body = AtendimentoCreate.from(req.jsonBody());
            AccessPolicy.requireSelfBooking(user.role(), user.personId(), body.clienteId());
            if (body.status() != AppointmentStatus.AGENDADO) {
                // fix P2: a new appointment is always AGENDADO
                throw new ValidationException("literal_error", List.of("body", "status"),
                        "Input should be 'AGENDADO'", body.status().name());
            }
            return Response.created(Views.appointment(appointments.create(body.clienteId(), body.barbeiroId(),
                    body.inicio(), body.fim(), body.observacoes())));
        });
        router.add("PUT", "/atendimentos/{id}", req -> {
            access.staff(req);
            int id = req.intParam("id");
            AtendimentoUpdate b = AtendimentoUpdate.from(req.jsonBody());
            AppointmentUpdate changes = new AppointmentUpdate(b.clienteId().value(), b.barbeiroId().value(),
                    b.inicio().value(), b.fim().value(), b.fim().isNull(), b.status().value(),
                    b.observacoes().value(), b.observacoes().isNull());
            return Response.ok(Views.appointment(appointments.update(id, changes)));
        });
        router.add("PATCH", "/atendimentos/{id}/status", req -> {
            access.staff(req);
            int id = req.intParam("id");
            AtendimentoStatusUpdate body = AtendimentoStatusUpdate.from(req.jsonBody());
            return Response.ok(Views.appointment(appointments.changeStatus(id, body.status())));
        });
        router.add("DELETE", "/atendimentos/{id}", req -> {
            access.staff(req);
            appointments.delete(req.intParam("id"));
            return Response.noContent();
        });
    }

    /** The appointment of the path; 404 first, then 403 unless the caller owns it or is staff. */
    private Appointment owned(Request req) {
        CurrentUser user = access.user(req);
        Appointment a = appointments.get(req.intParam("id"));
        AccessPolicy.requireOwnerOrStaff(user.role(), user.personId(), a.clientId());
        return a;
    }

    private static AppointmentItem line(Appointment appointment, int serviceId) {
        for (AppointmentItem item : appointment.items()) {
            if (item.serviceId() == serviceId) {
                return item;
            }
        }
        throw new IllegalStateException("added service not found");
    }

    private static br.ufrn.sigbarbershop.service.BarberUpdate barberUpdate(BarbeiroUpdate b) {
        return new br.ufrn.sigbarbershop.service.BarberUpdate(b.apelido().value(), b.apelido().isNull(),
                b.comissao().value(), b.comissao().isNull());
    }
}
