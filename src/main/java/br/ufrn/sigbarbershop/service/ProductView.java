package br.ufrn.sigbarbershop.service;

import br.ufrn.sigbarbershop.domain.Product;
import br.ufrn.sigbarbershop.domain.ProductPriceEntry;

/**
 * A product with its current price entry ({@code ProdutoResponse}). {@code current} is
 * {@code null} when the product has no current price. Hiding the cost price from non-admins is
 * done by the HTTP layer ({@code ResponseMasking}).
 */
public record ProductView(Product product, /*@ nullable @*/ ProductPriceEntry current) {
}
