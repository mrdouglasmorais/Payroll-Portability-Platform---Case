import type { ReceivingAccount } from '../../shared/api/types'

export type DestinationErrors = {
  banco?: string
  agencia?: string
  conta?: string
}

const BANK = /^[0-9]{3}$/
const AGENCY = /^[0-9]{1,6}$/
const ACCOUNT = /^[0-9]{1,12}(-[0-9X])?$/

export function validateDestination(account: ReceivingAccount): DestinationErrors {
  const errors: DestinationErrors = {}
  if (!account.banco.trim()) {
    errors.banco = 'Informe o banco.'
  } else if (!BANK.test(account.banco.trim())) {
    errors.banco = 'Código do banco deve ter 3 dígitos.'
  }
  if (!account.agencia.trim()) {
    errors.agencia = 'Informe a agência.'
  } else if (!AGENCY.test(account.agencia.trim())) {
    errors.agencia = 'Agência deve ser numérica.'
  }
  if (!account.conta.trim()) {
    errors.conta = 'Informe a conta.'
  } else if (!ACCOUNT.test(account.conta.trim())) {
    errors.conta = 'Conta deve ser numérica com dígito opcional.'
  }
  return errors
}

export function hasDestinationErrors(errors: DestinationErrors): boolean {
  return Object.keys(errors).length > 0
}

export function validateIdentity(beneficiaryId: string, agreementId: string): {
  beneficiaryId?: string
  agreementId?: string
} {
  const errors: { beneficiaryId?: string; agreementId?: string } = {}
  if (!beneficiaryId.trim()) {
    errors.beneficiaryId = 'Informe o beneficiário.'
  }
  if (!agreementId.trim()) {
    errors.agreementId = 'Informe o convênio.'
  }
  return errors
}
