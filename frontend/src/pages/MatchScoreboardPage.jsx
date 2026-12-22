import { useCallback, useEffect, useRef, useState } from 'react'
import { ArrowLeft, RefreshCw } from 'lucide-react'
import { Link, useParams } from 'react-router-dom'
import { getMatchBalls, getMatchById } from '../api/matchApi'
import { useMatchWebSocket } from '../hooks/useMatchWebSocket'
import BallFeed from '../components/BallFeed'

function formatOvers(legalBallsBowled) {
  const balls = Number.isInteger(legalBallsBowled) ? legalBallsBowled : 0
  return `${Math.floor(balls / 6)}.${balls % 6}`
}

function formatCreatedAt(createdAt) {
  if (!createdAt) {
    return null
  }

  const date = new Date(createdAt)
  if (Number.isNaN(date.getTime())) {
    return null
  }

  return new Intl.DateTimeFormat(undefined, {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(date)
}

function MatchScoreboardPage() {
  const { matchId } = useParams()
  const [match, setMatch] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [notFound, setNotFound] = useState(false)
  const requestControllerRef = useRef(null)
  const requestVersionRef = useRef(0)
  const ballRequestControllerRef = useRef(null)
  const [balls, setBalls] = useState([])
  const [ballsLoading, setBallsLoading] = useState(false)
  const [ballsError, setBallsError] = useState(null)

  const invalidMatchId =
    !/^\d+$/.test(matchId ?? '') || Number(matchId) <= 0

  const loadMatch = useCallback(async () => {
    if (invalidMatchId) {
      setLoading(false)
      setMatch(null)
      setError(null)
      setNotFound(true)
      return
    }

    requestControllerRef.current?.abort()
    const controller = new AbortController()
    const requestVersion = ++requestVersionRef.current
    requestControllerRef.current = controller

    setLoading(true)
    setError(null)
    setNotFound(false)

    try {
      const data = await getMatchById(matchId, controller.signal)
      if (!controller.signal.aborted
        && requestVersion === requestVersionRef.current) {
        setMatch(data)
      }
    } catch (requestError) {
      if (!controller.signal.aborted
        && requestVersion === requestVersionRef.current) {
        if (requestError.status === 404) {
          setNotFound(true)
        } else {
          setError(requestError)
        }
      }
    } finally {
      if (!controller.signal.aborted
        && requestVersion === requestVersionRef.current) {
        setLoading(false)
      }
    }
  }, [invalidMatchId, matchId])

  useEffect(() => {
    loadMatch()
    return () => requestControllerRef.current?.abort()
  }, [loadMatch])

  const loadBalls = useCallback(async () => {
    if (invalidMatchId) {
      setBalls([])
      setBallsLoading(false)
      setBallsError(null)
      return
    }

    ballRequestControllerRef.current?.abort()
    const controller = new AbortController()
    ballRequestControllerRef.current = controller
    setBallsLoading(true)
    setBallsError(null)

    try {
      const response = await getMatchBalls(matchId, 0, controller.signal)
      if (!controller.signal.aborted) {
        const deliveredBalls = Array.isArray(response?.balls) ? response.balls : []
        setBalls((current) => {
          const combined = new Map()
          current.forEach((ball) => {
            if (Number.isInteger(ball.sequenceNumber)) {
              combined.set(ball.sequenceNumber, ball)
            }
          })
          deliveredBalls.forEach((ball) => {
            if (Number.isInteger(ball.sequenceNumber)) {
              combined.set(ball.sequenceNumber, ball)
            }
          })
          return [...combined.values()].sort(
            (left, right) => left.sequenceNumber - right.sequenceNumber,
          )
        })
      }
    } catch (requestError) {
      if (!controller.signal.aborted
        && requestError?.code !== 'ERR_CANCELED') {
        setBallsError(requestError)
      }
    } finally {
      if (!controller.signal.aborted) {
        setBallsLoading(false)
      }
    }
  }, [invalidMatchId, matchId])

  useEffect(() => {
    setBalls([])
    loadBalls()
    return () => ballRequestControllerRef.current?.abort()
  }, [loadBalls])

  const refreshMatchFromBall = useCallback(async (event) => {
    const liveBall = event?.ball
    if (liveBall && Number.isInteger(liveBall.sequenceNumber)) {
      setBalls((current) => {
        const combined = new Map(
          current
            .filter((ball) => Number.isInteger(ball.sequenceNumber))
            .map((ball) => [ball.sequenceNumber, ball]),
        )
        combined.set(liveBall.sequenceNumber, liveBall)
        return [...combined.values()].sort(
          (left, right) => left.sequenceNumber - right.sequenceNumber,
        )
      })
    }

    if (invalidMatchId) {
      return
    }

    requestControllerRef.current?.abort()
    const controller = new AbortController()
    const requestVersion = ++requestVersionRef.current
    requestControllerRef.current = controller

    try {
      const data = await getMatchById(matchId, controller.signal)
      if (!controller.signal.aborted
        && requestVersion === requestVersionRef.current) {
        setMatch(data)
        setError(null)
        setNotFound(false)
      }
    } catch (requestError) {
      if (!controller.signal.aborted
        && requestVersion === requestVersionRef.current) {
        if (requestError.status === 404) {
          setNotFound(true)
        } else {
          setError(requestError)
        }
      }
    }
  }, [invalidMatchId, matchId])

  const { status: socketStatus } = useMatchWebSocket({
    matchId: invalidMatchId ? null : matchId,
    onBall: refreshMatchFromBall,
  })

  const status = match?.status || 'SCHEDULED'
  const isLive = status === 'LIVE'
  const createdAt = formatCreatedAt(match?.createdAt)

  return (
    <div className="app-shell">
      <header className="site-header">
        <div className="header-inner">
          <Link className="brand" to="/" aria-label="Krikbuzz Live home">
            <span className="brand-mark" aria-hidden="true">K</span>
            <span>
              <strong>Krikbuzz</strong>
              <small>LIVE</small>
            </span>
          </Link>

          <nav className="main-nav" aria-label="Primary navigation">
            <Link className="nav-link" to="/">Matches</Link>
            <span className={`connection-status connection-${socketStatus.toLowerCase()}`}>
              <span className="connection-dot" aria-hidden="true" />
              {socketStatus}
            </span>
          </nav>
        </div>
      </header>

      <main className="main-content scoreboard-content">
        <Link className="back-link" to="/">
          <ArrowLeft size={18} aria-hidden="true" />
          Back to matches
        </Link>

        {loading ? (
          <section className="scoreboard-panel" aria-label="Loading match" aria-busy="true">
            <div className="scoreboard-loading">
              <div className="skeleton skeleton-status" />
              <div className="skeleton skeleton-team" />
              <div className="skeleton scoreboard-skeleton-score" />
            </div>
          </section>
        ) : notFound ? (
          <section className="state-panel error-panel" role="alert">
            <p className="state-label">Match unavailable</p>
            <h2>{invalidMatchId ? 'Invalid match identifier' : 'Match not found'}</h2>
            <p>
              {invalidMatchId
                ? 'The match ID in the URL is not valid.'
                : 'No match exists for the requested identifier.'}
            </p>
            <Link className="state-button state-link" to="/">
              Back to matches
            </Link>
          </section>
        ) : error ? (
          <section className="state-panel error-panel" role="alert">
            <p className="state-label">Unable to load match</p>
            <h2>Connection problem</h2>
            <p>{error.message}</p>
            <button type="button" className="state-button" onClick={loadMatch}>
              <RefreshCw size={16} aria-hidden="true" />
              Try again
            </button>
          </section>
        ) : (
          <section className="scoreboard-panel" aria-labelledby="scoreboard-title">
            <div className="scoreboard-header">
              <div>
                <p className="eyebrow">Match #{match.id}</p>
                <h1 id="scoreboard-title">
                  {match.teamA} <span>vs</span> {match.teamB}
                </h1>
              </div>
              <span className={`status-badge status-${status.toLowerCase()}`}>
                {isLive && <span className="live-dot" aria-hidden="true" />}
                {status}
              </span>
            </div>

            <div className="scoreboard-main">
              <div className="prominent-score">
                <p>Score</p>
                <strong>
                  {match.totalRuns ?? 0}
                  <span>/{match.totalWickets ?? 0}</span>
                </strong>
              </div>

              <dl className="scoreboard-stats">
                <div>
                  <dt>Overs</dt>
                  <dd>{formatOvers(match.legalBallsBowled)}</dd>
                </div>
                <div>
                  <dt>Innings</dt>
                  <dd>{match.currentInnings ?? 1}</dd>
                </div>
              </dl>
            </div>

            {createdAt && (
              <p className="match-created">
                Match created <time dateTime={match.createdAt}>{createdAt}</time>
              </p>
            )}

            <BallFeed
              balls={balls}
              loading={ballsLoading}
              error={ballsError}
              onRetry={loadBalls}
            />
          </section>
        )}
      </main>
    </div>
  )
}

export default MatchScoreboardPage
