// Enderecos das APIs: vem do arquivo public/config.js (editavel no servidor, sem recompilar).
const config = window.LOJACARRO_CONFIG || {}
const semBarraFinal = valor => (valor || '').replace(/\/+$/, '')
const API = semBarraFinal(config.API_URL ?? import.meta.env.VITE_API_URL)
const LOGS = semBarraFinal(config.LOGS_URL ?? import.meta.env.VITE_LOGS_URL)

// A API devolve a foto como caminho relativo (/carros/1/foto); aqui ela ganha o endereco da API.
export const urlFoto = caminho => (caminho && caminho.startsWith('/') ? API + caminho : caminho)

export const apiLogs = (path, options = {}) => api(path, options, LOGS)

export async function api(path, options = {}, base = API) {
  const token = sessionStorage.getItem('lojacarro_token')
  const headers = { ...(options.body && !(options.body instanceof FormData) ? { 'Content-Type': 'application/json' } : {}), ...options.headers }
  if (token) headers.Authorization = 'Bearer ' + token
  let response
  try {
    response = await fetch(base + path, { ...options, headers })
  } catch {
    throw new Error('Não foi possível conectar à API. Confira se o backend está ligado.')
  }
  if (!response.ok) {
    const body = await response.json().catch(() => ({}))
    if (response.status === 401 && token) window.dispatchEvent(new Event('lojacarro:unauthorized'))
    throw new Error(body.message || body.detail || ({ 400: 'Confira os dados informados.', 401: 'Faça login novamente.', 403: 'Seu perfil não tem permissão para esta operação.', 404: 'Registro não encontrado.', 409: 'Este registro está em conflito com outro.' }[response.status] || 'Erro na operação (' + response.status + ').'))
  }
  if (response.status === 204) return null
  return response.json().catch(() => null)
}

export const money = value => Number(value || 0).toLocaleString('pt-BR', { style: 'currency', currency: 'BRL' })
export const dateTime = value => value ? new Date(value).toLocaleString('pt-BR', { dateStyle: 'short', timeStyle: 'short' }) : '—'
export const perfilNome = { ADMIN: 'Administrador', GERENTE: 'Gerente', VENDEDOR: 'Vendedor', CLIENT: 'Cliente' }
