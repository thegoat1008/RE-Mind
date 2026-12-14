// Local page for the Gmail account that sends signup codes (backend: /api/auth/admin/mail).
const api = '/api/auth/admin/mail'
const $ = (id) => document.getElementById(id)
const buttons = ['save', 'test', 'clear'].map($)

function show(text, kind = 'ok') {
  $('message').textContent = text
  $('message').dataset.kind = kind
}

async function call(method, path = '', body) {
  let response
  try {
    response = await fetch(api + path, {
      method,
      headers: body ? { 'Content-Type': 'application/json' } : {},
      body: body ? JSON.stringify(body) : undefined,
    })
  } catch {
    throw new Error('회원 서버(8081)에 연결하지 못했어요. 서버가 켜져 있는지 확인해 주세요.')
  }
  const data = await response.json().catch(() => null)
  if (!response.ok) throw new Error(data?.message || '회원 서버(8081)가 최신 버전인지 확인해 주세요. run-backend-mysql.cmd 로 다시 켜면 돼요.')
  return data
}

function render(status) {
  const box = $('status')
  if (!status.configured) {
    box.textContent = '아직 보내는 계정이 없어요. 인증 코드는 메일 대신 회원 서버 터미널에 표시돼요.'
    box.dataset.ok = 'false'
    $('clear').hidden = true
    return
  }
  const where = status.source === 'web' ? '이 화면에서 저장한 계정' : '.env.community 파일의 계정'
  box.textContent = `${status.username} 계정으로 인증 메일을 보내고 있어요. (${where})`
  box.dataset.ok = 'true'
  $('clear').hidden = status.source !== 'web'
  if (!$('username').value) $('username').value = status.username
}

async function busy(task) {
  buttons.forEach((button) => { button.disabled = true })
  try { await task() }
  catch (error) { show(error.message, 'error') }
  finally { buttons.forEach((button) => { button.disabled = false }) }
}

$('save-form').addEventListener('submit', (event) => {
  event.preventDefault()
  const username = $('username').value.trim()
  const password = $('password').value
  if (!username) return show('Gmail 주소를 입력해 주세요.', 'error')
  if (!password.trim()) return show('앱 비밀번호를 입력해 주세요.', 'error')
  show('Gmail에 로그인해 확인하는 중이에요...')
  return busy(async () => {
    render(await call('PUT', '', { username, password, from: $('from').value.trim() }))
    $('password').value = ''
    if (!$('test-to').value) $('test-to').value = username
    show('저장했어요. 이제 회원가입 인증 코드가 이 계정으로 발송돼요.')
  })
})

$('test-form').addEventListener('submit', (event) => {
  event.preventDefault()
  const email = $('test-to').value.trim()
  if (!email) return show('시험 메일을 받을 주소를 입력해 주세요.', 'error')
  show('보내는 중이에요...')
  return busy(async () => {
    await call('POST', '/test', { email })
    show(`${email} 받은편지함을 확인해 주세요. 안 보이면 스팸함도 확인해 주세요.`)
  })
})

$('clear').addEventListener('click', () => {
  if (!window.confirm('저장한 Gmail 계정을 지울까요? 지우면 인증 코드가 다시 터미널에 표시돼요.')) return
  busy(async () => {
    render(await call('DELETE'))
    show('지웠어요.')
  })
})

busy(async () => {
  try { render(await call('GET')) }
  catch (error) {
    $('status').textContent = '상태를 불러오지 못했어요. 아래 안내를 확인해 주세요.'
    throw error
  }
})
