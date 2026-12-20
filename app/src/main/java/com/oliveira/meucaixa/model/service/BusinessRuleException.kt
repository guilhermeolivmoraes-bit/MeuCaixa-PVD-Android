package com.oliveira.meucaixa.model.service

/** Operação recusada por uma regra do negócio; [message] é próprio para exibir ao operador. */
class BusinessRuleException(override val message: String) : IllegalStateException(message)
