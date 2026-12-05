package br.ufrn.sigbarbershop.domain;

/**
 * Central catalog of the {@code detail} messages of the original API (ASCII, no accents).
 * Grouped by the exception type that carries them.
 */
public final class DomainMessages {

    private DomainMessages() {
    }

    // 401 Unauthorized
    public static final String NOT_AUTHENTICATED = "Nao autenticado";
    public static final String INVALID_TOKEN = "Token invalido ou expirado";
    public static final String USER_NOT_FOUND = "Usuario nao encontrado";
    public static final String INVALID_CREDENTIALS = "Email ou senha invalidos";

    // 403 Forbidden
    public static final String NO_ROLE = "Pessoa sem papel de acesso definido";
    public static final String ADMIN_ONLY = "Acesso restrito a administradores";
    public static final String STAFF_ONLY = "Acesso restrito a funcionarios";
    public static final String OWNER_OR_STAFF_ONLY = "Acesso restrito ao proprio cliente ou a funcionarios";
    public static final String CLIENT_SELF_BOOKING_ONLY = "Cliente so pode agendar atendimento para si mesmo";

    // 404 Not Found
    public static final String PERSON_NOT_FOUND = "Pessoa nao encontrada";
    public static final String PHONE_NOT_FOUND = "Telefone nao encontrado";
    public static final String CLIENT_NOT_FOUND = "Cliente nao encontrado";
    public static final String CASHIER_NOT_FOUND = "Caixa nao encontrado";
    public static final String BARBER_NOT_FOUND = "Barbeiro nao encontrado";
    public static final String AVAILABILITY_NOT_FOUND = "Disponibilidade nao encontrada";
    public static final String SERVICE_NOT_FOUND = "Servico nao encontrado";
    public static final String PRODUCT_NOT_FOUND = "Produto nao encontrado";
    public static final String APPOINTMENT_NOT_FOUND = "Atendimento nao encontrado";
    public static final String SALE_NOT_FOUND = "Venda nao encontrada";
    public static final String LOYALTY_NOT_FOUND = "Fidelidade nao encontrada";
    public static final String SERVICE_NOT_LINKED = "Servico nao vinculado ao atendimento";
    public static final String PRODUCT_NOT_LINKED = "Produto nao vinculado a venda";

    // 409 Conflict
    public static final String CPF_TAKEN = "CPF ja cadastrado";
    public static final String EMAIL_TAKEN = "Email ja cadastrado";
    public static final String PERSON_HAS_LINKS = "Pessoa possui vinculos (cliente, barbeiro ou caixa)";
    public static final String ALREADY_CLIENT = "Pessoa ja esta cadastrada como cliente";
    public static final String ALREADY_CASHIER = "Pessoa ja esta cadastrada como caixa";
    public static final String ALREADY_BARBER = "Pessoa ja esta cadastrada como barbeiro";
    public static final String CLIENT_HAS_LINKS = "Cliente possui atendimentos, vendas ou historico de pontos";
    public static final String CASHIER_HAS_SALES = "Caixa possui vendas vinculadas";
    public static final String BARBER_HAS_APPOINTMENTS = "Barbeiro possui atendimentos vinculados";
    public static final String AVAILABILITY_OVERLAP = "Barbeiro ja possui disponibilidade sobreposta neste dia";
    public static final String SERVICE_HAS_APPOINTMENTS = "Servico possui atendimentos vinculados";
    public static final String PRODUCT_HAS_MOVEMENTS = "Produto possui movimentacoes vinculadas";
    public static final String SERVICE_HAS_LOYALTY_RULE = "Servico possui regra de fidelidade vinculada";
    public static final String PRODUCT_HAS_LOYALTY_RULE = "Produto possui regra de fidelidade vinculada";
    public static final String SALE_HAS_POINTS = "Venda possui historico de pontos";
    /** Duplicate phone of a person: 409 instead of the original 500 (finding N9). */
    public static final String PHONE_TAKEN = "Telefone ja cadastrado para esta pessoa";
    public static final String SERVICE_ALREADY_LINKED = "Servico ja vinculado ao atendimento";
    public static final String PRODUCT_ALREADY_LINKED = "Produto ja vinculado a venda";
    /** Like a sale with points (D5/N3 family): the history is auditable, so no delete. */
    public static final String APPOINTMENT_HAS_POINTS = "Atendimento possui historico de pontos";
    public static final String LOYALTY_HAS_POINTS = "Fidelidade possui historico de pontos";
    public static final String LOYALTY_ACTIVE_RULE_EXISTS = "Item ja possui regra de fidelidade ativa";
    public static final String SLOT_UNAVAILABLE = "Horario indisponivel para este barbeiro";
    public static final String APPOINTMENT_NOT_OPEN = "Atendimento nao esta aberto";
    public static final String SALE_NOT_OPEN = "Venda nao esta aberta";
    public static final String INVALID_STATUS_TRANSITION = "Transicao de status invalida";

    // 422 Business rule
    public static final String OUTSIDE_AVAILABILITY = "Horario fora da disponibilidade do barbeiro";
    public static final String LOYALTY_XOR = "Fidelidade deve referenciar exatamente um de SERVICO ou PRODUTO";
    public static final String NO_CASHIER_FOR_POINTS = "Nenhum caixa cadastrado para registrar pontos";
    public static final String END_BEFORE_START = "hora_fim deve ser posterior a hora_inicio";
    public static final String SERVICE_WITHOUT_PRICE = "Servico sem preco vigente";
    public static final String PRODUCT_WITHOUT_PRICE = "Produto sem preco vigente";
    public static final String INSUFFICIENT_POINTS = "Saldo de pontos insuficiente";
    public static final String LOYALTY_NOT_REDEEMABLE = "Fidelidade nao permite resgate";
    public static final String REDEEM_ORIGIN_MISMATCH = "Origem do resgate deve ser uma venda ou um atendimento do cliente";
}
