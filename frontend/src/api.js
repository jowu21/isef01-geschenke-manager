export const API_BASIS_URL = import.meta.env.VITE_API_BASE_URL || '/api/v1'
export async function csrfTokenAnfordern() {
  const response = await fetch(`${API_BASIS_URL}/auth/csrf`, {
    method: 'GET',
    credentials: 'include',
  })

  if (!response.ok) {
    throw new Error('Der CSRF-Token konnte nicht angefordert werden.')
  }
}
export function csrfTokenAuslesen() {
  const cookie = document.cookie
    .split('; ')
    .find(eintrag => eintrag.startsWith('XSRF-TOKEN='))

  return cookie
    ? decodeURIComponent(cookie.substring('XSRF-TOKEN='.length))
    : null
}
export async function anmelden(benutzername, passwort) {
  const csrfToken = csrfTokenAuslesen()

  if (!csrfToken) {
    throw new Error('Der CSRF-Token fehlt.')
  }

  const response = await fetch(`${API_BASIS_URL}/auth/login`, {
    method: 'POST',
    credentials: 'include',
    headers: {
      'Content-Type': 'application/json',
      'X-XSRF-TOKEN': csrfToken,
    },
    body: JSON.stringify({
      username: benutzername,
      password: passwort,
    }),
  })

  if (!response.ok) {
    const fehlerdaten = await response.json().catch(() => null)
    throw new Error(fehlerdaten?.code || 'Anmeldung fehlgeschlagen.')
  }

  return response.json()
}
export async function kontoAbrufen() {
  const response = await fetch(`${API_BASIS_URL}/account`, {
    method: 'GET',
    credentials: 'include',
  })

  if (response.status === 401) {
    return null
  }

  if (!response.ok) {
    throw new Error('Das Benutzerkonto konnte nicht abgerufen werden.')
  }

  return response.json()
}
export async function abmelden() {
  const csrfToken = csrfTokenAuslesen()

  if (!csrfToken) {
    throw new Error('Der CSRF-Token fehlt.')
  }

  const response = await fetch(`${API_BASIS_URL}/auth/logout`, {
    method: 'POST',
    credentials: 'include',
    headers: {
      'X-XSRF-TOKEN': csrfToken,
    },
  })

  if (!response.ok) {
    throw new Error('Die Abmeldung ist fehlgeschlagen.')
  }
}
export async function apiSchreiben(pfad, methode, daten = null) {
  await csrfTokenAnfordern()

  const csrfToken = csrfTokenAuslesen()

  if (!csrfToken) {
    throw new Error('Der CSRF-Token fehlt.')
  }

  const istFormData = daten instanceof FormData

  const headers = {
    'X-XSRF-TOKEN': csrfToken,
  }

  if (!istFormData && daten !== null) {
    headers['Content-Type'] = 'application/json'
  }

  const response = await fetch(`${API_BASIS_URL}${pfad}`, {
    method: methode,
    credentials: 'include',
    headers,
    body: daten === null
      ? undefined
      : istFormData
        ? daten
        : JSON.stringify(daten),
  })

  if (!response.ok) {
    const fehlerdaten = await response.json().catch(() => null)

    const fehler = new Error(
      fehlerdaten?.code || `HTTP ${response.status}`
    )

    fehler.status = response.status

    throw fehler
  }

  if (response.status === 204) {
    return null
  }

  return response.json()
}