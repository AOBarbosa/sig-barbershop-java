package br.ufrn.sigbarbershop.service;

import br.ufrn.sigbarbershop.domain.ServiceOffering;
import br.ufrn.sigbarbershop.domain.ServicePriceEntry;

/**
 * A service with its current price entry ({@code ServicoResponse}: price, duration and points come
 * from the current history row). {@code current} is {@code null} when the service has no current
 * price.
 */
public record ServiceOfferingView(ServiceOffering service, /*@ nullable @*/ ServicePriceEntry current) {
}
