import apiClient from './apiClient'

export async function getAllMatches() {
  const response = await apiClient.get('/api/matches')
  return response.data
}

export async function getMatchById(matchId) {
  const response = await apiClient.get(`/api/matches/${encodeURIComponent(matchId)}`)
  return response.data
}

export async function getMatchBalls(matchId, sequenceNumber = 0) {
  const since = Number.isInteger(sequenceNumber) && sequenceNumber >= 0
    ? sequenceNumber
    : 0

  const response = await apiClient.get(`/api/matches/${encodeURIComponent(matchId)}/balls`, {
    params: { since },
  })

  return response.data
}
