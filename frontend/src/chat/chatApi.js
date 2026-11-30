const endpoint = '/api/chatbot'

async function request(path, options) {
  let response
  try {
    response = await fetch(endpoint + path, { credentials: 'same-origin', ...options })
  } catch (error) {
    if (error.name === 'AbortError') throw error
    throw new Error('온이 서버에 연결하지 못했어요. 연결을 확인한 뒤 다시 시도해 주세요.')
  }
  const data = await response.json().catch(() => null)
  if (!response.ok || !data) {
    throw new Error(data?.message || '온이 서버가 응답하지 않아요. 잠시 후 다시 시도해 주세요.')
  }
  return data
}

export async function loadConversation(signal) {
  const data = await request('/conversation', { signal })
  if (!Array.isArray(data.messages)) throw new Error('대화 기록을 읽지 못했어요.')
  return data.messages
}

export async function sendChat(question) {
  const data = await request('/chat', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(question),
  })
  if (typeof data.reply !== 'string' || data.requestId !== question.requestId) {
    throw new Error('답변을 확인하지 못했어요. 다시 보내기를 눌러 주세요.')
  }
  return data
}

export function createRequestId() {
  if (crypto.randomUUID) return crypto.randomUUID()
  // Local Wi-Fi demos can run on HTTP, where randomUUID is unavailable.
  const bytes = crypto.getRandomValues(new Uint8Array(16))
  bytes[6] = (bytes[6] & 0x0f) | 0x40
  bytes[8] = (bytes[8] & 0x3f) | 0x80
  const hex = Array.from(bytes, byte => byte.toString(16).padStart(2, '0')).join('')
  return [hex.slice(0, 8), hex.slice(8, 12), hex.slice(12, 16), hex.slice(16, 20), hex.slice(20)].join('-')
}
