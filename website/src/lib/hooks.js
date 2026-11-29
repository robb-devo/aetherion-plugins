import { useEffect, useState } from 'react'
import { api } from './api.js'
import { usePolling } from './usePolling.js'

/** Live player count of the network, refreshed every 30 s. */
export function useNetworkStatus() {
  const { data, loading } = usePolling(() => api.network(), { interval: 30000 })
  return { status: data, loading }
}

/** Standalone vanilla Java server (not on Velocity). */
export function useVanillaStatus() {
  const { data, loading } = usePolling(() => api.vanilla(), { interval: 30000 })
  return { status: data, loading }
}

/** Re-renders every `ms` so relative times (uptime, countdowns) stay live. */
export function useNow(ms = 1000) {
  const [now, setNow] = useState(() => Date.now())
  useEffect(() => {
    const id = window.setInterval(() => setNow(Date.now()), ms)
    return () => window.clearInterval(id)
  }, [ms])
  return now
}
