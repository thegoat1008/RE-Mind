import { useEffect, useRef, useState } from 'react'
import { createRequestId, loadConversation, sendChat } from './chatApi.js'
import { useDictation } from './useDictation.js'
import './chat.css'

const designMessages = [
  { role: 'assistant', text: '보호자님, 오늘은 어떤 일이 있었나요?' },
  { role: 'user', text: '어머니가 밤마다 자주 깨셔서 걱정돼요.' },
  { role: 'assistant', text: '밤마다 깨시면 보호자님도 많이 지치셨겠어요. 최근 낮잠이나 저녁 활동에 변화가 있었나요?' },
]

function SourceList({ sources = [] }) {
  if (!sources.length) return null
  return <details className="oni-sources" open>
    <summary>참고 자료 {sources.length}건</summary>
    <ul>{sources.map(source => <li key={source.id}>
      {/^https?:\/\//i.test(source.sourceUrl)
        ? <a href={source.sourceUrl} target="_blank" rel="noreferrer">{source.title}</a>
        : <strong>{source.title}</strong>}
      {source.text && <p>{source.text}</p>}
      {source.fetchedAt && <small>자료 수집일 {source.fetchedAt.slice(0, 10)}</small>}
    </li>)}</ul>
  </details>
}

function Bubble({ role, text, sources }) {
  const user = role === 'user'
  return <div className={user ? 'design-166' : 'design-162'}>
    {!user && <img className="design-163" src="/assets/figma-v2/efa7a.svg" alt="온이" />}
    <div className={user ? 'design-167 oni-bubble oni-user' : 'design-164 oni-bubble'}>
      <p>{text}</p>
      {sources && <SourceList sources={sources} />}
    </div>
  </div>
}

export default function ChatPanel() {
  const designPreview = new URLSearchParams(window.location.hash.split('?')[1] || '').get('preview') === 'design'
  const [messages, setMessages] = useState([])
  const [draft, setDraft] = useState('')
  const [kind, setKind] = useState('TEXT')
  const [historyState, setHistoryState] = useState('loading')
  const [reload, setReload] = useState(0)
  const [pending, setPending] = useState(null)
  const [error, setError] = useState('')
  const [sending, setSending] = useState(false)
  const sendingLock = useRef(false)
  const list = useRef(null)
  const input = useRef(null)
  const voice = useDictation(text => {
    setDraft(current => [current, text].filter(Boolean).join(' ').slice(0, 2000))
    setKind('VOICE')
    input.current?.focus()
  })

  useEffect(() => {
    if (designPreview) {
      setMessages(designMessages)
      setHistoryState('ready')
      setError('')
      return
    }
    const controller = new AbortController()
    setHistoryState('loading')
    setError('')
    loadConversation(controller.signal).then(history => {
      if (!controller.signal.aborted) {
        setMessages(history)
        setHistoryState('ready')
      }
    }).catch(problem => {
      if (!controller.signal.aborted) {
        setHistoryState('error')
        setError(problem.message)
      }
    })
    return () => controller.abort()
  }, [reload])

  useEffect(() => {
    if (list.current) list.current.scrollTop = list.current.scrollHeight
  }, [messages, pending, sending, error, voice.notice, voice.listening])

  async function send(event) {
    event.preventDefault()
    const message = draft.trim()
    if (!message || sendingLock.current || voice.listening || historyState !== 'ready') return
    if (designPreview) {
      setMessages(previous => [...previous, { role: 'user', text: message },
        { role: 'assistant', text: '디자인 미리보기예요. 실제 온이의 답변은 서버에 연결하면 표시돼요.' }])
      setDraft('')
      return
    }
    const question = pending?.message === message && pending.inputKind === kind
      ? pending
      : { message, inputKind: kind, requestId: createRequestId() }
    sendingLock.current = true
    setPending(question)
    setSending(true)
    setError('')
    try {
      const answer = await sendChat(question)
      setMessages(previous => [...previous, { role: 'user', text: message },
        { role: 'assistant', text: answer.reply, sources: answer.sources }])
      setDraft('')
      setKind('TEXT')
      setPending(null)
    } catch (problem) {
      setError(problem.message)
    } finally {
      sendingLock.current = false
      setSending(false)
    }
  }

  const retry = pending && draft.trim() === pending.message && kind === pending.inputKind
  return <>
    <form className="design-159 oni-composer" onSubmit={send}>
      <div className="design-90">
        <input ref={input} className="design-input" aria-label="온이에게 보낼 메시지"
          placeholder="온이에게 편하게 물어보세요" maxLength={2000} value={draft} readOnly={sending}
          onChange={event => setDraft(event.target.value)}
          onKeyDown={event => { if (event.key === 'Enter' && event.nativeEvent.isComposing) event.preventDefault() }} />
        <button type="button" className="design-160" aria-label={voice.listening ? '음성 입력 마치기' : '음성 입력'}
          disabled={sending} onClick={voice.toggle}><img src="/assets/figma-v2/4bcbe.svg" alt="" /></button>
      </div>
      <button className="design-93" type="submit" aria-label={retry ? '다시 보내기' : '보내기'}
        disabled={sending || !draft.trim() || voice.listening || historyState !== 'ready'}>
        <img className="design-92" src="/assets/figma-v2/7e014.svg" alt="" />
      </button>
    </form>
    <div className="design-161 oni-messages" ref={list} role="log" aria-label="온이와의 대화" aria-live="polite">
      {designPreview && <p className="chat-design-preview-label">디자인 미리보기 · 예시 대화</p>}
      {historyState === 'loading' && <p>대화를 불러오고 있어요…</p>}
      {historyState === 'ready' && !messages.length && <Bubble role="assistant" text="보호자님, 오늘은 어떤 일이 있었나요?" />}
      {messages.map((turn, index) => <Bubble key={index} {...turn} />)}
      {pending && <Bubble role="user" text={pending.message} />}
      {sending && <p role="status">온이가 답변을 준비하고 있어요…</p>}
      {error && <div className="oni-notice" role="alert">
        <p>{error}</p>
        {historyState === 'error'
          ? <button onClick={() => setReload(n => n + 1)}>대화 다시 불러오기</button>
          : retry && <button onClick={send}>다시 보내기</button>}
      </div>}
      {!messages.length && !pending && historyState === 'ready' && <div className="oni-suggestions">
        {['요즘 돌보느라 지쳤어요', '치매 치료비 지원을 알려줘'].map(text =>
          <button key={text} type="button" onClick={() => { setKind('TEXT'); setDraft(text); input.current?.focus() }}>{text}</button>)}
      </div>}
      {voice.listening && <p role="status">듣고 있어요. 말씀을 마치면 내용을 확인한 뒤 보내 주세요.</p>}
      {voice.notice && <p role="status">{voice.notice}</p>}
    </div>
  </>
}
