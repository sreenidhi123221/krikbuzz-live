import { Link } from 'react-router-dom'

function formatOvers(legalBallsBowled) {
  const balls = Number.isInteger(legalBallsBowled) ? legalBallsBowled : 0
  return `${Math.floor(balls / 6)}.${balls % 6}`
}

function MatchCard({ match }) {
  const status = match.status || 'SCHEDULED'
  const isLive = status === 'LIVE'

  return (
    <Link
      className={`match-card match-card-link ${isLive ? 'live-card' : ''}`}
      to={`/matches/${match.id}`}
      aria-label={`View ${match.teamA} versus ${match.teamB}, match ${match.id}`}
    >
      <article>
      <div className="card-topline">
        <span className={`status-badge status-${status.toLowerCase()}`}>
          {isLive && <span className="live-dot" aria-hidden="true" />}
          {status}
        </span>
        <span className="match-id">Match #{match.id}</span>
      </div>

      <div className="teams" aria-label={`${match.teamA} versus ${match.teamB}`}>
        <div className="team-row">
          <span className="team-name">{match.teamA}</span>
        </div>
        <span className="versus">vs</span>
        <div className="team-row">
          <span className="team-name">{match.teamB}</span>
        </div>
      </div>

      <div className="score-row">
        <div>
          <p className="score-label">Score</p>
          <p className="score">
            {match.totalRuns ?? 0}
            <span>/{match.totalWickets ?? 0}</span>
          </p>
        </div>
        <div className="innings-stats">
          <div>
            <span>Overs</span>
            <strong>{formatOvers(match.legalBallsBowled)}</strong>
          </div>
          <div>
            <span>Innings</span>
            <strong>{match.currentInnings ?? 1}</strong>
          </div>
        </div>
      </div>
      </article>
    </Link>
  )
}

export default MatchCard
