package br.ufrn.sigbarbershop.domain;

/** Payment method of a sale (database ENUM {@code forma_pagamento}). */
public enum PaymentMethod {
    DINHEIRO, PIX, CARTAO_CREDITO, CARTAO_DEBITO, OUTRO
}
