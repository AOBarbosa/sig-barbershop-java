# 3. Trechos anotados

Oito trechos do código com a especificação JML que o OpenJML verifica. Os sete primeiros são do pacote `domain` e são **provados pelo ESC** (`scripts/verify-esc.sh`). O último é um contrato de repositório, conferido pelo `--check` e exercitado pelos testes. Os números de linha se referem à `main` na data deste documento.

Atalho do caminho: `domain/` = `src/main/java/br/ufrn/sigbarbershop/domain/`.

---

## 3.1 Máquina de estados do atendimento

[`domain/AppointmentStatus.java`](../../src/main/java/br/ufrn/sigbarbershop/domain/AppointmentStatus.java#L10-L24) e [`domain/Appointment.java`](../../src/main/java/br/ufrn/sigbarbershop/domain/Appointment.java#L316-L333)

```java
//@ public normal_behavior
//@   requires next != null;
//@   ensures \result == ((this == AGENDADO && (next == EM_EXECUCAO || next == CANCELADO))
//@                    || (this == EM_EXECUCAO && (next == CONCLUIDO || next == CANCELADO)));
//@ pure
public boolean canTransitionTo(AppointmentStatus next) { ... }

//@ public normal_behavior
//@   requires next != null;
//@   requires status.canTransitionTo(next);
//@   assignable status;
//@   ensures status == next;
//@   ensures \result == (next == AppointmentStatus.CONCLUIDO);
//@ also
//@ public exceptional_behavior
//@   requires next != null;
//@   requires !status.canTransitionTo(next);
//@   assignable \nothing;
//@   signals_only ConflictException;
public boolean changeStatus(AppointmentStatus next) { ... }
```

O `ensures` de `canTransitionTo` é a tabela de transições inteira, então o `switch` da implementação é provado igual a ela. `changeStatus` tem dois comportamentos **disjuntos**: transição válida muda só o `status` e devolve se o atendimento rende pontos (só `→ CONCLUIDO`, decisão D1); transição inválida não muda nada (`assignable \nothing`) e lança `ConflictException`, que vira 409. Isso corrige o defeito P2 do original, que aceitava qualquer troca de status.

---

## 3.2 Sobreposição de intervalos semiabertos

[`domain/DateTimeInterval.java`](../../src/main/java/br/ufrn/sigbarbershop/domain/DateTimeInterval.java#L15-L18)

```java
private final /*@ spec_public @*/ long startSecond;
private final /*@ spec_public @*/ long endSecond;
//@ public invariant startSecond < endSecond;

//@ requires other != null;
//@ ensures \result == (start.isBefore(other.end) && other.start.isBefore(end));
//@ ensures \result == other.overlaps(this);
//@ pure
public boolean overlaps(DateTimeInterval other) {
    return start.isBefore(other.end) && other.start.isBefore(end);
}
```

Intervalos são `[início, fim)`: um atendimento que termina às 10:00 não conflita com outro que começa às 10:00. Além do resultado, o contrato exige que a sobreposição seja **simétrica** (`a.overlaps(b) == b.overlaps(a)`), e o ESC prova isso. O invariante é escrito sobre os segundos em `long`, e não sobre `LocalDateTime`, porque o provador só carrega invariantes sobre campos primitivos de um estado para o outro (restrição R7 de `docs/jml-notes.md`).

---

## 3.3 Invariante de dinheiro e aritmética sem overflow

[`domain/Money.java`](../../src/main/java/br/ufrn/sigbarbershop/domain/Money.java#L12-L80)

```java
public static final long MAX_CENTS = 9_999_999_999L;   // DECIMAL(10,2)
//@ public invariant 0 <= cents && cents <= MAX_CENTS;

//@ public normal_behavior
//@   requires other != null;
//@   requires cents + other.cents <= MAX_CENTS;
//@   ensures \result.cents == cents + other.cents;
//@ also
//@ public exceptional_behavior
//@   requires other != null;
//@   requires cents + other.cents > MAX_CENTS;
//@   signals_only ArithmeticException;
//@ pure
public Money plus(Money other) { ... }
```

Dinheiro é guardado em centavos (`long`), nunca em `double`, e o invariante limita o valor ao que cabe na coluna `DECIMAL(10,2)` do MySQL. O contrato separa os dois casos possíveis da soma: dentro do limite, o resultado é exato; acima, `ArithmeticException`. Como o ESC checa também o overflow de `long` em cada operação, a prova garante que nenhuma conta de dinheiro do domínio dá a volta silenciosamente.

---

## 3.4 Histórico de preços: no máximo um preço vigente

[`domain/PriceHistory.java`](../../src/main/java/br/ufrn/sigbarbershop/domain/PriceHistory.java#L27-L39) e [`changePrice`](../../src/main/java/br/ufrn/sigbarbershop/domain/PriceHistory.java#L132-L171)

```java
//@ public invariant (\forall int i, j; 0 <= i && i < j && j < size;
//@     !(!entries[i].hasEnd && entries[i].active && !entries[j].hasEnd && entries[j].active));

//@ public normal_behavior
//@   requires next != null && next.isCurrent();
//@   ...
//@   ensures size == \old(size) + 1;
//@   ensures currentEntry() == next;
//@   ensures (\forall int k; 0 <= k && k < \old(size); entries[k] == \old(entries[k]));
//@   ensures (\forall int k; 0 <= k && k < \old(size);
//@                \old(!entries[k].hasEnd && entries[k].active) ==> entries[k].endDay == \old(next.startDay()));
public void changePrice(E next) { ... }
```

O invariante diz, com um `\forall` sobre pares de posições, que **nunca há duas entradas vigentes** (sem fim e ativas) no histórico de um serviço ou produto. A pós-condição de `changePrice` descreve a troca de preço completa: a entrada nova vira a vigente, as antigas continuam no mesmo lugar e a que era vigente é fechada exatamente na data de início da nova. O preço fica copiado no atendimento ou na venda, então mudar o catálogo não altera registros antigos.

---

## 3.5 Regra de fidelidade: serviço XOR produto

[`domain/LoyaltyRule.java`](../../src/main/java/br/ufrn/sigbarbershop/domain/LoyaltyRule.java#L28-L54)

```java
//@ public invariant serviceId >= 0 && productId >= 0;
//@ public invariant (serviceId > 0) != (productId > 0);

//@ public normal_behavior
//@   requires serviceId >= 0 && productId >= 0;
//@   requires (serviceId > 0) != (productId > 0);
//@   ...
//@ also
//@ public exceptional_behavior
//@   requires serviceId >= 0 && productId >= 0;
//@   requires (serviceId > 0) == (productId > 0);
//@   signals_only BusinessRuleException;
public LoyaltyRule(int serviceId, int productId, int pointsEarned, int pointsToRedeem, boolean active) { ... }
```

Cada regra pontua **exatamente um** item: um serviço ou um produto, nunca os dois e nunca nenhum. A referência ausente é `0`, porque ids reais são sempre `> 0`, e o XOR vira uma desigualdade entre dois booleanos, `(serviceId > 0) != (productId > 0)`. O construtor que recebe as duas ou nenhuma lança `BusinessRuleException` (422). No banco, a mesma regra é o `CHECK CK_FIDELIDADE_XOR` (decisão D2).

---

## 3.6 Laço com invariante: total bruto da venda

[`domain/Sale.java`](../../src/main/java/br/ufrn/sigbarbershop/domain/Sale.java#L146-L177)

```java
//@ public normal_behavior
//@   ensures 0 <= \result && \result <= (long) size * Money.MAX_CENTS;
//@ pure
public long grossCents() {
    long sum = 0;
    //@ maintaining 0 <= i && i <= size;
    //@ maintaining 0 <= sum && sum <= (long) i * Money.MAX_CENTS;
    //@ decreases size - i;
    for (int i = 0; i < size; i++) {
        sum = sum + items[i].subtotalCents();
    }
    return sum;
}
```

O `maintaining` é o invariante do laço: depois de `i` voltas, a soma é não negativa e no máximo `i` vezes o maior valor de uma linha. Com ele, o ESC prova que a soma **não estoura** o `long` e que o resultado respeita a pós-condição. O `decreases size - i` prova que o laço termina. O total da venda, `max(0, bruto − desconto)`, é especificado em cima deste método.

---

## 3.7 Saldo de pontos nunca negativo

[`domain/PointsLedger.java`](../../src/main/java/br/ufrn/sigbarbershop/domain/PointsLedger.java#L20) e [`redeem`](../../src/main/java/br/ufrn/sigbarbershop/domain/PointsLedger.java#L111-L134)

```java
//@ public invariant 0 <= balance && balance <= MAX_BALANCE;

//@ public normal_behavior
//@   requires cost > 0 && cost <= balance;
//@   assignable balance;
//@   ensures balance == \old(balance) - cost;
//@ also
//@ public exceptional_behavior
//@   requires cost > 0 && cost > balance;
//@   assignable \nothing;
//@   signals_only BusinessRuleException;
public void redeem(long cost) {
    if (cost <= 0) { throw new IllegalArgumentException("cost must be > 0"); }
    if (cost > balance) { throw new BusinessRuleException(DomainMessages.INSUFFICIENT_POINTS); }
    balance = balance - cost;
}
```

O resgate desconta exatamente o custo (`\old(balance) - cost`), e quando o saldo não basta ele não muda nada e lança `BusinessRuleException` ("Saldo de pontos insuficiente", 422). Este é o trecho usado na **mutação controlada** da demonstração: sem o segundo `if`, o ESC acusa que o invariante `0 <= balance` pode ser quebrado e que o `assignable \nothing` do caso de erro não é mais respeitado (ver `04-estrategia-verificacao.md`, passo 4).

---

## 3.8 Contrato de repositório com atributos de modelo

[`repository/PersonRepository.java`](../../src/main/java/br/ufrn/sigbarbershop/repository/PersonRepository.java#L17-L60) e [`repository/memory/InMemoryPersonRepository.java`](../../src/main/java/br/ufrn/sigbarbershop/repository/memory/InMemoryPersonRepository.java#L29-L34)

```java
// interface
//@ public model instance \datagroup contents;
//@ public model instance int count; //@ in contents;
//@ public instance invariant count >= 0;

//@ public normal_behavior
//@   requires person != null && person.id() == 0;
//@   assignable contents, person.id;
//@   ensures person.id() > 0;
//@   ensures !\old(exists(person.id()));
//@   ensures exists(person.id());
//@   ensures count == \old(count) + 1;
void save(Person person);

// implementation in memory
private /*@ spec_public @*/ int n; //@ in count;
//@ public represents count = n;
//@ public invariant n == rows.size();
```

A interface não tem campos, então o contrato fala de **atributos de modelo**: `count` (quantas linhas há) e o grupo de dados `contents`. O `save` promete gerar um id novo e aumentar a contagem em um. A versão em memória liga o modelo ao seu estado real com `represents` (um contador espelhado da tabela interna); na JDBC, o estado abstrato é a própria tabela do MySQL. Assim, **a mesma especificação** vale para as duas, e a suíte abstrata de testes de contrato (`repository/contract`) roda contra ambas: em memória sempre, e contra o MySQL quando `MYSQL_TEST_URL` está definida.
