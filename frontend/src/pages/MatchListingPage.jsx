import { useCallback, useEffect, useRef, useState } from 'react'
import { RefreshCw } from 'lucide-react'
import MatchCard from '../components/MatchCard'
import { getAllMatches } from '../api/matchApi'

function MatchListingPage() {
  const [matches, setMatches] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const requestControllerRef = useRef(null)

  const loadMatches = useCallback(async () => {
    requestControllerRef.current?.abort()
    const controller = new AbortController()
    requestControllerRef.current = controller

    setLoading(true)
    setError(null)

    try {
      const data = await getAllMatches(controller.signal)
      if (!controller.signal.aborted) {
        setMatches(Array.isArray(data) ? data : [])
      }
    } catch (requestError) {
      if (!controller.signal.aborted) {
        setError(requestError)
      }
    } finally {
      if (!controller.signal.aborted) {
        setLoading(false)
      }
    }
  }, [])

  useEffect(() => {
    loadMatches()
    return () => requestControllerRef.current?.abort()
  }, [loadMatches])

  const liveCount = matches.filter((match) => match.status === 'LIVE').length

  return (
    <div className="app-shell">
      <header className="site-header">
        <div className="header-inner">
          <a className="brand" href="/" aria-label="Krikbuzz Live home">
            <span className="brand-mark" aria-hidden="true">K</span>
            <span>
              <strong>Krikbuzz</strong>
              <small>LIVE</small>
            </span>
          </a>

          <nav className="main-nav" aria-label="Primary navigation">
            <a className="nav-link active" href="/">Matches</a>
            <span className="nav-status" aria-label={`${liveCount} live matches`}>
              <span className="live-dot" aria-hidden="true" />
              {liveCount} live
            </span>
          </nav>
        </div>
      </header>

      <main className="main-content">
        <section className="page-heading" aria-labelledby="matches-heading">
          <div>
            <p className="eyebrow">Match centre</p>
            <h1 id="matches-heading">Matches</h1>
          </div>
          <button
            type="button"
            className="refresh-button"
            onClick={loadMatches}
            disabled={loading}
          >
            <RefreshCw className={loading ? 'refresh-icon spinning' : 'refresh-icon'} size={18} />
            <span>Refresh</span>
          </button>
        </section>

        {loading ? (
          <section className="match-grid" aria-label="Loading matches" aria-busy="true">
            {[1, 2, 3].map((item) => (
              <div className="match-card skeleton-card" key={item} aria-hidden="true">
                <div className="skeleton skeleton-status" />
                <div className="skeleton skeleton-team" />
                <div className="skeleton skeleton-team" />
                <div className="skeleton skeleton-score" />
              </div>
            ))}
          </section>
        ) : error ? (
          <section className="state-panel error-panel" role="alert">
            <p className="state-label">Unable to load matches</p>
            <h2>Connection problem</h2>
            <p>{error.message}</p>
            <button type="button" className="state-button" onClick={loadMatches}>
              Try again
            </button>
          </section>
        ) : matches.length === 0 ? (
          <section className="state-panel">
            <p className="state-label">Match centre</p>
            <h2>No matches available</h2>
            <p>There are no matches to display right now.</p>
            <button type="button" className="state-button" onClick={loadMatches}>
              Refresh
            </button>
          </section>
        ) : (
          <section className="match-grid" aria-label="Match list">
            {matches.map((match) => (
              <MatchCard match={match} key={match.id} />
            ))}
          </section>
        )}
      </main>
    </div>
  )
}

export default MatchListingPage
