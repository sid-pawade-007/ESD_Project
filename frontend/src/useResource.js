import { useEffect, useState } from 'react'

export function useResource(load, params, enabled = true) {
  const [attempt, setAttempt] = useState(0)
  const [result, setResult] = useState(null)

  useEffect(() => {
    if (!enabled) return
    const controller = new AbortController()
    async function fetchData() {
      try {
        const data = await load(controller.signal, params)
        if (!controller.signal.aborted) setResult({ load, params, attempt, status: 'success', data })
      } catch (error) {
        if (!controller.signal.aborted) setResult({ load, params, attempt, status: 'error', error })
      }
    }
    fetchData()
    return () => controller.abort()
  }, [load, params, attempt, enabled])

  const current = enabled && result?.load === load && result.params === params && result.attempt === attempt
  return { ...(current ? result : { status: 'loading' }), retry: () => setAttempt((value) => value + 1) }
}
