import apiClient from './apiClient'

export async function getAllMatches(signal) {
  const response = await apiClient.get('/api/matches', { signal })
  return response.data
}

export async function getMatchById(matchId, signal) {
  const response = await apiClient.get(
    `/api/matches/${encodeURIComponent(matchId)}`,
    { signal },
  )
  return response.data
}

export async function getMatchBalls(matchId, sequenceNumber = 0, signal) {
  const since = Number.isInteger(sequenceNumber) && sequenceNumber >= 0
    ? sequenceNumber
    : 0

  const response = await apiClient.get(`/api/matches/${encodeURIComponent(matchId)}/balls`, {
    params: { since },
    signal,
  })

  return response.data
}
