import { useEffect, useRef, useState } from 'react'

export function useDictation(onTranscript) {
  const recognition = useRef(null)
  const [listening, setListening] = useState(false)
  const [notice, setNotice] = useState('')

  useEffect(() => () => {
    const active = recognition.current
    if (active) {
      active.onresult = active.onend = active.onerror = null
      active.abort()
    }
  }, [])

  function toggle() {
    if (recognition.current) {
      recognition.current.stop()
      return
    }
    const SpeechRecognition = window.SpeechRecognition || window.webkitSpeechRecognition
    if (!SpeechRecognition) {
      setNotice('이 브라우저에서는 음성 입력을 지원하지 않아요. 글로 입력해 주세요.')
      return
    }
    try {
      const engine = new SpeechRecognition()
      recognition.current = engine
      engine.lang = 'ko-KR'
      engine.onresult = event => {
        const transcript = event.results[0]?.[0]?.transcript?.trim()
        if (transcript) onTranscript(transcript)
      }
      engine.onend = () => { recognition.current = null; setListening(false) }
      engine.onerror = event => {
        if (event.error === 'aborted') return
        setNotice(event.error === 'not-allowed' ? '마이크 사용을 허용하거나 글로 입력해 주세요.' : '잘 듣지 못했어요. 다시 말씀해 주세요.')
      }
      setNotice('')
      engine.start()
      setListening(true)
    } catch {
      recognition.current = null
      setListening(false)
      setNotice('마이크를 열지 못했어요. 글로 입력해 주세요.')
    }
  }

  return { listening, notice, toggle }
}
