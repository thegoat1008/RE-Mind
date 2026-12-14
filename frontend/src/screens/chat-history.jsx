import { useEffect, useState } from 'react'
import { loadConversation } from '../chat/chatApi.js'

const assets = '/assets/figma-v2/'
const examples = [
  { mode: '공감', when: '오늘 오전', title: '요즘 너무 지쳐요.' },
  { mode: '해결책', when: '어제', title: '같은 질문을 계속 반복하세요.' },
  { mode: '해결책', when: '10월 15일', title: '밤마다 깨서 돌아다니세요.' },
  { mode: '공감', when: '10월 12일', title: '혼자 감당하는 게 외로워요.' },
]
export default function ChatHistory() {
  const preview = new URLSearchParams(window.location.hash.split('?')[1] || '').get('preview') === 'design'
  const [rows, setRows] = useState(preview ? examples : [])
  const [loading, setLoading] = useState(!preview)
  const [error, setError] = useState('')
  const [reload, setReload] = useState(0)

  useEffect(() => {
    if (preview) return
    const controller = new AbortController()
    setLoading(true)
    setError('')
    loadConversation(controller.signal).then((messages) => {
      if (controller.signal.aborted) return
      const first = messages.find((message) => message.role === 'user')
      setRows(first ? [{ mode: '대화', when: '현재 세션', title: first.text || first.content || '온이와 나눈 대화' }] : [])
      setLoading(false)
    }).catch((problem) => {
      if (controller.signal.aborted) return
      setRows([])
      setError(problem.message)
      setLoading(false)
    })
    return () => controller.abort()
  }, [reload, preview])

  return <div className="design-1 chat-history-screen" data-name="09-3 AI 챗팅 · 이전 대화">
    <div className="chat-history-status" aria-hidden="true">
      <span>9:41</span>
      <div><img src={assets + '4c652.svg'} alt="" /><img src={assets + 'f883c.svg'} alt="" /><img src={assets + '9efe4.svg'} alt="" /></div>
    </div>
    <div className="chat-history-content">
      <header className="chat-history-header">
        <button type="button" aria-label="대화 선택으로 돌아가기" onClick={() => { window.location.hash = '/chat-modes' }}>
          <img src={assets + '905bb.svg'} alt="" />
        </button>
        <h1>이전 대화</h1>
      </header>
      <div className="chat-history-list">
        {rows.map((row, index) => <button type="button" className="chat-history-card" key={row.id || index}
          onClick={() => { window.location.hash = preview ? '/chat?preview=design' : '/chat' }} aria-label={row.title + ' 이어서 대화하기'}>
          <span className="chat-history-meta">
            <span className={'chat-history-tag ' + (row.mode === '공감' ? 'is-empathy' : '')}>{row.mode}</span>
            <span className="chat-history-when">{row.when}</span>
          </span>
          <span className="chat-history-summary">
            <span className="chat-history-title">{row.title}</span>
            <svg className="chat-history-chevron" width="24" height="24" viewBox="0 0 24 24" fill="none" aria-hidden="true">
              <path d="m9 5 7 7-7 7" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" />
            </svg>
          </span>
        </button>)}
        {loading && <p className="chat-history-message" role="status">이전 대화를 불러오고 있어요…</p>}
        {error && <div className="chat-history-message" role="alert"><p>{error}</p><button type="button" onClick={() => setReload((value) => value + 1)}>다시 시도</button></div>}
        {!loading && !error && rows.length === 0 && <div className="chat-history-message">
          <p>아직 나눈 대화가 없어요.</p>
          <button type="button" onClick={() => { window.location.hash = '/chat-modes' }}>온이와 대화 시작하기</button>
        </div>}
      </div>
      {rows.length > 0 && <p className="chat-history-help">이어서 하면 온이가 이전 이야기를 참고해요.</p>}
      {!preview && <p className="chat-history-session-note">현재 브라우저 세션의 대화만 표시돼요.</p>}
    </div>
  </div>
}
