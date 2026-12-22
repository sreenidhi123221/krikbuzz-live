import { useEffect, useRef, useState } from 'react'
import { getMatchBalls } from '../api/matchApi'

const MAX_RETRY_DELAY = 30000
const MAX_RETRY_ATTEMPTS = 10

function buildWebSocketUrl(matchId, since) {
  const baseUrl = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080'

  let backendUrl
  try {
    backendUrl = new URL(baseUrl, window.location.origin)
  } catch {
    backendUrl = new URL('http://localhost:8080')
  }

  const protocol = backendUrl.protocol === 'https:' ? 'wss:' : 'ws:'
  return `${protocol}//${backendUrl.host}/ws?matchId=${encodeURIComponent(matchId)}&since=${since}`
}

export function useMatchWebSocket({
  matchId,
  onBall,
  enabled = true,
}) {
  const [status, setStatus] = useState(enabled ? 'Connecting' : 'Disconnected')
  const [latestSequence, setLatestSequence] = useState(0)

  const socketRef = useRef(null)
  const retryTimerRef = useRef(null)
  const retryAttemptRef = useRef(0)
  const latestSequenceRef = useRef(0)
  const recoveryInProgressRef = useRef(false)
  const mountedRef = useRef(true)
  const intentionalCloseRef = useRef(false)
  const processedSequenceRef = useRef(new Set())
  const pendingEventRef = useRef(null)
  const onBallRef = useRef(onBall)
  const recoveryControllerRef = useRef(null)

  useEffect(() => {
    onBallRef.current = onBall
  }, [onBall])

  useEffect(() => {
    mountedRef.current = true
    latestSequenceRef.current = 0
    processedSequenceRef.current = new Set()
    pendingEventRef.current = null
    recoveryInProgressRef.current = false

    if (!enabled || !matchId) {
      setStatus('Disconnected')
      return () => {
        mountedRef.current = false
      }
    }

    let disposed = false

    const clearRetryTimer = () => {
      if (retryTimerRef.current) {
        window.clearTimeout(retryTimerRef.current)
        retryTimerRef.current = null
      }
    }

    const updateLatestSequence = (sequence) => {
      if (sequence > latestSequenceRef.current) {
        latestSequenceRef.current = sequence
        setLatestSequence(sequence)
      }
    }

    const recoverMissedEvents = async () => {
      if (disposed || recoveryInProgressRef.current) {
        return
      }

      recoveryInProgressRef.current = true
      const recoverySequence = latestSequenceRef.current
      const controller = new AbortController()
      recoveryControllerRef.current = controller

      try {
        const response = await getMatchBalls(
          matchId,
          recoverySequence,
          controller.signal,
        )
        if (disposed) {
          return
        }

        const balls = Array.isArray(response?.balls) ? response.balls : []
        const recovered = balls
          .map((ball) => ({
            type: 'ball',
            seq: ball.sequenceNumber,
            matchId: Number(matchId),
            ball,
          }))
          .filter((event) =>
            Number.isInteger(event.seq)
            && event.seq > latestSequenceRef.current
            && !processedSequenceRef.current.has(event.seq)
          )
          .sort((left, right) => left.seq - right.seq)

        for (const event of recovered) {
          processedSequenceRef.current.add(event.seq)
          updateLatestSequence(event.seq)
          onBallRef.current?.(event)
        }
      } catch (error) {
        if (!disposed && error?.code !== 'ERR_CANCELED') {
          setStatus('Error')
        }
      } finally {
        if (recoveryControllerRef.current === controller) {
          recoveryControllerRef.current = null
        }
        recoveryInProgressRef.current = false

        if (disposed) {
          return
        }

        const pending = pendingEventRef.current
        pendingEventRef.current = null
        if (pending) {
          processBallEvent(pending)
        }
      }
    }

    const processBallEvent = (event) => {
      if (disposed) {
        return
      }

      if (
        event?.type !== 'ball'
        || !Number.isInteger(event.seq)
        || event.seq < 1
        || Number(event.matchId) !== Number(matchId)
        || !event.ball
      ) {
        setStatus('Error')
        return
      }

      if (
        processedSequenceRef.current.has(event.seq)
        || event.seq <= latestSequenceRef.current
      ) {
        return
      }

      if (event.seq > latestSequenceRef.current + 1) {
        pendingEventRef.current = event
        recoverMissedEvents()
        return
      }

      processedSequenceRef.current.add(event.seq)
      updateLatestSequence(event.seq)
      setStatus('Live')
      onBallRef.current?.(event)
    }

    const scheduleReconnect = () => {
      if (disposed) {
        return
      }

      if (retryAttemptRef.current >= MAX_RETRY_ATTEMPTS) {
        setStatus('Disconnected')
        return
      }

      setStatus('Reconnecting')
      const delay = Math.min(
        1000 * (2 ** retryAttemptRef.current),
        MAX_RETRY_DELAY,
      )
      retryAttemptRef.current += 1
      clearRetryTimer()
      retryTimerRef.current = window.setTimeout(() => {
        retryTimerRef.current = null
        connect()
      }, delay)
    }

    const connect = () => {
      if (disposed || socketRef.current?.readyState === WebSocket.OPEN
        || socketRef.current?.readyState === WebSocket.CONNECTING) {
        return
      }

      setStatus(retryAttemptRef.current > 0 ? 'Reconnecting' : 'Connecting')
      intentionalCloseRef.current = false

      const socket = new WebSocket(
        buildWebSocketUrl(matchId, latestSequenceRef.current),
      )
      socketRef.current = socket

      socket.onopen = () => {
        if (disposed) {
          socket.close()
          return
        }

        retryAttemptRef.current = 0
        setStatus('Live')
        recoverMissedEvents()
      }

      socket.onmessage = (messageEvent) => {
        if (disposed) {
          return
        }

        try {
          const event = JSON.parse(messageEvent.data)
          processBallEvent(event)
        } catch {
          setStatus('Error')
        }
      }

      socket.onerror = () => {
        if (!disposed) {
          setStatus('Error')
        }
      }

      socket.onclose = () => {
        if (socketRef.current === socket) {
          socketRef.current = null
        }

        if (!disposed && !intentionalCloseRef.current) {
          scheduleReconnect()
        }
      }
    }

    connect()

    return () => {
      disposed = true
      mountedRef.current = false
      clearRetryTimer()
      recoveryControllerRef.current?.abort()
      recoveryControllerRef.current = null
      intentionalCloseRef.current = true

      if (socketRef.current) {
        socketRef.current.onopen = null
        socketRef.current.onmessage = null
        socketRef.current.onerror = null
        socketRef.current.onclose = null
        if (socketRef.current.readyState === WebSocket.OPEN
          || socketRef.current.readyState === WebSocket.CONNECTING) {
          socketRef.current.close(1000)
        }
        socketRef.current = null
      }
    }
  }, [enabled, matchId])

  return {
    status,
    latestSequence,
  }
}
