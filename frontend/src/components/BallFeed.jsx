import { useEffect, useRef } from 'react'

function formatExtra(extraType) {
  switch (extraType) {
    case 'WIDE':
      return 'Wide'
    case 'NO_BALL':
      return 'No-ball'
    case 'BYE':
      return 'Bye'
    case 'LEG_BYE':
      return 'Leg bye'
    default:
      return null
  }
}

function formatOutcome(ball) {
  const extra = formatExtra(ball.extraType)

  if (ball.wicket) {
    return extra ? `Wicket · ${extra}` : 'Wicket'
  }

  if (extra) {
    return `${extra}${ball.extraRuns ? ` · ${ball.extraRuns} extra` : ''}`
  }

  if (ball.totalRuns === 0) {
    return 'Dot ball'
  }

  if ([1, 2, 3, 4, 6].includes(ball.totalRuns)) {
    return `${ball.totalRuns} run${ball.totalRuns === 1 ? '' : 's'}`
  }

  return `${ball.totalRuns ?? 0} runs`
}

function formatOver(ball) {
  if (Number.isInteger(ball.overNumber) && Number.isInteger(ball.ballNumber)) {
    return `${ball.overNumber}.${ball.ballNumber}`
  }
  return null
}

function BallFeed({ balls, loading, error, onRetry }) {
  const feedEndRef = useRef(null)

  useEffect(() => {
    feedEndRef.current?.scrollIntoView({ block: 'nearest' })
  }, [balls])

  if (loading) {
    return (
      <section className="ball-feed" aria-label="Loading ball-by-ball feed" aria-busy="true">
        <div className="ball-feed-header">
          <div>
            <p className="eyebrow">Delivery feed</p>
            <h2>Ball by ball</h2>
          </div>
        </div>
        <div className="ball-feed-list">
          {[1, 2, 3].map((item) => (
            <div className="ball-row skeleton-ball-row" key={item} aria-hidden="true">
              <div className="skeleton skeleton-ball" />
              <div className="skeleton skeleton-ball-detail" />
            </div>
          ))}
        </div>
      </section>
    )
  }

  if (error) {
    return (
      <section className="ball-feed" aria-label="Ball-by-ball feed">
        <div className="ball-feed-header">
          <div>
            <p className="eyebrow">Delivery feed</p>
            <h2>Ball by ball</h2>
          </div>
        </div>
        <div className="ball-feed-state" role="alert">
          <p>Unable to load deliveries.</p>
          <button type="button" className="state-button" onClick={onRetry}>
            Try again
          </button>
        </div>
      </section>
    )
  }

  if (balls.length === 0) {
    return (
      <section className="ball-feed" aria-label="Ball-by-ball feed">
        <div className="ball-feed-header">
          <div>
            <p className="eyebrow">Delivery feed</p>
            <h2>Ball by ball</h2>
          </div>
        </div>
        <div className="ball-feed-state">
          <p>No deliveries have been recorded yet.</p>
        </div>
      </section>
    )
  }

  return (
    <section className="ball-feed" aria-labelledby="ball-feed-title">
      <div className="ball-feed-header">
        <div>
          <p className="eyebrow">Delivery feed</p>
          <h2 id="ball-feed-title">Ball by ball</h2>
        </div>
        <span className="delivery-count">
          {balls.length} {balls.length === 1 ? 'delivery' : 'deliveries'}
        </span>
      </div>

      <ol className="ball-feed-list" aria-live="polite" aria-relevant="additions">
        {balls.map((ball) => {
          const over = formatOver(ball)
          const outcome = formatOutcome(ball)
          const extra = formatExtra(ball.extraType)

          return (
            <li className={`ball-row ${ball.wicket ? 'wicket-row' : ''}`} key={ball.sequenceNumber ?? ball.id}>
              <div className="ball-marker" aria-label={`Sequence ${ball.sequenceNumber}`}>
                <strong>{ball.sequenceNumber}</strong>
                {over && <span>Over {over}</span>}
              </div>
              <div className="ball-result">
                <span className={`outcome outcome-${outcome.toLowerCase().replace(/[^a-z0-9]+/g, '-')}`}>
                  {outcome}
                </span>
                <span className="delivery-details">
                  {ball.batsmanRuns !== undefined && `Bat: ${ball.batsmanRuns}`}
                  {ball.extraRuns !== undefined && ball.extraRuns > 0 && extra
                    ? ` · Extra: ${ball.extraRuns}`
                    : ''}
                  {ball.totalRuns !== undefined && ` · Total: ${ball.totalRuns}`}
                  {ball.innings !== undefined && ` · Innings ${ball.innings}`}
                </span>
              </div>
            </li>
          )
        })}
        <li ref={feedEndRef} aria-hidden="true" className="feed-end" />
      </ol>
    </section>
  )
}

export default BallFeed
